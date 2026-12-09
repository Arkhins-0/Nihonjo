package com.arkhins.nihonjo.presentation.screen.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalUriHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import com.arkhins.nihonjo.core.AccountManager
import com.arkhins.nihonjo.core.AccountState
import com.arkhins.nihonjo.core.ApiRequestIssue
import com.arkhins.nihonjo.core.HttpResponseException
import io.ktor.http.HttpStatusCode
import com.arkhins.nihonjo.core.sync.SyncFeatureState
import com.arkhins.nihonjo.core.sync.SyncManager
import com.arkhins.nihonjo.core.sync.SyncState
import com.arkhins.nihonjo.core.user_data.DeleteLocalDataUseCase
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import kotlinx.coroutines.launch
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.AndroidAccountScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountProfile
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenContainer
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenError
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenLoading
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenSignOutBlocked
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenSignedIn
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenSignedOut

object AndroidAccountScreenContent : AccountScreenContract.Content {

    @Composable
    override fun invoke(
        state: MainNavigationState,
        data: AccountScreenContract.ScreenData?
    ) {

        val viewModel = getMultiplatformViewModel<AndroidAccountScreenContract.ViewModel>()
        val uriHandler = LocalUriHandler.current

        LaunchedEffect(Unit) {
            if (data != null) viewModel.signIn(data)
        }

        FdroidAccountScreenUI(
            state = viewModel.state.collectAsState(),
            onUpClick = { state.navigateBack() },
            onSignInClick = { uriHandler.openUri(AccountScreenContract.deepLinkAuthUrl(viewModel.startSignIn())) },
            onSignOutClick = { viewModel.signOut() },
            onOpenSyncClick = { state.navigate(MainDestination.Sync) },
            refresh = { viewModel.refresh() },
            setName = viewModel::setName,
            setPhoto = viewModel::setPhoto,
            removePhoto = viewModel::removePhoto,
            message = viewModel.message.collectAsState().value
        )

    }

}

interface AndroidAccountScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>
        /** A fresh one-time sign-in code for the website to hand back. */
        fun startSignIn(): String
        fun signIn(data: AccountScreenContract.ScreenData)
        fun signOut()
        fun refresh()
        /** A short line under the profile: saving, saved, or what went wrong. */
        val message: StateFlow<String?>
        fun setName(name: String)
        fun setPhoto(jpeg: ByteArray)
        fun removePhoto()
    }

    sealed interface ScreenState {
        data object Loading : ScreenState
        data object SignedOut : ScreenState
        data class SignedIn(
            val email: String,
            val issue: ApiRequestIssue?,
            val profile: AccountProfile = AccountProfile()
        ) : ScreenState

        data class Error(
            val issue: ApiRequestIssue
        ) : ScreenState

        /** Sign-out couldn't sync first, so the account stays signed in; [message] says why. */
        data class SignOutBlocked(
            val message: String
        ) : ScreenState
    }

}

@Composable
fun FdroidAccountScreenUI(
    state: State<ScreenState>,
    onUpClick: () -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onOpenSyncClick: () -> Unit,
    refresh: () -> Unit,
    setName: (String) -> Unit,
    setPhoto: (ByteArray) -> Unit,
    removePhoto: () -> Unit,
    message: String?
) {

    AccountScreenContainer(
        state = state,
        onUpClick = onUpClick
    ) { screenState ->

        when (screenState) {
            ScreenState.SignedOut -> {
                AccountScreenSignedOut(
                    startSignIn = onSignInClick
                )
            }

            ScreenState.Loading -> {
                AccountScreenLoading()
            }

            is ScreenState.SignedIn -> {
                AccountScreenSignedIn(
                    email = screenState.email,
                    issue = screenState.issue,
                    refresh = refresh,
                    signOut = onSignOutClick,
                    signIn = onSignInClick,
                    profile = screenState.profile,
                    setName = setName,
                    setPhoto = setPhoto,
                    removePhoto = removePhoto,
                    message = message
                )
            }

            is ScreenState.Error -> {
                AccountScreenError(
                    issue = screenState.issue,
                    startSignIn = onSignInClick
                )
            }

            is ScreenState.SignOutBlocked -> {
                AccountScreenSignOutBlocked(
                    message = screenState.message,
                    openSync = onOpenSyncClick,
                    tryAgain = onSignOutClick
                )
            }
        }

    }

}

