package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings

import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.FuriganaSettingItem
import org.koin.core.qualifier.qualifier
import org.koin.dsl.module
import com.arkhins.nihonjo.presentation.multiplatformViewModel
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.DefaultHomeTabSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.SystemFontSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.ThemeSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.AccentSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.VoiceSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.WritingHintSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.HapticsSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.PitchLineSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.DailyResetTimeSettingItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.items.DictionaryDataSettingItem

val defaultSettingItemsQualifier = qualifier("default_setting_items")
val settingItemsQualifier = qualifier("setting_items")

val settingsScreenModule = module {

    multiplatformViewModel<SettingsScreenContract.ViewModel> {
        SettingsScreenViewModel(
            coroutineScope = it.component1(),
            defaultSettingItems = get(defaultSettingItemsQualifier),
            customSettingItems = get(settingItemsQualifier)
        )
    }

    factory(defaultSettingItemsQualifier) {
        listOf(
            ThemeSettingItem(themeManager = get()),
            AccentSettingItem(themeManager = get()),
            SystemFontSettingItem(themeManager = get()),
            DefaultHomeTabSettingItem(appPreferences = get()),
            FuriganaSettingItem(appPreferences = get()),
            DailyResetTimeSettingItem(appPreferences = get()),
            VoiceSettingItem(speech = get(), appPreferences = get()),
            WritingHintSettingItem(practicePreferences = get()),
            HapticsSettingItem(haptics = get()),
            PitchLineSettingItem(pitchLine = get()),
            DictionaryDataSettingItem(dictionaryUpdater = get())
        )
    }

    factory(settingItemsQualifier) { listOf<SettingsScreenContract.ListItem>() }

}