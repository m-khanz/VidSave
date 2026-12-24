package com.vidsave.app

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.AVFoundation.*
import platform.CoreMedia.CMTimeRangeMake
import platform.CoreMedia.kCMPersistentTrackID_Invalid
import platform.CoreMedia.kCMTimeZero
import platform.Foundation.*
import platform.UIKit.UIApplication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.coroutines.resume

/** yt-dlp running inside the app. Implemented in Swift, which can call Python directly. */
interface VideoEngine {
    /**
     * Downloads into [folder] and blocks until done. Returns "OK", or a message for the user.
     * The folder then holds one complete video, or video and audio as separate files.
     */
    fun download(link: String, folder: String, onStatus: (String) -> Unit): String
}

@OptIn(ExperimentalForeignApi::class)
class IosPlatform(private val engine: VideoEngine) : Platform {
    private val files = NSFileManager.defaultManager

    override suspend fun download(link: String, onStatus: (String) -> Unit): String {
        // iOS pauses apps soon after the screen locks, so keep it on.
        UIApplication.sharedApplication.idleTimerDisabled = true
        try {
            val name = withContext(Dispatchers.IO) {
                fetch(link) { status -> dispatch_async(dispatch_get_main_queue()) { onStatus(status) } }
            }
            return "Saved to Files › On My iPhone › VidSave:\n$name"
        } finally {
            UIApplication.sharedApplication.idleTimerDisabled = false
        }
    }

    private suspend fun fetch(link: String, onStatus: (String) -> Unit): String {
        val work = NSURL.fileURLWithPath(NSTemporaryDirectory(), isDirectory = true)
            .URLByAppendingPathComponent("download", isDirectory = true)!!
        files.removeItemAtURL(work, null)
        files.createDirectoryAtURL(work, withIntermediateDirectories = true, attributes = null, error = null)
        try {
            val result = engine.download(link, work.path!!, onStatus)
            if (result != "OK") throw VideoException(result)
            onStatus("Saving…")
            val parts = files.contentsOfDirectoryAtURL(work, null, 0u, null).orEmpty().map { it as NSURL }
            val video = parts.firstOrNull { it.pathExtension != "m4a" }
                ?: throw VideoException("No video found at that link.")
            val audio = parts.firstOrNull { it.pathExtension == "m4a" }
            // Separate files are named "Title.f137.mp4" and "Title.f140.m4a".
            val name = video.lastPathComponent!!.let {
                if (audio == null) it else it.replace(Regex("""\.f[^.]+(?=\.\w+$)"""), "")
            }
            val target = freeName(name)
            val saved = if (audio == null) files.moveItemAtURL(video, target, null) else merge(video, audio, target)
            if (!saved) throw VideoException("Couldn't save the video. Is the iPhone's storage full?")
            return target.lastPathComponent!!
        } finally {
            files.removeItemAtURL(work, null)
        }
    }

    /** "Title.mp4" in the app's folder in Files, or "Title (2).mp4" if that is taken. */
    private fun freeName(name: String): NSURL {
        val folder = files.URLsForDirectory(NSDocumentDirectory, NSUserDomainMask).first() as NSURL
        val base = name.substringBeforeLast('.')
        val extension = name.substringAfterLast('.')
        return generateSequence(1) { it + 1 }
            .map { folder.URLByAppendingPathComponent(if (it == 1) name else "$base ($it).$extension")!! }
            .first { !files.fileExistsAtPath(it.path!!) }
    }

    /** Puts the two tracks in one MP4 without re-encoding them. */
    private suspend fun merge(video: NSURL, audio: NSURL, target: NSURL): Boolean {
        val movie = AVMutableComposition()
        for ((url, type) in listOf(video to AVMediaTypeVideo, audio to AVMediaTypeAudio)) {
            val asset = AVURLAsset(uRL = url, options = null)
            val source = asset.tracksWithMediaType(type).firstOrNull() as? AVAssetTrack ?: return false
            val track = movie.addMutableTrackWithMediaType(type, kCMPersistentTrackID_Invalid) ?: return false
            val everything = CMTimeRangeMake(kCMTimeZero.readValue(), asset.duration)
            if (!track.insertTimeRange(everything, source, kCMTimeZero.readValue(), null)) return false
        }
        val export = AVAssetExportSession(asset = movie, presetName = AVAssetExportPresetPassthrough)
        export.outputURL = target
        export.outputFileType = AVFileTypeMPEG4
        suspendCancellableCoroutine { done ->
            export.exportAsynchronouslyWithCompletionHandler { done.resume(Unit) }
        }
        return export.status == AVAssetExportSessionStatusCompleted
    }
}
