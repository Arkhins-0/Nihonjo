package com.arkhins.nihonjo.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.core.logger.Logger
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import org.koin.core.module.Module
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesUserInfo

interface AccountManager {
    val state: StateFlow<AccountState>

    /**
     * Begins a sign-in: returns a fresh one-time code to send to the website, which hands it
     * back with the tokens. Only an answer carrying this code is accepted by [signIn].
     */
    fun startSignIn(): String

    /** Signs in with tokens from the website, if [state] is the code from [startSignIn]. */
    fun signIn(refreshToken: String, idToken: String, state: String)
    fun signOut()
    fun refreshUserData()
    fun invalidateAuth()

    /** Changes the account's name; empty goes back to the Google name, or none. */
    suspend fun setName(name: String): Result<Unit>
    suspend fun setPhoto(jpeg: ByteArray): Result<Unit>
    suspend fun removePhoto(): Result<Unit>
}

sealed interface AccountState {

    data object Loading : AccountState

    data object LoggedOut : AccountState

    data class LoggedIn(
        val email: String,
        val issue: ApiRequestIssue?,
        val name: String = "",
        val photo: String? = null,
        val providers: List<String> = emptyList(),
        val emailVerified: Boolean = true
    ) : AccountState {
        val hasPassword: Boolean get() = "password" in providers
        val hasGoogle: Boolean get() = "google.com" in providers
    }

    data class Error(
        val issue: ApiRequestIssue
    ) : AccountState

}

fun Module.addAccountDefinitions() {

    single<AccountManager> {
        DefaultAccountManager(
            coroutineScope = CoroutineScope(Dispatchers.IO),
            appPreferences = get(),
            networkApi = get()
        )
    }

}

class DefaultAccountManager(
    private val coroutineScope: CoroutineScope,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val networkApi: NetworkApi
) : AccountManager {

    private val _state = MutableStateFlow<AccountState>(AccountState.Loading)
    override val state: StateFlow<AccountState> = _state

    init {
        _state.launchWhenHasSubscribers(coroutineScope) { updateStateFromLocal() }
    }

    /** Also kept in memory, so the answer is accepted even before the stored copy is written. */
    private var pendingSignInState: String? = null

    @OptIn(ExperimentalUuidApi::class)
    override fun startSignIn(): String {
        val state = Uuid.random().toHexString()
        pendingSignInState = state
        coroutineScope.launch { appPreferences.signInState.set(state) }
        return state
    }

    override fun signIn(refreshToken: String, idToken: String, state: String) {
        _state.value = AccountState.Loading
        coroutineScope.launch {
            // A sign-in link must answer one this app started; otherwise any web page could
            // open nihonjo://signin with someone else's tokens, and the next sync would upload
            // this device's progress to that account. Each code works once.
            val expected = pendingSignInState ?: appPreferences.signInState.get()
            if (expected == null || expected != state) {
                // The waiting code is kept, so a stray link can't spoil a real sign-in in progress.
                Logger.d("Ignoring a sign-in this app didn't start")
                updateStateFromLocal(
                    ApiRequestIssue.Other(IllegalStateException("This sign-in wasn't started from this app. Tap Sign in again."))
                )
                return@launch
            }
            pendingSignInState = null
            appPreferences.signInState.set(null)

            appPreferences.refreshToken.set(refreshToken)
            appPreferences.idToken.set(idToken)
            updateStateFromRemote()
        }
    }

    override fun signOut() {
        _state.value = AccountState.LoggedOut
        coroutineScope.launch { clearUserData() }
    }

    override fun refreshUserData() {
        _state.value = AccountState.Loading
        coroutineScope.launch { updateStateFromRemote() }
    }

    override fun invalidateAuth() {
        coroutineScope.launch { updateStateFromLocal(ApiRequestIssue.NotAuthenticated) }
    }

    private suspend fun updateStateFromRemote() {
        val apiUserInfo = networkApi.getUserInfo().getOrElse {
            updateStateFromLocal(ApiRequestIssue.classify(it))
            return
        }

        val userInfo = apiUserInfo.toPreferencesType()
        appPreferences.userInfo.set(userInfo)

        updateStateFromLocal()
    }

    private suspend fun updateStateFromLocal(issue: ApiRequestIssue? = null) {
        // The network client clears the tokens when Firebase refuses them for good (the account
        // was deleted or disabled). Then the account is gone: show it signed out, not the old email.
        val accountGone = appPreferences.refreshToken.get() == null && appPreferences.userInfo.get() != null
        if (accountGone) clearUserData()
        val userInfo = appPreferences.userInfo.get()

        _state.value = when {
            accountGone -> AccountState.LoggedOut

            userInfo != null -> AccountState.LoggedIn(
                email = userInfo.email,
                issue = issue,
                name = userInfo.name,
                photo = userInfo.photo,
                providers = userInfo.providers,
                emailVerified = userInfo.emailVerified
            )

            issue != null -> AccountState.Error(issue)

            else -> AccountState.LoggedOut
        }
    }

    // The stored format keeps its old subscription fields so saved accounts still load; they are unused.
    private fun ApiUserInfo.toPreferencesType(): PreferencesUserInfo = PreferencesUserInfo(
        email = email,
        subscriptionEnabled = true,
        subscriptionDue = null,
        name = name,
        photo = photo,
        providers = providers,
        emailVerified = emailVerified
    )

    override suspend fun setName(name: String): Result<Unit> = applyProfile(networkApi.setUserName(name))
    override suspend fun setPhoto(jpeg: ByteArray): Result<Unit> = applyProfile(networkApi.uploadUserPhoto(jpeg))
    override suspend fun removePhoto(): Result<Unit> = applyProfile(networkApi.deleteUserPhoto())

    /** Saves the profile the server answered with and shows it. */
    private suspend fun applyProfile(result: Result<ApiUserInfo>): Result<Unit> = result.mapCatching {
        appPreferences.userInfo.set(it.toPreferencesType())
        updateStateFromLocal()
    }

    private suspend fun clearUserData() {
        appPreferences.apply {
            refreshToken.set(null)
            idToken.set(null)
            userInfo.set(null)
        }
    }

}