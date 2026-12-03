package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.local.DialerSettings
import com.example.data.local.IconPackOption
import com.example.data.local.ThemeMode
import com.example.data.local.ThemeScheduleMode
import com.example.data.local.UiDensityOption
import com.example.data.model.BlockedRuleEntity
import com.example.data.model.CallRecordEntity
import com.example.data.model.ContactEntity
import com.example.data.model.NumberTagEntity
import com.example.ui.theme.AccentTheme
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class BackupContactNote(
    val phoneNumber: String,
    val note: String,
)

data class BackupRestorePayload(
    val favoriteNumbers: List<String>,
    val blockedRules: List<BlockedRuleEntity>,
    val quickReply1: String?,
    val quickReply2: String?,
    val quickReply3: String?,
    val dtmfTonesEnabled: Boolean?,
    val hapticsEnabled: Boolean?,
    val numberTags: List<NumberTagEntity> = emptyList(),
    val contactNotes: List<BackupContactNote> = emptyList(),
    val themeMode: ThemeMode? = null,
    val themeScheduleMode: ThemeScheduleMode? = null,
    val accentTheme: AccentTheme? = null,
    val iconPack: IconPackOption? = null,
    val uiDensity: UiDensityOption? = null,
    val announceCallerName: Boolean? = null,
    val flipToSilence: Boolean? = null,
    val hideCallerIdPrefix: String? = null,
    val redialWhenFreeEnabled: Boolean? = null,
    val birthdayNotificationsEnabled: Boolean? = null,
    val dndScheduleEnabled: Boolean? = null,
    val dndStartMinutes: Int? = null,
    val dndEndMinutes: Int? = null,
)

data class BackupPreviewSummary(
    val favoriteCount: Int,
    val blockedRuleCount: Int,
    val numberTagCount: Int,
    val contactNoteCount: Int,
    val hasThemeSettings: Boolean,
    val wasEncrypted: Boolean,
    val payload: BackupRestorePayload,
)

object ExportImportHelper {
    private const val ENCRYPTED_PREFIX = "ICALL27_ENC_V1:"
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 65_536

    fun contactToVCard(contact: ContactEntity): String {
        val sb = StringBuilder()
        sb.appendLine("BEGIN:VCARD")
        sb.appendLine("VERSION:3.0")
        sb.appendLine("N:${escapeVCard(contact.lastName)};${escapeVCard(contact.firstName)};;;")
        sb.appendLine("FN:${escapeVCard(contact.fullName)}")
        if (contact.nickname.isNotBlank()) sb.appendLine("NICKNAME:${escapeVCard(contact.nickname)}")
        if (contact.company.isNotBlank()) sb.appendLine("ORG:${escapeVCard(contact.company)}")
        if (contact.jobTitle.isNotBlank()) sb.appendLine("TITLE:${escapeVCard(contact.jobTitle)}")
        if (contact.phoneNumber.isNotBlank()) {
            sb.appendLine("TEL;TYPE=${contact.label.uppercase()}:${contact.phoneNumber}")
        }
        if (contact.secondaryPhone.isNotBlank()) {
            sb.appendLine("TEL;TYPE=${contact.secondaryLabel.uppercase()}:${contact.secondaryPhone}")
        }
        if (contact.email.isNotBlank()) sb.appendLine("EMAIL;TYPE=INTERNET:${contact.email}")
        if (contact.secondaryEmail.isNotBlank()) sb.appendLine("EMAIL;TYPE=WORK:${contact.secondaryEmail}")
        if (contact.address.isNotBlank()) sb.appendLine("ADR:;;${escapeVCard(contact.address)};;;;")
        if (contact.website.isNotBlank()) sb.appendLine("URL:${contact.website}")
        if (contact.birthday.isNotBlank()) sb.appendLine("BDAY:${contact.birthday}")
        val plainNotes = CryptoHelper.decryptIfNeeded(contact.notes)
        if (plainNotes.isNotBlank()) sb.appendLine("NOTE:${escapeVCard(plainNotes)}")
        sb.appendLine("END:VCARD")
        return sb.toString()
    }

