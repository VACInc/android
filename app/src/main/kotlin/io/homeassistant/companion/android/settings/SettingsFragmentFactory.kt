package io.homeassistant.companion.android.settings

import android.annotation.SuppressLint
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentFactory
import io.homeassistant.companion.android.common.push.PushProviderManager
import io.homeassistant.companion.android.settings.assist.DefaultAssistantManager
import io.homeassistant.companion.android.settings.language.LanguagesProvider
import io.homeassistant.companion.android.unifiedpush.UnifiedPushManager
import javax.inject.Inject

class SettingsFragmentFactory @Inject constructor(
    private val settingsPresenter: SettingsPresenter,
    private val languagesProvider: LanguagesProvider,
    private val defaultAssistantManager: DefaultAssistantManager,
    private val pushProviderManager: PushProviderManager,
    private val unifiedPushManager: UnifiedPushManager,
) : FragmentFactory() {
    @SuppressLint("NewApi")
    override fun instantiate(classLoader: ClassLoader, className: String): Fragment {
        return when (className) {
            SettingsFragment::class.java.name -> SettingsFragment(
                presenter = settingsPresenter,
                langProvider = languagesProvider,
                defaultAssistantManager = defaultAssistantManager,
                pushProviderManager = pushProviderManager,
                unifiedPushManager = unifiedPushManager,
            )
            else -> super.instantiate(classLoader, className)
        }
    }
}
