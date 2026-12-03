package com.example.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.BlockedNumberContract
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.data.local.ICallDao
import com.example.data.model.BlockedRuleEntity
import com.example.data.model.CallDirection
import com.example.data.model.CallRecordEntity
import com.example.data.model.ContactEntity
import com.example.data.model.FavoriteChannel
import com.example.data.model.NumberTagEntity
import com.example.data.model.SpamCategory
import com.example.data.model.SpamLogEntity
import com.example.util.CryptoHelper
import com.example.util.LocalCrashLogger
import com.example.util.PhoneNumberHelper
import com.example.widget.FavoritesWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.util.Calendar

data class DuplicateContactPair(
    val primary: ContactEntity,
    val duplicate: ContactEntity,
    val normalizedDigits: String,
)

data class FrequentCallerSummary(
    val normalizedNumber: String,
    val displayName: String,
    val phoneNumber: String,
    val callCount: Int,
    val lastCalledAt: Long,
    val contact: ContactEntity?,
)

data class BirthdayCelebration(
    val contactId: Long,
    val displayName: String,
    val phoneNumber: String,
    val eventLabel: String,
    val dateString: String,
)

data class UnifiedSearchResults(
    val contacts: List<ContactEntity>,
    val callRecords: List<CallRecordEntity>,
    val numberTags: List<NumberTagEntity>,
    val notesMatches: List<ContactEntity>,
)

