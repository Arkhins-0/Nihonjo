package com.arkhins.nihonjo.di

import com.arkhins.nihonjo.presentation.screen.main.screen.exam.examModule
import org.koin.core.module.Module
import com.arkhins.nihonjo.core.coreModule
import com.arkhins.nihonjo.presentation.screen.main.mainScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.about.aboutScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.course.courseScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.daily_limit.dailyLimitScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_details.deckDetailsScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_edit.deckEditScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.deck_picker.deckPickerScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.feedback.feedbackScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.home.homeScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.dashboard_common.commonDashboardComponentModule
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.generalDashboardScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.letters_dashboard.lettersDashboardScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.search.searchScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.settings.settingsScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.stats.statsScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.vocab_dashboard.vocabDashboardScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.info.infoScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.listening.listeningModule
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_letter.letterPracticeScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.practice_vocab.vocabPracticeScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.sync.syncScreenModule
import com.arkhins.nihonjo.presentation.screen.main.screen.vocab_card.vocabCardScreenModule

private val screenModules = listOf(
    mainScreenModule,
    homeScreenModule,
    commonDashboardComponentModule,
    generalDashboardScreenModule,
    lettersDashboardScreenModule,
    vocabDashboardScreenModule,
    statsScreenModule,
    searchScreenModule,
    settingsScreenModule,
    aboutScreenModule,
    deckPickerScreenModule,
    deckEditScreenModule,
    deckDetailsScreenModule,
    letterPracticeScreenModule,
    vocabPracticeScreenModule,
    infoScreenModule,
    syncScreenModule,
    feedbackScreenModule,
    dailyLimitScreenModule,
    vocabCardScreenModule,
    courseScreenModule,
    examModule,
    listeningModule
)

val appModules: List<Module> = screenModules + listOf(
    coreModule,
    platformComponentsModule
)