package io.homeassistant.companion.android.settings

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.provider.Settings
import androidx.preference.ListPreference
import androidx.preference.PreferenceFragmentCompat
import androidx.test.core.app.ActivityScenario
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import io.homeassistant.companion.android.R
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

private const val DISTRIBUTOR = "com.example.distributor"

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class SettingsActivityTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Before
    fun setUp() {
        Settings.Secure.putString(
            RuntimeEnvironment.getApplication().contentResolver,
            Settings.Secure.ANDROID_ID,
            "test",
        )
        hiltRule.inject()
    }

    private fun ActivityScenario<SettingsActivity>.withPushProvider(block: (ListPreference) -> Unit) {
        ShadowLooper.idleMainLooper()
        onActivity { activity ->
            activity.supportFragmentManager.executePendingTransactions()
            val fragment = activity.supportFragmentManager.findFragmentById(R.id.content) as PreferenceFragmentCompat
            block(checkNotNull(fragment.findPreference("notification_push_provider")))
        }
    }

    @Test
    fun `Given no distributor When settings open and rotate Then push providers are listed without UnifiedPush`() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.withPushProvider { pref ->
                assertTrue("WebSocket" in pref.entryValues)
                assertFalse(pref.entryValues.any { it.startsWith("UnifiedPush") })
            }
            scenario.recreate()
            scenario.withPushProvider { pref ->
                assertFalse(pref.entries.isNullOrEmpty())
            }
        }
    }

    @Test
    fun `Given a distributor When settings open Then it can be chosen as push provider`() {
        shadowOf(RuntimeEnvironment.getApplication().packageManager).addResolveInfoForIntent(
            Intent("org.unifiedpush.android.distributor.REGISTER"),
            ResolveInfo().apply {
                activityInfo = ActivityInfo().apply {
                    packageName = DISTRIBUTOR
                    name = "Receiver"
                    exported = true
                    applicationInfo = ApplicationInfo().apply { packageName = DISTRIBUTOR }
                }
            },
        )

        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.withPushProvider { pref ->
                assertTrue("UnifiedPush:$DISTRIBUTOR" in pref.entryValues)
            }
        }
    }
}
