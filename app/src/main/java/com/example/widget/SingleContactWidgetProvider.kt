package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.ICallDatabase
import com.example.util.ShortcutAndWidgetHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SingleContactWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_WIDGET_PINNED) {
            val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            val contactId = intent.getLongExtra(EXTRA_CONTACT_ID, getPendingContactId(context))
            if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && contactId > 0L) {
                saveWidgetContactId(context, widgetId, contactId)
                updateSingleWidget(context, AppWidgetManager.getInstance(context), widgetId)
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val dao = ICallDatabase.getInstance(context.applicationContext).iCallDao()
                appWidgetIds.forEach { widgetId ->
                    var contactId = getWidgetContactId(context, widgetId)
                    if (contactId <= 0L) {
                        val pendingId = getPendingContactId(context)
                        if (pendingId > 0L) {
                            contactId = pendingId
                            saveWidgetContactId(context, widgetId, contactId)
                        }
                    }
                    val contact = if (contactId > 0L) {
                        runCatching { dao.getContactById(contactId) }.getOrNull()
                    } else {
                        runCatching { dao.getAllContactsSnapshot().firstOrNull() }.getOrNull()
                    }
                    val views = RemoteViews(context.packageName, R.layout.widget_single_contact)
                    if (contact != null) {
                        views.setTextViewText(R.id.single_widget_initials, contact.initials)
                        views.setTextViewText(R.id.single_widget_name, contact.firstName.ifBlank { contact.fullName })
                        views.setTextViewText(R.id.single_widget_sub, "Tap to Call")
                        val callIntent = PendingIntent.getActivity(
                            context,
                            1200 + widgetId,
                            Intent(context, MainActivity::class.java).apply {
                                action = ShortcutAndWidgetHelper.ACTION_CALL_CONTACT_DIRECT
                                data = Uri.fromParts("tel", contact.phoneNumber, null)
                                putExtra(ShortcutAndWidgetHelper.EXTRA_DIRECT_NUMBER, contact.phoneNumber)
                                putExtra(ShortcutAndWidgetHelper.EXTRA_DIRECT_NAME, contact.fullName)
                                putExtra(ShortcutAndWidgetHelper.EXTRA_DIRECT_CONTACT_ID, contact.id)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        )
                        views.setOnClickPendingIntent(R.id.single_widget_root, callIntent)
                    } else {
                        views.setTextViewText(R.id.single_widget_initials, "?")
                        views.setTextViewText(R.id.single_widget_name, "Pick Contact")
                        views.setTextViewText(R.id.single_widget_sub, "Tap to Setup")
                        val cfgIntent = PendingIntent.getActivity(
                            context,
                            1300 + widgetId,
                            Intent(context, SingleContactWidgetConfigActivity::class.java).apply {
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        )
                        views.setOnClickPendingIntent(R.id.single_widget_root, cfgIntent)
                    }
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        appWidgetIds.forEach { prefs.remove("$KEY_PREFIX$it") }
        prefs.apply()
    }

    companion object {
        private const val PREFS_NAME = "single_contact_widget_prefs"
        private const val KEY_PREFIX = "widget_contact_"
        private const val KEY_PENDING_ID = "pending_contact_id"
        const val ACTION_WIDGET_PINNED = "com.example.ACTION_SINGLE_WIDGET_PINNED"
        const val EXTRA_CONTACT_ID = "extra_widget_contact_id"

        fun saveWidgetContactId(context: Context, widgetId: Int, contactId: Long) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong("$KEY_PREFIX$widgetId", contactId)
                .apply()
        }

        fun getWidgetContactId(context: Context, widgetId: Int): Long =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong("$KEY_PREFIX$widgetId", -1L)

        fun setPendingContactId(context: Context, contactId: Long) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_PENDING_ID, contactId)
                .apply()
        }

        fun getPendingContactId(context: Context): Long =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_PENDING_ID, -1L)

        fun updateSingleWidget(context: Context, appWidgetManager: AppWidgetManager, widgetId: Int) {
            val intent = Intent(context, SingleContactWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(widgetId))
            }
            context.sendBroadcast(intent)
        }
    }
}
