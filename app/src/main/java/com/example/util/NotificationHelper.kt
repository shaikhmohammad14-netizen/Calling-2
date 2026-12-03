package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.InCallActivity
import com.example.MainActivity
import com.example.R
import com.example.receiver.CallNotificationActionReceiver

object NotificationHelper {
    const val CHANNEL_MISSED = "icall_missed_calls"
    const val CHANNEL_ONGOING = "icall_ongoing_calls"
    const val CHANNEL_SPAM = "icall_spam_screened"
    const val CHANNEL_REMINDERS = "icall_callback_reminders"
    const val CHANNEL_BIRTHDAYS = "icall_birthdays"

    private const val GROUP_MISSED = "group_missed_calls"
    private const val MISSED_SUMMARY_ID = 7001
    const val ONGOING_CALL_NOTIFICATION_ID = 7002
    private const val TEST_NOTIF_ID = 7099
    private const val SPAM_BASE_ID = 7200
    private const val REMINDER_BASE_ID = 7400
    private const val REDIAL_BASE_ID = 7600
    private const val BIRTHDAY_BASE_ID = 7800

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val channels = listOf(
            NotificationChannel(
                CHANNEL_MISSED,
                "Missed Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts and quick actions for missed calls"
            },
            NotificationChannel(
                CHANNEL_ONGOING,
                "Active Calls",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Ongoing call controls and return-to-call shortcut"
                setSound(null, null)
            },
            NotificationChannel(
                CHANNEL_SPAM,
                "Screened & Spam Calls",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Silent summary of screened or blocked spam callers"
            },
            NotificationChannel(
                CHANNEL_REMINDERS,
                "Callback Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled reminders to return a call"
            },
            NotificationChannel(
                CHANNEL_BIRTHDAYS,
                "Birthdays & Anniversaries",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily reminders for contact birthdays and anniversaries"
            },
        )
        channels.forEach { nm.createNotificationChannel(it) }
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun safeNotify(context: Context, id: Int, notification: android.app.Notification): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return try {
            NotificationManagerCompat.from(context).notify(id, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showOngoingCallNotification(
        context: Context,
        callerName: String,
        phoneNumber: String,
        status: String,
    ) {
        ensureChannels(context)
        if (!canPostNotifications(context)) return

        val openIntent = PendingIntent.getActivity(
            context,
            10,
            Intent(context, InCallActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(CallLauncher.EXTRA_CALLER_NAME, callerName)
                putExtra(CallLauncher.EXTRA_PHONE_NUMBER, phoneNumber)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val endIntent = PendingIntent.getBroadcast(
            context,
            11,
            Intent(context, CallNotificationActionReceiver::class.java).apply {
                action = CallNotificationActionReceiver.ACTION_END_ACTIVE_CALL
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(callerName.ifBlank { phoneNumber })
            .setContentText(status)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, context.getString(R.string.action_end_call), endIntent)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        safeNotify(context, ONGOING_CALL_NOTIFICATION_ID, notification)
    }

    fun cancelOngoingCallNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(ONGOING_CALL_NOTIFICATION_ID)
        }
    }

    fun showMissedCallNotification(
        context: Context,
        callerName: String,
        phoneNumber: String,
    ) {
        ensureChannels(context)
        if (!canPostNotifications(context)) return

        val notifId = 7100 + (phoneNumber.hashCode() and 0x7F)
        val openAppIntent = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java).apply {
                action = "com.example.ACTION_OPEN_RECENTS"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val callBackIntent = PendingIntent.getBroadcast(
            context,
            notifId + 1000,
            Intent(context, CallNotificationActionReceiver::class.java).apply {
                action = CallNotificationActionReceiver.ACTION_CALL_BACK
                putExtra(CallNotificationActionReceiver.EXTRA_PHONE, phoneNumber)
                putExtra(CallNotificationActionReceiver.EXTRA_NOTIF_ID, notifId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val messageIntent = PendingIntent.getBroadcast(
            context,
            notifId + 2000,
            Intent(context, CallNotificationActionReceiver::class.java).apply {
                action = CallNotificationActionReceiver.ACTION_MESSAGE
                putExtra(CallNotificationActionReceiver.EXTRA_PHONE, phoneNumber)
                putExtra(CallNotificationActionReceiver.EXTRA_NOTIF_ID, notifId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val display = callerName.ifBlank { phoneNumber }
        val itemNotif = NotificationCompat.Builder(context, CHANNEL_MISSED)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Missed call")
            .setContentText(display)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .setGroup(GROUP_MISSED)
            .addAction(0, context.getString(R.string.action_call), callBackIntent)
            .addAction(0, context.getString(R.string.action_message), messageIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val summaryNotif = NotificationCompat.Builder(context, CHANNEL_MISSED)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Missed calls")
            .setContentText("Recent missed calls in iCall 27")
            .setGroup(GROUP_MISSED)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()

        safeNotify(context, notifId, itemNotif)
        safeNotify(context, MISSED_SUMMARY_ID, summaryNotif)
    }

    fun showScreenedCallNotification(
        context: Context,
        phoneNumber: String,
        reason: String,
    ) {
        ensureChannels(context)
        if (!canPostNotifications(context)) return

        val notifId = SPAM_BASE_ID + (phoneNumber.hashCode() and 0x7F)
        val openIntent = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java).apply {
                action = "com.example.ACTION_OPEN_RECENTS"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_SPAM)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Call screened silently")
            .setContentText("$phoneNumber — $reason")
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        safeNotify(context, notifId, notification)
    }

    fun showCallbackReminderNotification(
        context: Context,
        callerName: String,
        phoneNumber: String,
    ) {
        ensureChannels(context)
        if (!canPostNotifications(context)) return

        val notifId = REMINDER_BASE_ID + (phoneNumber.hashCode() and 0x7F)
        val callBackIntent = PendingIntent.getBroadcast(
            context,
            notifId + 100,
            Intent(context, CallNotificationActionReceiver::class.java).apply {
                action = CallNotificationActionReceiver.ACTION_CALL_BACK
                putExtra(CallNotificationActionReceiver.EXTRA_PHONE, phoneNumber)
                putExtra(CallNotificationActionReceiver.EXTRA_NOTIF_ID, notifId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val display = callerName.ifBlank { phoneNumber }
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Callback reminder")
            .setContentText("Call back $display ($phoneNumber)")
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.action_call), callBackIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        safeNotify(context, notifId, notification)
    }

    fun showRedialAttemptNotification(
        context: Context,
        callerName: String,
        phoneNumber: String,
        attempt: Int,
        maxAttempts: Int,
    ) {
        ensureChannels(context)
        if (!canPostNotifications(context)) return

        val notifId = REDIAL_BASE_ID + (phoneNumber.hashCode() and 0x7F)
        val callNowIntent = PendingIntent.getBroadcast(
            context,
            notifId + 100,
            Intent(context, CallNotificationActionReceiver::class.java).apply {
                action = CallNotificationActionReceiver.ACTION_CALL_BACK
                putExtra(CallNotificationActionReceiver.EXTRA_PHONE, phoneNumber)
                putExtra(CallNotificationActionReceiver.EXTRA_NOTIF_ID, notifId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopRedialIntent = PendingIntent.getBroadcast(
            context,
            notifId + 200,
            Intent(context, CallNotificationActionReceiver::class.java).apply {
                action = CallNotificationActionReceiver.ACTION_CANCEL_REDIAL
                putExtra(CallNotificationActionReceiver.EXTRA_PHONE, phoneNumber)
                putExtra(CallNotificationActionReceiver.EXTRA_NOTIF_ID, notifId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val display = callerName.ifBlank { phoneNumber }
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Smart Redial ($attempt/$maxAttempts)")
            .setContentText("Retrying call to $display")
            .setAutoCancel(true)
            .addAction(0, "Call Now", callNowIntent)
            .addAction(0, "Stop Redial", stopRedialIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        safeNotify(context, notifId, notification)
    }

    fun showBirthdayNotification(
        context: Context,
        title: String,
        body: String,
        phoneNumber: String = "",
    ) {
        ensureChannels(context)
        if (!canPostNotifications(context)) return

        val notifId = BIRTHDAY_BASE_ID + (title.hashCode() and 0x7F)
        val builder = NotificationCompat.Builder(context, CHANNEL_BIRTHDAYS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        if (phoneNumber.isNotBlank()) {
            val callIntent = PendingIntent.getBroadcast(
                context,
                notifId + 50,
                Intent(context, CallNotificationActionReceiver::class.java).apply {
                    action = CallNotificationActionReceiver.ACTION_CALL_BACK
                    putExtra(CallNotificationActionReceiver.EXTRA_PHONE, phoneNumber)
                    putExtra(CallNotificationActionReceiver.EXTRA_NOTIF_ID, notifId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, context.getString(R.string.action_call), callIntent)
        }

        safeNotify(context, notifId, builder.build())
    }

    fun showTestNotification(context: Context): Boolean {
        ensureChannels(context)
        if (!canPostNotifications(context)) return false

        val openIntent = PendingIntent.getActivity(
            context,
            TEST_NOTIF_ID,
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("iCall 27 Health Check")
            .setContentText("Notifications and callback actions are working properly.")
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        return safeNotify(context, TEST_NOTIF_ID, notification)
    }
}
