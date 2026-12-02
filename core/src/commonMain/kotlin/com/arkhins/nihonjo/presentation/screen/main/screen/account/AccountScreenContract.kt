package com.arkhins.nihonjo.presentation.screen.main.screen.account

import androidx.compose.runtime.Composable
import io.ktor.http.Url
import kotlinx.serialization.Serializable
import com.arkhins.nihonjo.presentation.screen.main.MainNavigationState

interface AccountScreenContract {

    companion object {

        const val ACCOUNT_WEB_PAGE_URL = "https://nihonjo.arkhins.com/account"
        const val ACCOUNT_DELETE_URL = "$ACCOUNT_WEB_PAGE_URL?delete=true"
        const val DEEP_LINK_AUTH_REDIRECT_URL = "nihonjo://signin"

        /** The sign-in page for phones; [state] comes from AccountManager.startSignIn. */
        fun deepLinkAuthUrl(state: String): String = "$ACCOUNT_WEB_PAGE_URL?deepLinkAuth=true&state=$state"

        /** The sign-in page for desktop, which posts back to the app's local port. */
        fun serverAuthUrl(port: Int, state: String): String = "$ACCOUNT_WEB_PAGE_URL?callbackPort=$port&state=$state"

        fun parseDeepLink(url: String): ScreenData? {
            return Url(url).parameters.run {
                ScreenData(
                    refreshToken = get("refreshToken") ?: return@run null,
                    idToken = get("idToken") ?: return@run null,
                    // Links without the code (old website, or not started here) are refused later.
                    state = get("state") ?: ""
                )
            }
        }
    }

    @Serializable
    data class ScreenData(
        val refreshToken: String,
        val idToken: String,
        val state: String
    ) {
        // Never print the tokens: this object ends up in logs (navigation, deep links).
        override fun toString(): String = "ScreenData(tokens hidden)"
    }

    interface Content {

        @Composable
        operator fun invoke(
            state: MainNavigationState,
            data: ScreenData?
        )

    }

}