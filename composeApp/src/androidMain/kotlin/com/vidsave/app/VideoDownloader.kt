package com.vidsave.app

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.MediaStore.Downloads
import android.util.Log
import android.webkit.MimeTypeMap
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File

class SavedVideo(val uri: Uri, val name: String)

/** Runs yt-dlp on the phone. Every call blocks, so use a background thread. */
class VideoDownloader(private val context: Context) {
    private val prefs = context.getSharedPreferences("vidsave", Context.MODE_PRIVATE)
    private val work = File(context.cacheDir, "download")

    fun download(link: String, onStatus: (String) -> Unit): SavedVideo {
        onStatus("Getting ready…")
        YoutubeDL.init(context)
        FFmpeg.init(context)
        updateDaily()

        onStatus("Getting the video…")
        work.deleteRecursively()
        work.mkdirs()
        try {
            val request = YoutubeDLRequest(link)
                .addOption("--no-playlist")
                .addOption("--playlist-items", "1")
                // H.264 + AAC in MP4 plays everywhere.
                .addOption("-S", "vcodec:h264,res,fps,acodec:aac")
                .addOption("--merge-output-format", "mp4")
                .addOption("-o", "${work.path}/%(title).80B.%(ext)s")
            YoutubeDL.execute(request, null) { percent, _, _ ->
                if (percent > 0) onStatus("Downloading… ${percent.toInt()}%")
            }
            val file = work.listFiles()?.maxByOrNull { it.length() }
                ?: throw VideoException("No video found at that link.")
            onStatus("Saving…")
            return SavedVideo(saveToDownloads(file), file.name)
        } catch (e: YoutubeDLException) {
            Log.w("VidSave", e)
            throw VideoException(readable(e.message.orEmpty()))
        } finally {
            work.deleteRecursively()
        }
    }

    /** Sites change often; a fresh yt-dlp keeps the app working without a new APK. */
    private fun updateDaily() {
        val now = System.currentTimeMillis()
        if (now - prefs.getLong("updated", 0) < 24 * 60 * 60 * 1000) return
        try {
            YoutubeDL.updateYoutubeDL(context, YoutubeDL.UpdateChannel._STABLE)
            prefs.edit().putLong("updated", now).apply()
        } catch (e: YoutubeDLException) {
            Log.w("VidSave", "Update failed; using the current yt-dlp", e)
        }
    }

    private fun saveToDownloads(file: File): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension) ?: "video/mp4")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw VideoException("Couldn't save to Downloads.")
        try {
            resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            return uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw VideoException("Couldn't save the video. Is the phone's storage full?")
        }
    }

    /** yt-dlp's last error without its "ERROR: [site] id:" prefix and command-line advice. */
    private fun readable(output: String): String {
        val error = output.lines().lastOrNull { it.startsWith("ERROR:") }
            ?: return "Couldn't download that video."
        return error
            .replace(Regex("""^ERROR: (\[[^]]+] )?([\w-]+: )?"""), "")
            .split(Regex("""; please report| \(caused by|\. Use --|\. See """)).first()
            .take(300)
    }
}
