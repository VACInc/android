package io.homeassistant.companion.android.notifications

import java.io.File
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.buffer
import okio.sink
import timber.log.Timber

private val VIDEO_GUESS_DURATION = 7.seconds

/** Kept short: the notification is only shown once its video is processed. */
private val VIDEO_RETRY_DELAYS = listOf(1.seconds, 2.seconds)

/**
 * Parses the duration reported by [android.media.MediaMetadataRetriever] for a video.
 *
 * Fragmented MP4 files (e.g. clips streamed by Frigate) don't have a duration in their header and are
 * reported as `0`, so anything that isn't a positive number is considered unknown and guessed.
 */
internal fun notificationVideoDuration(metadata: String?): Duration =
    metadata?.toLongOrNull()?.takeIf { it > 0 }?.milliseconds ?: VIDEO_GUESS_DURATION

/**
 * Downloads the video of [request] to [file], trying again after each of the [retryDelays] when the
 * server can't be reached or doesn't return a successful response.
 *
 * @throws IOException when the last attempt fails
 */
internal suspend fun OkHttpClient.downloadNotificationVideo(
    request: Request,
    file: File,
    retryDelays: List<Duration> = VIDEO_RETRY_DELAYS,
) {
    retryDelays.forEach { retryDelay ->
        try {
            return downloadTo(request, file)
        } catch (e: IOException) {
            Timber.w(e, "Couldn't download video for notification, trying again in $retryDelay")
            delay(retryDelay)
        }
    }
    downloadTo(request, file)
}

private fun OkHttpClient.downloadTo(request: Request, file: File) {
    newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw IOException("Unexpected response ${response.code}")
        file.sink().buffer().use { it.writeAll(response.body.source()) }
    }
}
