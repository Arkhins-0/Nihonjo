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
import com.arkhins.nihonjo.presentation.getMultiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.AndroidAccountScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenContainer
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenContract
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenError
import com.arkhins.nihonjo.presentation.screen.main.screen.account.AccountScreenLoading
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
            refresh = { viewModel.refresh() }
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
    }

    sealed interface ScreenState {
        data object Loading : ScreenState
        data object SignedOut : ScreenState
        data class SignedIn(
            val email: String,
            val issue: ApiRequestIssue?
        ) : ScreenState

        data class Error(
            val issue: ApiRequestIssue
        ) : ScreenState
    }

}

@Composable
fun FdroidAccountScreenUI(
    state: State<ScreenState>,
    onUpClick: () -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    refresh: () -> Unit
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
                    signIn = onSignInClick
                )
            }

            is ScreenState.Error -> {
                AccountScreenError(
                    issue = screenState.issue,
                    startSignIn = onSignInClick
                )
            }
        }

    }

}

class AndroidAccountScreenViewModel(
    coroutineScope: CoroutineScope,
    private val accountManager: AccountManager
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
                        issue = it.issue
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

    override fun signOut() {
        accountManager.signOut()
    }

    override fun refresh() {
        accountManager.refreshUserData()
    }

}
