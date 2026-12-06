package com.arkhins.nihonjo.core

import io.ktor.client.request.delete
import io.ktor.client.request.forms.ChannelProvider
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.util.network.UnresolvedAddressException
import io.ktor.utils.io.ByteReadChannel
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesSyncDataInfo

interface NetworkApi {

    suspend fun getUserInfo(): Result<ApiUserInfo>
    /** Any account; an empty name goes back to the Google name, or none. */
    suspend fun setUserName(name: String): Result<ApiUserInfo>
    /** A small JPEG (the app sends 256 px). */
    suspend fun uploadUserPhoto(jpeg: ByteArray): Result<ApiUserInfo>
    suspend fun deleteUserPhoto(): Result<ApiUserInfo>
    suspend fun getUserId(): Result<String>

    suspend fun getSyncDataInfo(): Result<ApiSyncDataInfo>
    suspend fun getSyncData(): Result<ByteReadChannel>
    /** Removes this account's cloud backup; the account stays. */
    suspend fun deleteSyncData(): Result<Unit>
    suspend fun updateSyncData(
        syncDataInfo: ApiSyncDataInfo,
        channelProvider: ChannelProvider
    ): Result<Unit>

    suspend fun postFeedback(data: FeedbackApiData): Result<Unit>
    suspend fun postDonationPurchase(data: DonationPurchaseApiData): Result<Unit>
    suspend fun getDonations(): Result<List<ApiDonation>>

    /** Weekly league: opt in, opt out (the server deletes the league data), send this week's points, the table. */
    suspend fun joinLeague(): Result<ApiLeague>
    suspend fun leaveLeague(): Result<Unit>
    suspend fun sendLeaguePoints(week: String, points: Int): Result<ApiLeague>
    suspend fun getLeague(): Result<ApiLeague>

}

data class HttpResponseException(
    val statusCode: HttpStatusCode,
    override val message: String?
) : Throwable()

sealed interface ApiRequestIssue {

    data object NoConnection : ApiRequestIssue
    data object NotAuthenticated : ApiRequestIssue
    data class Other(val throwable: Throwable) : ApiRequestIssue

    companion object {
        fun classify(throwable: Throwable): ApiRequestIssue {
            return when (throwable) {
                is UnresolvedAddressException -> NoConnection
                is HttpResponseException -> when (throwable.statusCode) {
                    HttpStatusCode.Unauthorized -> NotAuthenticated
                    else -> Other(throwable)
                }

                else -> {
                    Other(throwable)
                }
            }
        }
    }

}


// The server may send more fields (it still reports "subscription" for old builds); they are ignored.
@Serializable
data class ApiUserInfo(
    val email: String,
    /** The chosen name, else the Google name, else empty. */
    val name: String = "",
    /** The chosen photo, else the Google photo (https), else null. */
    val photo: String? = null,
    /** How the account signs in: "google.com", "password" or both. */
    val providers: List<String> = emptyList(),
    val emailVerified: Boolean = true
)

@Serializable
data class ApiSyncDataInfo(
    val dataId: String,
    val dataVersion: Long,
    val dataTimestamp: Long? = null
)

fun ApiSyncDataInfo.toPreferencesType() =
    PreferencesSyncDataInfo(dataId, dataVersion, dataTimestamp)

fun PreferencesSyncDataInfo.toApiType() = ApiSyncDataInfo(dataId, dataVersion, dataTimestamp)

data class FeedbackApiData(
    val topic: String,
    val message: String,
    val userData: JsonObject
)

data class DonationPurchaseApiData(
    val email: String,
    val message: String,
    val purchasesJson: List<String>
)

@Serializable
data class ApiDonation(
    val time: Long,
    val amountJpy: Float
)

/** This week's league as the server sends it; [members] is empty until this week's first points. */
@Serializable
data class ApiLeague(
    val joined: Boolean,
    val week: String,
    /** When the week ends, in epoch milliseconds (Monday 00:00 UTC). */
    val endsAt: Long,
    val members: List<ApiLeagueMember> = emptyList()
)

@Serializable
data class ApiLeagueMember(
    val rank: Int,
    val name: String,
    val photo: String? = null,
    val points: Int,
    val me: Boolean = false
)

