package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.ICallDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class FavoritesWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val favorites = runCatching {
                    ICallDatabase.getInstance(context.applicationContext)
                        .iCallDao()
                        .observeFavorites()
                        .first()
                }.getOrDefault(emptyList())

                appWidgetIds.forEach { widgetId ->
                    val views = RemoteViews(context.packageName, R.layout.widget_favorites)

                    val keypadIntent = PendingIntent.getActivity(
                        context,
                        900,
                        Intent(context, MainActivity::class.java).apply {
                            action = "com.example.ACTION_OPEN_KEYPAD"
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    views.setOnClickPendingIntent(R.id.widget_open_keypad, keypadIntent)

                    val slotIds = listOf(
                        Triple(R.id.widget_fav_0, R.id.widget_fav_0_initials, R.id.widget_fav_0_name),
                        Triple(R.id.widget_fav_1, R.id.widget_fav_1_initials, R.id.widget_fav_1_name),
                        Triple(R.id.widget_fav_2, R.id.widget_fav_2_initials, R.id.widget_fav_2_name),
                    )

                    slotIds.forEachIndexed { idx, (containerId, initId, nameId) ->
                        val fav = favorites.getOrNull(idx)
                        if (fav != null) {
                            views.setViewVisibility(containerId, View.VISIBLE)
                            views.setTextViewText(initId, fav.initials)
                            views.setTextViewText(nameId, fav.firstName.ifBlank { fav.fullName })
                            val callIntent = PendingIntent.getActivity(
                                context,
                                910 + idx,
                                Intent(Intent.ACTION_DIAL, android.net.Uri.fromParts("tel", fav.phoneNumber, null)).apply {
                                    setClass(context, MainActivity::class.java)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                },
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                            )
                            views.setOnClickPendingIntent(containerId, callIntent)
                        } else {
                            views.setViewVisibility(containerId, View.INVISIBLE)
                        }
                    }

                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun refreshWidgets(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, FavoritesWidgetProvider::class.java))
                if (ids.isNotEmpty()) {
                    val intent = Intent(context, FavoritesWidgetProvider::class.java).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    context.sendBroadcast(intent)
                }
            }
        }
    }
}
