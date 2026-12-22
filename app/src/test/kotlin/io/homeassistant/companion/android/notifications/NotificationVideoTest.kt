package io.homeassistant.companion.android.notifications

import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource

class NotificationVideoTest {

    @TempDir
    lateinit var folder: File

    private val request = Request.Builder().url("http://localhost/clip.mp4").build()
    private var calls = 0

    @Test
    fun `Given a duration when parsing then it is used`() {
        assertEquals(15258.milliseconds, notificationVideoDuration("15258"))
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ["0", "-1", "", "unknown"])
    fun `Given a fragmented video without duration when parsing then it is guessed`(metadata: String?) {
        assertEquals(7.seconds, notificationVideoDuration(metadata))
    }

    @Test
    fun `Given failing attempts when downloading then it retries and keeps only the video`() = runTest {
        val file = File(folder, "video")

        client(500, null, 200).downloadNotificationVideo(request, file)

        assertEquals("200", file.readText())
        assertEquals(3, calls)
    }

    @Test
    fun `Given a working server when downloading then it requests the video once`() = runTest {
        client(200, 500).downloadNotificationVideo(request, File(folder, "video"))

        assertEquals(1, calls)
    }

    @Test
    fun `Given only failures when downloading then it gives up`() = runTest {
        val result = runCatching {
            client(500, 404, 503, 200).downloadNotificationVideo(request, File(folder, "video"))
        }

        assertInstanceOf(IOException::class.java, result.exceptionOrNull())
        assertEquals(3, calls)
    }

    /** Answers with the given status codes in order, `null` being a connection failure. */
    private fun client(vararg codes: Int?) = OkHttpClient.Builder().addInterceptor { chain ->
        val code = codes[calls++] ?: throw IOException("connection failed")
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
            .code(code).message("").body("$code".toResponseBody()).build()
    }.build()
}
