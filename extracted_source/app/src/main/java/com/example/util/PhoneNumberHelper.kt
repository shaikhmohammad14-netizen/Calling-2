package com.example.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.data.model.CallDirection
import com.example.data.model.CallRecordEntity
import com.example.data.model.ContactEntity
import io.michaelrocks.libphonenumber.android.PhoneNumberUtil
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.min

data class NumberMetadata(
    val e164: String,
    val formatted: String,
    val regionCode: String,
    val numberTypeLabel: String,
    val isValid: Boolean,
    val isEmergency: Boolean,
    val isUssdOrMmi: Boolean,
)

data class CollapsedCallGroup(
    val primary: CallRecordEntity,
    val count: Int,
    val groupedIds: List<Long>,
    val dayBucket: String,
)

object PhoneNumberHelper {

    @Volatile
    private var phoneUtilInstance: PhoneNumberUtil? = null

    fun init(context: Context) {
        if (phoneUtilInstance == null) {
            synchronized(this) {
                if (phoneUtilInstance == null) {
                    phoneUtilInstance = runCatching {
                        PhoneNumberUtil.createInstance(context.applicationContext)
                    }.getOrNull()
                }
            }
        }
    }

    fun detectRegionIso(context: Context?): String {
        if (context != null) {
            val tm = runCatching {
                context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            }.getOrNull()
            val sim = tm?.simCountryIso?.uppercase(Locale.US)?.takeIf { it.length == 2 }
            if (sim != null) return sim
            val net = tm?.networkCountryIso?.uppercase(Locale.US)?.takeIf { it.length == 2 }
            if (net != null) return net
        }
        return Locale.getDefault().country.uppercase(Locale.US).takeIf { it.length == 2 } ?: "US"
    }

    private val t9Map = mapOf(
        'A' to '2', 'B' to '2', 'C' to '2',
        'D' to '3', 'E' to '3', 'F' to '3',
        'G' to '4', 'H' to '4', 'I' to '4',
        'J' to '5', 'K' to '5', 'L' to '5',
        'M' to '6', 'N' to '6', 'O' to '6',
        'P' to '7', 'Q' to '7', 'R' to '7', 'S' to '7',
        'T' to '8', 'U' to '8', 'V' to '8',
        'W' to '9', 'X' to '9', 'Y' to '9', 'Z' to '9',
    )

    private val emergencySet = setOf("911", "112", "999", "000", "110", "119", "100", "101", "102", "108")

