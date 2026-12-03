package com.example.util

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.VoicemailContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class VoicemailItem(
    val id: Long,
    val number: String,
    val timestamp: Long,
    val durationSeconds: Long,
    val transcription: String,
    val contentUri: Uri?,
    val isRead: Boolean,
)

class VisualVoicemailHelper(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null

    suspend fun loadSystemVoicemails(): Result<List<VoicemailItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val items = mutableListOf<VoicemailItem>()
            val projection = arrayOf(
                VoicemailContract.Voicemails._ID,
                VoicemailContract.Voicemails.NUMBER,
                VoicemailContract.Voicemails.DATE,
                VoicemailContract.Voicemails.DURATION,
                VoicemailContract.Voicemails.TRANSCRIPTION,
                VoicemailContract.Voicemails.IS_READ,
            )
            context.contentResolver.query(
                VoicemailContract.Voicemails.CONTENT_URI,
                projection,
                null,
                null,
                "${VoicemailContract.Voicemails.DATE} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(VoicemailContract.Voicemails._ID)
                val numCol = cursor.getColumnIndex(VoicemailContract.Voicemails.NUMBER)
                val dateCol = cursor.getColumnIndex(VoicemailContract.Voicemails.DATE)
                val durCol = cursor.getColumnIndex(VoicemailContract.Voicemails.DURATION)
                val transCol = cursor.getColumnIndex(VoicemailContract.Voicemails.TRANSCRIPTION)
                val readCol = cursor.getColumnIndex(VoicemailContract.Voicemails.IS_READ)

                while (cursor.moveToNext()) {
                    val id = if (idCol >= 0) cursor.getLong(idCol) else continue
                    val number = if (numCol >= 0) cursor.getString(numCol).orEmpty() else ""
                    val date = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    val duration = if (durCol >= 0) cursor.getLong(durCol) else 0L
                    val trans = if (transCol >= 0) cursor.getString(transCol).orEmpty() else ""
                    val isRead = if (readCol >= 0) cursor.getInt(readCol) == 1 else true
                    val uri = Uri.withAppendedPath(VoicemailContract.Voicemails.CONTENT_URI, id.toString())
                    items.add(
                        VoicemailItem(
                            id = id,
                            number = number.ifBlank { "Carrier Voicemail" },
                            timestamp = date,
                            durationSeconds = duration,
                            transcription = trans,
                            contentUri = uri,
                            isRead = isRead,
                        )
                    )
                }
            }
            items
        }
    }

    fun play(uri: Uri, speed: Float = 1.0f, onCompletion: () -> Unit): Boolean {
        stop()
        return runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(context, uri)
                prepare()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    playbackParams = playbackParams.setSpeed(speed.coerceIn(0.5f, 2.0f))
                }
                setOnCompletionListener { onCompletion() }
                start()
            }
            mediaPlayer = mp
            true
        }.getOrDefault(false)
    }

    fun setPlaybackSpeed(speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                mediaPlayer?.let { mp ->
                    if (mp.isPlaying) {
                        mp.playbackParams = mp.playbackParams.setSpeed(speed.coerceIn(0.5f, 2.0f))
                    }
                }
            }
        }
    }

    fun stop() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }
}
