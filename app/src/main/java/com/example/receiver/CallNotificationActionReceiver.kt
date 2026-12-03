package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationManagerCompat
import com.example.service.CallStateManager
import com.example.util.CallLauncher
import com.example.util.NotificationHelper
import com.example.worker.AutoRedialWorker

class CallNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val phone = intent.getStringExtra(EXTRA_PHONE).orEmpty()
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, -1)

        if (notifId != -1) {
            runCatching { NotificationManagerCompat.from(context).cancel(notifId) }
        }

        when (action) {
            ACTION_END_ACTIVE_CALL -> {
                CallStateManager.disconnectAllOrPrimary()
                NotificationHelper.cancelOngoingCallNotification(context)
            }
            ACTION_CALL_BACK -> {
                if (phone.isNotBlank()) {
                    AutoRedialWorker.cancel(context)
                    CallLauncher.placeCallOrOpenDialer(context, phoneNumber = phone)
                }
            }
            ACTION_CANCEL_REDIAL -> {
                AutoRedialWorker.cancel(context)
            }
            ACTION_MESSAGE -> {
                if (phone.isNotBlank()) {
                    val sms = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(sms) }
                }
            }
        }
    }

    companion object {
        const val ACTION_END_ACTIVE_CALL = "com.example.ACTION_END_ACTIVE_CALL"
        const val ACTION_CALL_BACK = "com.example.ACTION_CALL_BACK"
        const val ACTION_CANCEL_REDIAL = "com.example.ACTION_CANCEL_REDIAL"
        const val ACTION_MESSAGE = "com.example.ACTION_MESSAGE"
        const val EXTRA_PHONE = "extra_phone"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
    }
}
