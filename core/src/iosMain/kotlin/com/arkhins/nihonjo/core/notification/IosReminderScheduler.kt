package com.arkhins.nihonjo.core.notification

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.datetime.LocalTime
import platform.Foundation.NSDateComponents
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.coroutines.resume
import com.arkhins.nihonjo.core.logger.Logger

/**
 * The daily study reminder on iOS: a local notification repeating at the chosen time.
 * Local notifications need no Apple developer account or push server.
 *
 * Unlike Android, iOS gives the app no chance to run at the reminder time, so the text
 * can't carry the day's counts; it names the parts instead. The app's badge is left alone.
 */
class IosReminderScheduler {

    private companion object {
        const val RequestId = "nihonjo_daily_reminder"
    }

    private val center get() = UNUserNotificationCenter.currentNotificationCenter()

    /** Asks once; afterwards iOS answers from the user's choice without showing anything. */
    suspend fun requestPermission(): Boolean = suspendCancellableCoroutine { continuation ->
        center.requestAuthorizationWithOptions(
            UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
        ) { granted, error ->
            if (error != null) Logger.d("Notification permission error: ${error.localizedDescription}")
            continuation.resume(granted)
        }
    }

    fun schedule(time: LocalTime) {
        unschedule()

        val content = UNMutableNotificationContent()
        content.setTitle("Time to study")
        content.setBody("Today's kanji, words, grammar and reading are waiting in Nihonjo.")
        content.setSound(UNNotificationSound.defaultSound)

        val components = NSDateComponents()
        components.hour = time.hour.toLong()
        components.minute = time.minute.toLong()

        val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(components, repeats = true)
        val request = UNNotificationRequest.requestWithIdentifier(RequestId, content, trigger)
        center.addNotificationRequest(request) { error ->
            if (error != null) Logger.d("Could not schedule the reminder: ${error.localizedDescription}")
        }
    }

    fun unschedule() {
        center.removePendingNotificationRequestsWithIdentifiers(listOf(RequestId))
    }

}
