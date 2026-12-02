package com.arkhins.nihonjo.core.notification

import android.app.ActivityManager
import com.arkhins.nihonjo.core.analytics.AnalyticsManager
import com.arkhins.nihonjo.core.course.CourseManager
import com.arkhins.nihonjo.core.course.loadTodaySummary
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.srs.LetterSrsManager
import com.arkhins.nihonjo.core.srs.VocabSrsManager
import com.arkhins.nihonjo.core.user_data.preferences.PreferencesContract

class ReminderNotificationHandleScheduledActionUseCase(
    private val activityManager: ActivityManager,
    private val courseManager: CourseManager,
    private val letterSrsManager: LetterSrsManager,
    private val vocabSrsManager: VocabSrsManager,
    private val notificationManager: ReminderNotificationContract.Manager,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val scheduler: ReminderNotificationContract.Scheduler,
    private val analyticsManager: AnalyticsManager,
) : ReminderNotificationContract.HandleScheduledActionUseCase {

    override suspend fun handle() {
        // Tomorrow's reminder is queued even if today's can't be built (data not ready, a read
        // error): otherwise one failure ended the chain and reminders stopped for good.
        try {
            showNotification()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Logger.d("Reminder could not be shown: $e")
        } finally {
            scheduleNextNotification()
        }
    }

    private suspend fun showNotification() {
        // Someone already studying doesn't need reminding. This used to check for any task
        // in Recents, which hid the reminder whenever the app had merely been opened that day.
        if (isAppInForeground()) return

        // The same parts and counts the Study tab shows: course kanji, words, grammar and
        // reading, plus the user's own decks; just their decks when no course is running.
        val summary = loadTodaySummary(courseManager, letterSrsManager, vocabSrsManager)
        Logger.d("Preparing to show notification: ${summary.partsLeft.map { it.title }}")

        if (summary.allDone) {
            analyticsManager.sendEvent("showing_notification_but_daily_goal_met")
            return
        }
        notificationManager.showNotification(summary)
        analyticsManager.sendEvent("showing_notification")
    }

    private fun isAppInForeground(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    private suspend fun scheduleNextNotification() {
        val time = appPreferences.reminderTime.get()
        scheduler.scheduleNotification(time)
    }

}
