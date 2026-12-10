package com.example.realtime

import android.net.Uri
import com.example.BuildConfig

data class ParsedAvatarUri(
    val rawUrl: String,
    val isVideo: Boolean,
    val posterUrl: String?,
    val mediaId: String?,
    val mimeType: String?,
    val httpOrDataUrl: String?
)

object RelayConfig {
    private val originRegex = Regex("^https?://[a-zA-Z0-9.-]+(:\\d+)?$")

    val relayOrigin: String by lazy {
        val raw = runCatching { BuildConfig.RELAY_BASE_URL }.getOrDefault("").trim().trimEnd('/')
        if (raw.matches(originRegex)) raw else ""
    }

    fun hasExternalRelay(): Boolean = relayOrigin.isNotEmpty()

    fun getRelayHttpUrl(path: String): String {
        if (path.isBlank()) return path
        if (path.startsWith("http://", true) || path.startsWith("https://", true) || path.startsWith("data:", true)) {
            return path
        }
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        return if (relayOrigin.isNotEmpty()) "$relayOrigin$cleanPath" else cleanPath
    }

    fun getRelayWsUrl(): String {
        val base = relayOrigin.ifEmpty { "https://ais-pre-bx5oimpmeosba4kk44wtnk-389861743317.asia-east1.run.app" }
        val wsOrigin = base
            .replaceFirst("https://", "wss://", ignoreCase = true)
            .replaceFirst("http://", "ws://", ignoreCase = true)
        return "$wsOrigin/ws"
    }

    fun resolveMediaUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val trimmed = url.trim()
        if (trimmed.startsWith("/api/uploads/") && relayOrigin.isNotEmpty()) {
            return "$relayOrigin$trimmed"
        }
        return trimmed
    }

    fun parseAvatarUrl(rawUrl: String?): ParsedAvatarUri {
        if (rawUrl.isNullOrBlank()) {
            return ParsedAvatarUri("", false, null, null, null, null)
        }
        val trimmed = rawUrl.trim()
        val hashIdx = trimmed.indexOf('#')
        val basePart = if (hashIdx >= 0) trimmed.substring(0, hashIdx) else trimmed
        val fragment = if (hashIdx >= 0) trimmed.substring(hashIdx + 1) else ""

        var isVideo = fragment.contains("type=video")
        var poster: String? = null
        if (fragment.isNotBlank()) {
            for (part in fragment.split("&")) {
                val eq = part.indexOf('=')
                if (eq > 0 && part.substring(0, eq) == "poster") {
                    poster = Uri.decode(part.substring(eq + 1))
                }
            }
        }

        if (basePart.startsWith("airhub-avatar://")) {
            val uri = Uri.parse(basePart)
            val mediaId = uri.host.orEmpty()
            val mime = uri.getQueryParameter("mime") ?: if (isVideo) "video/mp4" else "image/webp"
            if (mime.startsWith("video/", ignoreCase = true)) isVideo = true
            return ParsedAvatarUri(
                rawUrl = trimmed,
                isVideo = isVideo,
                posterUrl = poster,
                mediaId = mediaId,
                mimeType = mime,
                httpOrDataUrl = null
            )
        }

        val resolved = resolveMediaUrl(basePart)
        if (!isVideo && (resolved?.contains(".mp4", true) == true || resolved?.contains(".webm", true) == true || basePart.startsWith("data:video/", true))) {
            isVideo = true
        }
        return ParsedAvatarUri(
            rawUrl = trimmed,
            isVideo = isVideo,
            posterUrl = poster,
            mediaId = null,
            mimeType = null,
            httpOrDataUrl = resolved
        )
    }
}
