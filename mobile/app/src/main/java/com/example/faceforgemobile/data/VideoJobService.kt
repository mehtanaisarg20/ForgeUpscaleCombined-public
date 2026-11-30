package com.example.faceforgemobile.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import com.example.faceforgemobile.MainActivity
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import java.util.UUID
import kotlin.concurrent.withLock
import org.json.JSONObject
import org.json.JSONArray

class VideoJobService : Service() {
  private val activeTasks = AtomicInteger(0)
  private val runningVideoJobs = ConcurrentHashMap.newKeySet<String>()

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
    File(filesDir, QUEUED_UPLOAD_DIR).listFiles()?.filter { it.lastModified() < cutoff }?.forEach(File::delete)
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent == null) {
      stopSelf(startId)
      return START_NOT_STICKY
    }
    val taskCount = activeTasks.incrementAndGet()
    getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
      .putInt(KEY_ACTIVE_TASK_COUNT, taskCount)
      .apply()
    startForeground(NOTIFICATION_ID, notification("ForgeUpscale queue", "Preparing queued work..."))
    Thread {
      try {
        runJob(intent)
      } finally {
        val remainingTasks = activeTasks.decrementAndGet()
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
          .putInt(KEY_ACTIVE_TASK_COUNT, remainingTasks)
          .apply()
        if (remainingTasks == 0) {
          if (stopSelfResult(startId)) stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
          update("ForgeUpscale queue", "${activeTasks.get()} background job(s) remaining")
        }
      }
    }.start()
    return START_REDELIVER_INTENT
  }

  private fun runJob(intent: Intent) {
    val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val cancellationBaseline = prefs.getLong(KEY_CANCEL_REQUESTED_AT, 0L)
    fun cancellationRequested() = prefs.getLong(KEY_CANCEL_REQUESTED_AT, 0L) != cancellationBaseline
    val kind = intent.getStringExtra(EXTRA_KIND).orEmpty()
    val ip = intent.getStringExtra(EXTRA_IP).orEmpty().ifBlank { DEFAULT_LAPTOP_IP }
    val port = intent.getIntExtra(EXTRA_PORT, DEFAULT_PORT)
    if (kind == KIND_IMAGE_SWAP || kind == KIND_IMAGE_UPSCALE) {
      runImageJob(intent, kind, ip, port, prefs, ::cancellationRequested)
      return
    }
    val videoUri = intent.getStringExtra(EXTRA_VIDEO_URI)?.let(Uri::parse)
    if (videoUri == null) {
      saveError(prefs, "Missing video URI.")
      return
    }

    try {
      val client = FaceForgeBridgeClient(ip, port)
      val originalFileName = displayName(videoUri)
      val videoExtension = extensionFromUri(videoUri)
      update("Staging queued video", "Securing $originalFileName for background upload...")
      val stagedVideo = stageVideo(videoUri, videoExtension)
      if (cancellationRequested()) {
        stagedVideo.delete()
        update("Canceled", "$originalFileName was removed before upload.")
        return
      }
      val settingsJson = intent.getStringExtra(EXTRA_SETTINGS_JSON).orEmpty()
      if (kind == KIND_ANALYZE) {
        try {
          update("Scanning people", "Detecting unique people with FaceForge...")
          val analyzed = VIDEO_UPLOAD_LOCK.withLock { client.analyzeVideoFile(stagedVideo, videoExtension) }
          if (!analyzed.ok) throw IllegalStateException(analyzed.error ?: "Could not scan people.")
          val peopleJson = JSONArray().apply {
            analyzed.people.forEach { person ->
              put(
                JSONObject()
                  .put("slotId", person.slotId)
                  .put("frameNumber", person.frameNumber)
                  .put("confidence", person.confidence.toDouble())
                  .put("cropBase64", Base64.encodeToString(person.cropBytes, Base64.NO_WRAP)),
              )
            }
          }
          prefs.edit()
            .putString(KEY_VIDEO_PEOPLE_JSON, peopleJson.toString())
            .putLong(KEY_VIDEO_PEOPLE_TOKEN, System.currentTimeMillis())
            .putString(KEY_SERVICE_MESSAGE, analyzed.message)
            .apply()
          update("People ready", analyzed.message)
        } finally {
          stagedVideo.delete()
        }
        return
      }
      val sourceUri = intent.getStringExtra(EXTRA_SOURCE_URI)?.takeIf { it.isNotBlank() }?.let(Uri::parse)
      val sourceName = sourceUri?.let(::displayName)
        ?: runCatching { JSONObject(settingsJson).optString("faceModelName") }.getOrDefault("face")
      val sourceBytes = sourceUri?.let { readBytes(it) }
      val expressionUri = intent.getStringExtra(EXTRA_EXPRESSION_URI)?.takeIf { it.isNotBlank() }?.let(Uri::parse)
      val expressionBytes = expressionUri?.let { readBytes(it) }
      val started = try {
        VIDEO_UPLOAD_LOCK.withLock {
        if (kind == KIND_UPSCALE) {
          val preset = intent.getStringExtra(EXTRA_UPSCALE_PRESET).orEmpty().ifBlank { "Balanced Fast" }
          update("Uploading video", "Adding $originalFileName to upscale queue...")
          client.startVideoUpscaleFile(
            videoFile = stagedVideo,
            videoExtension = videoExtension,
            scale = intent.getIntExtra(EXTRA_SCALE, 2),
            faceStrength = intent.getFloatExtra(EXTRA_FACE_STRENGTH, 0.5f),
            temporalSmooth = intent.getFloatExtra(EXTRA_TEMPORAL_SMOOTH, 0.35f),
            preset = preset,
            originalFileName = originalFileName,
          )
        } else {
          update("Uploading video", "Adding $originalFileName to FaceSwap queue...")
          client.startVideoSwapFile(
            videoFile = stagedVideo,
            videoExtension = videoExtension,
            sourceBytes = sourceBytes,
            expressionBytes = expressionBytes,
            settingsJson = settingsJson,
            originalFileName = originalFileName,
            sourceName = sourceName,
          )
        }
        }
      } finally {
        stagedVideo.delete()
      }

      if (!started.ok || started.jobId.isBlank()) {
        saveError(prefs, started.error ?: "Could not start laptop video job.")
        update("Video job failed", started.error ?: "Could not start laptop video job.")
        return
      }

      if (cancellationRequested()) {
        client.cancelJob(started.jobId)
        update("Canceled", "$originalFileName was removed from the queue.")
        return
      }

      val key = if (kind == KIND_UPSCALE) KEY_ACTIVE_UPSCALE_VIDEO_JOB else KEY_ACTIVE_VIDEO_JOB
      prefs.edit()
        .putString(KEY_RESULT_KIND, "video")
        .remove(KEY_IMAGE_RESULT_FILE)
        .remove(KEY_IMAGE_BEFORE_FILE)
        .remove(KEY_IMAGE_RESULT_PATH)
        .remove(KEY_IMAGE_RESULT_TOKEN)
        .putString(key, started.jobId)
        .putStringSet(KEY_ACTIVE_JOB_IDS, prefs.getStringSet(KEY_ACTIVE_JOB_IDS, emptySet()).orEmpty() + started.jobId)
        .putString(KEY_SERVICE_MESSAGE, started.progress.ifBlank { "Laptop video job started." })
        .apply()
      update("Laptop job running", started.progress.ifBlank { "Job ${started.jobId}" })

      while (true) {
        Thread.sleep(3000)
        if (cancellationRequested()) client.cancelJob(started.jobId)
        val status = client.videoJobStatus(started.jobId, fetchResult = false)
        val progress = status.progress.ifBlank { status.state }
        prefs.edit().putString(KEY_SERVICE_MESSAGE, progress).apply()
        when (status.state) {
          "running" -> runningVideoJobs.add(started.jobId)
          "done", "failed", "canceled" -> runningVideoJobs.remove(started.jobId)
        }
        if (status.state != "queued" || runningVideoJobs.isEmpty()) {
          update(if (kind == KIND_UPSCALE) "Video upscale" else "Video FaceSwap", progress)
        }
        if (status.state == "done" || status.state == "failed" || status.state == "canceled") {
          if (status.state == "done") {
            val saveMessage = saveCompletedVideo(
              client = client,
              jobId = started.jobId,
              resultPath = status.resultPath,
              mimeType = status.mimeType,
              originalFileName = originalFileName,
              kind = kind,
              sourceName = sourceName,
              scale = intent.getIntExtra(EXTRA_SCALE, 2),
              preset = intent.getStringExtra(EXTRA_UPSCALE_PRESET).orEmpty(),
            )
            prefs.edit().putString(KEY_SERVICE_MESSAGE, saveMessage).apply()
            if (saveMessage.startsWith("Saved to ")) {
              val saved = prefs.getStringSet(KEY_AUTO_SAVED_JOB_IDS, emptySet()).orEmpty() + started.jobId
              prefs.edit().putStringSet(KEY_AUTO_SAVED_JOB_IDS, saved).apply()
            }
            update("Video saved", saveMessage)
          }
          val remaining = prefs.getStringSet(KEY_ACTIVE_JOB_IDS, emptySet()).orEmpty() - started.jobId
          val editor = prefs.edit().putStringSet(KEY_ACTIVE_JOB_IDS, remaining)
          if (prefs.getString(key, "").orEmpty() == started.jobId) editor.remove(key)
          editor.apply()
          break
        }
      }
    } catch (error: Exception) {
      saveError(prefs, error.message ?: error.toString())
      update("Video job failed", error.message ?: error.toString())
    }
  }

  private fun runImageJob(
    intent: Intent,
    kind: String,
    ip: String,
    port: Int,
    prefs: android.content.SharedPreferences,
    cancellationRequested: () -> Boolean,
  ) {
    try {
      val inputUri = intent.getStringExtra(EXTRA_TARGET_URI)?.let(Uri::parse)
        ?: throw IllegalArgumentException("Missing input image URI.")
      update(if (kind == KIND_IMAGE_SWAP) "Image FaceSwap" else "Image upscale", "Reading selected image...")
      val inputBytes = readBytes(inputUri)
      if (cancellationRequested()) {
        update("Canceled", "Image work was canceled before processing.")
        return
      }
      val client = FaceForgeBridgeClient(ip, port)
      if (kind == KIND_IMAGE_SWAP) {
        val sourceUri = intent.getStringExtra(EXTRA_SOURCE_URI)?.takeIf { it.isNotBlank() }?.let(Uri::parse)
        val settingsJson = intent.getStringExtra(EXTRA_SETTINGS_JSON).orEmpty()
        val sourceName = sourceUri?.let(::displayName)
          ?: runCatching { JSONObject(settingsJson).optString("faceModelName") }.getOrDefault("face")
        update("Image FaceSwap", "Adding image to FaceSwap queue...")
        val started = client.startImageSwapJson(
          sourceBytes = sourceUri?.let { readBytes(it) },
          targetBytes = inputBytes,
          settingsJson = settingsJson,
          upscaleAfter = intent.getBooleanExtra(EXTRA_UPSCALE_AFTER, false),
          upscaleScale = intent.getIntExtra(EXTRA_SCALE, 2),
          faceStrength = intent.getFloatExtra(EXTRA_FACE_STRENGTH, 0.5f),
          originalFileName = displayName(inputUri),
          sourceName = sourceName,
        )
        if (!started.ok || started.jobId.isBlank()) {
          throw IllegalStateException(started.error ?: "Could not add image to the FaceSwap queue.")
        }
        if (cancellationRequested()) {
          client.cancelJob(started.jobId)
          update("Canceled", "Image work was removed from the queue.")
          return
        }
        prefs.edit()
          .putStringSet(KEY_ACTIVE_JOB_IDS, prefs.getStringSet(KEY_ACTIVE_JOB_IDS, emptySet()).orEmpty() + started.jobId)
          .putString(KEY_SERVICE_MESSAGE, started.progress.ifBlank { "Image queued." })
          .apply()
        while (true) {
          Thread.sleep(1500)
          if (cancellationRequested()) client.cancelJob(started.jobId)
          val status = client.videoJobStatus(started.jobId)
          val progress = status.progress.ifBlank { status.state }
          prefs.edit().putString(KEY_SERVICE_MESSAGE, progress).apply()
          update("Image FaceSwap", progress)
          if (status.state !in setOf("done", "failed", "canceled")) continue
          val remaining = prefs.getStringSet(KEY_ACTIVE_JOB_IDS, emptySet()).orEmpty() - started.jobId
          prefs.edit().putStringSet(KEY_ACTIVE_JOB_IDS, remaining).apply()
          when (status.state) {
            "done" -> {
              val result = status.result ?: throw IllegalStateException("No image result returned.")
              val bytes = result.resultBytes ?: throw IllegalStateException("No image result returned.")
              val resultFile = File(filesDir, "image_result_${started.jobId}.png")
              val beforeFile = File(filesDir, "image_before_${started.jobId}.png")
              resultFile.writeBytes(bytes)
              beforeFile.writeBytes(inputBytes)
              prefs.edit()
                .putString(KEY_IMAGE_RESULT_FILE, resultFile.absolutePath)
                .putString(KEY_IMAGE_BEFORE_FILE, beforeFile.absolutePath)
                .putString(KEY_IMAGE_RESULT_MIME, result.mimeType)
                .putString(KEY_IMAGE_RESULT_PATH, result.resultPath)
                .putString(KEY_SERVICE_MESSAGE, result.message.ifBlank { "Image complete." })
                .putLong(KEY_IMAGE_RESULT_TOKEN, System.currentTimeMillis())
                .putString(KEY_RESULT_KIND, "image")
                .apply()
              update("Image complete", "Result is ready in ForgeUpscale.")
            }
            "failed" -> saveError(prefs, status.error ?: "Image face swap failed.")
            else -> update("Canceled", "Image work was removed from the queue.")
          }
          return
        }
      }
      val result = if (kind == KIND_IMAGE_UPSCALE) {
        update("Image upscale", "Processing with AI Upscaler Next...")
        client.upscale(
          imageBytes = inputBytes,
          scale = intent.getIntExtra(EXTRA_SCALE, 2),
          faceStrength = intent.getFloatExtra(EXTRA_FACE_STRENGTH, 0.5f),
        )
      } else throw IllegalArgumentException("Unsupported image job: $kind")
      if (cancellationRequested()) {
        update("Canceled", "Image result was discarded.")
        return
      }
      if (!result.ok || result.resultBytes == null) throw IllegalStateException(result.error ?: "No image result returned.")
      val resultFile = File(filesDir, "recovered_image_result.png")
      val beforeFile = File(filesDir, "recovered_image_before.png")
      resultFile.writeBytes(result.resultBytes)
      beforeFile.writeBytes(inputBytes)
      prefs.edit()
        .putString(KEY_IMAGE_RESULT_FILE, resultFile.absolutePath)
        .putString(KEY_IMAGE_BEFORE_FILE, beforeFile.absolutePath)
        .putString(KEY_IMAGE_RESULT_MIME, result.mimeType)
        .putString(KEY_IMAGE_RESULT_PATH, result.resultPath)
        .putString(KEY_SERVICE_MESSAGE, result.message.ifBlank { "Image complete." })
        .putLong(KEY_IMAGE_RESULT_TOKEN, System.currentTimeMillis())
        .putString(KEY_RESULT_KIND, "image")
        .apply()
      update("Image complete", "Result is ready in ForgeUpscale.")
    } catch (error: Exception) {
      saveError(prefs, error.message ?: error.toString())
      update("Image job failed", error.message ?: error.toString())
    }
  }

  private fun readBytes(uri: Uri): ByteArray =
    contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)

  private fun stageVideo(uri: Uri, extension: String): File {
    val directory = File(filesDir, QUEUED_UPLOAD_DIR).apply { mkdirs() }
    val target = File(directory, "${UUID.randomUUID()}$extension")
    try {
      contentResolver.openInputStream(uri)?.use { input ->
        target.outputStream().buffered(1024 * 1024).use { output -> input.copyTo(output, 1024 * 1024) }
      } ?: throw IllegalStateException("Could not open selected video.")
      return target
    } catch (error: Exception) {
      target.delete()
      throw error
    }
  }

  private fun extensionFromUri(uri: Uri): String {
    val type = contentResolver.getType(uri).orEmpty().lowercase()
    return when {
      "quicktime" in type -> ".mov"
      "matroska" in type -> ".mkv"
      "webm" in type -> ".webm"
      else -> ".mp4"
    }
  }

  private fun displayName(uri: Uri): String {
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0) return cursor.getString(index).orEmpty().ifBlank { "phone_video" }
      }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "phone_video" } ?: "phone_video"
  }

  private fun saveCompletedVideo(
    client: FaceForgeBridgeClient,
    jobId: String,
    resultPath: String,
    mimeType: String,
    originalFileName: String,
    kind: String,
    sourceName: String,
    scale: Int,
    preset: String,
  ): String {
    val remoteName = resultPath.replace('\\', '/').substringAfterLast('/').trim()
    val originalStem = originalFileName.substringBeforeLast('.').toSafeName("video")
    val operation = if (kind == KIND_UPSCALE) {
      "Upscaled_${scale}x_${preset.toSafeName("AI")}"
    } else {
      "FaceSwap_${sourceName.substringBeforeLast('.').toSafeName("face")}"
    }
    val suggested = remoteName.ifBlank { "${originalStem}_${operation}.mp4" }
    val extension = suggested.substringAfterLast('.', "mp4").toSafeName("mp4")
    val stem = suggested.substringBeforeLast('.').toSafeName("${originalStem}_${operation}")
    val name = "${stem}_${jobId.takeLast(8)}.$extension"
    val values = ContentValues().apply {
      put(MediaStore.MediaColumns.DISPLAY_NAME, name)
      put(MediaStore.MediaColumns.MIME_TYPE, mimeType.ifBlank { "video/mp4" })
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/ForgeUpscale")
        put(MediaStore.MediaColumns.IS_PENDING, 1)
      }
    }
    val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
      ?: return "Completed, but automatic save could not create Movies/ForgeUpscale/$name"
    return try {
      contentResolver.openOutputStream(uri)?.use { client.downloadJob(jobId, it) }
        ?: throw IllegalStateException("Could not open the phone gallery output.")
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
      }
      "Saved to Movies/ForgeUpscale/$name"
    } catch (error: Exception) {
      contentResolver.delete(uri, null, null)
      "Completed, but automatic save failed: ${error.message ?: "unknown error"}"
    }
  }

  private fun String.toSafeName(fallback: String): String =
    trim().replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_', '.').ifBlank { fallback }

  private fun saveError(prefs: android.content.SharedPreferences, message: String) {
    prefs.edit().putString(KEY_SERVICE_MESSAGE, "Error: $message").apply()
  }

  private fun update(title: String, text: String) {
    getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
      .putString(KEY_SERVICE_TITLE, title)
      .putString(KEY_SERVICE_MESSAGE, text)
      .putLong(KEY_SERVICE_HEARTBEAT, System.currentTimeMillis())
      .apply()
    val manager = getSystemService(NotificationManager::class.java)
    manager.notify(NOTIFICATION_ID, notification(title, text.take(180)))
  }

  private fun notification(title: String, text: String): Notification {
    val manager = getSystemService(NotificationManager::class.java)
    if (manager.getNotificationChannel(CHANNEL_ID) == null) {
      val channel = NotificationChannel(CHANNEL_ID, "ForgeUpscale live progress", NotificationManager.IMPORTANCE_DEFAULT).apply {
        description = "Queue and frame progress for FaceSwap and upscale jobs"
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        setSound(null, null)
        enableVibration(false)
      }
      manager.createNotificationChannel(channel)
    }
    val openApp = PendingIntent.getActivity(
      this,
      0,
      Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val builder = Notification.Builder(this, CHANNEL_ID)
      .setSmallIcon(android.R.drawable.stat_sys_upload)
      .setContentTitle(title)
      .setContentText(text)
      .setSubText("${activeTasks.get()} active")
      .setContentIntent(openApp)
      .setCategory(Notification.CATEGORY_PROGRESS)
      .setVisibility(Notification.VISIBILITY_PUBLIC)
      .setOnlyAlertOnce(true)
      .setOngoing(true)
    val frame = FRAME_PROGRESS.find(text)
    if (frame != null) {
      val current = frame.groupValues[1].toIntOrNull() ?: 0
      val total = frame.groupValues[2].toIntOrNull() ?: 0
      if (total > 0) builder.setProgress(total, current.coerceIn(0, total), false)
    } else if (text.contains("queue", true) || text.contains("upload", true) || text.contains("starting", true)) {
      builder.setProgress(0, 0, true)
    }
    return builder.build()
  }

  companion object {
    const val KIND_SWAP = "video_swap"
    const val KIND_UPSCALE = "video_upscale"
    const val KIND_IMAGE_SWAP = "image_swap"
    const val KIND_IMAGE_UPSCALE = "image_upscale"
    const val KIND_ANALYZE = "video_people"
    const val EXTRA_KIND = "kind"
    const val EXTRA_IP = "ip"
    const val EXTRA_PORT = "port"
    const val EXTRA_VIDEO_URI = "video_uri"
    const val EXTRA_TARGET_URI = "target_uri"
    const val EXTRA_SOURCE_URI = "source_uri"
    const val EXTRA_EXPRESSION_URI = "expression_uri"
    const val EXTRA_SETTINGS_JSON = "settings_json"
    const val EXTRA_SCALE = "scale"
    const val EXTRA_FACE_STRENGTH = "face_strength"
    const val EXTRA_TEMPORAL_SMOOTH = "temporal_smooth"
    const val EXTRA_UPSCALE_PRESET = "upscale_preset"
    const val EXTRA_UPSCALE_AFTER = "upscale_after"

    private val VIDEO_UPLOAD_LOCK = ReentrantLock()
    private val FRAME_PROGRESS = Regex("(?:frame|frames?)\\s+(\\d+)\\s*/\\s*(\\d+)", RegexOption.IGNORE_CASE)
    private const val CHANNEL_ID = "forgeupscale_live_progress_v2"
    private const val NOTIFICATION_ID = 5042
    private const val DEFAULT_LAPTOP_IP = "10.0.0.70"
    private const val DEFAULT_PORT = 8777
    private const val PREFS = "forgeupscale_settings_10_20_134_212"
    private const val KEY_ACTIVE_VIDEO_JOB = "active_video_job"
    private const val KEY_ACTIVE_UPSCALE_VIDEO_JOB = "active_upscale_video_job"
    private const val KEY_SERVICE_MESSAGE = "video_service_message"
    private const val KEY_SERVICE_TITLE = "video_service_title"
    private const val KEY_ACTIVE_TASK_COUNT = "active_task_count"
    private const val KEY_SERVICE_HEARTBEAT = "service_heartbeat"
    private const val KEY_CANCEL_REQUESTED_AT = "cancel_requested_at"
    private const val KEY_ACTIVE_JOB_IDS = "active_job_ids"
    private const val KEY_AUTO_SAVED_JOB_IDS = "auto_saved_job_ids"
    private const val KEY_IMAGE_RESULT_FILE = "image_result_file"
    private const val KEY_IMAGE_BEFORE_FILE = "image_before_file"
    private const val KEY_IMAGE_RESULT_MIME = "image_result_mime"
    private const val KEY_IMAGE_RESULT_PATH = "image_result_path"
    private const val KEY_IMAGE_RESULT_TOKEN = "image_result_token"
    private const val KEY_RESULT_KIND = "last_result_kind"
    const val KEY_VIDEO_PEOPLE_JSON = "video_people_json"
    const val KEY_VIDEO_PEOPLE_TOKEN = "video_people_token"
    private const val QUEUED_UPLOAD_DIR = "queued_video_uploads"
  }
}
