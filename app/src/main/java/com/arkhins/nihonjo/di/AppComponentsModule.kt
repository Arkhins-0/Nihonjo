package com.arkhins.nihonjo.di

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import com.arkhins.nihonjo.core.analytics.AnalyticsManager
import com.arkhins.nihonjo.core.analytics.FirebaseAnalyticsManager
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.AndroidReminderSettingListItem
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.settingItemsQualifier
import com.arkhins.nihonjo.presentation.screen.settings.AnalyticsSettingListItem

// Loaded last, so these replace core's defaults (print-only analytics, reminder-only settings list).
val appComponentsModule = module {

    single<AnalyticsManager> {
        FirebaseAnalyticsManager(
            firebaseAnalytics = FirebaseAnalytics.getInstance(androidContext()),
            crashlytics = FirebaseCrashlytics.getInstance()
        )
    }

    factory {
        AnalyticsSettingListItem(
            appPreferences = get(),
            analyticsManager = get()
        )
    }

    factory(settingItemsQualifier) {
        listOf(
            get<AnalyticsSettingListItem>(),
            get<AndroidReminderSettingListItem>()
        )
    }

}
