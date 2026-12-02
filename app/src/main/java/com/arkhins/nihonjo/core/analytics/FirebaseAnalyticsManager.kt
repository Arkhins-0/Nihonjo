package com.arkhins.nihonjo.core.analytics

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.arkhins.nihonjo.core.logger.Logger

/**
 * Sends usage events to Firebase Analytics. The user's analytics switch also
 * turns Crashlytics crash reporting on or off; Firebase remembers both settings
 * across launches.
 */
class FirebaseAnalyticsManager(
    private val firebaseAnalytics: FirebaseAnalytics,
    private val crashlytics: FirebaseCrashlytics
) : AnalyticsManager {

    override fun setAnalyticsEnabled(enabled: Boolean) {
        firebaseAnalytics.setAnalyticsCollectionEnabled(enabled)
        crashlytics.setCrashlyticsCollectionEnabled(enabled)
    }

    override fun setScreen(screenName: String) {
        Logger.d("screenName[$screenName]")
        firebaseAnalytics.logEvent(
            FirebaseAnalytics.Event.SCREEN_VIEW,
            Bundle().apply { putString(FirebaseAnalytics.Param.SCREEN_NAME, screenName) }
        )
    }

    override fun sendEvent(
        eventName: String,
        parametersBuilder: MutableMap<String, Any>.() -> Unit
    ) {
        Logger.d("eventName[$eventName]")
        val parameters = mutableMapOf<String, Any>().apply { parametersBuilder() }
        firebaseAnalytics.logEvent(
            eventName,
            Bundle().apply {
                parameters.forEach { (key, value) -> putString(key, value.toString()) }
            }
        )
    }

}
