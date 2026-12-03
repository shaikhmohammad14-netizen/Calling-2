package com.example.util

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.speech.tts.TextToSpeech
import android.telecom.TelecomManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

class CallerNameAnnouncer(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var pendingName: String? = null
    private var hasAnnouncedForCurrentCall = false

    init {
        runCatching {
            tts = TextToSpeech(appContext, this)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isReady = true
            runCatching {
                val res = tts?.setLanguage(Locale.getDefault())
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.US)
                }
            }
            pendingName?.let { name ->
                pendingName = null
                announceInternal(name)
            }
        }
    }

    fun announceOnce(callerName: String) {
        if (hasAnnouncedForCurrentCall || callerName.isBlank()) return
        if (!shouldAnnounceAudio()) return
        if (isReady) {
            announceInternal(callerName)
        } else {
            pendingName = callerName
        }
    }

    private fun shouldAnnounceAudio(): Boolean {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val headsetAttached = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { dev ->
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        dev.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                }
            } else {
                @Suppress("DEPRECATION")
                am.isBluetoothScoOn || am.isWiredHeadsetOn
            }
        }.getOrDefault(false)

        if (headsetAttached) return am.ringerMode != AudioManager.RINGER_MODE_SILENT
        return am.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    private fun announceInternal(callerName: String) {
        if (hasAnnouncedForCurrentCall) return
        hasAnnouncedForCurrentCall = true
        val spoken = "Incoming call from $callerName"
        runCatching {
            tts?.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "icall_announce_caller")
        }
    }

    fun stop() {
        pendingName = null
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        isReady = false
    }
}

class FlipToSilenceDetector(
    context: Context,
    private val onFlippedFaceDown: () -> Unit,
) : SensorEventListener {
    private val sensorManager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var sawFaceUpOrNeutral = false
    private var triggered = false

    val isSupported: Boolean
        get() = accelerometer != null

    fun start() {
        val acc = accelerometer ?: return
        triggered = false
        sawFaceUpOrNeutral = false
        runCatching {
            sensorManager?.registerListener(this, acc, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    fun stop() {
        runCatching { sensorManager?.unregisterListener(this) }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val values = event?.values ?: return
        if (values.size < 3 || triggered) return
        val z = values[2]
        if (z > -2.5f) {
            sawFaceUpOrNeutral = true
        } else if (sawFaceUpOrNeutral && z < -7.5f) {
            triggered = true
            onFlippedFaceDown()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

class RingVolumeRamper(context: Context) {
    private val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var job: Job? = null
    private var savedRingVolume: Int? = null

    fun startRamping(scope: CoroutineScope) {
        val audio = am ?: return
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        stopAndRestore()
        runCatching {
            val currentVol = audio.getStreamVolume(AudioManager.STREAM_RING)
            val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_RING).coerceAtLeast(1)
            if (currentVol <= 1) return
            savedRingVolume = currentVol
            val startVol = (currentVol * 0.25f).toInt().coerceIn(1, currentVol)
            audio.setStreamVolume(AudioManager.STREAM_RING, startVol, 0)

            job = scope.launch(Dispatchers.Default) {
                val steps = 4
                for (step in 1..steps) {
                    delay(1_150L)
                    val target = startVol + (((currentVol - startVol) * step) / steps)
                    runCatching {
                        audio.setStreamVolume(AudioManager.STREAM_RING, target.coerceIn(1, maxVol), 0)
                    }
                }
            }
        }
    }

    fun stopAndRestore() {
        job?.cancel()
        job = null
        val prev = savedRingVolume ?: return
        savedRingVolume = null
        runCatching {
            am?.setStreamVolume(AudioManager.STREAM_RING, prev, 0)
        }
    }
}

object SilenceRingerHelper {
    fun silenceIncomingRinger(context: Context): Boolean {
        val silencedByTelecom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            RoleAndSystemHelper.isDefaultDialer(context)
        ) {
            runCatching {
                val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                @Suppress("MissingPermission")
                tm?.silenceRinger()
                true
            }.getOrDefault(false)
        } else {
            false
        }
        return silencedByTelecom
    }
}
