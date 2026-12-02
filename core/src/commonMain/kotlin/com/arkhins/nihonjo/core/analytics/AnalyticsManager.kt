package com.arkhins.nihonjo.core.analytics

interface AnalyticsManager {

    fun setAnalyticsEnabled(enabled: Boolean)

    fun setScreen(screenName: String)

    fun sendEvent(
        eventName: String,
        parametersBuilder: MutableMap<String, Any>.() -> Unit = {}
    )

}
