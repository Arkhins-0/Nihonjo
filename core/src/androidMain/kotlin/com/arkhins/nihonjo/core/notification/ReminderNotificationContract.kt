package com.arkhins.nihonjo.core.notification

import kotlinx.datetime.LocalTime
import com.arkhins.nihonjo.core.course.TodaySummary

interface ReminderNotificationContract {

    interface Scheduler {
        fun scheduleNotification(time: LocalTime)
        fun unscheduleNotification()
    }

    interface Manager {
        /** Today's parts that are still open, the first one named in the headline. */
        fun showNotification(summary: TodaySummary)
        fun dismissNotification()
    }

    interface HandleScheduledActionUseCase {
        suspend fun handle()
    }

}

data class ReminderNotificationConfiguration(
    val enabled: Boolean,
    val time: LocalTime
)