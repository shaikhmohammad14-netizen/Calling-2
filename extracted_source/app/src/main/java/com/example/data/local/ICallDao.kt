package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.BlockedRuleEntity
import com.example.data.model.CallRecordEntity
import com.example.data.model.CallerLookupCacheEntity
import com.example.data.model.ContactEntity
import com.example.data.model.NumberTagEntity
import com.example.data.model.SpamLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ICallDao {
    @Query("SELECT * FROM contacts WHERE isMyCard = 0 AND isDeleted = 0 ORDER BY firstName COLLATE NOCASE ASC, lastName COLLATE NOCASE ASC")
    fun observeContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE isMyCard = 0 AND isDeleted = 1 ORDER BY deletedAt DESC")
    fun observeDeletedContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE isMyCard = 1 AND isDeleted = 0 LIMIT 1")
    fun observeMyCard(): Flow<ContactEntity?>

    @Query("SELECT * FROM contacts WHERE isFavorite = 1 AND isMyCard = 0 AND isDeleted = 0 ORDER BY favoriteOrder ASC, firstName COLLATE NOCASE ASC")
    fun observeFavorites(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE speedDialDigit = :digit AND isDeleted = 0 LIMIT 1")
    suspend fun getContactBySpeedDial(digit: Int): ContactEntity?

    @Query("SELECT * FROM contacts WHERE id = :id LIMIT 1")
    suspend fun getContactById(id: Long): ContactEntity?

    @Query("SELECT * FROM contacts WHERE isMyCard = 0 AND isDeleted = 0")
    suspend fun getAllContactsSnapshot(): List<ContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: ContactEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContacts(contacts: List<ContactEntity>)

    @Update
    suspend fun updateContact(contact: ContactEntity)

    @Update
    suspend fun updateContacts(contacts: List<ContactEntity>)

    @Query("UPDATE contacts SET isFavorite = :isFavorite, favoriteChannel = :channel WHERE id = :contactId")
    suspend fun setFavorite(contactId: Long, isFavorite: Boolean, channel: String)

    @Query("UPDATE contacts SET isBlocked = :isBlocked, isSpam = :isSpam WHERE id = :contactId")
    suspend fun setBlockedStatus(contactId: Long, isBlocked: Boolean, isSpam: Boolean)

    @Query("UPDATE contacts SET speedDialDigit = NULL WHERE speedDialDigit = :digit")
    suspend fun clearSpeedDialDigit(digit: Int)

    @Query("UPDATE contacts SET speedDialDigit = :digit WHERE id = :contactId")
    suspend fun setSpeedDialDigit(contactId: Long, digit: Int?)

    @Query("UPDATE contacts SET isDeleted = 1, deletedAt = :deletedAt, isFavorite = 0 WHERE id = :id")
    suspend fun softDeleteContactById(id: Long, deletedAt: Long = System.currentTimeMillis())

    @Query("UPDATE contacts SET isDeleted = 0, deletedAt = NULL WHERE id = :id")
    suspend fun restoreContactById(id: Long)

    @Query("DELETE FROM contacts WHERE id = :id")
    suspend fun hardDeleteContactById(id: Long)

    @Query("DELETE FROM contacts WHERE isDeleted = 1 AND deletedAt < :cutoffTimestamp")
    suspend fun purgeExpiredDeletedContacts(cutoffTimestamp: Long)

    // Call Records
    @Query("SELECT * FROM call_records ORDER BY timestamp DESC")
    fun observeCallRecords(): Flow<List<CallRecordEntity>>

    @Query("SELECT * FROM call_records WHERE contactId = :contactId OR phoneNumber = :phoneNumber ORDER BY timestamp DESC")
    fun observeCallRecordsForContact(contactId: Long, phoneNumber: String): Flow<List<CallRecordEntity>>

    @Query("SELECT * FROM call_records ORDER BY timestamp DESC")
    suspend fun getCallRecordsSnapshot(): List<CallRecordEntity>

    @Query("SELECT * FROM call_records WHERE timestamp >= :sinceTimestamp ORDER BY timestamp DESC")
    suspend fun getRecentCallRecordsSince(sinceTimestamp: Long): List<CallRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallRecord(record: CallRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallRecords(records: List<CallRecordEntity>)

    @Query("UPDATE call_records SET note = :note WHERE id = :id")
    suspend fun updateCallNote(id: Long, note: String)

    @Query("UPDATE call_records SET aiSummary = :summary WHERE id = :id")
    suspend fun updateCallAiSummary(id: Long, summary: String)

    @Query("DELETE FROM call_records WHERE id IN (:ids)")
    suspend fun deleteCallRecordsByIds(ids: List<Long>)

    @Query("DELETE FROM call_records WHERE id = :id")
    suspend fun deleteCallRecordById(id: Long)

    @Query("DELETE FROM call_records")
    suspend fun clearAllCallRecords()

    // Block Rules
    @Query("SELECT * FROM blocked_rules ORDER BY createdAt DESC")
    fun observeBlockedRules(): Flow<List<BlockedRuleEntity>>

    @Query("SELECT * FROM blocked_rules")
    suspend fun getBlockedRulesSnapshot(): List<BlockedRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockedRule(rule: BlockedRuleEntity): Long

    @Query("DELETE FROM blocked_rules WHERE id = :id")
    suspend fun deleteBlockedRuleById(id: Long)

    @Query("DELETE FROM blocked_rules WHERE pattern = :pattern")
    suspend fun deleteBlockedRuleByPattern(pattern: String)

    // Spam Logs
    @Query("SELECT * FROM spam_logs ORDER BY timestamp DESC")
    fun observeSpamLogs(): Flow<List<SpamLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpamLog(log: SpamLogEntity): Long

    @Query("DELETE FROM spam_logs WHERE id = :id")
    suspend fun deleteSpamLogById(id: Long)

    @Query("DELETE FROM spam_logs")
    suspend fun clearSpamLogs()

    // Reverse Lookup Cache
    @Query("SELECT * FROM caller_lookup_cache WHERE phoneNumber = :phoneNumber LIMIT 1")
    suspend fun getCachedCallerLookup(phoneNumber: String): CallerLookupCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallerLookupCache(entry: CallerLookupCacheEntity)

    // Clear all local data for Privacy screen
    @Query("DELETE FROM contacts WHERE isMyCard = 0")
    suspend fun deleteAllNonSelfContacts()

    @Query("DELETE FROM blocked_rules")
    suspend fun clearBlockedRules()

    @Query("DELETE FROM caller_lookup_cache")
    suspend fun clearCallerLookupCache()

    // Unknown Number Tags & Notes
    @Query("SELECT * FROM number_tags ORDER BY updatedAt DESC")
    fun observeNumberTags(): Flow<List<NumberTagEntity>>

    @Query("SELECT * FROM number_tags ORDER BY updatedAt DESC")
    suspend fun getNumberTagsSnapshot(): List<NumberTagEntity>

    @Query("SELECT * FROM number_tags WHERE normalizedNumber = :normalizedNumber LIMIT 1")
    suspend fun getNumberTag(normalizedNumber: String): NumberTagEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNumberTag(tag: NumberTagEntity)

    @Query("DELETE FROM number_tags WHERE normalizedNumber = :normalizedNumber")
    suspend fun deleteNumberTag(normalizedNumber: String)

    @Query("DELETE FROM number_tags")
    suspend fun clearNumberTags()
}
