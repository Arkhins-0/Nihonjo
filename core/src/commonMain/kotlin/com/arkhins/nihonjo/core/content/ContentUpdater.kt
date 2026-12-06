package com.arkhins.nihonjo.core.content

import com.arkhins.nihonjo.BuildConfig
import com.arkhins.nihonjo.core.NetworkClients
import com.arkhins.nihonjo.core.course.CourseChanges
import com.arkhins.nihonjo.core.course.CourseContentRepository
import com.arkhins.nihonjo.core.logger.Logger
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Checks the GitHub `content-vN` releases and downloads course files newer than the app's own. */
class ContentUpdater(
    private val store: ContentFileStore,
    private val repository: CourseContentRepository,
    private val networkClients: NetworkClients,
    private val courseChanges: CourseChanges
) {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _badges = MutableStateFlow<Map<String, ContentBadge>>(emptyMap())

    /** The New and Updated tags by item id. */
    val badges: StateFlow<Map<String, ContentBadge>> = _badges

    private var badgesLoaded = false

    fun loadBadges() {
        if (badgesLoaded) return
        badgesLoaded = true
        scope.launch { mutex.withLock { publishBadges(repository.contentState()) } }
    }

    /** The item was opened: its tag goes. */
    fun markSeen(id: String) {
        if (id !in _badges.value) return
        _badges.value = _badges.value - id
        scope.launch {
            mutex.withLock {
                val state = repository.contentState()
                saveState(state.copy(newIds = state.newIds - id, updatedIds = state.updatedIds - id))
            }
        }
    }

    /** With [force] false, at most once every [CheckInterval]. */
    suspend fun check(force: Boolean): ContentUpdateResult = mutex.withLock {
        val state = repository.contentState()
        val now = Clock.System.now().toEpochMilliseconds()
        if (!force && now - state.lastCheckMillis < CheckIntervalMillis) return@withLock ContentUpdateResult.Skipped

        try {
            val latest = latestRelease() ?: return@withLock ContentUpdateResult.UpToDate.also {
                saveState(state.copy(lastCheckMillis = now))
            }
            val manifest = json.decodeFromString<ContentManifest>(download(latest.manifestUrl))
            val bundled = repository.bundledManifest()

            if (manifest.minAppVersionCode > BuildConfig.versionCode) {
                saveState(state.copy(lastCheckMillis = now))
                return@withLock ContentUpdateResult.NeedsNewerApp
            }
            if (manifest.version <= maxOf(state.packVersion, bundled.version)) {
                saveState(state.copy(lastCheckMillis = now))
                return@withLock ContentUpdateResult.UpToDate
            }

            val bundledVersions = bundled.files.associate { it.name to it.version }
            val installed = state.installed.toMutableMap()
            val newIds = state.newIds.toMutableSet()
            val updatedIds = state.updatedIds.toMutableSet()
            var files = 0
            var newItems = 0
            var updatedItems = 0

            manifest.files.forEach { entry ->
                if (!isContentFileName(entry.name)) return@forEach
                val current = maxOf(bundledVersions[entry.name] ?: 0, installed[entry.name] ?: 0)
                if (entry.version <= current) return@forEach
                val tag = entry.tag.ifEmpty { latest.tag }
                val text = download("https://github.com/$Repository/releases/download/$tag/${entry.name}")
                json.parseToJsonElement(text) // a broken download is not kept
                store.write(entry.name, text)
                installed[entry.name] = entry.version
                files++
                entry.new.forEach { if (newIds.add(it)) newItems++ }
                entry.updated.filterNot { it in newIds }.forEach { if (updatedIds.add(it)) updatedItems++ }
            }

            val newState = ContentState(
                packVersion = manifest.version,
                installed = installed,
                newIds = newIds,
                updatedIds = updatedIds,
                lastCheckMillis = now
            )
            saveState(newState)
            repository.clearCaches()
            publishBadges(newState)
            courseChanges.notifyChanged()
            if (files == 0) ContentUpdateResult.UpToDate
            else ContentUpdateResult.Updated(files, newItems, updatedItems, manifest.notes)
        } catch (e: Exception) {
            Logger.d("content check failed: ${e.message}")
            ContentUpdateResult.Failed
        }
    }

    private class LatestRelease(val tag: String, val manifestUrl: String)

    /** The `content-vN` release with the highest N that has a manifest, or null when there is none. */
    private suspend fun latestRelease(): LatestRelease? {
        val releases = json.parseToJsonElement(download("https://api.github.com/repos/$Repository/releases?per_page=50"))
        return releases.jsonArray.mapNotNull { element ->
            val release = element.jsonObject
            val tag = release["tag_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val number = ContentTag.matchEntire(tag)?.groupValues?.get(1)?.toIntOrNull() ?: return@mapNotNull null
            val manifest = release["assets"]?.jsonArray?.map { it.jsonObject }
                ?.firstOrNull { it["name"]?.jsonPrimitive?.content == "manifest.json" }
                ?.get("browser_download_url")?.jsonPrimitive?.content ?: return@mapNotNull null
            number to LatestRelease(tag, manifest)
        }.maxByOrNull { it.first }?.second
    }

    private suspend fun download(url: String): String {
        val response = networkClients.unauthenticatedClient.get(url) {
            header("Accept", "application/vnd.github+json, application/octet-stream, */*")
            header("User-Agent", "Nihonjo")
        }
        if (!response.status.isSuccess()) error("$url answered ${response.status.value}")
        return response.bodyAsText()
    }

    private suspend fun saveState(state: ContentState) {
        repository.saveContentState(state)
    }

    private fun publishBadges(state: ContentState) {
        _badges.value = state.updatedIds.associateWith { ContentBadge.Updated } +
                state.newIds.associateWith { ContentBadge.New }
    }

    private companion object {
        const val Repository = "Arkhins-0/Nihonjo"
        val ContentTag = Regex("^content-v(\\d+)$")
        const val CheckIntervalMillis = 12L * 60 * 60 * 1000
    }

}