    fun contactsToVCardBatch(contacts: List<ContactEntity>): String =
        contacts.joinToString("\n") { contactToVCard(it) }

    fun parseVCardContacts(rawVcf: String): List<ContactEntity> {
        val blocks = rawVcf.split("BEGIN:VCARD", ignoreCase = true)
            .drop(1)
        val parsed = mutableListOf<ContactEntity>()
        for ((index, block) in blocks.withIndex()) {
            var firstName = ""
            var lastName = ""
            var fullName = ""
            var phone = ""
            var secPhone = ""
            var email = ""
            var org = ""
            var title = ""
            var note = ""
            var address = ""
            var website = ""
            var bday = ""

            block.lines().forEach { rawLine ->
                val line = rawLine.trim()
                val colonIdx = line.indexOf(':')
                if (colonIdx <= 0) return@forEach
                val key = line.substring(0, colonIdx).uppercase()
                val value = line.substring(colonIdx + 1).trim()
                when {
                    key == "FN" -> fullName = unescapeVCard(value)
                    key == "N" -> {
                        val parts = value.split(";")
                        lastName = unescapeVCard(parts.getOrNull(0).orEmpty())
                        firstName = unescapeVCard(parts.getOrNull(1).orEmpty())
                    }
                    key.startsWith("TEL") -> {
                        if (phone.isEmpty()) phone = value else if (secPhone.isEmpty()) secPhone = value
                    }
                    key.startsWith("EMAIL") -> if (email.isEmpty()) email = value
                    key.startsWith("ORG") -> org = unescapeVCard(value)
                    key.startsWith("TITLE") -> title = unescapeVCard(value)
                    key.startsWith("NOTE") -> note = unescapeVCard(value)
                    key.startsWith("ADR") -> address = unescapeVCard(value.replace(";", " ").trim())
                    key.startsWith("URL") -> website = value
                    key.startsWith("BDAY") -> bday = value
                }
            }

            if (firstName.isEmpty() && fullName.isNotEmpty()) {
                val parts = fullName.split(" ", limit = 2)
                firstName = parts.getOrNull(0).orEmpty()
                lastName = parts.getOrNull(1).orEmpty()
            }
            if (phone.isNotBlank() || firstName.isNotBlank()) {
                parsed.add(
                    ContactEntity(
                        firstName = firstName.ifEmpty { phone },
                        lastName = lastName,
                        phoneNumber = phone,
                        secondaryPhone = secPhone,
                        email = email,
                        company = org,
                        jobTitle = title,
                        notes = note,
                        address = address,
                        website = website,
                        birthday = bday,
                        avatarGradientIndex = index % 6,
                    )
                )
            }
        }
        return parsed
    }

    fun callRecordsToCsv(records: List<CallRecordEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("id,displayName,phoneNumber,direction,durationSeconds,timestampIso,locationLabel,simSlot,spamScore,note")
        records.forEach { rec ->
            sb.append(rec.id).append(',')
                .append(csvCell(rec.displayName)).append(',')
                .append(csvCell(rec.phoneNumber)).append(',')
                .append(csvCell(rec.direction)).append(',')
                .append(rec.durationSeconds).append(',')
                .append(csvCell(PhoneNumberHelper.formatFullTimestamp(rec.timestamp))).append(',')
                .append(csvCell(rec.locationLabel)).append(',')
                .append(rec.simSlot + 1).append(',')
                .append(rec.spamScore).append(',')
                .append(csvCell(CryptoHelper.decryptIfNeeded(rec.note)))
                .append('\n')
        }
        return sb.toString()
    }

