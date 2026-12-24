package com.vidsave.app

/** What each OS does its own way. */
interface Platform {
    /** Saves the video behind [link], reporting progress, and returns a message for the user. */
    suspend fun download(link: String, onStatus: (String) -> Unit): String
}

/** An error whose message is meant for the user. */
class VideoException(message: String) : Exception(message)

/** Share sheets often copy "Check this out! https://…", so pick the link out of the text. */
fun findLink(text: String): String? =
    Regex("""https?://\S+""", RegexOption.IGNORE_CASE).find(text)?.value
