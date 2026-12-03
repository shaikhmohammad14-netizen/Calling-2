package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.ICallDatabase
import com.example.data.local.UserPreferences
import com.example.data.repository.PhoneRepository
import com.example.service.CallStateManager
import com.example.util.NotificationHelper
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class AutoRedialWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val callerName = inputData.getString(KEY_CALLER_NAME).orEmpty()
        val phoneNumber = inputData.getString(KEY_PHONE_NUMBER).orEmpty()
        val attempt = inputData.getInt(KEY_ATTEMPT, 1)

        if (phoneNumber.isBlank() || attempt > MAX_ATTEMPTS) {
            return Result.success()
        }

        // Do not stack another retry if a call is currently active
        if (CallStateManager.calls.value.isNotEmpty()) {
            return Result.success()
        }

        NotificationHelper.showRedialAttemptNotification(
            context = applicationContext,
            callerName = callerName,
            phoneNumber = phoneNumber,
            attempt = attempt,
            maxAttempts = MAX_ATTEMPTS,
        )

        if (attempt < MAX_ATTEMPTS) {
            enqueueAttempt(
                context = applicationContext,
                callerName = callerName,
                phoneNumber = phoneNumber,
                attempt = attempt + 1,
                delaySeconds = 45L,
            )
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "icall27_auto_redial"
        private const val KEY_CALLER_NAME = "key_caller_name"
        private const val KEY_PHONE_NUMBER = "key_phone_number"
        private const val KEY_ATTEMPT = "key_attempt"
        const val MAX_ATTEMPTS = 3

        fun schedule(context: Context, callerName: String, phoneNumber: String) {
            if (phoneNumber.isBlank()) return
            enqueueAttempt(context, callerName, phoneNumber, attempt = 1, delaySeconds = 12L)
        }

        private fun enqueueAttempt(
            context: Context,
            callerName: String,
            phoneNumber: String,
            attempt: Int,
            delaySeconds: Long,
        ) {
            val data = Data.Builder()
                .putString(KEY_CALLER_NAME, callerName)
                .putString(KEY_PHONE_NUMBER, phoneNumber)
                .putInt(KEY_ATTEMPT, attempt)
                .build()

            val request = OneTimeWorkRequestBuilder<AutoRedialWorker>()
                .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
                .setInputData(data)
                .build()

            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
            }
        }

        fun cancel(context: Context) {
            runCatching {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
            }
        }
    }
}

class BirthdayCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = UserPreferences(applicationContext)
        val settings = runCatching { prefs.settings.first() }.getOrNull()
        if (settings?.birthdayNotificationsEnabled == false) {
            return Result.success()
        }

        val dao = ICallDatabase.getInstance(applicationContext).iCallDao()
        val repository = PhoneRepository(dao, applicationContext)
        val celebrations = repository.getTodaysBirthdaysAndAnniversaries()
        celebrations.forEach { item ->
            NotificationHelper.showBirthdayNotification(
                context = applicationContext,
                title = "${item.eventLabel}: ${item.displayName}",
                body = "Today (${item.dateString}) — tap Call to wish them well.",
                phoneNumber = item.phoneNumber,
            )
        }
        return Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "icall27_daily_birthdays"

        fun enqueuePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<BirthdayCheckWorker>(24L, TimeUnit.HOURS)
                .build()
            runCatching {
                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    PERIODIC_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request,
                )
            }
        }
    }
}