    fun callRecordsToJson(records: List<CallRecordEntity>): String {
        val arr = JSONArray()
        records.forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("displayName", rec.displayName)
                    put("phoneNumber", rec.phoneNumber)
                    put("direction", rec.direction)
                    put("durationSeconds", rec.durationSeconds)
                    put("timestamp", rec.timestamp)
                    put("locationLabel", rec.locationLabel)
                    put("simSlot", rec.simSlot)
                    put("spamScore", rec.spamScore)
                    put("spamReason", rec.spamReason)
                    put("note", CryptoHelper.decryptIfNeeded(rec.note))
                    put("aiSummary", rec.aiSummary)
                }
            )
        }
        return arr.toString(2)
    }

    fun exportBlockedRulesJson(rules: List<BlockedRuleEntity>): String {
        val arr = JSONArray()
        rules.forEach { rule ->
            arr.put(
                JSONObject().apply {
                    put("pattern", rule.pattern)
                    put("label", rule.label)
                    put("reason", rule.reason)
                    put("isPattern", rule.isPattern)
                }
            )
        }
        return JSONObject().apply {
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("blockedRules", arr)
        }.toString(2)
    }

    fun buildBackupJson(
        settings: DialerSettings,
        favorites: List<ContactEntity>,
        blockedRules: List<BlockedRuleEntity>,
        numberTags: List<NumberTagEntity> = emptyList(),
        contactNotes: Map<String, String> = emptyMap(),
    ): String {
        val root = JSONObject()
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())

        val settingsObj = JSONObject().apply {
            put("quickReply1", settings.quickReply1)
            put("quickReply2", settings.quickReply2)
            put("quickReply3", settings.quickReply3)
            put("dtmfTonesEnabled", settings.dtmfTonesEnabled)
            put("hapticsEnabled", settings.hapticsEnabled)
            put("themeMode", settings.themeMode.name)
            put("themeScheduleMode", settings.themeScheduleMode.name)
            put("accentTheme", settings.accentTheme.name)
            put("iconPack", settings.iconPack.name)
            put("uiDensity", settings.uiDensity.name)
            put("announceCallerName", settings.announceCallerName)
            put("flipToSilence", settings.flipToSilence)
            put("hideCallerIdPrefix", settings.hideCallerIdPrefix)
            put("redialWhenFreeEnabled", settings.redialWhenFreeEnabled)
            put("birthdayNotificationsEnabled", settings.birthdayNotificationsEnabled)
            put("dndScheduleEnabled", settings.dndScheduleEnabled)
            put("dndStartMinutes", settings.dndStartMinutes)
            put("dndEndMinutes", settings.dndEndMinutes)
        }
        root.put("settings", settingsObj)

        val favArr = JSONArray()
        favorites.forEach { favArr.put(it.phoneNumber) }
        root.put("favorites", favArr)

        val rulesArr = JSONArray()
        blockedRules.forEach { r ->
            rulesArr.put(
                JSONObject().apply {
                    put("pattern", r.pattern)
                    put("label", r.label)
                    put("reason", r.reason)
                    put("isPattern", r.isPattern)
                }
            )
        }
        root.put("blockedRules", rulesArr)

        val tagsArr = JSONArray()
        numberTags.forEach { tag ->
            tagsArr.put(
                JSONObject().apply {
                    put("normalizedNumber", tag.normalizedNumber)
                    put("rawNumber", tag.rawNumber)
                    put("tagLabel", tag.tagLabel)
                    put("note", tag.note)
                }
            )
        }
        root.put("numberTags", tagsArr)

        val notesArr = JSONArray()
        contactNotes.forEach { (phone, note) ->
            if (phone.isNotBlank() && note.isNotBlank()) {
                notesArr.put(
                    JSONObject().apply {
                        put("phoneNumber", phone)
                        put("note", CryptoHelper.decryptIfNeeded(note))
                    }
                )
            }
        }
        root.put("contactNotes", notesArr)

        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String): BackupRestorePayload? {
        return runCatching {
            val root = JSONObject(rawJson)
            val favs = mutableListOf<String>()
            val favArr = root.optJSONArray("favorites")
            if (favArr != null) {
                for (i in 0 until favArr.length()) {
                    val v = favArr.optString(i).trim()
                    if (v.isNotEmpty()) favs.add(v)
                }
            }

            val rules = mutableListOf<BlockedRuleEntity>()
            val rulesArr = root.optJSONArray("blockedRules")
            if (rulesArr != null) {
                for (i in 0 until rulesArr.length()) {
                    val obj = rulesArr.optJSONObject(i) ?: continue
                    val pattern = obj.optString("pattern").trim()
                    if (pattern.isNotEmpty()) {
                        rules.add(
                            BlockedRuleEntity(
                                pattern = pattern,
                                label = obj.optString("label"),
                                reason = obj.optString("reason", "Restored rule"),
                                isPattern = obj.optBoolean("isPattern", pattern.contains("*")),
                            )
                        )
                    }
                }
            }

            val tags = mutableListOf<NumberTagEntity>()
            val tagsArr = root.optJSONArray("numberTags")
            if (tagsArr != null) {
                for (i in 0 until tagsArr.length()) {
                    val obj = tagsArr.optJSONObject(i) ?: continue
                    val raw = obj.optString("rawNumber").trim()
                    val norm = obj.optString("normalizedNumber").trim()
                        .ifEmpty { PhoneNumberHelper.normalizeComparableDigits(raw) }
                    val tagLabel = obj.optString("tagLabel").trim()
                    if (norm.isNotEmpty() && tagLabel.isNotEmpty()) {
                        tags.add(
                            NumberTagEntity(
                                normalizedNumber = norm,
                                rawNumber = raw.ifEmpty { norm },
                                tagLabel = tagLabel,
                                note = obj.optString("note").trim(),
                            )
                        )
                    }
                }
            }

            val notes = mutableListOf<BackupContactNote>()
            val notesArr = root.optJSONArray("contactNotes")
            if (notesArr != null) {
                for (i in 0 until notesArr.length()) {
                    val obj = notesArr.optJSONObject(i) ?: continue
                    val num = obj.optString("phoneNumber").trim()
                    val note = obj.optString("note").trim()
                    if (num.isNotEmpty() && note.isNotEmpty()) {
                        notes.add(BackupContactNote(num, note))
                    }
                }
            }

            val s = root.optJSONObject("settings")
            fun <T : Enum<T>> optEnum(key: String, parser: (String) -> T): T? {
                val raw = s?.optString(key)?.takeIf { it.isNotBlank() } ?: return null
                return runCatching { parser(raw) }.getOrNull()
            }

            BackupRestorePayload(
                favoriteNumbers = favs,
                blockedRules = rules,
                quickReply1 = s?.optString("quickReply1")?.takeIf { it.isNotBlank() },
                quickReply2 = s?.optString("quickReply2")?.takeIf { it.isNotBlank() },
                quickReply3 = s?.optString("quickReply3")?.takeIf { it.isNotBlank() },
                dtmfTonesEnabled = if (s?.has("dtmfTonesEnabled") == true) s.getBoolean("dtmfTonesEnabled") else null,
                hapticsEnabled = if (s?.has("hapticsEnabled") == true) s.getBoolean("hapticsEnabled") else null,
                numberTags = tags,
                contactNotes = notes,
                themeMode = optEnum("themeMode") { ThemeMode.valueOf(it) },
                themeScheduleMode = optEnum("themeScheduleMode") { ThemeScheduleMode.valueOf(it) },
                accentTheme = optEnum("accentTheme") { AccentTheme.valueOf(it) },
                iconPack = optEnum("iconPack") { IconPackOption.valueOf(it) },
                uiDensity = optEnum("uiDensity") { UiDensityOption.valueOf(it) },
                announceCallerName = if (s?.has("announceCallerName") == true) s.getBoolean("announceCallerName") else null,
                flipToSilence = if (s?.has("flipToSilence") == true) s.getBoolean("flipToSilence") else null,
                hideCallerIdPrefix = s?.optString("hideCallerIdPrefix")?.takeIf { it.isNotBlank() },
                redialWhenFreeEnabled = if (s?.has("redialWhenFreeEnabled") == true) s.getBoolean("redialWhenFreeEnabled") else null,
                birthdayNotificationsEnabled = if (s?.has("birthdayNotificationsEnabled") == true) s.getBoolean("birthdayNotificationsEnabled") else null,
                dndScheduleEnabled = if (s?.has("dndScheduleEnabled") == true) s.getBoolean("dndScheduleEnabled") else null,
                dndStartMinutes = if (s?.has("dndStartMinutes") == true) s.getInt("dndStartMinutes") else null,
                dndEndMinutes = if (s?.has("dndEndMinutes") == true) s.getInt("dndEndMinutes") else null,
            )
        }.getOrNull()
    }

    fun isEncryptedBackup(rawText: String): Boolean =
        rawText.trimStart().startsWith(ENCRYPTED_PREFIX)

    fun encryptBackupEnvelope(plainJson: String, passphrase: String): String {
        val cleanPass = passphrase.trim()
        require(cleanPass.isNotEmpty()) { "Passphrase cannot be empty" }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { rng.nextBytes(it) }
        val key = deriveAesKey(cleanPass, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        val combined = ByteArray(SALT_BYTES + IV_BYTES + ciphertext.size)
        System.arraycopy(salt, 0, combined, 0, SALT_BYTES)
        System.arraycopy(iv, 0, combined, SALT_BYTES, IV_BYTES)
        System.arraycopy(ciphertext, 0, combined, SALT_BYTES + IV_BYTES, ciphertext.size)
        return ENCRYPTED_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decryptBackupEnvelope(rawText: String, passphrase: String): Result<Pair<String, Boolean>> {
        val trimmed = rawText.trim()
        if (!isEncryptedBackup(trimmed)) {
            return Result.success(trimmed to false)
        }
        val cleanPass = passphrase.trim()
        if (cleanPass.isEmpty()) {
            return Result.failure(IllegalArgumentException("Passphrase required to unlock encrypted backup"))
        }
        return runCatching {
            val encoded = trimmed.removePrefix(ENCRYPTED_PREFIX).trim()
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            require(combined.size > SALT_BYTES + IV_BYTES + 16) { "Corrupted backup envelope" }
            val salt = combined.copyOfRange(0, SALT_BYTES)
            val iv = combined.copyOfRange(SALT_BYTES, SALT_BYTES + IV_BYTES)
            val ciphertext = combined.copyOfRange(SALT_BYTES + IV_BYTES, combined.size)
            val key = deriveAesKey(cleanPass, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            val plain = String(cipher.doFinal(ciphertext), Charsets.UTF_8)
            plain to true
        }.recoverCatching {
            throw IllegalArgumentException("Incorrect passphrase or corrupted encrypted backup", it)
        }
    }

    fun buildBackupPreview(payload: BackupRestorePayload, wasEncrypted: Boolean): BackupPreviewSummary {
        val hasTheme = payload.themeMode != null ||
            payload.accentTheme != null ||
            payload.iconPack != null ||
            payload.uiDensity != null ||
            payload.themeScheduleMode != null
        return BackupPreviewSummary(
            favoriteCount = payload.favoriteNumbers.size,
            blockedRuleCount = payload.blockedRules.size,
            numberTagCount = payload.numberTags.size,
            contactNoteCount = payload.contactNotes.size,
            hasThemeSettings = hasTheme,
            wasEncrypted = wasEncrypted,
            payload = payload,
        )
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val secret = factory.generateSecret(spec)
        return SecretKeySpec(secret.encoded, "AES")
    }

    fun shareTextFile(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String,
        chooserTitle: String,
    ): Boolean {
        return runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
            val file = File(exportDir, fileName)
            file.writeText(content)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }

    private fun csvCell(value: String): String {
        val escaped = value.replace("\"", "\"\"").replace("\n", " ")
        return "\"$escaped\""
    }

    private fun escapeVCard(value: String): String =
        value.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;").replace("\n", "\\n")

    private fun unescapeVCard(value: String): String =
        value.replace("\\n", "\n").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\")
}
