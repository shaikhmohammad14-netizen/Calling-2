package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.AiSpamMode
import com.example.data.local.DialerSettings
import com.example.data.local.ICallDao
import com.example.data.model.CallerLookupCacheEntity
import com.example.service.ICallScreeningService
import com.example.util.LocalCrashLogger
import com.example.util.PhoneNumberHelper
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class SpamRiskResult(
    val phoneNumber: String,
    val score: Int,
    val category: String,
    val summary: String,
    val suggestedName: String,
    val source: String,
    val errorMessage: String? = null,
)

class AiIntelligenceRepository(
    private val dao: ICallDao,
    private val appContext: Context,
) {
    private val spamSchema = Schema.obj(
        properties = mapOf(
            "riskScore" to Schema.integer(description = "0 to 100 likelihood of spam"),
            "category" to Schema.enumeration(
                values = listOf("Safe", "Telemarketing", "Scam", "Robocall", "Unknown"),
                description = "Likely category"
            ),
            "suggestedLabel" to Schema.string(description = "Short caller identity or region hint"),
            "reason" to Schema.string(description = "Concise one-sentence explanation"),
        )
    )

    private val spamModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = spamSchema
            }
        )
    }

    private val generalModel by lazy {
        Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
    }

    suspend fun assessCallerRisk(
        phoneNumber: String,
        settings: DialerSettings,
    ): SpamRiskResult = withContext(Dispatchers.IO) {
        val prefs = com.example.data.local.UserPreferences(appContext)
        val norm = PhoneNumberHelper.normalizeComparableDigits(phoneNumber)
        val cached = dao.getCachedCallerLookup(norm.ifEmpty { phoneNumber })
        val cacheTtlMs = 24 * 60 * 60 * 1000L
        if (cached != null && (System.currentTimeMillis() - cached.cachedAt) < cacheTtlMs) {
            runCatching {
                prefs.recordLastSpamResult(cached.spamScore, "Cached: ${cached.carrierOrLocation}", "Cache")
            }
            return@withContext SpamRiskResult(
                phoneNumber = phoneNumber,
                score = cached.spamScore,
                category = cached.category.ifBlank { "Cached" },
                summary = "Cached caller intelligence (${cached.carrierOrLocation})",
                suggestedName = cached.resolvedName,
                source = "Cache",
            )
        }

        val since24h = System.currentTimeMillis() - 86_400_000L
        val recentRecords = runCatching { dao.getRecentCallRecordsSince(since24h) }.getOrDefault(emptyList())
        val offlineAssessment = ICallScreeningService.evaluateOfflineSpamRisk(phoneNumber, recentRecords)
        val heuristicScore = offlineAssessment.score
        val meta = PhoneNumberHelper.inspectNumber(phoneNumber, context = appContext)
        val heuristicCategory = offlineAssessment.category

        val canUseOnline = settings.aiOnlineOptIn &&
            settings.reverseLookupOptIn &&
            (settings.aiSpamMode == AiSpamMode.ONLINE || settings.aiSpamMode == AiSpamMode.HYBRID)

        if (!canUseOnline) {
            val summary = "${meta.numberTypeLabel} (${meta.regionCode}) • ${offlineAssessment.reason} ($heuristicScore% risk)"
            runCatching { prefs.recordLastSpamResult(heuristicScore, offlineAssessment.reason, "On-Device") }
            return@withContext SpamRiskResult(
                phoneNumber = phoneNumber,
                score = heuristicScore,
                category = heuristicCategory,
                summary = summary,
                suggestedName = meta.numberTypeLabel,
                source = "On-Device",
            )
        }

        try {
            val prompt = "Analyze this phone number pattern and metadata for telecom caller safety without claiming private personal data: number='$phoneNumber', region='${meta.regionCode}', lineType='${meta.numberTypeLabel}'."
            val response = withTimeout(30_000L) {
                spamModel.generateContent(prompt)
            }
            val text = response.text ?: throw IllegalStateException("Empty AI response")
            val json = JSONObject(text)
            val score = json.optInt("riskScore", heuristicScore).coerceIn(0, 100)
            val category = json.optString("category", heuristicCategory)
            val suggested = json.optString("suggestedLabel", meta.numberTypeLabel)
            val reason = json.optString("reason", "AI safety check complete")

            dao.insertCallerLookupCache(
                CallerLookupCacheEntity(
                    phoneNumber = norm.ifEmpty { phoneNumber },
                    resolvedName = suggested,
                    carrierOrLocation = "${meta.regionCode} • ${meta.numberTypeLabel}",
                    spamScore = score,
                    category = category,
                )
            )
            runCatching { prefs.recordLastSpamResult(score, reason, "Firebase AI") }

            SpamRiskResult(
                phoneNumber = phoneNumber,
                score = score,
                category = category,
                summary = reason,
                suggestedName = suggested,
                source = "Firebase AI",
            )
        } catch (e: TimeoutCancellationException) {
            LocalCrashLogger.logError(appContext, TAG, "Caller AI lookup timed out", e)
            runCatching { prefs.recordLastSpamResult(heuristicScore, offlineAssessment.reason, "Offline Fallback") }
            SpamRiskResult(
                phoneNumber = phoneNumber,
                score = heuristicScore,
                category = heuristicCategory,
                summary = "AI timed out — ${offlineAssessment.reason} ($heuristicScore% risk).",
                suggestedName = meta.numberTypeLabel,
                source = "Offline Fallback",
                errorMessage = "Online lookup timed out",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI caller assessment failed", e)
            LocalCrashLogger.logError(appContext, TAG, "AI caller lookup error", e)
            runCatching { prefs.recordLastSpamResult(heuristicScore, offlineAssessment.reason, "Offline Fallback") }
            SpamRiskResult(
                phoneNumber = phoneNumber,
                score = heuristicScore,
                category = heuristicCategory,
                summary = "AI unavailable — ${offlineAssessment.reason} ($heuristicScore% risk).",
                suggestedName = meta.numberTypeLabel,
                source = "Offline Fallback",
                errorMessage = e.localizedMessage ?: "AI service unavailable",
            )
        }
    }

    suspend fun generateCallScript(
        callerName: String,
        intentTopic: String,
        settings: DialerSettings,
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!settings.aiOnlineOptIn) {
            return@withContext Result.success(
                "Offline Script for ${callerName.ifBlank { "Caller" }}:\n" +
                    "• Greeting: \"Hi, this is regarding ${intentTopic.ifBlank { "our scheduled follow-up" }}.\"\n" +
                    "• Key Question: Confirm timeline, next owner, and preferred follow-up method.\n" +
                    "• Tip: Enable Online AI in Privacy & Security for tailored Gemini call scripts."
            )
        }
        try {
            val prompt = "Write a concise 3-bullet phone call talking script for calling '$callerName' about '${intentTopic.ifBlank { "quick check-in" }}'. Keep under 70 words."
            val response = withTimeout(30_000L) {
                generalModel.generateContent(prompt)
            }
            val text = response.text?.trim()
            if (text.isNullOrBlank()) {
                Result.failure(IllegalStateException("Gemini returned an empty script."))
            } else {
                Result.success(text)
            }
        } catch (e: TimeoutCancellationException) {
            LocalCrashLogger.logError(appContext, TAG, "Call script generation timed out", e)
            Result.failure(Exception("AI script timed out after 30s. Try again or use offline script."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Call script failed", e)
            LocalCrashLogger.logError(appContext, TAG, "Call script error", e)
            Result.failure(e)
        }
    }

    suspend fun summarizeCallNotes(
        callerName: String,
        durationSeconds: Int,
        notesOrTranscript: String,
        settings: DialerSettings,
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanNotes = notesOrTranscript.trim()
        if (cleanNotes.isEmpty()) {
            return@withContext Result.success(
                "Call with ${callerName.ifBlank { "Unknown" }} (${PhoneNumberHelper.formatVerboseDuration(durationSeconds)}). Add a note to summarize key takeaways."
            )
        }
        if (!settings.aiOnlineOptIn) {
            return@withContext Result.success(
                "Local Summary (${PhoneNumberHelper.formatVerboseDuration(durationSeconds)}): $cleanNotes"
            )
        }
        try {
            val prompt = "Summarize this ${durationSeconds}s phone call with '$callerName' in 2 concise sentences plus one clear next step:\n$cleanNotes"
            val response = withTimeout(30_000L) {
                generalModel.generateContent(prompt)
            }
            val text = response.text?.trim()
            if (text.isNullOrBlank()) {
                Result.failure(IllegalStateException("Empty summary returned."))
            } else {
                Result.success(text)
            }
        } catch (e: TimeoutCancellationException) {
            LocalCrashLogger.logError(appContext, TAG, "Call summary timed out", e)
            Result.failure(Exception("AI summary timed out after 30s."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Call summary failed", e)
            LocalCrashLogger.logError(appContext, TAG, "Call summary error", e)
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "AiIntelligenceRepo"
    }
}
