package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class CallDirection {
    INCOMING,
    OUTGOING,
    MISSED,
    BLOCKED,
    SCREENED,
}

enum class FavoriteChannel(val label: String) {
    CALL("Call"),
    VIDEO("FaceTime"),
    MESSAGE("Message"),
}

enum class SpamCategory(val label: String) {
    TELEMARKETING("Telemarketing"),
    SCAM("Scam"),
    ROBOCALL("Robocall"),
    OTHER("Other"),
}

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val firstName: String,
    val lastName: String,
    val nickname: String = "",
    val phoneNumber: String,
    val label: String = "Mobile",
    val secondaryPhone: String = "",
    val secondaryLabel: String = "Work",
    val company: String = "",
    val jobTitle: String = "",
    val email: String = "",
    val secondaryEmail: String = "",
    val address: String = "",
    val website: String = "",
    val birthday: String = "",
    val relationship: String = "",
    val groupLabel: String = "Personal",
    val notes: String = "",
    val photoUri: String? = null,
    val ringtoneUri: String? = null,
    val vibrationPattern: String = "Default",
    val preferredSimSlot: Int = -1, // -1 = Default/Ask, 0 = SIM 1, 1 = SIM 2
    val avatarGradientIndex: Int = 0,
    val isFavorite: Boolean = false,
    val favoriteOrder: Int = 0,
    val favoriteChannel: String = FavoriteChannel.CALL.name,
    val speedDialDigit: Int? = null, // 2..9
    val isBlocked: Boolean = false,
    val isSpam: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val isMyCard: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val fullName: String
        get() = listOf(firstName.trim(), lastName.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .ifEmpty { nickname.trim().ifEmpty { phoneNumber } }

    fun displayName(lastFirst: Boolean): String {
        val f = firstName.trim()
        val l = lastName.trim()
        return when {
            f.isEmpty() && l.isEmpty() -> nickname.trim().ifEmpty { phoneNumber }
            lastFirst && l.isNotEmpty() && f.isNotEmpty() -> "$l, $f"
            else -> listOf(f, l).filter { it.isNotEmpty() }.joinToString(" ")
        }
    }

    val initials: String
        get() {
            val first = firstName.trim().firstOrNull()?.uppercaseChar()
            val last = lastName.trim().firstOrNull()?.uppercaseChar()
            return when {
                first != null && last != null -> "$first$last"
                first != null -> "$first"
                last != null -> "$last"
                else -> "#"
            }
        }

    val sortLetter: Char
        get() {
            val ch = fullName.trim().firstOrNull()?.uppercaseChar() ?: '#'
            return if (ch in 'A'..'Z') ch else '#'
        }
}

@Entity(tableName = "call_records")
data class CallRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val contactId: Long? = null,
    val displayName: String,
    val phoneNumber: String,
    val direction: String = CallDirection.OUTGOING.name,
    val durationSeconds: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val locationLabel: String = "Mobile",
    val simSlot: Int = 0,
    val spamScore: Int = 0,
    val spamReason: String = "",
    val note: String = "",
    val aiSummary: String = "",
)

@Entity(tableName = "blocked_rules")
data class BlockedRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val pattern: String,
    val label: String = "",
    val reason: String = "Blocked by user",
    val isPattern: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "spam_logs")
data class SpamLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val phoneNumber: String,
    val callerLabel: String = "Unknown",
    val category: String = SpamCategory.OTHER.name,
    val score: Int = 75,
    val source: String = "Heuristic",
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "caller_lookup_cache")
data class CallerLookupCacheEntity(
    @PrimaryKey val phoneNumber: String,
    val resolvedName: String,
    val carrierOrLocation: String,
    val spamScore: Int = 0,
    val category: String = "",
    val cachedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "number_tags")
data class NumberTagEntity(
    @PrimaryKey val normalizedNumber: String,
    val rawNumber: String,
    val tagLabel: String,
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
)
