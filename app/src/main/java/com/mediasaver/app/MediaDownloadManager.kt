package com.mediasaver.app

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaDownloadManager(private val context: Context) {

    fun getOutputDir(): File {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val dir = File(downloads, "MediaSaver")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    suspend fun fetchInfo(url: String): Result<MediaPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val request = YoutubeDLRequest(url)
            request.addOption("--no-playlist")
            request.addOption("--no-warnings")
            val info = YoutubeDL.getInstance().getInfo(request)
            MediaPreview(
                title = info.title?.takeIf { it.isNotBlank() } ?: "فيديو بدون عنوان",
                uploader = info.uploader?.takeIf { it.isNotBlank() } ?: "غير معروف",
                durationSec = info.duration,
                extractor = info.extractorKey ?: info.extractor ?: "عام"
            )
        }
    }

    suspend fun download(
        processId: String,
        url: String,
        mode: OutputMode,
        videoQuality: VideoQuality,
        audioFormat: AudioFormat,
        audioBitrate: AudioBitrate,
        allowPlaylist: Boolean,
        onProgress: (Float, Long, String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = getOutputDir()
            val beforeFiles = dir.listFiles()?.map { it.absolutePath }?.toSet() ?: emptySet()

            val request = YoutubeDLRequest(url)
            request.addOption("--no-mtime")
            request.addOption("--restrict-filenames")
            if (!allowPlaylist) {
                request.addOption("--no-playlist")
            }
            request.addOption("-o", "${dir.absolutePath}/%(title).80s.%(ext)s")

            if (mode == OutputMode.AUDIO) {
                request.addOption("-x")
                request.addOption("--audio-format", audioFormat.ytdlpArg)
                if (audioFormat != AudioFormat.WAV) {
                    request.addOption("--audio-quality", audioBitrate.ytdlpArg)
                }
                request.addOption("-f", "bestaudio/best")
            } else {
                val maxH = videoQuality.maxHeight
                val formatExpr = if (maxH != null) {
                    "bv*[ext=mp4][height<=$maxH]+ba[ext=m4a]/b[ext=mp4][height<=$maxH]/bv*[height<=$maxH]+ba/b[height<=$maxH]/best"
                } else {
                    "bv*[ext=mp4]+ba[ext=m4a]/b[ext=mp4]/bv*+ba/best"
                }
                request.addOption("-f", formatExpr)
                request.addOption("--merge-output-format", "mp4")
            }

            YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                onProgress(progress, etaInSeconds, line)
            }

            // Scan newly saved files so Gallery & Music apps detect them immediately
            val afterFiles = dir.listFiles()?.filter { it.isFile } ?: emptyList()
            val newPaths = afterFiles
                .filter { it.absolutePath !in beforeFiles }
                .map { it.absolutePath }
                .toTypedArray()

            if (newPaths.isNotEmpty()) {
                MediaScannerConnection.scanFile(context, newPaths, null, null)
            } else if (afterFiles.isNotEmpty()) {
                val latest = afterFiles.maxByOrNull { it.lastModified() }
                if (latest != null) {
                    MediaScannerConnection.scanFile(context, arrayOf(latest.absolutePath), null, null)
                }
            }

            val countText = if (newPaths.size > 1) "${newPaths.size} ملفات" else "ملف واحد"
            "تم الحفظ بنجاح ($countText) في Download/MediaSaver"
        }
    }

    fun cancel(processId: String) {
        try {
            YoutubeDL.getInstance().destroyProcessById(processId)
        } catch (_: Throwable) {
        }
    }

    suspend fun updateEngine(): Result<YoutubeDL.UpdateStatus> = withContext(Dispatchers.IO) {
        runCatching {
            val status = YoutubeDL.getInstance().updateYoutubeDL(
                context,
                YoutubeDL.UpdateChannel._STABLE
            ) ?: YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE
            status
        }
    }

    suspend fun listDownloads(): List<DownloadedItem> = withContext(Dispatchers.IO) {
        val dir = getOutputDir()
        val audioExts = setOf("mp3", "m4a", "wav", "ogg", "opus", "flac", "aac")
        val mediaExts = audioExts + setOf("mp4", "mkv", "webm", "mov", "avi", "3gp")

        (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && it.extension.lowercase() in mediaExts }
            .sortedByDescending { it.lastModified() }
            .map { file ->
                DownloadedItem(
                    file = file,
                    name = file.name,
                    sizeBytes = file.length(),
                    lastModified = file.lastModified(),
                    isAudio = file.extension.lowercase() in audioExts
                )
            }
    }

    suspend fun deleteDownload(file: File): Boolean = withContext(Dispatchers.IO) {
        val deleted = file.delete()
        if (deleted) {
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null)
        }
        deleted
    }
}
