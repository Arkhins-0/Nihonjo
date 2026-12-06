package com.arkhins.nihonjo.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import com.arkhins.nihonjo.core.notification.ReminderNotificationContract

/**
 * Alpha (debug) builds only: shows today's study reminder now, to check how it looks without
 * waiting for its time. The app must not be in front, as for the real reminder.
 *
 *   adb shell am broadcast -n com.arkhins.nihonjo.alpha/com.arkhins.nihonjo.debug.ShowReminderReceiver
 */
class ShowReminderReceiver : BroadcastReceiver(), KoinComponent {

    private val useCase: ReminderNotificationContract.HandleScheduledActionUseCase by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                useCase.handle()
            } finally {
                pending.finish()
            }
        }
    }
}
