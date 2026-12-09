package com.arkhins.nihonjo.updater

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The GitHub repository whose releases carry the app's APKs. */
const val GITHUB_REPO = "Arkhins-0/Nihonjo"

/** The source answered, but not with a release. */
class HttpStatusException(val code: Int, message: String) : IOException(message)

/** The latest release of the app, as far as updating needs it. */
data class UpdateInfo(
    val version: String,
    val releaseUrl: String,
    val notes: String,
    /** The universal APK, or null when the release has none (only the release page can help then). */
    val apkUrl: String?,
    /** APKs for one processor type each ("arm64-v8a", …), smaller than the universal one. */
    val abiApks: Map<String, String>,
    /** SHA-256 in lowercase hex by APK link, read from the release's SHA256SUMS file when it has one. */
    val sha256: Map<String, String>,
    /**
     * The release APK's build number (versionCode), read from the release's VERSION_CODE file;
     * null for older releases without one, which are then compared by version name only.
     */
    val versionCode: Long? = null,
) {
    /** The APK for this phone: its own processor type's when the release has one, else the universal one. */
    fun apkFor(abis: Array<String>): String? =
        abis.firstNotNullOfOrNull { abiApks[it.lowercase()] } ?: apkUrl
}

/**
 * Reads the latest release straight from GitHub's Releases API. "Latest"
 * on GitHub never is a draft or a pre-release, so tagging a beta as a
 * pre-release keeps it away from everyone's phone.
 *
 * Release assets the updater understands:
 * - `*.apk` — the universal APK (anything with "debug" in its name is ignored)
 * - `*.arm64-v8a.apk`, `*.armeabi-v7a.apk`, `*.x86_64.apk`, `*.x86.apk` — per-ABI APKs (optional)
 * - `SHA256SUMS` — `sha256sum` output for the APKs (optional; downloads are verified when present)
 * - `VERSION_CODE` — the APKs' build number (optional; lets a re-release of the same version be offered)
 */
object GitHubReleases {

    private val json = Json { ignoreUnknownKeys = true }
    private val abiSuffix = Regex("""\.(arm64-v8a|armeabi-v7a|x86_64|x86)\.apk$""", RegexOption.IGNORE_CASE)

    /** The latest release, or null when the repository has published none. */
    suspend fun latest(): UpdateInfo? = withContext(Dispatchers.IO) {
        val release = try {
            json.parseToJsonElement(get("https://api.github.com/repos/$GITHUB_REPO/releases/latest")).jsonObject
        } catch (e: HttpStatusException) {
            if (e.code == 404) return@withContext null
            throw e
        }
        toUpdateInfo(release)
    }

    /**
     * The newest beta: a pre-release tagged `beta-<version>`, for the beta app. Its version
     * reads as "<version>-beta", the beta app's own version name.
     */
    suspend fun latestBeta(): UpdateInfo? = withContext(Dispatchers.IO) {
        val releases = json.parseToJsonElement(get("https://api.github.com/repos/$GITHUB_REPO/releases?per_page=30")).jsonArray
        releases.map { it.jsonObject }
            .filter { r ->
                r["prerelease"]?.jsonPrimitive?.content == "true" && r["draft"]?.jsonPrimitive?.content != "true" &&
                        r["tag_name"]?.jsonPrimitive?.content.orEmpty().startsWith(BETA_TAG)
            }
            .map { toUpdateInfo(it) }
            .maxWithOrNull { a, b ->
                if (isNewerRelease(a, b.version, b.versionCode)) 1
                else if (isNewerRelease(b, a.version, a.versionCode)) -1
                else 0
            }
    }

    private const val BETA_TAG = "beta-"

