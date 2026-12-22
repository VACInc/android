package io.homeassistant.companion.android.unifiedpush

import dagger.hilt.android.testing.HiltTestApplication
import io.homeassistant.companion.android.notifications.MessagingManager
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.slot
import org.junit.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.unifiedpush.android.connector.data.PushMessage

@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class UnifiedPushServiceTest {

    @Test
    fun `Given nested data When message arrives Then the nested structure reaches MessagingManager`() {
        val received = slot<Map<String, Any>>()
        val messagingManager = mockk<MessagingManager> {
            justRun { handleMessage(capture(received), any(), any()) }
        }
        val service = UnifiedPushService().also { it.messagingManager = messagingManager }

        service.onMessage(
            PushMessage(
                """
                {
                  "message": "hello",
                  "title": null,
                  "data": {"tag": "t1", "actions": [{"action": "OK", "title": "Okay"}]},
                  "registration_info": {"webhook_id": "abc"}
                }
                """.trimIndent().toByteArray(),
                true,
            ),
            "default",
        )

        assertEquals(
            mapOf(
                "message" to "hello",
                "data" to mapOf(
                    "tag" to "t1",
                    "actions" to listOf(mapOf("action" to "OK", "title" to "Okay")),
                ),
                "registration_info" to mapOf("webhook_id" to "abc"),
            ),
            received.captured,
        )
    }
}