class DefaultNetworkApi(
    private val networkClients: NetworkClients,
    private val json: Json
) : NetworkApi {

    override suspend fun getUserInfo(): Result<ApiUserInfo> {
        return safeRequest { networkClients.authenticatedClient.get(GET_USER_INFO_URL) }
            .mapCatching { json.decodeFromString(it.bodyAsText()) }
    }

    override suspend fun setUserName(name: String): Result<ApiUserInfo> {
        return safeRequest {
            val body = JsonObject(mapOf("name" to JsonPrimitive(name)))
            networkClients.authenticatedClient.post(USER_NAME_URL) {
                contentType(ContentType.Application.Json)
                setBody(body.toString())
            }
        }.mapCatching { json.decodeFromString(it.bodyAsText()) }
    }

    override suspend fun uploadUserPhoto(jpeg: ByteArray): Result<ApiUserInfo> {
        return safeRequest {
            networkClients.authenticatedClient.post(USER_PHOTO_URL) {
                contentType(ContentType.Image.JPEG)
                setBody(jpeg)
            }
        }.mapCatching { json.decodeFromString(it.bodyAsText()) }
    }

    override suspend fun deleteUserPhoto(): Result<ApiUserInfo> {
        return safeRequest { networkClients.authenticatedClient.delete(USER_PHOTO_URL) }
            .mapCatching { json.decodeFromString(it.bodyAsText()) }
    }

    override suspend fun getUserId(): Result<String> {
        return safeRequest { networkClients.authenticatedClient.get(GET_USER_ID_URL) }
            .mapCatching { it.bodyAsText() }
    }

    override suspend fun getSyncDataInfo(): Result<ApiSyncDataInfo> {
        return safeRequest { networkClients.authenticatedClient.get(GET_SYNC_INFO_URL) }
            .mapCatching { json.decodeFromString<ApiSyncDataInfo>(it.bodyAsText()) }
    }

    override suspend fun deleteSyncData(): Result<Unit> = safeRequestUnit {
        networkClients.authenticatedClient.post(DELETE_SYNC_URL)
    }

    override suspend fun getSyncData(): Result<ByteReadChannel> {
        return safeRequest { networkClients.authenticatedClient.get(GET_SYNC_URL) }
            .mapCatching { it.bodyAsChannel() }
    }


    override suspend fun updateSyncData(
        syncDataInfo: ApiSyncDataInfo,
        channelProvider: ChannelProvider
    ): Result<Unit> = safeRequestUnit {
        val infoJson = json.encodeToString(syncDataInfo)
        networkClients.authenticatedClient.post(UPDATE_SYNC_URL) {
            val partDataList = formData {
                append("info", infoJson)
                append("data", channelProvider, Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=\"data.zip\"")
                })
            }
            setBody(MultiPartFormDataContent(partDataList))
        }
    }

    override suspend fun postFeedback(data: FeedbackApiData) = safeRequestUnit {
        val requestBody = JsonObject(
            mapOf(
                "topic" to JsonPrimitive(data.topic),
                "text" to JsonPrimitive(data.message),
                "user" to data.userData
            )
        )

        networkClients.unauthenticatedClient.post(FEEDBACK_URL) {
            contentType(ContentType.Application.Json)
            setBody(requestBody.toString())
        }
    }

    override suspend fun postDonationPurchase(data: DonationPurchaseApiData) = safeRequestUnit {
        val requestBody = JsonObject(
            mapOf(
                "email" to JsonPrimitive(data.email),
                "message" to JsonPrimitive(data.message),
                "paymentsJson" to JsonArray(
                    content = data.purchasesJson.map { JsonPrimitive(it) }
                )
            )
        )

        networkClients.unauthenticatedClient.post(SPONSOR_URL) {
            contentType(ContentType.Application.Json)
            setBody(requestBody.toString())
        }
    }

    override suspend fun getDonations(): Result<List<ApiDonation>> {
        return safeRequest { networkClients.unauthenticatedClient.get(DONATIONS_URL) }
            .mapCatching { json.decodeFromString(it.bodyAsText()) }
    }

    override suspend fun joinLeague(): Result<ApiLeague> {
        return safeRequest { networkClients.authenticatedClient.post(LEAGUE_JOIN_URL) }
            .mapCatching { json.decodeFromString(it.bodyAsText()) }
    }

    override suspend fun leaveLeague(): Result<Unit> = safeRequestUnit {
        networkClients.authenticatedClient.post(LEAGUE_LEAVE_URL)
    }

    override suspend fun sendLeaguePoints(week: String, points: Int): Result<ApiLeague> {
        return safeRequest {
            val body = JsonObject(mapOf("week" to JsonPrimitive(week), "points" to JsonPrimitive(points)))
            networkClients.authenticatedClient.post(LEAGUE_POINTS_URL) {
                contentType(ContentType.Application.Json)
                setBody(body.toString())
            }
        }.mapCatching { json.decodeFromString(it.bodyAsText()) }
    }

    override suspend fun getLeague(): Result<ApiLeague> {
        return safeRequest { networkClients.authenticatedClient.get(LEAGUE_GET_URL) }
            .mapCatching { json.decodeFromString(it.bodyAsText()) }
    }

    private suspend fun safeRequest(
        block: suspend () -> HttpResponse
    ): Result<HttpResponse> {
        return runCatching {
            val response = block()
            if (response.status != HttpStatusCode.OK) {
                val message = response.bodyAsText()
                    .takeIf { it.isNotEmpty() }
                    ?: response.status.run { "$value $description" }
                Logger.d("Network request failed, status[${response.status}], message[$message]")
                throw HttpResponseException(
                    statusCode = response.status,
                    message = message
                )
            }
            response
        }
    }

    private suspend fun safeRequestUnit(
        block: suspend () -> HttpResponse
    ): Result<Unit> {
        return safeRequest(block).mapCatching {}
    }

    private companion object {

        const val BASE = "https://nihonjo.arkhins.com/api/v2"

        const val GET_USER_INFO_URL = "$BASE/user/info"
        const val USER_NAME_URL = "$BASE/user/name"
        const val USER_PHOTO_URL = "$BASE/user/photo"
        const val GET_USER_ID_URL = "$BASE/user/id"
        const val GET_SYNC_INFO_URL = "$BASE/sync/info"
        const val GET_SYNC_URL = "$BASE/sync/get"
        const val UPDATE_SYNC_URL = "$BASE/sync/update"
        const val DELETE_SYNC_URL = "$BASE/sync/delete"
        const val FEEDBACK_URL = "$BASE/feedback"
        const val SPONSOR_URL = "$BASE/sponsor"
        const val DONATIONS_URL = "$BASE/donations"
        const val LEAGUE_JOIN_URL = "$BASE/league/join"
        const val LEAGUE_LEAVE_URL = "$BASE/league/leave"
        const val LEAGUE_POINTS_URL = "$BASE/league/points"
        const val LEAGUE_GET_URL = "$BASE/league/get"

    }

}
