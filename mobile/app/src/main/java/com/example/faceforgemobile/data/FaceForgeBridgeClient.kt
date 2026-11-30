package com.example.faceforgemobile.data

import android.util.Base64
import android.util.Base64OutputStream
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterOutputStream
import java.io.OutputStreamWriter
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

data class BridgeStatus(
  val reachable: Boolean,
  val simswapReady: Boolean,
  val upscaleReady: Boolean,
  val missing: List<String>,
  val faceModels: List<String>,
  val swapModels: List<String>,
  val restoreModels: List<String>,
  val blendModes: List<String>,
  val videoBackends: List<String>,
  val error: String? = null,
)

data class FaceForgeSettings(
  val sourceMode: String,
  val faceModelName: String,
  val swapModel: String,
  val swapStrength: Float,
  val faceIndex: String,
  val keepOriginalEyes: Boolean,
  val preserveObstructions: Boolean,
  val retargetEyeMotion: Boolean,
  val eyeMotionStrength: Float,
  val enableRestore: Boolean,
  val restoreModel: String,
  val fidelity: Float,
  val blendMode: String,
  val colourMatchStrength: Float,
  val sharpenStrength: Float,
  val useTextureBank: Boolean,
  val textureTransferStrength: Float,
  val videoSwapAll: Boolean,
  val videoTargetIndexes: String,
  val genderFilter: String,
  val restoreVisibility: Float,
  val encoder: String,
  val crf: Int,
  val videoBackend: String,
  val lowVramMode: Boolean,
  val outputName: String,
  val staticExpressionEnabled: Boolean,
  val personAssignments: List<PersonAssignment>,
)

data class PersonAssignment(
  val slotId: Int,
  val modelName: String,
  val similarityThreshold: Float = 0.45f,
)

data class DetectedPerson(
  val slotId: Int,
  val frameNumber: Int,
  val confidence: Float,
  val cropBytes: ByteArray,
)

data class VideoPeopleResult(
  val ok: Boolean,
  val people: List<DetectedPerson>,
  val message: String,
  val error: String? = null,
)

data class ProcessResult(
  val ok: Boolean,
  val resultBytes: ByteArray?,
  val mimeType: String,
  val resultPath: String,
  val message: String,
  val error: String?,
)

data class VideoJobStatus(
  val ok: Boolean,
  val jobId: String,
  val state: String,
  val progress: String,
  val logs: List<String>,
  val result: ProcessResult?,
  val error: String?,
  val resultPath: String = "",
  val mimeType: String = "video/mp4",
)

data class BridgeJob(
  val jobId: String,
  val kind: String,
  val origin: String,
  val inputName: String,
  val sourceName: String,
  val outputName: String,
  val preset: String,
  val scale: Int,
  val createdAt: Long,
  val completedAt: Long,
  val state: String,
  val progress: String,
  val resultPath: String,
  val mimeType: String,
  val inputPreviewUrl: String,
  val error: String?,
)

class FaceForgeBridgeClient(private val laptopIp: String, private val port: Int = 8777) {
  private val baseUrl = "http://$laptopIp:$port"

