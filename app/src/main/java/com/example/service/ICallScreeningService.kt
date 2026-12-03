package com.example.service

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import androidx.annotation.RequiresApi
import com.example.data.local.AiSpamMode
import com.example.data.local.ICallDatabase
import com.example.data.local.UserPreferences
import com.example.data.local.currentMinutesOfDay
import com.example.data.local.isMinutesWindowActive
import com.example.data.model.CallDirection
import com.example.data.model.CallRecordEntity
import com.example.data.model.SpamCategory
import com.example.data.model.SpamLogEntity
import com.example.util.NotificationHelper
import com.example.util.PhoneNumberHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class OfflineSpamAssessment(
    val score: Int,
    val category: String,
    val reason: String,
)

@RequiresApi(Build.VERSION_CODES.N)
class ICallScreeningService : CallScreeningService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        val number = callDetails.handle?.schemeSpecificPart.orEmpty()
        if (PhoneNumberHelper.isEmergencyNumber(number, applicationContext)) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        serviceScope.launch {
            val prefs = UserPreferences(applicationContext)
            runCatching { prefs.recordIncomingCallTimestamp(System.currentTimeMillis()) }

            val db = ICallDatabase.getInstance(applicationContext)
            val dao = db.iCallDao()
            val settings = runCatching { prefs.settings.first() }
                .getOrNull() ?: com.example.data.local.DialerSettings()

            val norm = PhoneNumberHelper.normalizeComparableDigits(number)
            val contacts = dao.getAllContactsSnapshot()
            val matchedContact = contacts.firstOrNull {
                norm.isNotEmpty() && PhoneNumberHelper.normalizeComparableDigits(it.phoneNumber) == norm
            }
            val savedTag = if (matchedContact == null && norm.isNotEmpty()) {
                runCatching { dao.getNumberTag(norm) }.getOrNull()
            } else null

            val resolvedName = matchedContact?.fullName
                ?: savedTag?.tagLabel?.takeIf { it.isNotBlank() }?.let { "$it ($number)" }
                ?: number

            if (matchedContact?.isBlocked == true) {
                runCatching { prefs.recordLastSpamResult(95, "Blocked contact", "Block Rule") }
                rejectAndLog(callDetails, number, resolvedName, "Blocked contact", 95, CallDirection.BLOCKED)
                return@launch
            }

            val rules = dao.getBlockedRulesSnapshot()
            val matchedRule = rules.firstOrNull { rule ->
                matchesRule(number, norm, rule.pattern, rule.isPattern)
            }
            if (matchedRule != null) {
                val reason = matchedRule.reason.ifBlank { "Matched block rule ${matchedRule.pattern}" }
                runCatching { prefs.recordLastSpamResult(92, reason, "Block Rule") }
                rejectAndLog(
                    callDetails,
                    number,
                    resolvedName,
                    reason,
                    92,
                    CallDirection.BLOCKED
                )
                return@launch
            }

            val quietWindowActive = settings.dndScheduleEnabled && isMinutesWindowActive(
                currentMinutesOfDay = currentMinutesOfDay(),
                startMinutes = settings.dndStartMinutes,
                endMinutes = settings.dndEndMinutes,
            )
            if ((settings.dndFavoritesOnly || quietWindowActive) && (matchedContact == null || !matchedContact.isFavorite)) {
                val reason = if (quietWindowActive) {
                    "Silenced by quiet-hours Favorites schedule"
                } else {
                    "Silenced by Favorites-only mode"
                }
                silenceAndLog(
                    callDetails,
                    number,
                    resolvedName,
                    reason,
                    CallDirection.SCREENED
                )
                return@launch
            }

            if (settings.blockUnknownCallers && matchedContact == null) {
                silenceAndLog(
                    callDetails,
                    number,
                    resolvedName.ifBlank { "Unknown Caller" },
                    "Unknown caller silenced",
                    CallDirection.SCREENED
                )
                return@launch
            }

            if (settings.aiSpamMode != AiSpamMode.OFF && matchedContact == null) {
                val since24h = System.currentTimeMillis() - 86_400_000L
                val recentRecords = runCatching { dao.getRecentCallRecordsSince(since24h) }.getOrDefault(emptyList())
                val assessment = evaluateOfflineSpamRisk(number, recentRecords)
                runCatching {
                    prefs.recordLastSpamResult(assessment.score, assessment.reason, "On-Device Heuristic")
                }

                if (assessment.score >= 75) {
                    dao.insertSpamLog(
                        SpamLogEntity(
                            phoneNumber = number,
                            callerLabel = "Suspected ${assessment.category}",
                            category = SpamCategory.TELEMARKETING.name,
                            score = assessment.score,
                            source = "On-Device Heuristic",
                        )
                    )
                    silenceAndLog(
                        callDetails,
                        number,
                        resolvedName,
                        "${assessment.reason} (${assessment.score}% risk)",
                        CallDirection.SCREENED,
                        spamScore = assessment.score
                    )
                    if (settings.screenedNotificationSummary) {
                        NotificationHelper.showScreenedCallNotification(
                            applicationContext,
                            number,
                            "${assessment.reason} (${assessment.score}% risk)"
                        )
                    }
                    return@launch
                }
            }

            respondToCall(callDetails, CallResponse.Builder().build())
        }
    }

    private suspend fun rejectAndLog(
        callDetails: Call.Details,
        number: String,
        displayName: String,
        reason: String,
        score: Int,
        direction: CallDirection,
    ) {
        val response = CallResponse.Builder()
            .setDisallowCall(true)
            .setRejectCall(true)
            .setSkipNotification(true)
            .setSkipCallLog(false)
            .build()
        respondToCall(callDetails, response)

        ICallDatabase.getInstance(applicationContext).iCallDao().insertCallRecord(
            CallRecordEntity(
                displayName = displayName.ifBlank { number },
                phoneNumber = number,
                direction = direction.name,
                durationSeconds = 0,
                spamScore = score,
                spamReason = reason,
                locationLabel = "Blocked",
            )
        )
    }

    private suspend fun silenceAndLog(
        callDetails: Call.Details,
        number: String,
        displayName: String,
        reason: String,
        direction: CallDirection,
        spamScore: Int = 0,
    ) {
        val builder = CallResponse.Builder()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setSilenceCall(true)
            builder.setDisallowCall(false)
        } else {
            builder.setDisallowCall(true)
        }
        val response = builder.build()
        respondToCall(callDetails, response)

        ICallDatabase.getInstance(applicationContext).iCallDao().insertCallRecord(
            CallRecordEntity(
                displayName = displayName.ifBlank { number },
                phoneNumber = number,
                direction = direction.name,
                durationSeconds = 0,
                spamScore = spamScore,
                spamReason = reason,
                locationLabel = "Screened",
            )
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private val telemarketingPrefixes = listOf(
            "140", "0140", "1800", "1888", "1877", "1866", "1855", "1844", "1833", "800", "888", "900"
        )

        fun matchesRule(rawNumber: String, normDigits: String, pattern: String, isPattern: Boolean): Boolean {
            val cleanPattern = pattern.trim()
            if (cleanPattern.isEmpty()) return false
            if (isPattern || cleanPattern.contains("*")) {
                val prefix = cleanPattern.removeSuffix("*").filter { it.isDigit() }
                val rawDigits = rawNumber.filter { it.isDigit() }
                return prefix.isNotEmpty() && (rawDigits.startsWith(prefix) || normDigits.startsWith(prefix))
            }
            val patternNorm = PhoneNumberHelper.normalizeComparableDigits(cleanPattern)
            return patternNorm.isNotEmpty() && patternNorm == normDigits
        }

        fun evaluateOfflineSpamRisk(
            rawNumber: String,
            recentRecords: List<CallRecordEntity>,
            nowMs: Long = System.currentTimeMillis(),
        ): OfflineSpamAssessment {
            val digits = rawNumber.filter { it.isDigit() }
            if (digits.isEmpty()) {
                return OfflineSpamAssessment(40, "Unknown", "Private or hidden caller ID")
            }

            var score = 12
            val reasons = mutableListOf<String>()
            var category = "Safe"

            if (telemarketingPrefixes.any { digits.startsWith(it) }) {
                score += 48
                category = "Telemarketing"
                reasons.add("Known telemarketing or toll-free prefix")
            }

            if (digits.endsWith("0000") || digits.endsWith("9999") || digits.contains("55501") || digits.contains("12345")) {
                score += 35
                category = if (category == "Safe") "Robocall" else category
                reasons.add("Suspicious synthetic sequence")
            }

            if (digits.length < 6 || digits.length > 15) {
                score += 22
                if (category == "Safe") category = "Suspicious"
                reasons.add("Unusual caller ID length")
            }

            val norm = PhoneNumberHelper.normalizeComparableDigits(rawNumber)
            val cutoff24h = nowMs - 86_400_000L
            val shortRingBurst = if (norm.isNotEmpty()) {
                recentRecords.count { rec ->
                    rec.timestamp >= cutoff24h &&
                        rec.durationSeconds < 8 &&
                        PhoneNumberHelper.normalizeComparableDigits(rec.phoneNumber) == norm
                }
            } else 0

            if (shortRingBurst >= 4) {
                score += 42
                category = "Robocall"
                reasons.add("Repeat short-ring burst ($shortRingBurst calls in 24h)")
            }

            val finalScore = score.coerceIn(0, 99)
            if (finalScore >= 75 && category == "Safe") {
                category = "Scam"
            }
            val reasonText = reasons.firstOrNull() ?: "No local spam patterns matched"
            return OfflineSpamAssessment(
                score = finalScore,
                category = category,
                reason = reasonText,
            )
        }

        fun evaluateHeuristicSpamScore(rawNumber: String): Int =
            evaluateOfflineSpamRisk(rawNumber, emptyList()).score
    }
}
