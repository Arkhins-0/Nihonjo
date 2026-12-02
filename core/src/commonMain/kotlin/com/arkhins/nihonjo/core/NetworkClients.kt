package com.arkhins.nihonjo.core

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.authProvider
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.RefreshTokensParams
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.koin.core.module.Module
import com.arkhins.nihonjo.BuildConfig
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract

interface NetworkClients {

    val unauthenticatedClient: HttpClient

    val authenticatedClient: HttpClient
    fun invalidateTokens()

}

fun Module.addNetworkClientsDefinitions() {

    factory<HttpClientEngineFactory<*>> { CIO }

    single<NetworkClients> {
        DefaultNetworkClients(
            appPreferences = get(),
            engineFactory = get()
        )
    }

}

class DefaultNetworkClients(
    private val appPreferences: PreferencesContract.AppPreferences,
    engineFactory: HttpClientEngineFactory<*>
) : NetworkClients {

    private val coroutineScope = CoroutineScope(Dispatchers.Unconfined)

    init {
        appPreferences.refreshToken.onModified
            .onEach { invalidateTokens() }
            .launchIn(coroutineScope)
    }

    override val unauthenticatedClient: HttpClient = HttpClient(engineFactory)
    override val authenticatedClient: HttpClient = HttpClient(engineFactory) {
        install(Auth) {
            bearer {
                loadTokens(::loadInitialTokens)
                refreshTokens(::tokenRefreshHandler)
            }
        }
    }

    override fun invalidateTokens() {
        authenticatedClient.authProvider<BearerAuthProvider>()!!.clearToken()
    }

    private suspend fun loadInitialTokens(): BearerTokens? {
        val (refreshToken, idToken) = appPreferences.run {
            refreshToken.get() to idToken.get()
        }
        return if (refreshToken != null && idToken != null) {
            BearerTokens(accessToken = idToken, refreshToken = refreshToken)
        } else {
            null
        }
    }

    private suspend fun tokenRefreshHandler(params: RefreshTokensParams): BearerTokens? {
        Logger.d("Session expired, refreshing token")

        val refreshToken = appPreferences.refreshToken.get()
        if (refreshToken == null) {
            Logger.d("No refresh token found")
            return null
        }

        val newTokens = runCatching {
            val response = unauthenticatedClient.post(TOKEN_REFRESH_URL) {
                val payload = buildJsonObject {
                    put("grant_type", "refresh_token")
                    put("refresh_token", refreshToken)
                }
                val payloadJson = Json.encodeToString(payload)
                setBody(payloadJson)
            }

            Logger.d("response status[${response.status}]")
            val body = Json.decodeFromString<JsonObject>(response.bodyAsText())

            // Firebase refuses the refresh token for good when the account was deleted or
            // disabled, or its sign-ins were revoked. Forget the sign-in so the app shows
            // the account as signed out instead of keeping the old email on screen.
            val error = body["error"]?.let { it as? JsonObject }?.get("message")?.jsonPrimitive?.content
            if (error != null && PermanentRefreshErrors.any { error.startsWith(it) }) {
                Logger.d("Sign-in no longer valid [$error], signing out")
                // Only the tokens: AccountManager sees the saved user with no token, clears it
                // and shows Signed out (clearing the user here too left it showing an error).
                appPreferences.refreshToken.set(null)
                appPreferences.idToken.set(null)
                return null
            }

            val idToken = body["id_token"]!!.jsonPrimitive.content
            Logger.d("Received new id token")

            appPreferences.idToken.set(idToken)
            BearerTokens(
                accessToken = idToken,
                refreshToken = refreshToken
            )
        }.getOrElse {
            Logger.d("Id Token refreshing error [$it]")
            null
        }

        return newTokens
    }

    private companion object {
        /** securetoken.googleapis.com errors that no retry will fix. */
        val PermanentRefreshErrors = listOf("USER_NOT_FOUND", "USER_DISABLED", "INVALID_REFRESH_TOKEN", "TOKEN_EXPIRED")

        // From app/google-services.json at build time (see core/build.gradle.kts)
        const val PROJECT_KEY = BuildConfig.firebaseApiKey
        const val TOKEN_REFRESH_URL = "https://securetoken.googleapis.com/v1/token?key=$PROJECT_KEY"
    }

}
