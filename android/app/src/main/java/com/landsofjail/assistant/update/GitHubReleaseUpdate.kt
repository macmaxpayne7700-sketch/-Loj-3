package com.landsofjail.assistant.update

import org.json.JSONObject

internal data class AvailableAppRelease(
    val version: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val publishedAt: String?,
    val apkSizeBytes: Long
)

internal fun isNewerAppVersion(latest: String, current: String): Boolean {
    fun parts(value: String): List<Int>? {
        val normalized = value.trim().removePrefix("v").substringBefore('-')
        if (normalized.isBlank()) return null
        val tokens = normalized.split('.')
        if (tokens.any { it.isEmpty() || it.any { char -> !char.isDigit() } }) return null
        return tokens.map { it.toIntOrNull() ?: return null }
    }
    val newer = parts(latest) ?: return false
    val installed = parts(current) ?: return false
    for (index in 0 until maxOf(newer.size, installed.size)) {
        val left = newer.getOrElse(index) { 0 }
        val right = installed.getOrElse(index) { 0 }
        if (left != right) return left > right
    }
    return false
}

internal fun parseLatestAppRelease(json: String): AvailableAppRelease? {
    val root = JSONObject(json)
    if (root.optBoolean("draft", true) || root.optBoolean("prerelease", true)) return null
    val version = root.optString("tag_name").takeIf { it.isNotBlank() } ?: return null
    val releaseUrl = root.optString("html_url").takeIf {
        it.startsWith("https://github.com/macmaxpayne7700-sketch/-Loj-3/releases/")
    } ?: return null
    val assets = root.optJSONArray("assets") ?: return null
    var apkSize: Long? = null
    for (index in 0 until assets.length()) {
        val asset = assets.optJSONObject(index) ?: continue
        val name = asset.optString("name")
        val url = asset.optString("browser_download_url")
        val size = asset.optLong("size", -1L)
        if (name.endsWith(".apk", ignoreCase = true) &&
            url.startsWith("https://github.com/macmaxpayne7700-sketch/-Loj-3/releases/download/") &&
            size > 0L
        ) {
            apkSize = size
            break
        }
    }
    return apkSize?.let {
        AvailableAppRelease(
            version = version.removePrefix("v"),
            releaseNotes = root.optString("body").take(12_000),
            releasePageUrl = releaseUrl,
            publishedAt = root.optString("published_at").takeIf { value -> value.isNotBlank() && value != "null" },
            apkSizeBytes = it
        )
    }
}
