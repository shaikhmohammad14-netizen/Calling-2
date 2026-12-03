package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.util.NotificationHelper
import java.util.Calendar
import java.util.concurrent.TimeUnit

enum class ReminderDelayPreset(val label: String) {
    FIFTEEN_MINUTES("15 min"),
    ONE_HOUR("1 hour"),
    TOMORROW_MORNING("Tomorrow 9 AM"),
}

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val callerName = inputData.getString(KEY_CALLER_NAME).orEmpty()
        val phoneNumber = inputData.getString(KEY_PHONE_NUMBER).orEmpty()
        if (phoneNumber.isNotBlank()) {
            NotificationHelper.showCallbackReminderNotification(
                context = applicationContext,
                callerName = callerName,
                phoneNumber = phoneNumber,
            )
        }
        return Result.success()
    }

    companion object {
        private const val KEY_CALLER_NAME = "key_caller_name"
        private const val KEY_PHONE_NUMBER = "key_phone_number"

        fun schedule(context: Context, callerName: String, phoneNumber: String, delayMinutes: Long = 15L) {
            val data = Data.Builder()
                .putString(KEY_CALLER_NAME, callerName)
                .putString(KEY_PHONE_NUMBER, phoneNumber)
                .build()

            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delayMinutes.coerceAtLeast(1L), TimeUnit.MINUTES)
                .setInputData(data)
                .build()

            runCatching {
                WorkManager.getInstance(context.applicationContext).enqueue(request)
            }
        }

        fun schedulePreset(
            context: Context,
            callerName: String,
            phoneNumber: String,
            preset: ReminderDelayPreset,
        ) {
            val delayMinutes = when (preset) {
                ReminderDelayPreset.FIFTEEN_MINUTES -> 15L
                ReminderDelayPreset.ONE_HOUR -> 60L
                ReminderDelayPreset.TOMORROW_MORNING -> calculateTomorrowMorningDelayMinutes()
            }
            schedule(context, callerName, phoneNumber, delayMinutes)
        }

        fun calculateTomorrowMorningDelayMinutes(now: Calendar = Calendar.getInstance()): Long {
            val target = (now.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return ((target.timeInMillis - now.timeInMillis) / 60_000L).coerceAtLeast(60L)
        }
    }
}
