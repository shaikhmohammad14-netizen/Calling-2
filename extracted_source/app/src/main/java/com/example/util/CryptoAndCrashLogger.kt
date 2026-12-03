package com.example.util

import android.content.Context
import android.content.Intent
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.FileProvider
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object CryptoHelper {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "icall27_notes_aes_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val ENC_PREFIX = "ENC_V1:"

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun encryptIfRequested(plain: String, encrypt: Boolean): String {
        if (!encrypt || plain.isBlank() || plain.startsWith(ENC_PREFIX)) return plain
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plain.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
            ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrElse { plain }
    }

    fun decryptIfNeeded(stored: String): String {
        if (!stored.startsWith(ENC_PREFIX)) return stored
        return runCatching {
            val raw = Base64.decode(stored.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
            if (raw.size <= 12) return stored
            val iv = raw.copyOfRange(0, 12)
            val cipherBytes = raw.copyOfRange(12, raw.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        }.getOrElse { "[Encrypted Note]" }
    }

    fun isEncrypted(stored: String): Boolean = stored.startsWith(ENC_PREFIX)
}

object LocalCrashLogger {
    private const val LOG_DIR = "logs"
    private const val LOG_FILE = "icall27_errors.log"
    private const val MAX_BYTES = 128 * 1024L

    fun logError(context: Context, tag: String, message: String, throwable: Throwable? = null) {
        runCatching {
            val dir = File(context.filesDir, LOG_DIR).apply { if (!exists()) mkdirs() }
            val file = File(dir, LOG_FILE)
            if (file.exists() && file.length() > MAX_BYTES) {
                val tail = file.readText().takeLast(32_000)
                file.writeText(tail)
            }
            val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val stack = throwable?.let { "\n${it::class.java.simpleName}: ${it.message}" } ?: ""
            file.appendText("[$stamp] [$tag] $message$stack\n")
        }
    }

    fun readLogSummary(context: Context): String {
        val file = File(File(context.filesDir, LOG_DIR), LOG_FILE)
        return if (file.exists() && file.length() > 0L) {
            file.readText().takeLast(8_000)
        } else {
            "No local errors recorded."
        }
    }

    fun clearLogs(context: Context) {
        runCatching {
            File(File(context.filesDir, LOG_DIR), LOG_FILE).delete()
        }
    }

    fun shareCrashLog(context: Context): Boolean {
        return runCatching {
            val file = File(File(context.filesDir, LOG_DIR), LOG_FILE)
            if (!file.exists()) {
                file.parentFile?.mkdirs()
                file.writeText("iCall 27 Diagnostics — No errors recorded.\n")
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "iCall 27 Diagnostic Log")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share Diagnostic Log").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }
}
