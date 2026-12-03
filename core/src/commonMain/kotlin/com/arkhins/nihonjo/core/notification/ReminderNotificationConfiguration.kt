package com.arkhins.nihonjo.core.notification

import kotlinx.datetime.LocalTime

/** The daily reminder setting, shared by the Android and iOS reminder rows. */
data class ReminderNotificationConfiguration(
    val enabled: Boolean,
    val time: LocalTime
)