    fun digitsOnly(input: String): String =
        input.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }

    fun normalizeComparableDigits(input: String): String {
        val util = phoneUtilInstance
        if (util != null && input.isNotBlank()) {
            val parsed = runCatching { util.parse(input, "US") }.getOrNull()
            if (parsed != null && util.isPossibleNumber(parsed)) {
                return util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.E164)
                    .filter { it.isDigit() }
                    .takeLast(10)
            }
        }
        return input.filter { it.isDigit() }.takeLast(10)
    }

    fun toE164(input: String, region: String = "US"): String {
        val util = phoneUtilInstance
        if (util != null) {
            val parsed = runCatching { util.parse(input, region) }.getOrNull()
            if (parsed != null) {
                return util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.E164)
            }
        }
        val clean = digitsOnly(input)
        return if (clean.startsWith("+")) clean else "+1${clean.filter { it.isDigit() }}"
    }

    fun inspectNumber(raw: String, region: String = "US", context: Context? = null): NumberMetadata {
        val clean = digitsOnly(raw)
        val emergency = isEmergencyNumber(clean, context)
        val ussd = isUssdOrMmiCode(clean)
        val util = phoneUtilInstance

        if (util == null || clean.isEmpty() || ussd) {
            return NumberMetadata(
                e164 = clean,
                formatted = formatDisplayNumber(clean, region),
                regionCode = region,
                numberTypeLabel = if (ussd) "Service Code" else if (emergency) "Emergency" else "Number",
                isValid = emergency || ussd,
                isEmergency = emergency,
                isUssdOrMmi = ussd,
            )
        }

        val parsed = runCatching { util.parse(clean, region) }.getOrNull()
        return if (parsed != null) {
            val valid = util.isValidNumber(parsed)
            val typeLabel = when (util.getNumberType(parsed)) {
                PhoneNumberUtil.PhoneNumberType.MOBILE -> "Mobile"
                PhoneNumberUtil.PhoneNumberType.FIXED_LINE -> "Landline"
                PhoneNumberUtil.PhoneNumberType.FIXED_LINE_OR_MOBILE -> "Mobile / Landline"
                PhoneNumberUtil.PhoneNumberType.TOLL_FREE -> "Toll-Free"
                PhoneNumberUtil.PhoneNumberType.VOIP -> "VoIP"
                PhoneNumberUtil.PhoneNumberType.PREMIUM_RATE -> "Premium Rate"
                else -> "Number"
            }
            val detectedRegion = util.getRegionCodeForNumber(parsed) ?: region
            val formatted = util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL)
                .takeIf { clean.startsWith("+") }
                ?: util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.NATIONAL)
            NumberMetadata(
                e164 = util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.E164),
                formatted = formatted,
                regionCode = detectedRegion,
                numberTypeLabel = if (emergency) "Emergency" else typeLabel,
                isValid = valid || emergency,
                isEmergency = emergency,
                isUssdOrMmi = false,
            )
        } else {
            NumberMetadata(
                e164 = clean,
                formatted = formatDisplayNumber(clean, region),
                regionCode = region,
                numberTypeLabel = if (emergency) "Emergency" else "Number",
                isValid = emergency,
                isEmergency = emergency,
                isUssdOrMmi = false,
            )
        }
    }

    fun isEmergencyNumber(raw: String, context: Context? = null): Boolean {
        val clean = raw.filter { it.isDigit() }
        if (clean in emergencySet) return true
        if (context != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val tm = runCatching {
                context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            }.getOrNull()
            val hasPhoneState = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_STATE
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPhoneState && tm != null) {
                val tmResult = runCatching { tm.isEmergencyNumber(clean) }.getOrDefault(false)
                if (tmResult) return true
            }
        }
        @Suppress("DEPRECATION")
        return runCatching { PhoneNumberUtils.isEmergencyNumber(clean) }.getOrDefault(false)
    }

    fun isUssdOrMmiCode(raw: String): Boolean {
        val clean = raw.trim()
        return (clean.startsWith("*") || clean.startsWith("#")) && clean.endsWith("#") && clean.length >= 3
    }

    fun sendUssdOrFallback(
        context: Context,
        code: String,
        onResult: (String) -> Unit,
    ) {
        if (code == "*#06#") {
            val label = "Device Hardware Identifiers\n\nFor privacy on Android 10+, IMEI/MEID queries require carrier or system privileged permissions. Use Settings > About Phone for hardware IDs."
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                onResult(label)
                return
            }
        }

        val hasCallPhone = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasCallPhone) {
            val tm = runCatching {
                context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            }.getOrNull()
            if (tm != null) {
                val callback = object : TelephonyManager.UssdResponseCallback() {
                    override fun onReceiveUssdResponse(
                        telephonyManager: TelephonyManager?,
                        request: String?,
                        response: CharSequence?,
                    ) {
                        onResult(response?.toString().orEmpty().ifBlank { "USSD request completed ($code)." })
                    }

                    override fun onReceiveUssdResponseFailed(
                        telephonyManager: TelephonyManager?,
                        request: String?,
                        failureCode: Int,
                    ) {
                        onResult("Carrier did not return a USSD response for $code (code $failureCode).")
                    }
                }
                val sent = runCatching {
                    tm.sendUssdRequest(code, callback, Handler(Looper.getMainLooper()))
                    true
                }.getOrDefault(false)
                if (sent) return
            }
        }

        onResult("USSD / MMI code $code detected. Grant Phone permission or dial via your carrier SIM to execute $code on the network.")
    }

    fun formatDisplayNumber(raw: String, region: String = "US"): String {
        if (raw.isEmpty()) return ""
        if (raw.contains('*') || raw.contains('#')) return raw

        val util = phoneUtilInstance
        if (util != null) {
            val formatted = runCatching {
                val formatter = util.getAsYouTypeFormatter(region)
                var out = ""
                for (ch in raw) {
                    if (ch.isDigit() || ch == '+') {
                        out = formatter.inputDigit(ch)
                    }
                }
                out
            }.getOrNull()
            if (!formatted.isNullOrBlank()) return formatted
        }

        if (raw.startsWith("+1") && raw.length > 2) {
            val rest = raw.drop(2).filter { it.isDigit() }
            return "+1 " + formatUsDigits(rest)
        }
        if (raw.startsWith("+")) return raw
        val digits = raw.filter { it.isDigit() }
        return if (digits.length <= 10 && digits.length == raw.length) {
            formatUsDigits(digits)
        } else {
            raw
        }
    }

    private fun formatUsDigits(digits: String): String {
        return when {
            digits.length <= 3 -> digits
            digits.length <= 6 -> "(${digits.take(3)}) ${digits.drop(3)}"
            digits.length <= 10 -> "(${digits.take(3)}) ${digits.substring(3, 6)}-${digits.drop(6)}"
            else -> digits
        }
    }

    fun toT9Digits(name: String): String {
        val sb = StringBuilder()
        for (ch in name.uppercase(Locale.US)) {
            when {
                ch.isDigit() -> sb.append(ch)
                t9Map.containsKey(ch) -> sb.append(t9Map[ch])
            }
        }
        return sb.toString()
    }

    fun findBestMatches(query: String, contacts: List<ContactEntity>): List<ContactEntity> {
        val cleanQuery = query.filter { it.isDigit() }
        if (cleanQuery.isEmpty()) return emptyList()
        return contacts.filter { !it.isDeleted && !it.isBlocked }.filter { contact ->
            val phoneDigits = contact.phoneNumber.filter { it.isDigit() }
            val secDigits = contact.secondaryPhone.filter { it.isDigit() }
            val nameT9 = toT9Digits("${contact.fullName} ${contact.nickname} ${contact.company}")
            phoneDigits.contains(cleanQuery) || secDigits.contains(cleanQuery) || nameT9.contains(cleanQuery)
        }.take(6)
    }

    fun smartSearchContacts(query: String, contacts: List<ContactEntity>): List<ContactEntity> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return contacts
        val lower = trimmed.lowercase(Locale.getDefault())
        val digits = trimmed.filter { it.isDigit() }

        return contacts.filter { contact ->
            val nameLower = contact.fullName.lowercase(Locale.getDefault())
            val nickLower = contact.nickname.lowercase(Locale.getDefault())
            val compLower = contact.company.lowercase(Locale.getDefault())
            val notesLower = contact.notes.lowercase(Locale.getDefault())
            val phoneClean = contact.phoneNumber.filter { it.isDigit() }
            val secClean = contact.secondaryPhone.filter { it.isDigit() }

            val directHit = nameLower.contains(lower) ||
                nickLower.contains(lower) ||
                compLower.contains(lower) ||
                notesLower.contains(lower) ||
                contact.phoneNumber.lowercase(Locale.getDefault()).contains(lower) ||
                (digits.isNotEmpty() && (phoneClean.contains(digits) || secClean.contains(digits) ||
                    toT9Digits(contact.fullName).contains(digits)))

            if (directHit) return@filter true

            // Typo-tolerant fuzzy match on words >= 3 chars
            if (lower.length >= 3) {
                val tokens = (nameLower + " " + nickLower + " " + compLower)
                    .split(" ")
                    .filter { it.length >= 3 }
                tokens.any { token ->
                    val prefix = token.take(lower.length)
                    levenshtein(lower, prefix) <= 1
                }
            } else {
                false
            }
        }
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                prev = temp
            }
        }
        return dp[b.length]
    }

    fun formatDayBucket(timestamp: Long): String {
        val calNow = Calendar.getInstance()
        val calItem = Calendar.getInstance().apply { timeInMillis = timestamp }
        val sameYear = calNow.get(Calendar.YEAR) == calItem.get(Calendar.YEAR)
        val dayDiff = calNow.get(Calendar.DAY_OF_YEAR) - calItem.get(Calendar.DAY_OF_YEAR)
        return when {
            sameYear && dayDiff == 0 -> "Today"
            sameYear && dayDiff == 1 -> "Yesterday"
            else -> SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(timestamp))
        }
    }

    fun collapseConsecutiveCalls(records: List<CallRecordEntity>): List<CollapsedCallGroup> {
        if (records.isEmpty()) return emptyList()
        val result = mutableListOf<CollapsedCallGroup>()
        var currentPrimary = records.first()
        var currentDay = formatDayBucket(currentPrimary.timestamp)
        var currentIds = mutableListOf(currentPrimary.id)

        for (i in 1 until records.size) {
            val next = records[i]
            val nextDay = formatDayBucket(next.timestamp)
            val sameNumber = normalizeComparableDigits(next.phoneNumber) ==
                normalizeComparableDigits(currentPrimary.phoneNumber)
            val sameDirection = next.direction == currentPrimary.direction
            val sameDay = nextDay == currentDay

            if (sameNumber && sameDirection && sameDay) {
                currentIds.add(next.id)
            } else {
                result.add(
                    CollapsedCallGroup(
                        primary = currentPrimary,
                        count = currentIds.size,
                        groupedIds = currentIds.toList(),
                        dayBucket = currentDay,
                    )
                )
                currentPrimary = next
                currentDay = nextDay
                currentIds = mutableListOf(next.id)
            }
        }
        result.add(
            CollapsedCallGroup(
                primary = currentPrimary,
                count = currentIds.size,
                groupedIds = currentIds.toList(),
                dayBucket = currentDay,
            )
        )
        return result
    }

    fun formatRelativeTimestamp(timestamp: Long): String {
        val now = System.currentTimeMillis()
        val diff = (now - timestamp).coerceAtLeast(0L)
        val calNow = Calendar.getInstance()
        val calItem = Calendar.getInstance().apply { timeInMillis = timestamp }

        return when {
            diff < 60_000L -> "Just now"
            diff < 3_600_000L -> "${diff / 60_000L}m ago"
            calNow.get(Calendar.YEAR) == calItem.get(Calendar.YEAR) &&
                calNow.get(Calendar.DAY_OF_YEAR) == calItem.get(Calendar.DAY_OF_YEAR) ->
                SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))
            calNow.get(Calendar.YEAR) == calItem.get(Calendar.YEAR) &&
                calNow.get(Calendar.DAY_OF_YEAR) - calItem.get(Calendar.DAY_OF_YEAR) == 1 ->
                "Yesterday"
            diff < 7 * 86_400_000L ->
                SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(timestamp))
            else ->
                SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestamp))
        }
    }

    fun formatFullTimestamp(timestamp: Long): String =
        SimpleDateFormat("EEE, MMM d, yyyy • h:mm a", Locale.getDefault()).format(Date(timestamp))

    fun formatDuration(seconds: Int): String {
        val mins = seconds / 60
        val secs = seconds % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun formatVerboseDuration(seconds: Int): String {
        if (seconds <= 0) return "0s"
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return when {
            hrs > 0 -> "${hrs}h ${mins}m"
            mins > 0 -> "${mins}m ${secs}s"
            else -> "${secs}s"
        }
    }
}
