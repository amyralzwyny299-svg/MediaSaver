package com.mediasaver.app

import java.io.File

enum class OutputMode(val labelAr: String) {
    VIDEO("فيديو (MP4)"),
    AUDIO("صوت فقط")
}

enum class VideoQuality(val labelAr: String, val maxHeight: Int?) {
    BEST("أعلى جودة", null),
    Q1080("1080p", 1080),
    Q720("720p", 720),
    Q480("480p", 480),
    Q360("360p", 360)
}

enum class AudioFormat(val label: String, val ytdlpArg: String) {
    MP3("MP3", "mp3"),
    M4A("M4A", "m4a"),
    WAV("WAV", "wav")
}

enum class AudioBitrate(val label: String, val ytdlpArg: String) {
    B320("320k", "320K"),
    B192("192k", "192K"),
    B128("128k", "128K")
}

data class MediaPreview(
    val title: String,
    val uploader: String,
    val durationSec: Int,
    val extractor: String
)

data class DownloadedItem(
    val file: File,
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isAudio: Boolean
)

data class PlatformInfo(
    val name: String,
    val badgeColorHex: Long
)

object PlatformDetector {
    fun detect(rawUrl: String): PlatformInfo? {
        val url = rawUrl.trim().lowercase()
        if (url.isEmpty()) return null
        return when {
            "youtube.com" in url || "youtu.be" in url -> PlatformInfo("YouTube", 0xFFDC2626)
            "facebook.com" in url || "fb.watch" in url || "fb.com" in url -> PlatformInfo("Facebook", 0xFF1D4ED8)
            "instagram.com" in url || "instagr.am" in url -> PlatformInfo("Instagram", 0xFFC026D3)
            "tiktok.com" in url -> PlatformInfo("TikTok", 0xFF111827)
            "twitter.com" in url || "x.com" in url -> PlatformInfo("X / Twitter", 0xFF0F172A)
            "reddit.com" in url || "redd.it" in url -> PlatformInfo("Reddit", 0xFFEA580C)
            "vimeo.com" in url -> PlatformInfo("Vimeo", 0xFF0284C7)
            "dailymotion.com" in url || "dai.ly" in url -> PlatformInfo("Dailymotion", 0xFF0369A1)
            "soundcloud.com" in url -> PlatformInfo("SoundCloud", 0xFFF97316)
            "twitch.tv" in url -> PlatformInfo("Twitch", 0xFF7C3AED)
            "pinterest." in url || "pin.it" in url -> PlatformInfo("Pinterest", 0xFFBE123C)
            url.startsWith("http://") || url.startsWith("https://") -> PlatformInfo("رابط عام", 0xFF0F766E)
            else -> null
        }
    }

    fun extractFirstUrl(text: String): String {
        val regex = Regex("""https?://\S+""")
        return regex.find(text)?.value?.trimEnd('.', ',', ';', ')', ']') ?: text.trim()
    }
}

fun formatDuration(totalSec: Int): String {
    if (totalSec <= 0) return "--:--"
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
    else String.format("%d:%02d", m, s)
}

fun formatFileSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format("%.1f MB", mb)
    return String.format("%.2f GB", mb / 1024.0)
}
