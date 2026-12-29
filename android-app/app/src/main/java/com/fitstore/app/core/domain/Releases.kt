package com.fitstore.app.core.domain

import org.json.JSONArray
import org.json.JSONObject

data class AppVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion) = compareValuesBy(this, other, AppVersion::major, AppVersion::minor, AppVersion::patch)
    override fun toString() = "$major.$minor.$patch"

    companion object {
        private val pattern = Regex("""(?:FitStore-|v)?(\d{1,6})\.(\d{1,6})\.(\d{1,6})""", RegexOption.IGNORE_CASE)

        /** Reads "0.1.0", "v0.1.0" and "FitStore-0.1.0". Anything else is not a version. */
        fun parse(text: String): AppVersion? = pattern.matchEntire(text.trim())?.destructured?.let { (a, b, c) -> AppVersion(a.toInt(), b.toInt(), c.toInt()) }
    }
}

data class AppUpdate(
    val version: AppVersion,
    val notes: String,
    val url: String,
    val bytes: Long,
    /** From GitHub, to prove the download arrived whole. Older releases may not have one. */
    val sha256: String?,
)

object Releases {
    const val REPO = "JanardhanPavan/FitStore_ai"

    /**
     * Picks the newest release that has an APK and is newer than [current]. Pre-releases count, because
     * early versions are published that way. Files hosted anywhere but the project's own releases are ignored.
     */
    fun newest(json: String, current: AppVersion): AppUpdate? {
        val list = JSONArray(json)
        return (0 until list.length())
            .mapNotNull { read(list.getJSONObject(it)) }
            .filter { it.version > current }
            .maxByOrNull { it.version }
    }

    private fun read(release: JSONObject): AppUpdate? {
        if (release.optBoolean("draft")) return null
        val version = AppVersion.parse(release.optString("tag_name")) ?: return null
        val files = release.optJSONArray("assets") ?: return null
        val apks = (0 until files.length()).map(files::getJSONObject).filter {
            it.optString("name").endsWith(".apk", ignoreCase = true) &&
                it.optString("state", "uploaded") == "uploaded" &&
                it.optString("browser_download_url").startsWith("https://github.com/$REPO/releases/download/")
        }
        val apk = apks.find { it.optString("name").equals("FitStore-$version.apk", ignoreCase = true) } ?: apks.firstOrNull() ?: return null
        return AppUpdate(
            version,
            if (release.isNull("body")) "" else release.optString("body"),
            apk.getString("browser_download_url"),
            apk.optLong("size"),
            apk.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"),
        )
    }

    enum class NoteKind { Heading, Bullet, Text }

    data class NoteLine(val kind: NoteKind, val text: String)

    /** Turns GitHub release notes into plain lines. The "Install" part is for the website, so it is left out. */
    fun notes(markdown: String): List<NoteLine> {
        var skipping = false
        return markdown.lines().mapNotNull { raw ->
            val line = raw.trim()
            val text = line.trimStart('#', '-', '*', ' ').replace("**", "").replace("`", "").replace(Regex("""\[([^]]+)]\([^)]*\)"""), "$1")
            val heading = line.startsWith("#")
            if (heading) skipping = text.equals("Install", ignoreCase = true)
            when {
                skipping || text.isBlank() -> null
                heading -> NoteLine(NoteKind.Heading, text)
                line.startsWith("- ") || line.startsWith("* ") -> NoteLine(NoteKind.Bullet, text)
                else -> NoteLine(NoteKind.Text, text)
            }
        }
    }
}
