package com.example.util

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.ContactEntity
import com.example.widget.SingleContactWidgetProvider

object ShortcutAndWidgetHelper {
    const val ACTION_CALL_CONTACT_DIRECT = "com.example.ACTION_CALL_CONTACT_DIRECT"
    const val EXTRA_DIRECT_NUMBER = "extra_direct_number"
    const val EXTRA_DIRECT_NAME = "extra_direct_name"
    const val EXTRA_DIRECT_CONTACT_ID = "extra_direct_contact_id"

    fun updateDynamicShortcuts(
        context: Context,
        mostCalledContactName: String?,
        mostCalledNumber: String?,
        mostCalledContactId: Long? = null,
    ) {
        runCatching {
            val shortcuts = mutableListOf<ShortcutInfoCompat>()

            shortcuts.add(
                ShortcutInfoCompat.Builder(context, "dyn_keypad")
                    .setShortLabel(context.getString(R.string.nav_keypad))
                    .setLongLabel(context.getString(R.string.shortcut_keypad_long))
                    .setIcon(IconCompat.createWithResource(context, R.drawable.ic_launcher_monochrome))
                    .setIntent(
                        Intent(context, MainActivity::class.java).apply {
                            action = "com.example.ACTION_OPEN_KEYPAD"
                        }
                    )
                    .build()
            )

            shortcuts.add(
                ShortcutInfoCompat.Builder(context, "dyn_favorites")
                    .setShortLabel(context.getString(R.string.nav_favorites))
                    .setLongLabel(context.getString(R.string.shortcut_favorites_long))
                    .setIcon(IconCompat.createWithResource(context, R.drawable.ic_launcher_monochrome))
                    .setIntent(
                        Intent(context, MainActivity::class.java).apply {
                            action = "com.example.ACTION_OPEN_FAVORITES"
                        }
                    )
                    .build()
            )

            shortcuts.add(
                ShortcutInfoCompat.Builder(context, "dyn_recents")
                    .setShortLabel(context.getString(R.string.nav_recents))
                    .setLongLabel("Open Recent Calls")
                    .setIcon(IconCompat.createWithResource(context, R.drawable.ic_launcher_monochrome))
                    .setIntent(
                        Intent(context, MainActivity::class.java).apply {
                            action = "com.example.ACTION_OPEN_RECENTS"
                        }
                    )
                    .build()
            )

            if (!mostCalledNumber.isNullOrBlank()) {
                val label = mostCalledContactName?.takeIf { it.isNotBlank() } ?: mostCalledNumber
                shortcuts.add(
                    ShortcutInfoCompat.Builder(context, "dyn_top_caller")
                        .setShortLabel("Call $label".take(18))
                        .setLongLabel("Call $label (Most Called)")
                        .setIcon(buildInitialsIcon(label.take(2).uppercase(), 0))
                        .setIntent(
                            Intent(context, MainActivity::class.java).apply {
                                action = ACTION_CALL_CONTACT_DIRECT
                                putExtra(EXTRA_DIRECT_NUMBER, mostCalledNumber)
                                putExtra(EXTRA_DIRECT_NAME, label)
                                mostCalledContactId?.let { putExtra(EXTRA_DIRECT_CONTACT_ID, it) }
                            }
                        )
                        .build()
                )
            }

            ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
        }
    }

    fun pinContactShortcut(context: Context, contact: ContactEntity): Pair<Boolean, String> {
        if (contact.phoneNumber.isBlank()) {
            return false to "Contact has no phone number to pin"
        }
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return false to "Home screen launcher does not support pinned shortcuts on this device"
        }
        val shortcutIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_CALL_CONTACT_DIRECT
            data = Uri.fromParts("tel", contact.phoneNumber, null)
            putExtra(EXTRA_DIRECT_NUMBER, contact.phoneNumber)
            putExtra(EXTRA_DIRECT_NAME, contact.fullName)
            putExtra(EXTRA_DIRECT_CONTACT_ID, contact.id)
        }
        val shortcut = ShortcutInfoCompat.Builder(context, "pin_contact_${contact.id}")
            .setShortLabel(contact.firstName.ifBlank { contact.fullName }.take(16))
            .setLongLabel("Call ${contact.fullName}")
            .setIcon(buildInitialsIcon(contact.initials, contact.avatarGradientIndex))
            .setIntent(shortcutIntent)
            .build()

        val ok = runCatching {
            ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
        }.getOrDefault(false)
        return if (ok) {
            true to "Pin shortcut prompt sent for ${contact.fullName}"
        } else {
            false to "Unable to request home screen shortcut on this launcher"
        }
    }

    fun requestPinSingleContactWidget(context: Context, contact: ContactEntity): Pair<Boolean, String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return false to "Pinning widgets directly requires Android 8.0+; add it from your home screen widget picker."
        }
        val appWidgetManager = AppWidgetManager.getInstance(context)
        if (!appWidgetManager.isRequestPinAppWidgetSupported) {
            return false to "This launcher doesn't support in-app widget pinning — add iCall 27 Single Contact from your home screen."
        }
        SingleContactWidgetProvider.setPendingContactId(context, contact.id)
        val provider = ComponentName(context, SingleContactWidgetProvider::class.java)
        val callbackIntent = PendingIntent.getBroadcast(
            context,
            contact.id.toInt(),
            Intent(context, SingleContactWidgetProvider::class.java).apply {
                action = SingleContactWidgetProvider.ACTION_WIDGET_PINNED
                putExtra(SingleContactWidgetProvider.EXTRA_CONTACT_ID, contact.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        val requested = runCatching {
            appWidgetManager.requestPinAppWidget(provider, null, callbackIntent)
        }.getOrDefault(false)
        return if (requested) {
            true to "Widget placement prompt sent for ${contact.fullName}"
        } else {
            false to "Launcher declined widget pin request"
        }
    }

    private fun buildInitialsIcon(initials: String, gradientIndex: Int): IconCompat {
        val colors = intArrayOf(
            0xFF0A84FF.toInt(),
            0xFF30D158.toInt(),
            0xFF5E5CE6.toInt(),
            0xFFFF9F0A.toInt(),
            0xFF64D2FF.toInt(),
            0xFFBF5AF2.toInt(),
        )
        val bgColor = colors[Math.floorMod(gradientIndex, colors.size)]
        val size = 144
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, bgPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 54f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val text = initials.ifBlank { "?" }.take(2)
        val bounds = Rect()
        textPaint.getTextBounds(text, 0, text.length, bounds)
        canvas.drawText(text, size / 2f, size / 2f - bounds.exactCenterY(), textPaint)
        return IconCompat.createWithBitmap(bmp)
    }
}
