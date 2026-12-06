package com.arkhins.nihonjo.core.league

import com.arkhins.nihonjo.core.ApiLeague
import com.arkhins.nihonjo.core.ApiRequestIssue
import com.arkhins.nihonjo.core.HttpResponseException
import com.arkhins.nihonjo.core.NetworkApi
import com.arkhins.nihonjo.core.NetworkClients
import com.arkhins.nihonjo.core.course.StudyWeeksLoader
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.time.TimeUtils
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract
import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import org.koin.core.module.Module
import kotlin.time.Duration.Companion.minutes

/**
 * The weekly league (opt-in): this week's reviews, the same count as "Your weeks" on Progress,
 * are the points, and the learner sees the up to 30 learners of their league this week.
 * The server keeps the league; this keeps the opt-in, sends the points and holds the last table.
 */
sealed interface LeagueState {

    data object Loading : LeagueState

    /** The league needs an account; the page links to the account screen. */
    data object SignedOut : LeagueState

    data object NotJoined : LeagueState

    data class Joined(val league: ApiLeague) : LeagueState

    /** The server couldn't be reached; [last] is the table from before, if there was one. */
    data class Failed(val message: String, val last: ApiLeague?) : LeagueState

}

fun Module.addLeagueDefinitions() {
    single {
        LeagueManager(
            networkApi = get(),
            networkClients = get(),
            appPreferences = get(),
            weeksLoader = get(),
            timeUtils = get()
        )
    }
}

class LeagueManager(
    private val networkApi: NetworkApi,
    private val networkClients: NetworkClients,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val weeksLoader: StudyWeeksLoader,
    private val timeUtils: TimeUtils
) {

    private val _state = MutableStateFlow<LeagueState>(LeagueState.Loading)
    val state: StateFlow<LeagueState> = _state

    private val mutex = Mutex()

    /** When the points were last sent, so opening the app or the page doesn't send them every time. */
    private var lastSent: Instant? = null

    /** The last table loaded, still shown under a failed refresh. */
    private var lastTable: ApiLeague? = null

    /** On app start: sends this week's points if the learner joined and is signed in. Never shows anything. */
    suspend fun sendPointsIfJoined() {
        if (!isSignedIn() || !appPreferences.leagueJoined.get()) return
        mutex.withLock { if (!sentRecently()) sendPoints() }
    }

    /** On opening the League page: the opt-in from the server, this week's points, and the table. */
    /** [force] (pull to refresh) sends this week's points even if they went up a moment ago. */
    suspend fun refresh(force: Boolean = false) {
        mutex.withLock {
            if (!isSignedIn()) {
                lastTable = null
                _state.value = LeagueState.SignedOut
                return
            }
            // A table already on screen stays there while it is brought up to date.
            if (_state.value !is LeagueState.Joined) _state.value = LeagueState.Loading

            if (appPreferences.leagueJoined.get() && (force || !sentRecently())) {
                sendPoints()
                return
            }
            networkApi.getLeague()
                .onSuccess { league ->
                    appPreferences.leagueJoined.set(league.joined)
                    // Joined on another device, or a while ago: this week's points go up now.
                    if (league.joined && !sentRecently()) sendPoints() else show(league)
                }
                .onFailure { fail(it) }
        }
    }

    suspend fun join() {
        mutex.withLock {
            _state.value = LeagueState.Loading
            networkApi.joinLeague()
                .onSuccess {
                    appPreferences.leagueJoined.set(true)
                    sendPoints()
                }
                .onFailure { fail(it) }
        }
    }

    /** Leaves the league; the server deletes the name, photo and points it kept. */
    suspend fun leave() {
        mutex.withLock {
            _state.value = LeagueState.Loading
            networkApi.leaveLeague()
                .onSuccess {
                    appPreferences.leagueJoined.set(false)
                    lastSent = null
                    lastTable = null
                    _state.value = LeagueState.NotJoined
                }
                .onFailure { fail(it) }
        }
    }

    /** A member's account photo, or null when it can't be loaded (the page shows the initial). */
    suspend fun loadPhoto(url: String): ByteArray? = runCatching {
        val response = networkClients.unauthenticatedClient.get(url)
        if (response.status.isSuccess()) response.readRawBytes() else null
    }.getOrNull()

    private suspend fun sendPoints() {
        val week = weeksLoader.load().thisWeek
        val result = networkApi.sendLeaguePoints(isoWeekKey(week.start), week.reviews)
            .onSuccess {
                lastSent = timeUtils.now()
                show(it)
            }
        val error = result.exceptionOrNull() ?: return
        when {
            // Not in the league (it was left on another device, or this is another account).
            error is HttpResponseException && error.statusCode == HttpStatusCode.Forbidden -> {
                appPreferences.leagueJoined.set(false)
                lastTable = null
                _state.value = LeagueState.NotJoined
            }
            // The week has just turned over in one time zone and not yet in the other: show the
            // table without this send; the next one goes up once both agree.
            error is HttpResponseException && error.statusCode == HttpStatusCode.Conflict ->
                networkApi.getLeague().onSuccess { show(it) }.onFailure { fail(it) }

            else -> fail(error)
        }
    }

    private fun show(league: ApiLeague) {
        lastTable = league.takeIf { it.joined }
        _state.value = if (league.joined) LeagueState.Joined(league) else LeagueState.NotJoined
    }

    private fun fail(error: Throwable) {
        Logger.d("League request failed [$error]")
        val message = when (ApiRequestIssue.classify(error)) {
            ApiRequestIssue.NoConnection -> "No connection right now. The league will be here when you're back online."
            ApiRequestIssue.NotAuthenticated -> "Your sign-in has expired. Sign in again on the account page."
            is ApiRequestIssue.Other -> "The league couldn't be loaded just now. Try again in a little while."
        }
        _state.value = LeagueState.Failed(message, lastTable)
    }

    private fun sentRecently(): Boolean =
        lastSent?.let { timeUtils.now() - it < SendEvery } ?: false

    private suspend fun isSignedIn(): Boolean =
        appPreferences.refreshToken.get() != null && appPreferences.userInfo.get() != null

    companion object {
        private val SendEvery = 3.minutes

        /** The ISO week of the week starting on [monday], as the server names weeks: "2026-W49". */
        fun isoWeekKey(monday: LocalDate): String {
            val thursday = monday.plus(3, DateTimeUnit.DAY) // the Thursday decides the week's year
            val week = (thursday.dayOfYear - 1) / 7 + 1
            return "${thursday.year}-W${week.toString().padStart(2, '0')}"
        }
    }

}