    private fun toUpdateInfo(release: JsonObject): UpdateInfo {
        val assets = release["assets"]?.jsonArray.orEmpty().map { it.jsonObject }
            .mapNotNull { a ->
                val name = a["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val url = a["browser_download_url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                name to url
            }

        val apks = assets.filter { (name, _) ->
            name.endsWith(".apk", ignoreCase = true) && !name.contains("debug", ignoreCase = true)
        }
        val universal = apks.firstOrNull { (name, _) -> !abiSuffix.containsMatchIn(name) }
        val abiApks = apks.mapNotNull { (name, url) ->
            abiSuffix.find(name)?.groupValues?.get(1)?.lowercase()?.let { it to url }
        }.toMap()

        // Checksums are a nicety: a release without them, or a failure reading them, still updates.
        val sums = assets.firstOrNull { (name, _) ->
            name.equals("SHA256SUMS", ignoreCase = true) || name.equals("SHA256SUMS.txt", ignoreCase = true)
        }?.let { (_, url) -> runCatching { parseChecksums(get(url)) }.getOrNull() }.orEmpty()

        // The build number, when the release has one; without it the version name decides alone.
        val versionCode = assets.firstOrNull { (name, _) ->
            name.equals("VERSION_CODE", ignoreCase = true) || name.equals("VERSION_CODE.txt", ignoreCase = true)
        }?.let { (_, url) -> runCatching { get(url).trim().toLongOrNull() }.getOrNull() }

        return UpdateInfo(
            version = release["tag_name"]?.jsonPrimitive?.content.orEmpty().trim().let { tag ->
                if (tag.startsWith(BETA_TAG)) tag.removePrefix(BETA_TAG) + "-beta" else tag.removePrefix("v")
            },
            releaseUrl = release["html_url"]?.jsonPrimitive?.content.orEmpty(),
            notes = release["body"]?.jsonPrimitive?.takeIf { it.isString }?.content.orEmpty(),
            apkUrl = universal?.second,
            abiApks = abiApks,
            sha256 = apks.mapNotNull { (name, url) -> sums[name]?.let { url to it } }.toMap(),
            versionCode = versionCode,
        )
    }

    /** SHA256SUMS ("<hex>  <file>" a line, as sha256sum writes it) by file name. */
    private fun parseChecksums(text: String): Map<String, String> = buildMap {
        val line = Regex("""^([0-9a-fA-F]{64})\s+\*?(.+)$""")
        text.lineSequence().forEach { raw ->
            line.find(raw.trim())?.let { put(it.groupValues[2].trim(), it.groupValues[1].lowercase()) }
        }
    }

    private fun get(url: String): String {
        val connection = try {
            (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                useCaches = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Nihonjo-Android")
            }.also { it.connect() }
        } catch (e: IOException) {
            throw IOException("No connection. Please try again.", e)
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw HttpStatusException(code, "Could not check for updates ($code).")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

}

/**
 * Whether [remote] is a newer version than [local].
 *
 * Versions are dotted numeric segments of any length ("2.2.1", "v3.0");
 * a missing segment counts as 0. A pre-release suffix ("-beta", "+abc")
 * is cut off first, and a pre-release counts as older than the plain
 * version it leads up to.
 */
fun isNewerVersion(remote: String, local: String): Boolean {
    val r = versionSegments(remote)
    val l = versionSegments(local)
    for (i in 0 until maxOf(r.size, l.size)) {
        val rv = r.getOrElse(i) { 0 }
        val lv = l.getOrElse(i) { 0 }
        if (rv != lv) return rv > lv
    }
    return isPreRelease(local) && !isPreRelease(remote)
}

/**
 * Whether [remote] should be offered over the installed app ([localVersion], [localVersionCode]):
 * a newer version name, or the same version re-released with a higher build number. A release
 * without a build number (older releases) or an unknown local one falls back to the name alone.
 */
fun isNewerRelease(remote: UpdateInfo, localVersion: String, localVersionCode: Long?): Boolean {
    if (isNewerVersion(remote.version, localVersion)) return true
    if (isNewerVersion(localVersion, remote.version)) return false
    val remoteCode = remote.versionCode ?: return false
    return localVersionCode != null && remoteCode > localVersionCode
}

private fun baseVersion(version: String): String =
    version.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')

private fun isPreRelease(version: String): Boolean = '-' in version.trim()

private fun versionSegments(version: String): List<Int> =
    baseVersion(version).split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