  fun status(): BridgeStatus =
    try {
      val json = request("GET", "/status", null, 15000)
      BridgeStatus(
        reachable = json.optString("helper") == "running",
        simswapReady = json.optBoolean("faceForgeReady", json.optBoolean("simswapReady", false)),
        upscaleReady = json.optBoolean("upscaleReady", false),
        missing = json.optJSONArray("missing").toStringList(),
        faceModels = json.optJSONArray("faceModels").toStringList(),
        swapModels = json.optJSONArray("swapModels").toStringList(),
        restoreModels = json.optJSONArray("restoreModels").toStringList(),
        blendModes = json.optJSONArray("blendModes").toStringList(),
        videoBackends = json.optJSONArray("videoBackends").toStringList(),
      )
    } catch (error: Exception) {
      BridgeStatus(false, false, false, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), error.message)
    }

  fun swap(
    sourceBytes: ByteArray?,
    targetBytes: ByteArray,
    settings: FaceForgeSettings,
    upscaleAfter: Boolean,
    upscaleScale: Int,
    faceStrength: Float,
  ): ProcessResult {
    val payload = JSONObject()
      .put("targetImageBase64", targetBytes.toBase64())
      .put("clientApp", "forgeupscale")
      .put("settings", settings.toJson())
      .put("upscaleAfter", upscaleAfter)
      .put("upscaleScale", upscaleScale)
      .put("faceStrength", faceStrength.toDouble())
    if (sourceBytes != null) payload.put("sourceImageBase64", sourceBytes.toBase64())
    return process("/swap", payload)
  }

  fun swapJson(
    sourceBytes: ByteArray?,
    targetBytes: ByteArray,
    settingsJson: String,
    upscaleAfter: Boolean,
    upscaleScale: Int,
    faceStrength: Float,
  ): ProcessResult {
    val payload = JSONObject()
      .put("targetImageBase64", targetBytes.toBase64())
      .put("settings", JSONObject(settingsJson))
      .put("upscaleAfter", upscaleAfter)
      .put("upscaleScale", upscaleScale)
      .put("faceStrength", faceStrength.toDouble())
    if (sourceBytes != null) payload.put("sourceImageBase64", sourceBytes.toBase64())
    return process("/swap", payload)
  }

  fun startImageSwapJson(
    sourceBytes: ByteArray?,
    targetBytes: ByteArray,
    settingsJson: String,
    upscaleAfter: Boolean,
    upscaleScale: Int,
    faceStrength: Float,
    originalFileName: String,
    sourceName: String,
  ): VideoJobStatus {
    val payload = JSONObject()
      .put("targetImageBase64", targetBytes.toBase64())
      .put("settings", JSONObject(settingsJson))
      .put("upscaleAfter", upscaleAfter)
      .put("upscaleScale", upscaleScale)
      .put("faceStrength", faceStrength.toDouble())
      .put("originalFileName", originalFileName)
      .put("sourceName", sourceName)
    if (sourceBytes != null) payload.put("sourceImageBase64", sourceBytes.toBase64())
    return try {
      request("POST", "/swap-async", payload, 900000).toVideoJobStatus()
    } catch (error: Exception) {
      VideoJobStatus(false, "", "failed", "", emptyList(), null, error.message)
    }
  }

  fun upscale(imageBytes: ByteArray, scale: Int, faceStrength: Float): ProcessResult {
    val payload = JSONObject()
      .put("imageBase64", imageBytes.toBase64())
      .put("scale", scale)
      .put("faceStrength", faceStrength.toDouble())
    return process("/upscale", payload)
  }

  fun videoSwap(
    videoBytes: ByteArray,
    videoExtension: String,
    sourceBytes: ByteArray?,
    settings: FaceForgeSettings,
  ): ProcessResult {
    val payload = JSONObject()
      .put("videoBase64", videoBytes.toBase64())
      .put("clientApp", "forgeupscale")
      .put("videoExtension", videoExtension)
      .put("settings", settings.toJson())
    if (sourceBytes != null) payload.put("sourceImageBase64", sourceBytes.toBase64())
    return process("/video-swap", payload)
  }

  fun startVideoSwap(
    videoBytes: ByteArray,
    videoExtension: String,
    sourceBytes: ByteArray?,
    settings: FaceForgeSettings,
  ): VideoJobStatus {
    val payload = JSONObject()
      .put("videoBase64", videoBytes.toBase64())
      .put("clientApp", "forgeupscale")
      .put("videoExtension", videoExtension)
      .put("settings", settings.toJson())
    if (sourceBytes != null) payload.put("sourceImageBase64", sourceBytes.toBase64())
    return try {
      request("POST", "/video-swap-async", payload, 900000).toVideoJobStatus()
    } catch (error: Exception) {
      VideoJobStatus(false, "", "failed", "", emptyList(), null, error.message)
    }
  }

  fun startVideoSwapJson(
    videoBytes: ByteArray,
    videoExtension: String,
    sourceBytes: ByteArray?,
    expressionBytes: ByteArray?,
    settingsJson: String,
    originalFileName: String,
    sourceName: String,
  ): VideoJobStatus {
    val payload = JSONObject()
      .put("videoBase64", videoBytes.toBase64())
      .put("clientApp", "forgeupscale")
      .put("videoExtension", videoExtension)
      .put("settings", JSONObject(settingsJson))
      .put("originalFileName", originalFileName)
      .put("sourceName", sourceName)
    if (sourceBytes != null) payload.put("sourceImageBase64", sourceBytes.toBase64())
    if (expressionBytes != null) payload.put("expressionImageBase64", expressionBytes.toBase64())
    return try {
      request("POST", "/video-swap-async", payload, 900000).toVideoJobStatus()
    } catch (error: Exception) {
      VideoJobStatus(false, "", "failed", "", emptyList(), null, error.message)
    }
  }

  fun startVideoSwapFile(
    videoFile: File,
    videoExtension: String,
    sourceBytes: ByteArray?,
    expressionBytes: ByteArray?,
    settingsJson: String,
    originalFileName: String,
    sourceName: String,
  ): VideoJobStatus {
    val metadata = JSONObject()
      .put("clientApp", "forgeupscale")
      .put("videoExtension", videoExtension)
      .put("settings", JSONObject(settingsJson))
      .put("originalFileName", originalFileName)
      .put("sourceName", sourceName)
    if (sourceBytes != null) metadata.put("sourceImageBase64", sourceBytes.toBase64())
    if (expressionBytes != null) metadata.put("expressionImageBase64", expressionBytes.toBase64())
    return uploadVideoFile("/video-swap-async", metadata, videoFile)
  }

  fun videoJobStatus(jobId: String): VideoJobStatus =
    videoJobStatus(jobId, fetchResult = true)

  fun videoJobStatus(jobId: String, fetchResult: Boolean): VideoJobStatus =
    try {
      request("GET", "/jobs/$jobId", null, 30000).toVideoJobStatus(fetchResult)
    } catch (error: Exception) {
      VideoJobStatus(false, jobId, "unreachable", "Waiting for WiFi bridge", emptyList(), null, error.message)
    }

  fun listJobs(): List<BridgeJob> =
    try {
      val items = request("GET", "/jobs", null, 30000).optJSONArray("jobs") ?: JSONArray()
      List(items.length()) { index ->
        val item = items.optJSONObject(index) ?: JSONObject()
        BridgeJob(
          jobId = item.optString("jobId"),
          kind = item.optString("kind", "job"),
          origin = item.optString("origin", if (item.optString("kind") == "scail_face_scan") "scail_studio" else "external"),
          inputName = item.optString("inputName"),
          sourceName = item.optString("sourceName"),
          outputName = item.optString("outputName"),
          preset = item.optString("preset"),
          scale = item.optInt("scale", 0),
          createdAt = item.optLong("createdAt", 0L),
          completedAt = item.optLong("completedAt", 0L),
          state = item.optString("state"),
          progress = item.optString("progress"),
          resultPath = item.optString("resultPath"),
          mimeType = item.optString("mimeType", "video/mp4"),
          inputPreviewUrl = item.optString("inputPreviewUrl"),
          error = item.optString("error").ifBlank { null },
        )
      }.filter { it.jobId.isNotBlank() }
    } catch (_: Exception) {
      emptyList()
    }

  fun downloadJob(jobId: String, output: OutputStream) {
    val connection = URL("$baseUrl/jobs/$jobId/file").openConnection() as HttpURLConnection
    connection.requestMethod = "GET"
    connection.connectTimeout = 8000
    connection.readTimeout = 900000
    val code = connection.responseCode
    if (code !in 200..299) {
      val text = connection.errorStream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
      throw IllegalStateException("HTTP $code: $text")
    }
    connection.inputStream.use { input -> input.copyTo(output, 1024 * 1024) }
  }

  fun downloadJobInputPreview(jobId: String): ByteArray =
    download("/jobs/$jobId/input-preview", 30000)

  fun cancelJob(jobId: String): VideoJobStatus =
    try {
      request("POST", "/jobs/$jobId/cancel", JSONObject(), 30000).toVideoJobStatus()
    } catch (error: Exception) {
      VideoJobStatus(false, jobId, "failed", "", emptyList(), null, error.message)
    }

  fun startVideoUpscale(
    videoBytes: ByteArray,
    videoExtension: String,
    scale: Int,
    faceStrength: Float,
    temporalSmooth: Float,
    preset: String,
    originalFileName: String,
  ): VideoJobStatus {
    val payload = JSONObject()
      .put("videoBase64", videoBytes.toBase64())
      .put("videoExtension", videoExtension)
      .put("scale", scale)
      .put("faceStrength", faceStrength.toDouble())
      .put("temporalSmooth", temporalSmooth.toDouble())
      .put("preset", preset)
      .put("originalFileName", originalFileName)
    return try {
      request("POST", "/upscale-video-async", payload, 900000).toVideoJobStatus()
    } catch (error: Exception) {
      VideoJobStatus(false, "", "failed", "", emptyList(), null, error.message)
    }
  }

  fun startVideoUpscaleFile(
    videoFile: File,
    videoExtension: String,
    scale: Int,
    faceStrength: Float,
    temporalSmooth: Float,
    preset: String,
    originalFileName: String,
  ): VideoJobStatus {
    val metadata = JSONObject()
      .put("videoExtension", videoExtension)
      .put("scale", scale)
      .put("faceStrength", faceStrength.toDouble())
      .put("temporalSmooth", temporalSmooth.toDouble())
      .put("preset", preset)
      .put("originalFileName", originalFileName)
    return uploadVideoFile("/upscale-video-async", metadata, videoFile)
  }

  fun analyzeVideoFile(videoFile: File, videoExtension: String): VideoPeopleResult =
    try {
      val json = uploadVideoJson("/video-people", JSONObject().put("videoExtension", videoExtension), videoFile)
      val peopleJson = json.optJSONArray("people") ?: JSONArray()
      val people = buildList {
        for (index in 0 until peopleJson.length()) {
          val item = peopleJson.optJSONObject(index) ?: continue
          val crop = item.optString("cropBase64", "")
          if (crop.isBlank()) continue
          add(
            DetectedPerson(
              slotId = item.optInt("slotId", index),
              frameNumber = item.optInt("frameNumber", 0),
              confidence = item.optDouble("confidence", 0.0).toFloat(),
              cropBytes = Base64.decode(crop, Base64.DEFAULT),
            ),
          )
        }
      }
      VideoPeopleResult(json.optBoolean("ok", true), people, json.optString("message", "Found ${people.size} people."))
    } catch (error: Exception) {
      VideoPeopleResult(false, emptyList(), "", error.message)
    }

  private fun uploadVideoFile(path: String, metadata: JSONObject, videoFile: File): VideoJobStatus =
    try {
      uploadVideoJson(path, metadata, videoFile).toVideoJobStatus()
    } catch (error: Exception) {
      VideoJobStatus(false, "", "failed", "", emptyList(), null, error.message)
    }

  private fun uploadVideoJson(path: String, metadata: JSONObject, videoFile: File): JSONObject {
      metadata.put("videoBase64", "")
      val serialized = metadata.toString()
      val marker = "\"videoBase64\":\"\""
      val markerIndex = serialized.indexOf(marker)
      check(markerIndex >= 0) { "Could not prepare video upload." }
      val prefix = (serialized.substring(0, markerIndex) + "\"videoBase64\":\"").toByteArray(Charsets.UTF_8)
      val suffix = ("\"" + serialized.substring(markerIndex + marker.length)).toByteArray(Charsets.UTF_8)
      val base64Length = 4L * ((videoFile.length() + 2L) / 3L)
      val contentLength = prefix.size.toLong() + base64Length + suffix.size.toLong()
      val connection = URL("$baseUrl$path").openConnection() as HttpURLConnection
      connection.requestMethod = "POST"
      connection.connectTimeout = 8000
      connection.readTimeout = 900000
      connection.doOutput = true
      connection.setRequestProperty("Accept", "application/json")
      connection.setRequestProperty("Content-Type", "application/json")
      connection.setFixedLengthStreamingMode(contentLength)
      connection.outputStream.buffered(1024 * 1024).use { output ->
        output.write(prefix)
        val base64Output = Base64OutputStream(NonClosingOutputStream(output), Base64.NO_WRAP)
        videoFile.inputStream().buffered(1024 * 1024).use { input -> input.copyTo(base64Output, 1024 * 1024) }
        base64Output.close()
        output.write(suffix)
      }
      val code = connection.responseCode
      val stream = if (code in 200..299) connection.inputStream else connection.errorStream
      val text = stream.bufferedReader().use(BufferedReader::readText)
      if (code !in 200..299) throw IllegalStateException("HTTP $code: $text")
      return JSONObject(text)
    }

  private class NonClosingOutputStream(output: OutputStream) : FilterOutputStream(output) {
    override fun close() = flush()
  }

  private fun process(path: String, payload: JSONObject): ProcessResult {
    return try {
      val json = request("POST", path, payload, 900000)
      val ok = json.optBoolean("ok", false)
      val resultBase64 = json.optString("resultBase64", "")
      ProcessResult(
        ok = ok,
        resultBytes = if (resultBase64.isBlank()) null else Base64.decode(resultBase64, Base64.DEFAULT),
        mimeType = json.optString("mimeType", "image/jpeg"),
        resultPath = json.optString("resultPath", ""),
        message = json.optString("message", ""),
        error = json.optString("error", "").ifBlank { if (ok) null else json.toString(2) },
      )
    } catch (error: Exception) {
      ProcessResult(false, null, "image/jpeg", "", "", error.message)
    }
  }

  private fun request(method: String, path: String, payload: JSONObject?, timeoutMs: Int): JSONObject {
    val connection = URL("$baseUrl$path").openConnection() as HttpURLConnection
    connection.requestMethod = method
    connection.connectTimeout = 8000
    connection.readTimeout = timeoutMs
    connection.setRequestProperty("Accept", "application/json")
    if (payload != null) {
      connection.doOutput = true
      connection.setRequestProperty("Content-Type", "application/json")
      OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
    }
    val code = connection.responseCode
    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
    val text = stream.bufferedReader().use(BufferedReader::readText)
    if (code !in 200..299) throw IllegalStateException("HTTP $code: $text")
    return JSONObject(text)
  }

  private fun download(path: String, timeoutMs: Int): ByteArray {
    val connection = URL("$baseUrl$path").openConnection() as HttpURLConnection
    connection.requestMethod = "GET"
    connection.connectTimeout = 8000
    connection.readTimeout = timeoutMs
    val code = connection.responseCode
    if (code !in 200..299) {
      val text = connection.errorStream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
      throw IllegalStateException("HTTP $code: $text")
    }
    val out = ByteArrayOutputStream()
    connection.inputStream.use { input ->
      val buffer = ByteArray(1024 * 1024)
      while (true) {
        val read = input.read(buffer)
        if (read <= 0) break
        out.write(buffer, 0, read)
      }
    }
    return out.toByteArray()
  }

  private fun JSONObject.toVideoJobStatus(fetchResult: Boolean): VideoJobStatus {
    val ok = optBoolean("ok", false)
    val resultBase64 = optString("resultBase64", "")
    val downloadUrl = optString("downloadUrl", "")
    val result = when {
      resultBase64.isNotBlank() -> ProcessResult(
        ok = true,
        resultBytes = Base64.decode(resultBase64, Base64.DEFAULT),
        mimeType = optString("mimeType", "video/mp4"),
        resultPath = optString("resultPath", ""),
        message = optString("message", optString("progress", "")),
        error = null,
      )
      fetchResult && optString("state") == "done" && downloadUrl.isNotBlank() -> ProcessResult(
        ok = true,
        resultBytes = download(downloadUrl, 900000),
        mimeType = optString("mimeType", "video/mp4"),
        resultPath = optString("resultPath", ""),
        message = optString("message", optString("progress", "")),
        error = null,
      )
      else -> null
    }
    return VideoJobStatus(
      ok = ok,
      jobId = optString("jobId", ""),
      state = optString("state", if (ok) "running" else "failed"),
      progress = optString("progress", ""),
      logs = optJSONArray("logs").toStringList(),
      result = result,
      error = optString("error", "").ifBlank { if (ok) null else toString(2) },
      resultPath = optString("resultPath", ""),
      mimeType = optString("mimeType", "video/mp4"),
    )
  }
}

