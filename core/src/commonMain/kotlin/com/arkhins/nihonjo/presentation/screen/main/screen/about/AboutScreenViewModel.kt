package com.arkhins.nihonjo.presentation.screen.main.screen.about

import com.arkhins.nihonjo.core.analytics.AnalyticsManager

class AboutScreenViewModel(
    private val analyticsManager: AnalyticsManager
) : AboutScreenContract.ViewModel {

    override fun reportUrlClick(url: String) {
        analyticsManager.sendEvent("about_url_click") { put("url", url) }
    }
}