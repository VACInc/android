package io.homeassistant.companion.android.unifiedpush

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import dagger.hilt.android.testing.HiltTestApplication
import io.homeassistant.companion.android.common.data.servers.ServerManager
import io.homeassistant.companion.android.notifications.MessagingManager
import io.mockk.coEvery
import io.mockk.mockk
import kotlin.time.Duration.Companion.seconds
import org.junit.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.unifiedpush.android.connector.data.PushMessage

@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class UnifiedPushServiceTest {

    private val context: Application = RuntimeEnvironment.getApplication()

    private val serverManager = mockk<ServerManager>(relaxed = true) {
        coEvery { getServer(any<Int>()) } returns mockk(relaxed = true)
    }

    private val messagingManager = MessagingManager(
        context = context,
        okHttpClientProvider = mockk(relaxed = true),
        serverManager = serverManager,
        prefsRepository = mockk(relaxed = true),
        notificationDao = mockk(relaxed = true),
        sensorRepository = mockk(relaxed = true),
        settingsDao = mockk(relaxed = true),
        textToSpeechClient = mockk(relaxed = true),
        flashlightHelper = mockk(relaxed = true),
        permissionRequestMediator = mockk(relaxed = true),
        assistConfigManager = mockk(relaxed = true),
        defaultAssistantManager = mockk(relaxed = true),
        bluetoothSensorManager = mockk(relaxed = true),
        clock = kotlin.time.Clock.System,
    )

    private fun receive(json: String): Notification {
        UnifiedPushService().also { it.messagingManager = messagingManager }
            .onMessage(PushMessage(json.toByteArray(), true), "default")
        val shadowManager = shadowOf(context.getSystemService(NotificationManager::class.java))
        val deadline = System.nanoTime() + 10.seconds.inWholeNanoseconds
        while (shadowManager.allNotifications.isEmpty() && System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(10)
        }
        return shadowManager.allNotifications.single()
    }

    @Test
    fun `Given buttons When a message arrives Then only the flagged buttons need unlocking`() {
        val notification = receive(
            """
            {"message": "Front door", "data": {"tag": "t1", "actions": [
              {"action": "UNLOCK", "title": "Unlock", "authenticationRequired": true},
              {"action": "IGNORE", "title": "Ignore"},
              {"action": "REPLY", "title": "Reply", "authenticationRequired": null}
            ]}}
            """.trimIndent(),
        )

        assertEquals(
            listOf("Unlock" to true, "Ignore" to false, "Reply" to true),
            notification.actions.map { it.title.toString() to it.isAuthenticationRequired },
        )
    }
}
