package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.model.ContactEntity
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

object QrCodeHelper {

    fun generateQrBitmap(content: String, sizePx: Int = 640): ImageBitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
        }.getOrNull()
    }

    fun scanQrCode(
        context: Context,
        onResult: (String) -> Unit,
        onCancelled: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        val scanner = runCatching { GmsBarcodeScanning.getClient(context, options) }.getOrNull()
        if (scanner == null) {
            onError("QR scanner unavailable on this device without Google Play Services.")
            return
        }
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue.orEmpty().trim()
                if (raw.isNotEmpty()) {
                    onResult(raw)
                } else {
                    onError("Scanned QR code contained no readable contact text.")
                }
            }
            .addOnCanceledListener {
                onCancelled()
            }
            .addOnFailureListener { exc ->
                val msg = exc.localizedMessage.orEmpty()
                if (msg.contains("ModuleInstall", ignoreCase = true) ||
                    msg.contains("PLAY_SERVICES", ignoreCase = true) ||
                    msg.contains("API is not available", ignoreCase = true)
                ) {
                    onError("Google Play Services barcode scanner module is unavailable on this device.")
                } else {
                    onError(msg.ifBlank { "Unable to start QR scanner on this device." })
                }
            }
    }

    fun parseScannedQrPayload(raw: String): List<ContactEntity> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()

        if (trimmed.contains("BEGIN:VCARD", ignoreCase = true)) {
            return ExportImportHelper.parseVCardContacts(trimmed)
        }

        if (trimmed.startsWith("MECARD:", ignoreCase = true)) {
            var name = ""
            var phone = ""
            var email = ""
            var note = ""
            trimmed.removePrefix("MECARD:").split(";").forEach { token ->
                when {
                    token.startsWith("N:", ignoreCase = true) -> name = token.substring(2).replace(",", " ").trim()
                    token.startsWith("TEL:", ignoreCase = true) -> if (phone.isEmpty()) phone = token.substring(4).trim()
                    token.startsWith("EMAIL:", ignoreCase = true) -> if (email.isEmpty()) email = token.substring(6).trim()
                    token.startsWith("NOTE:", ignoreCase = true) -> note = token.substring(5).trim()
                }
            }
            if (phone.isNotBlank() || name.isNotBlank()) {
                val parts = name.split(" ", limit = 2)
                return listOf(
                    ContactEntity(
                        firstName = parts.getOrNull(0).orEmpty().ifBlank { phone },
                        lastName = parts.getOrNull(1).orEmpty(),
                        phoneNumber = phone,
                        email = email,
                        notes = note,
                    )
                )
            }
        }

        if (trimmed.startsWith("tel:", ignoreCase = true)) {
            val number = trimmed.removePrefix("tel:").trim()
            if (number.isNotBlank()) {
                return listOf(ContactEntity(firstName = number, lastName = "", phoneNumber = number))
            }
        }

        val digits = PhoneNumberHelper.digitsOnly(trimmed)
        if (digits.filter { it.isDigit() }.length >= 4) {
            return listOf(ContactEntity(firstName = digits, lastName = "", phoneNumber = digits))
        }
        return emptyList()
    }
}