private fun JSONObject.toVideoJobStatus(): VideoJobStatus {
  val ok = optBoolean("ok", false)
  val resultBase64 = optString("resultBase64", "")
  val result = if (resultBase64.isBlank()) {
    null
  } else {
    ProcessResult(
      ok = true,
      resultBytes = Base64.decode(resultBase64, Base64.DEFAULT),
      mimeType = optString("mimeType", "video/mp4"),
      resultPath = optString("resultPath", ""),
      message = optString("message", optString("progress", "")),
      error = null,
    )
  }
  return VideoJobStatus(
    ok = ok,
    jobId = optString("jobId", ""),
    state = optString("state", if (ok) "running" else "failed"),
    progress = optString("progress", ""),
    logs = optJSONArray("logs").toStringList(),
    result = result,
    error = optString("error", "").ifBlank { if (ok) null else toString(2) },
    resultPath = optString("resultPath", ""),
    mimeType = optString("mimeType", "video/mp4"),
  )
}

private fun FaceForgeSettings.toJson(): JSONObject =
  JSONObject()
    .put("sourceMode", sourceMode)
    .put("faceModelName", faceModelName)
    .put("swapModel", swapModel)
    .put("swapStrength", swapStrength.toDouble())
    .put("faceIndex", faceIndex)
    .put("keepOriginalEyes", keepOriginalEyes)
    .put("preserveObstructions", preserveObstructions)
    .put("retargetEyeMotion", retargetEyeMotion)
    .put("eyeMotionStrength", eyeMotionStrength.toDouble())
    .put("enableRestore", enableRestore)
    .put("restoreModel", restoreModel)
    .put("fidelity", fidelity.toDouble())
    .put("blendMode", blendMode)
    .put("colourMatchStrength", colourMatchStrength.toDouble())
    .put("sharpenStrength", sharpenStrength.toDouble())
    .put("useTextureBank", useTextureBank)
    .put("textureTransferStrength", textureTransferStrength.toDouble())
    .put("videoSwapAll", videoSwapAll)
    .put("videoTargetIndexes", videoTargetIndexes)
    .put("genderFilter", genderFilter)
    .put("restoreVisibility", restoreVisibility.toDouble())
    .put("encoder", encoder)
    .put("crf", crf)
    .put("videoBackend", videoBackend)
    .put("lowVramMode", lowVramMode)
    .put("outputName", outputName)
    .put("staticExpressionEnabled", staticExpressionEnabled)
    .put(
      "personAssignments",
      JSONArray().apply {
        personAssignments.forEach { assignment ->
          put(
            JSONObject()
              .put("slotId", assignment.slotId)
              .put("modelName", assignment.modelName)
              .put("similarityThreshold", assignment.similarityThreshold.toDouble()),
          )
        }
      },
    )

fun FaceForgeSettings.toJsonString(): String = toJson().toString()

private fun ByteArray.toBase64(): String = Base64.encodeToString(this, Base64.NO_WRAP)

private fun org.json.JSONArray?.toStringList(): List<String> {
  if (this == null) return emptyList()
  return List(length()) { index -> optString(index) }.filter { it.isNotBlank() }
}
