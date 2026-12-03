package com.example.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import com.example.InCallActivity

object CallLauncher {
    const val EXTRA_CALLER_NAME = "extra_caller_name"
    const val EXTRA_PHONE_NUMBER = "extra_phone_number"
    const val EXTRA_CONTACT_ID = "extra_contact_id"
    const val EXTRA_AVATAR_INDEX = "extra_avatar_index"
    const val EXTRA_IS_VIDEO = "extra_is_video"
    const val EXTRA_IS_INCOMING = "extra_is_incoming"
    const val EXTRA_LABEL = "extra_label"
    const val EXTRA_SIM_SLOT = "extra_sim_slot"
    const val EXTRA_PHOTO_URI = "extra_photo_uri"
    const val EXTRA_IS_PREVIEW = "extra_is_preview"

    fun placeCallOrOpenDialer(
        context: Context,
        phoneNumber: String,
        callerName: String? = null,
        contactId: Long? = null,
        avatarIndex: Int = 0,
        isVideo: Boolean = false,
        label: String = "Mobile",
        simSlot: Int = 0,
        photoUri: String? = null,
    ) {
        if (phoneNumber.isBlank()) return
        val isEmergency = PhoneNumberHelper.isEmergencyNumber(phoneNumber, context)
        if (isEmergency) {
            launchEmergencyCall(context, phoneNumber)
            return
        }

        val hasCallPhone = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        if (RoleAndSystemHelper.isDefaultDialer(context) && hasCallPhone) {
            val placed = placeTelecomCall(context, phoneNumber, simSlot, isVideo)
            if (placed) return
        }

        launchInCall(
            context = context,
            phoneNumber = phoneNumber,
            callerName = callerName,
            contactId = contactId,
            avatarIndex = avatarIndex,
            isVideo = isVideo,
            isIncoming = false,
            label = label,
            simSlot = simSlot,
            photoUri = photoUri,
        )
    }

    fun placeTelecomCall(
        context: Context,
        phoneNumber: String,
        simSlot: Int = 0,
        isVideo: Boolean = false,
    ): Boolean {
        val hasCallPhone = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCallPhone) return false

        return runCatching {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager ?: return false
            val uri = Uri.fromParts("tel", phoneNumber, null)
            val extras = Bundle().apply {
                if (isVideo) {
                    putInt(
                        TelecomManager.EXTRA_START_CALL_WITH_VIDEO_STATE,
                        android.telecom.VideoProfile.STATE_BIDIRECTIONAL
                    )
                }
                val accounts = runCatching { tm.callCapablePhoneAccounts }.getOrNull().orEmpty()
                accounts.getOrNull(simSlot)?.let { handle ->
                    putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
                }
            }
            tm.placeCall(uri, extras)
            true
        }.getOrDefault(false)
    }

    fun launchEmergencyCall(context: Context, phoneNumber: String) {
        val uri = Uri.fromParts("tel", phoneNumber, null)
        val hasCallPhone = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        val intent = Intent(
            if (hasCallPhone) Intent.ACTION_CALL else Intent.ACTION_DIAL,
            uri
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun launchInCall(
        context: Context,
        phoneNumber: String,
        callerName: String? = null,
        contactId: Long? = null,
        avatarIndex: Int = 0,
        isVideo: Boolean = false,
        isIncoming: Boolean = false,
        label: String = "Mobile",
        simSlot: Int = 0,
        photoUri: String? = null,
        isPreview: Boolean = false,
    ) {
        if (phoneNumber.isBlank()) return
        val intent = Intent(context, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_PHONE_NUMBER, phoneNumber)
            putExtra(EXTRA_CALLER_NAME, callerName ?: phoneNumber)
            putExtra(EXTRA_CONTACT_ID, contactId ?: -1L)
            putExtra(EXTRA_AVATAR_INDEX, avatarIndex)
            putExtra(EXTRA_IS_VIDEO, isVideo)
            putExtra(EXTRA_IS_INCOMING, isIncoming)
            putExtra(EXTRA_LABEL, label)
            putExtra(EXTRA_SIM_SLOT, simSlot)
            putExtra(EXTRA_IS_PREVIEW, isPreview)
            if (!photoUri.isNullOrBlank()) {
                putExtra(EXTRA_PHOTO_URI, photoUri)
            }
        }
        context.startActivity(intent)
    }

    fun launchSystemCarrierCall(context: Context, phoneNumber: String) {
        if (phoneNumber.isBlank()) return
        val uri = Uri.fromParts("tel", phoneNumber, null)
        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val intent = Intent(
            if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL,
            uri
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
