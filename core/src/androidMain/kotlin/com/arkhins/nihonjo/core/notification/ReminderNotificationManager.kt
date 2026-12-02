package com.arkhins.nihonjo.core.notification

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.arkhins.nihonjo.core.R
import com.arkhins.nihonjo.core.course.TodaySummary
import com.arkhins.nihonjo.presentation.common.resources.string.getStrings

class ReminderNotificationManager(
    private val context: Context,
    private val notificationManager: NotificationManagerCompat
) : ReminderNotificationContract.Manager {

    companion object {
        private const val ReminderNotificationChannelId = "reminder_notification_channel"
        private const val ReminderNotificationId = 1

        /** The app's rose, for the small icon and accents the system draws. */
        private const val AccentColor = 0xFFC2102F.toInt()
    }

    @SuppressLint("MissingPermission")
    override fun showNotification(summary: TodaySummary) {
        val strings = getStrings().reminderNotification

        val channel = NotificationChannelCompat
            .Builder(ReminderNotificationChannelId, NotificationManagerCompat.IMPORTANCE_DEFAULT)
            .setName(strings.channelName)
            .build()
        notificationManager.createNotificationChannel(channel)

        val left = summary.partsLeft
        // Expanded, the notification lists every open part like the Today list does.
        val inbox = NotificationCompat.InboxStyle()
            .setBigContentTitle("Today's study")
        left.forEach { inbox.addLine("${it.glyph}  ${it.title} · ${it.detail}") }

        val notification = NotificationCompat.Builder(context, ReminderNotificationChannelId)
            .setSmallIcon(R.drawable.ic_notification_nihonjo)
            .setColor(AccentColor)
            .setContentTitle("Time to study")
            .setContentText(summary.headline)
            .setStyle(inbox)
            .setNumber(left.size)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    0,
                    context.packageManager.getLaunchIntentForPackage(context.packageName),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setAutoCancel(true)
            .build()

        notificationManager.notify(ReminderNotificationId, notification)
    }

    override fun dismissNotification() {
        notificationManager.cancel(ReminderNotificationId)
    }

}
