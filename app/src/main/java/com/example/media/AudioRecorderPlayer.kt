package com.example.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import com.example.security.InputSanitizer
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Records and plays back audio voice notes stored strictly inside app-private filesDir/attachments.
 */
@Singleton
class AudioRecorderPlayer @Inject constructor(
  @param:ApplicationContext private val context: Context,
) {
  private var recorder: MediaRecorder? = null
  private var currentRecordingFile: File? = null
  private var recordingStartedAt: Long = 0L
  private var player: MediaPlayer? = null

  val isRecording: Boolean
    get() = recorder != null

  fun startRecording(): File? {
    stopRecording()
    val attachmentsDir = File(context.filesDir, "attachments").apply { if (!exists()) mkdirs() }
    val outFile =
      InputSanitizer.resolveConfinedFile(
        attachmentsDir,
        "voice_${UUID.randomUUID().toString().take(8)}.m4a",
      )

    val mr =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        MediaRecorder(context)
      } else {
        @Suppress("DEPRECATION")
        MediaRecorder()
      }

    return runCatching {
      mr.apply {
        setAudioSource(MediaRecorder.AudioSource.MIC)
        setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        setAudioEncodingBitRate(128_000)
        setAudioSamplingRate(44_100)
        setOutputFile(outFile.absolutePath)
        prepare()
        start()
      }
      recorder = mr
      currentRecordingFile = outFile
      recordingStartedAt = System.currentTimeMillis()
      outFile
    }.getOrElse {
      runCatching { mr.release() }
      outFile.delete()
      null
    }
  }

  fun stopRecording(): Pair<File, Long>? {
    val mr = recorder ?: return null
    val file = currentRecordingFile
    val duration = (System.currentTimeMillis() - recordingStartedAt).coerceAtLeast(0L)
    recorder = null
    currentRecordingFile = null
    runCatching {
      mr.stop()
      mr.release()
    }.onFailure {
      runCatching { mr.release() }
    }
    return if (file != null && file.exists() && file.length() > 0L) file to duration else null
  }

  fun playFile(filePath: String, onCompletion: () -> Unit) {
    stopPlayback()
    val file = File(filePath)
    if (!file.exists()) return
    runCatching {
      player =
        MediaPlayer().apply {
          setDataSource(file.absolutePath)
          setOnCompletionListener {
            stopPlayback()
            onCompletion()
          }
          prepare()
          start()
        }
    }
  }

  fun stopPlayback() {
    player?.let { mp ->
      runCatching {
        if (mp.isPlaying) mp.stop()
        mp.release()
      }
    }
    player = null
  }
}