class PhoneRepository(
    private val dao: ICallDao,
    private val appContext: Context,
) {
    val contacts: Flow<List<ContactEntity>> = dao.observeContacts()
    val deletedContacts: Flow<List<ContactEntity>> = dao.observeDeletedContacts()
    val myCard: Flow<ContactEntity?> = dao.observeMyCard()
    val favorites: Flow<List<ContactEntity>> = dao.observeFavorites()
    val callRecords: Flow<List<CallRecordEntity>> = dao.observeCallRecords()
    val blockedRules: Flow<List<BlockedRuleEntity>> = dao.observeBlockedRules()
    val spamLogs: Flow<List<SpamLogEntity>> = dao.observeSpamLogs()
    val numberTags: Flow<List<NumberTagEntity>> = dao.observeNumberTags()

    fun observeCallRecordsForContact(contactId: Long, phoneNumber: String): Flow<List<CallRecordEntity>> =
        dao.observeCallRecordsForContact(contactId, phoneNumber)

    fun observeSystemContactsChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        val registered = runCatching {
            appContext.contentResolver.registerContentObserver(
                ContactsContract.Contacts.CONTENT_URI,
                true,
                observer,
            )
            true
        }.getOrDefault(false)

        awaitClose {
            if (registered) {
                runCatching { appContext.contentResolver.unregisterContentObserver(observer) }
            }
        }
    }

    suspend fun getContactById(id: Long): ContactEntity? = withContext(Dispatchers.IO) {
        dao.getContactById(id)
    }

    suspend fun getContactBySpeedDial(digit: Int): ContactEntity? = withContext(Dispatchers.IO) {
        dao.getContactBySpeedDial(digit)
    }

    suspend fun saveContact(contact: ContactEntity, encryptNotes: Boolean = false): Long = withContext(Dispatchers.IO) {
        val processed = contact.copy(
            notes = CryptoHelper.encryptIfRequested(contact.notes, encryptNotes)
        )
        val savedId = if (processed.id == 0L) {
            dao.insertContact(processed)
        } else {
            dao.updateContact(processed)
            processed.id
        }
        if (processed.speedDialDigit != null) {
            dao.clearSpeedDialDigit(processed.speedDialDigit)
            dao.setSpeedDialDigit(savedId, processed.speedDialDigit)
        }
        FavoritesWidgetProvider.refreshWidgets(appContext)
        savedId
    }

    suspend fun assignSpeedDial(contactId: Long, digit: Int?) = withContext(Dispatchers.IO) {
        if (digit != null) {
            dao.clearSpeedDialDigit(digit)
        }
        dao.setSpeedDialDigit(contactId, digit)
    }

    suspend fun toggleFavorite(contact: ContactEntity, channel: FavoriteChannel = FavoriteChannel.CALL) =
        withContext(Dispatchers.IO) {
            dao.setFavorite(
                contactId = contact.id,
                isFavorite = !contact.isFavorite,
                channel = channel.name,
            )
            FavoritesWidgetProvider.refreshWidgets(appContext)
        }

    suspend fun setFavorite(contactId: Long, isFavorite: Boolean, channel: FavoriteChannel = FavoriteChannel.CALL) =
        withContext(Dispatchers.IO) {
            dao.setFavorite(contactId, isFavorite, channel.name)
            FavoritesWidgetProvider.refreshWidgets(appContext)
        }

    suspend fun updateFavoritesOrder(ordered: List<ContactEntity>) = withContext(Dispatchers.IO) {
        val updated = ordered.mapIndexed { idx, c -> c.copy(favoriteOrder = idx) }
        dao.updateContacts(updated)
        FavoritesWidgetProvider.refreshWidgets(appContext)
    }

    suspend fun setContactBlocked(contactId: Long, blocked: Boolean, spam: Boolean = blocked, number: String? = null) =
        withContext(Dispatchers.IO) {
            dao.setBlockedStatus(contactId, blocked, spam)
            if (blocked && !number.isNullOrBlank()) {
                val existing = dao.getBlockedRulesSnapshot().any {
                    PhoneNumberHelper.normalizeComparableDigits(it.pattern) ==
                        PhoneNumberHelper.normalizeComparableDigits(number)
                }
                if (!existing) {
                    dao.insertBlockedRule(
                        BlockedRuleEntity(
                            pattern = number,
                            label = "Blocked contact",
                            reason = "Blocked by user",
                            isPattern = false,
                        )
                    )
                }
            } else if (!blocked && !number.isNullOrBlank()) {
                dao.deleteBlockedRuleByPattern(number)
            }
        }

    suspend fun softDeleteContact(id: Long) = withContext(Dispatchers.IO) {
        dao.softDeleteContactById(id, System.currentTimeMillis())
        FavoritesWidgetProvider.refreshWidgets(appContext)
    }

    suspend fun restoreContact(id: Long) = withContext(Dispatchers.IO) {
        dao.restoreContactById(id)
    }

    suspend fun hardDeleteContact(id: Long) = withContext(Dispatchers.IO) {
        dao.hardDeleteContactById(id)
    }

    suspend fun purgeExpiredDeletedContacts(days: Long = 30L) = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - days * 86_400_000L
        dao.purgeExpiredDeletedContacts(cutoff)
    }

    suspend fun saveNumberTag(rawNumber: String, tagLabel: String, note: String = "") = withContext(Dispatchers.IO) {
        val norm = PhoneNumberHelper.normalizeComparableDigits(rawNumber)
        if (norm.isBlank()) return@withContext
        val cleanTag = tagLabel.trim()
        val cleanNote = note.trim()
        if (cleanTag.isBlank() && cleanNote.isBlank()) {
            dao.deleteNumberTag(norm)
        } else {
            dao.upsertNumberTag(
                NumberTagEntity(
                    normalizedNumber = norm,
                    rawNumber = rawNumber.trim(),
                    tagLabel = cleanTag.ifBlank { "Tagged" },
                    note = cleanNote,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun deleteNumberTag(rawNumber: String) = withContext(Dispatchers.IO) {
        val norm = PhoneNumberHelper.normalizeComparableDigits(rawNumber)
        if (norm.isNotBlank()) dao.deleteNumberTag(norm)
    }

    suspend fun getNumberTag(rawNumber: String): NumberTagEntity? = withContext(Dispatchers.IO) {
        val norm = PhoneNumberHelper.normalizeComparableDigits(rawNumber)
        if (norm.isBlank()) null else dao.getNumberTag(norm)
    }

    suspend fun logCall(
        contactId: Long?,
        displayName: String,
        phoneNumber: String,
        direction: CallDirection = CallDirection.OUTGOING,
        durationSeconds: Int = 0,
        locationLabel: String = "Mobile",
        simSlot: Int = 0,
        spamScore: Int = 0,
        spamReason: String = "",
        aiSummary: String = "",
    ): Long = withContext(Dispatchers.IO) {
        val snapshot = if (contactId == null) {
            val norm = PhoneNumberHelper.normalizeComparableDigits(phoneNumber)
            dao.getAllContactsSnapshot().firstOrNull {
                norm.isNotEmpty() && PhoneNumberHelper.normalizeComparableDigits(it.phoneNumber) == norm
            }
        } else null

        dao.insertCallRecord(
            CallRecordEntity(
                contactId = contactId ?: snapshot?.id,
                displayName = snapshot?.fullName ?: displayName.ifBlank { phoneNumber },
                phoneNumber = phoneNumber,
                direction = direction.name,
                durationSeconds = durationSeconds,
                timestamp = System.currentTimeMillis(),
                locationLabel = snapshot?.label ?: locationLabel,
                simSlot = simSlot,
                spamScore = spamScore,
                spamReason = spamReason,
                aiSummary = aiSummary,
            )
        )
    }

    suspend fun updateCallNote(recordId: Long, note: String, encrypt: Boolean = false) = withContext(Dispatchers.IO) {
        dao.updateCallNote(recordId, CryptoHelper.encryptIfRequested(note, encrypt))
    }

    suspend fun updateCallAiSummary(recordId: Long, summary: String) = withContext(Dispatchers.IO) {
        dao.updateCallAiSummary(recordId, summary)
    }

    suspend fun deleteCallRecord(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteCallRecordById(id)
    }

    suspend fun deleteCallRecordsByIds(ids: List<Long>) = withContext(Dispatchers.IO) {
        if (ids.isNotEmpty()) dao.deleteCallRecordsByIds(ids)
    }

    suspend fun clearAllCallRecords() = withContext(Dispatchers.IO) {
        dao.clearAllCallRecords()
    }

    suspend fun addBlockedRule(pattern: String, label: String, reason: String) = withContext(Dispatchers.IO) {
        val clean = pattern.trim()
        if (clean.isEmpty()) return@withContext
        dao.insertBlockedRule(
            BlockedRuleEntity(
                pattern = clean,
                label = label.trim().ifBlank { clean },
                reason = reason.trim().ifBlank { "Custom rule" },
                isPattern = clean.contains("*"),
            )
        )
    }

    suspend fun deleteBlockedRule(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteBlockedRuleById(id)
    }

    suspend fun importSystemBlockedNumbers(): Result<Int> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return@withContext Result.failure(UnsupportedOperationException("System block list requires Android 7.0 or higher."))
        }
        val canBlock = runCatching { BlockedNumberContract.canCurrentUserBlockNumbers(appContext) }.getOrDefault(false)
        if (!canBlock) {
            return@withContext Result.failure(
                SecurityException("Set iCall 27 as your Default Phone App to read Android's system blocked numbers.")
            )
        }
        try {
            val existingPatterns = dao.getBlockedRulesSnapshot()
                .map { PhoneNumberHelper.normalizeComparableDigits(it.pattern) }
                .filter { it.isNotEmpty() }
                .toHashSet()
            var imported = 0
            appContext.contentResolver.query(
                BlockedNumberContract.BlockedNumbers.CONTENT_URI,
                arrayOf(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER),
                null,
                null,
                null,
            )?.use { cursor ->
                val numIdx = cursor.getColumnIndex(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER)
                while (cursor.moveToNext()) {
                    val number = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                    val norm = PhoneNumberHelper.normalizeComparableDigits(number)
                    if (number.isNotBlank() && norm.isNotEmpty() && existingPatterns.add(norm)) {
                        dao.insertBlockedRule(
                            BlockedRuleEntity(
                                pattern = number,
                                label = "System Block List",
                                reason = "Imported from Android Blocked Numbers",
                                isPattern = false,
                            )
                        )
                        imported++
                    }
                }
            }
            Result.success(imported)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            Result.failure(SecurityException("Default Phone App permission is needed to access Android's system blocked list.", e))
        } catch (e: Exception) {
            LocalCrashLogger.logError(appContext, "PhoneRepository", "System block import failed", e)
            Result.failure(e)
        }
    }

    suspend fun getTodaysBirthdaysAndAnniversaries(now: Calendar = Calendar.getInstance()): List<BirthdayCelebration> =
        withContext(Dispatchers.IO) {
            val todayMonth = now.get(Calendar.MONTH) + 1
            val todayDay = now.get(Calendar.DAY_OF_MONTH)
            val allContacts = dao.getAllContactsSnapshot()
            val results = mutableListOf<BirthdayCelebration>()
            val seenIds = hashSetOf<Long>()

            allContacts.forEach { c ->
                if (matchesMonthDay(c.birthday, todayMonth, todayDay)) {
                    seenIds.add(c.id)
                    results.add(
                        BirthdayCelebration(
                            contactId = c.id,
                            displayName = c.fullName,
                            phoneNumber = c.phoneNumber,
                            eventLabel = "Birthday",
                            dateString = c.birthday,
                        )
                    )
                }
            }

            val hasContactsPerm = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.READ_CONTACTS,
            ) == PackageManager.PERMISSION_GRANTED

            if (hasContactsPerm) {
                runCatching {
                    val uri = ContactsContract.Data.CONTENT_URI
                    val projection = arrayOf(
                        ContactsContract.CommonDataKinds.Event.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Event.START_DATE,
                        ContactsContract.CommonDataKinds.Event.TYPE,
                    )
                    val selection = "${ContactsContract.Data.MIMETYPE} = ?"
                    val selectionArgs = arrayOf(ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE)
                    appContext.contentResolver.query(uri, projection, selection, selectionArgs, null)?.use { cursor ->
                        val nameCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Event.DISPLAY_NAME)
                        val dateCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Event.START_DATE)
                        val typeCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Event.TYPE)
                        while (cursor.moveToNext()) {
                            val dateStr = if (dateCol >= 0) cursor.getString(dateCol).orEmpty() else ""
                            if (!matchesMonthDay(dateStr, todayMonth, todayDay)) continue
                            val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                            if (name.isBlank()) continue
                            val type = if (typeCol >= 0) cursor.getInt(typeCol) else ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY
                            val eventLabel = when (type) {
                                ContactsContract.CommonDataKinds.Event.TYPE_ANNIVERSARY -> "Anniversary"
                                ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY -> "Birthday"
                                else -> "Special Day"
                            }
                            val matchedContact = allContacts.firstOrNull {
                                it.fullName.equals(name, ignoreCase = true)
                            }
                            val cid = matchedContact?.id ?: -(name.hashCode().toLong() and 0x7FFFFFL)
                            if (seenIds.add(cid)) {
                                results.add(
                                    BirthdayCelebration(
                                        contactId = cid,
                                        displayName = name,
                                        phoneNumber = matchedContact?.phoneNumber.orEmpty(),
                                        eventLabel = eventLabel,
                                        dateString = dateStr,
                                    )
                                )
                            }
                        }
                    }
                }
            }
            results
        }

    suspend fun reportSpam(
        phoneNumber: String,
        callerLabel: String,
        category: SpamCategory,
        blockToo: Boolean = true,
    ) = withContext(Dispatchers.IO) {
        dao.insertSpamLog(
            SpamLogEntity(
                phoneNumber = phoneNumber,
                callerLabel = callerLabel.ifBlank { category.label },
                category = category.name,
                score = 90,
                source = "User Report",
            )
        )
        if (blockToo) {
            addBlockedRule(phoneNumber, callerLabel.ifBlank { category.label }, "Reported ${category.label}")
        }
    }

    suspend fun clearSpamLogs() = withContext(Dispatchers.IO) {
        dao.clearSpamLogs()
    }

    suspend fun findDuplicateGroups(): List<DuplicateContactPair> = withContext(Dispatchers.IO) {
        val all = dao.getAllContactsSnapshot()
        val byNorm = linkedMapOf<String, MutableList<ContactEntity>>()
        all.forEach { c ->
            val norm = PhoneNumberHelper.normalizeComparableDigits(c.phoneNumber)
            if (norm.length >= 6) {
                byNorm.getOrPut(norm) { mutableListOf() }.add(c)
            }
        }
        val pairs = mutableListOf<DuplicateContactPair>()
        byNorm.forEach { (norm, list) ->
            if (list.size > 1) {
                val primary = list.first()
                list.drop(1).forEach { dup ->
                    pairs.add(DuplicateContactPair(primary, dup, norm))
                }
            }
        }
        pairs
    }

    suspend fun mergeContacts(primary: ContactEntity, duplicate: ContactEntity) = withContext(Dispatchers.IO) {
        val merged = primary.copy(
            secondaryPhone = primary.secondaryPhone.ifBlank {
                if (duplicate.phoneNumber != primary.phoneNumber) duplicate.phoneNumber else duplicate.secondaryPhone
            },
            company = primary.company.ifBlank { duplicate.company },
            jobTitle = primary.jobTitle.ifBlank { duplicate.jobTitle },
            email = primary.email.ifBlank { duplicate.email },
            address = primary.address.ifBlank { duplicate.address },
            website = primary.website.ifBlank { duplicate.website },
            birthday = primary.birthday.ifBlank { duplicate.birthday },
            notes = listOf(
                CryptoHelper.decryptIfNeeded(primary.notes),
                CryptoHelper.decryptIfNeeded(duplicate.notes)
            ).filter { it.isNotBlank() }.distinct().joinToString("\n"),
            isFavorite = primary.isFavorite || duplicate.isFavorite,
        )
        dao.updateContact(merged)
        dao.hardDeleteContactById(duplicate.id)
        FavoritesWidgetProvider.refreshWidgets(appContext)
    }

    suspend fun insertImportedContacts(list: List<ContactEntity>): Int = withContext(Dispatchers.IO) {
        val existingNumbers = dao.getAllContactsSnapshot()
            .map { PhoneNumberHelper.normalizeComparableDigits(it.phoneNumber) }
            .filter { it.isNotEmpty() }
            .toHashSet()

        val unique = list.filter { c ->
            val norm = PhoneNumberHelper.normalizeComparableDigits(c.phoneNumber)
            norm.isNotEmpty() && existingNumbers.add(norm)
        }
        if (unique.isNotEmpty()) {
            dao.insertContacts(unique)
        }
        unique.size
    }

    suspend fun importDeviceContacts(): Result<Int> = withContext(Dispatchers.IO) {
        val granted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            return@withContext Result.failure(SecurityException("READ_CONTACTS permission required"))
        }

        try {
            val existingContacts = dao.getAllContactsSnapshot()
            val existingNumbers = existingContacts
                .map { PhoneNumberHelper.normalizeComparableDigits(it.phoneNumber) }
                .filter { it.isNotEmpty() }
                .toHashSet()

            val imported = mutableListOf<ContactEntity>()
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.TYPE,
                ContactsContract.CommonDataKinds.Phone.STARRED,
                ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
            )

            appContext.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val typeCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)
                val starCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.STARRED)
                val photoCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)

                while (cursor.moveToNext()) {
                    val rawName = cursor.getString(nameCol)?.trim().orEmpty()
                    val rawNumber = cursor.getString(numCol)?.trim().orEmpty()
                    val norm = PhoneNumberHelper.normalizeComparableDigits(rawNumber)
                    if (rawNumber.isEmpty() || norm.isEmpty() || existingNumbers.contains(norm)) continue

                    existingNumbers.add(norm)
                    val parts = rawName.split(" ", limit = 2)
                    val first = parts.getOrNull(0).orEmpty()
                    val last = parts.getOrNull(1).orEmpty()
                    val label = when (if (typeCol >= 0) cursor.getInt(typeCol) else 0) {
                        ContactsContract.CommonDataKinds.Phone.TYPE_HOME -> "Home"
                        ContactsContract.CommonDataKinds.Phone.TYPE_WORK -> "Work"
                        else -> "Mobile"
                    }
                    val starred = starCol >= 0 && cursor.getInt(starCol) == 1
                    val photo = if (photoCol >= 0) cursor.getString(photoCol) else null

                    imported.add(
                        ContactEntity(
                            firstName = first.ifEmpty { rawNumber },
                            lastName = last,
                            phoneNumber = rawNumber,
                            label = label,
                            photoUri = photo,
                            isFavorite = starred,
                            avatarGradientIndex = imported.size % 6,
                        )
                    )
                }
            }

            if (imported.isNotEmpty()) {
                dao.insertContacts(imported)
                FavoritesWidgetProvider.refreshWidgets(appContext)
            }
            Result.success(imported.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LocalCrashLogger.logError(appContext, "PhoneRepository", "Contact import failed", e)
            Result.failure(e)
        }
    }

    suspend fun syncSystemCallLog(): Result<Int> = withContext(Dispatchers.IO) {
        val granted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            return@withContext Result.failure(SecurityException("READ_CALL_LOG permission required"))
        }

        try {
            val existingKeys = dao.getCallRecordsSnapshot()
                .map { "${PhoneNumberHelper.normalizeComparableDigits(it.phoneNumber)}_${it.timestamp / 1000L}" }
                .toHashSet()
            val contactsList = dao.getAllContactsSnapshot()
            val inserted = mutableListOf<CallRecordEntity>()

            val projection = arrayOf(
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
                CallLog.Calls.GEOCODED_LOCATION,
            )

            appContext.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val numCol = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val nameCol = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val typeCol = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateCol = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durCol = cursor.getColumnIndex(CallLog.Calls.DURATION)
                val locCol = cursor.getColumnIndex(CallLog.Calls.GEOCODED_LOCATION)

                var count = 0
                while (cursor.moveToNext() && count < 100) {
                    count++
                    val num = cursor.getString(numCol)?.trim().orEmpty()
                    if (num.isEmpty()) continue
                    val ts = cursor.getLong(dateCol)
                    val key = "${PhoneNumberHelper.normalizeComparableDigits(num)}_${ts / 1000L}"
                    if (existingKeys.contains(key)) continue
                    existingKeys.add(key)

                    val dir = when (cursor.getInt(typeCol)) {
                        CallLog.Calls.INCOMING_TYPE -> CallDirection.INCOMING
                        CallLog.Calls.OUTGOING_TYPE -> CallDirection.OUTGOING
                        CallLog.Calls.MISSED_TYPE -> CallDirection.MISSED
                        CallLog.Calls.BLOCKED_TYPE, CallLog.Calls.REJECTED_TYPE -> CallDirection.BLOCKED
                        else -> CallDirection.INCOMING
                    }
                    val cachedName = cursor.getString(nameCol)?.trim().orEmpty()
                    val matched = contactsList.firstOrNull {
                        PhoneNumberHelper.normalizeComparableDigits(it.phoneNumber) ==
                            PhoneNumberHelper.normalizeComparableDigits(num)
                    }
                    val loc = if (locCol >= 0) cursor.getString(locCol).orEmpty() else ""

                    inserted.add(
                        CallRecordEntity(
                            contactId = matched?.id,
                            displayName = matched?.fullName ?: cachedName.ifBlank { num },
                            phoneNumber = num,
                            direction = dir.name,
                            durationSeconds = cursor.getInt(durCol).coerceAtLeast(0),
                            timestamp = ts,
                            locationLabel = loc.ifBlank { matched?.label ?: "Mobile" },
                        )
                    )
                }
            }

            if (inserted.isNotEmpty()) {
                dao.insertCallRecords(inserted)
            }
            Result.success(inserted.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LocalCrashLogger.logError(appContext, "PhoneRepository", "CallLog sync failed", e)
            Result.failure(e)
        }
    }

    suspend fun clearAllLocalData() = withContext(Dispatchers.IO) {
        dao.deleteAllNonSelfContacts()
        dao.clearAllCallRecords()
        dao.clearBlockedRules()
        dao.clearSpamLogs()
        dao.clearCallerLookupCache()
        dao.clearNumberTags()
        LocalCrashLogger.clearLogs(appContext)
        FavoritesWidgetProvider.refreshWidgets(appContext)
    }

    suspend fun getContactsSnapshot(): List<ContactEntity> = withContext(Dispatchers.IO) {
        dao.getAllContactsSnapshot()
    }

    suspend fun getCallRecordsSnapshot(): List<CallRecordEntity> = withContext(Dispatchers.IO) {
        dao.getCallRecordsSnapshot()
    }

    suspend fun getBlockedRulesSnapshot(): List<BlockedRuleEntity> = withContext(Dispatchers.IO) {
        dao.getBlockedRulesSnapshot()
    }

    suspend fun getNumberTagsSnapshot(): List<NumberTagEntity> = withContext(Dispatchers.IO) {
        dao.getNumberTagsSnapshot()
    }

    companion object {
        fun computeFrequentlyCalled(
            contacts: List<ContactEntity>,
            records: List<CallRecordEntity>,
            days: Long = 90L,
            limit: Int = 6,
            nowMs: Long = System.currentTimeMillis(),
        ): List<FrequentCallerSummary> {
            val cutoff = nowMs - days * 86_400_000L
            val recent = records.filter { rec ->
                rec.timestamp >= cutoff &&
                    rec.phoneNumber.isNotBlank() &&
                    rec.direction != CallDirection.BLOCKED.name &&
                    rec.direction != CallDirection.SCREENED.name
            }
            if (recent.isEmpty()) return emptyList()

            val contactsByNorm = contacts.associateBy {
                PhoneNumberHelper.normalizeComparableDigits(it.phoneNumber)
            }

            val grouped = recent.groupBy {
                PhoneNumberHelper.normalizeComparableDigits(it.phoneNumber).ifBlank { it.phoneNumber }
            }

            return grouped.entries.mapNotNull { (norm, list) ->
                if (norm.isBlank()) return@mapNotNull null
                val latest = list.maxByOrNull { it.timestamp } ?: return@mapNotNull null
                val matched = contactsByNorm[norm] ?: contacts.firstOrNull { it.id == latest.contactId }
                FrequentCallerSummary(
                    normalizedNumber = norm,
                    displayName = matched?.fullName ?: latest.displayName.ifBlank { latest.phoneNumber },
                    phoneNumber = matched?.phoneNumber ?: latest.phoneNumber,
                    callCount = list.size,
                    lastCalledAt = latest.timestamp,
                    contact = matched,
                )
            }
                .sortedWith(
                    compareByDescending<FrequentCallerSummary> { it.callCount }
                        .thenByDescending { it.lastCalledAt }
                )
                .take(limit)
        }

        fun searchAllUnified(
            query: String,
            contacts: List<ContactEntity>,
            records: List<CallRecordEntity>,
            tags: List<NumberTagEntity>,
        ): UnifiedSearchResults {
            val q = query.trim().lowercase()
            if (q.isEmpty()) {
                return UnifiedSearchResults(emptyList(), emptyList(), emptyList(), emptyList())
            }
            val contactMatches = PhoneNumberHelper.smartSearchContacts(q, contacts).take(15)
            val recordMatches = records.filter { rec ->
                val notePlain = CryptoHelper.decryptIfNeeded(rec.note).lowercase()
                rec.displayName.lowercase().contains(q) ||
                    rec.phoneNumber.lowercase().contains(q) ||
                    notePlain.contains(q) ||
                    rec.aiSummary.lowercase().contains(q)
            }.distinctBy { "${PhoneNumberHelper.normalizeComparableDigits(it.phoneNumber)}_${it.id}" }.take(15)

            val tagMatches = tags.filter { tag ->
                tag.tagLabel.lowercase().contains(q) ||
                    tag.note.lowercase().contains(q) ||
                    tag.rawNumber.lowercase().contains(q)
            }.take(12)

            val notesMatches = contacts.filter { c ->
                val plain = CryptoHelper.decryptIfNeeded(c.notes).lowercase()
                plain.contains(q)
            }.take(10)

            return UnifiedSearchResults(
                contacts = contactMatches,
                callRecords = recordMatches,
                numberTags = tagMatches,
                notesMatches = notesMatches,
            )
        }

        fun matchesMonthDay(rawDate: String, month: Int, day: Int): Boolean {
            val trimmed = rawDate.trim()
            if (trimmed.isEmpty()) return false
            val numbers = Regex("\\d+").findAll(trimmed).map { it.value.toIntOrNull() }.toList()
            return when {
                // yyyy-MM-dd
                numbers.size >= 3 && (numbers[0] ?: 0) > 1000 -> numbers[1] == month && numbers[2] == day
                // --MM-dd or MM-dd or MM/dd
                numbers.size == 2 -> numbers[0] == month && numbers[1] == day
                else -> false
            }
        }
    }
}