class AndroidAccountScreenViewModel(
    private val coroutineScope: CoroutineScope,
    private val accountManager: AccountManager,
    private val syncManager: SyncManager,
    private val deleteLocalDataUseCase: DeleteLocalDataUseCase,
    private val appPreferences: PreferencesContract.AppPreferences
) : AndroidAccountScreenContract.ViewModel {

    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)
    override val state: StateFlow<ScreenState> = _state

    init {

        accountManager.state
            .onEach {
                _state.value = when (it) {
                    AccountState.Loading -> ScreenState.Loading
                    AccountState.LoggedOut -> ScreenState.SignedOut
                    is AccountState.LoggedIn -> ScreenState.SignedIn(
                        email = it.email,
                        issue = it.issue,
                        profile = AccountProfile(name = it.name, photo = it.photo, providers = it.providers, emailVerified = it.emailVerified)
                    )

                    is AccountState.Error -> ScreenState.Error(it.issue)
                }
            }
            .launchIn(coroutineScope)

    }

    override fun startSignIn(): String = accountManager.startSignIn()

    override fun signIn(data: AccountScreenContract.ScreenData) {
        accountManager.signIn(data.refreshToken, data.idToken, data.state)
    }

    /**
     * Signing out first syncs this device with the cloud, then clears the device's data, so the
     * next account starts clean and nothing from this account is left behind. If the sync can't
     * finish (offline, or the two sides differ), the account stays signed in and says why.
     */
    override fun signOut() {
        val sync = syncManager.state.value as? SyncFeatureState.Enabled
        _state.value = ScreenState.Loading
        coroutineScope.launch {
            val result = sync?.sync()?.await()
            if (result !is SyncState.TrackingChanges) {
                val why = if (result is SyncState.Conflict)
                    "This phone and the cloud have different data. Open Sync, choose which to keep, then try again."
                else if (sync == null)
                    "Sync is off, so your progress isn't saved yet. Open Sync to turn it on, then try again."
                else
                    "Couldn't sync your progress, so you're still signed in. Connect to the internet and try again."
                _state.value = ScreenState.SignOutBlocked(why)
                return@launch
            }
            deleteLocalDataUseCase()
            // Marks the device as empty, so the next sign-in downloads that account's data.
            appPreferences.localDataTimestamp.set(null)
            appPreferences.lastSyncedDataInfo.set(null)
            accountManager.signOut()
        }
    }

    override fun refresh() {
        accountManager.refreshUserData()
    }

    private val _message = MutableStateFlow<String?>(null)
    override val message: StateFlow<String?> = _message

    override fun setName(name: String) = save("Saving your name…", "Name saved") { accountManager.setName(name) }
    override fun setPhoto(jpeg: ByteArray) = save("Uploading your photo…", "Photo saved") { accountManager.setPhoto(jpeg) }
    override fun removePhoto() = save("Removing your photo…", "Photo removed") { accountManager.removePhoto() }

    private fun save(doing: String, done: String, action: suspend () -> Result<Unit>) {
        _message.value = doing
        coroutineScope.launch {
            _message.value = action().fold(
                onSuccess = { done },
                onFailure = {
                    if ((it as? HttpResponseException)?.statusCode == HttpStatusCode.Forbidden) {
                        // The website refuses changes until the email is confirmed.
                        accountManager.refreshUserData()
                        return@fold "Confirm your email first: open the link we sent you, then tap Refresh."
                    }
                    when (ApiRequestIssue.classify(it)) {
                        ApiRequestIssue.NoConnection -> "No connection. Try again when you're online."
                        else -> "Couldn't save that. Try again in a moment."
                    }
                }
            )
        }
    }

}
