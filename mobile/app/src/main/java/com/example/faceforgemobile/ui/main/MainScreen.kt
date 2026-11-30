package com.example.faceforgemobile.ui.main

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.faceforgemobile.data.BridgeStatus
import com.example.faceforgemobile.data.BridgeJob
import com.example.faceforgemobile.data.FaceForgeSettings
import com.example.faceforgemobile.data.FaceForgeBridgeClient
import com.example.faceforgemobile.data.ProcessResult
import com.example.faceforgemobile.data.DetectedPerson
import com.example.faceforgemobile.data.PersonAssignment
import com.example.faceforgemobile.data.VideoJobService
import com.example.faceforgemobile.data.toJsonString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import org.json.JSONObject
import org.json.JSONArray

private const val DEFAULT_LAPTOP_IP = "10.0.0.70"
private const val OLD_LAPTOP_IP = "10.20.134.212"
private const val DEFAULT_PORT = "8777"
private const val PREFS = "forgeupscale_settings_10_20_134_212"
private const val KEY_IP = "laptop_ip"
private const val KEY_PORT = "helper_port"
private const val KEY_ACTIVE_VIDEO_JOB = "active_video_job"
private const val KEY_ACTIVE_UPSCALE_VIDEO_JOB = "active_upscale_video_job"
private const val KEY_SERVICE_MESSAGE = "video_service_message"
private const val KEY_SERVICE_TITLE = "video_service_title"
private const val KEY_ACTIVE_JOB_IDS = "active_job_ids"
private const val KEY_ACTIVE_TASK_COUNT = "active_task_count"
private const val KEY_LAST_STATUS_TEXT = "last_status_text"
private const val KEY_LAST_REACHABLE = "last_reachable"
private const val KEY_SERVICE_HEARTBEAT = "service_heartbeat"
private const val KEY_CANCEL_REQUESTED_AT = "cancel_requested_at"
private const val KEY_IMAGE_RESULT_FILE = "image_result_file"
private const val KEY_IMAGE_BEFORE_FILE = "image_before_file"
private const val KEY_IMAGE_RESULT_MIME = "image_result_mime"
private const val KEY_IMAGE_RESULT_PATH = "image_result_path"
private const val KEY_IMAGE_RESULT_TOKEN = "image_result_token"
private const val KEY_PROCESSING_SETTINGS = "processing_settings"
private const val KEY_UPSCALE_SETTINGS = "upscale_settings"
private const val KEY_AUTO_SAVED_JOB_IDS = "auto_saved_job_ids"
private const val KEY_AUTO_SAVE_CUTOFF = "auto_save_cutoff"
private const val KEY_VIDEO_PEOPLE_JSON = "video_people_json"
private const val KEY_VIDEO_PEOPLE_TOKEN = "video_people_token"
private const val KEY_RESULT_KIND = "last_result_kind"
private const val KEY_STATIC_EXPRESSION_URI = "static_expression_uri"

private val Ink = Color(0xFF070B16)
private val Ink2 = Color(0xFF0A1020)
private val Panel = Color(0xFF10182A)
private val Panel2 = Color(0xFF151F35)
private val Stroke = Color(0xFF202D45)
private val Purple = Color(0xFF8A3FFC)
private val Purple2 = Color(0xFF5A1FD6)
private val Glow = Color(0xFFB86DFF)
private val Green = Color(0xFF22D36B)
private val GreenSoft = Color(0xFF14351F)
private val Amber = Color(0xFFFFC247)
private val Red = Color(0xFFFF5A66)
private val TextMain = Color(0xFFF5F7FB)
private val Muted = Color(0xFF9AA8BE)

private enum class Mode { Swap, Video, Upscale, Settings, Jobs }

@Composable
fun MainScreen(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
  val savedSettings = remember {
    runCatching { JSONObject(prefs.getString(KEY_PROCESSING_SETTINGS, "{}").orEmpty()) }.getOrElse { JSONObject() }
  }
  val savedUpscaleSettings = remember {
    runCatching { JSONObject(prefs.getString(KEY_UPSCALE_SETTINGS, "{}").orEmpty()) }.getOrElse { JSONObject() }
  }
  var laptopIp by remember {
    val savedIp = prefs.getString(KEY_IP, DEFAULT_LAPTOP_IP).orEmpty()
    mutableStateOf(if (savedIp.isBlank() || savedIp == OLD_LAPTOP_IP) DEFAULT_LAPTOP_IP else savedIp)
  }
  var portText by remember { mutableStateOf(prefs.getString(KEY_PORT, DEFAULT_PORT) ?: DEFAULT_PORT) }
  var draftIp by remember { mutableStateOf(laptopIp) }
  var draftPort by remember { mutableStateOf(portText) }
  var mode by remember { mutableStateOf(Mode.Swap) }
  var settingsReturnMode by remember { mutableStateOf(Mode.Swap) }
  val cachedReachable = remember { prefs.getBoolean(KEY_LAST_REACHABLE, false) }
  val cachedActive = remember {
    prefs.getInt(KEY_ACTIVE_TASK_COUNT, 0) > 0 ||
      prefs.getStringSet(KEY_ACTIVE_JOB_IDS, emptySet()).orEmpty().isNotEmpty()
  }
  var status by remember { mutableStateOf(BridgeStatus(cachedReachable, false, false, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), "Restoring")) }
  var statusText by remember { mutableStateOf(prefs.getString(KEY_LAST_STATUS_TEXT, "Checking WiFi bridge").orEmpty()) }
  var busy by remember { mutableStateOf(cachedActive) }
  var progressLabel by remember { mutableStateOf(prefs.getString(KEY_SERVICE_TITLE, "Preparing").orEmpty()) }
  var sourceUri by remember { mutableStateOf<Uri?>(null) }
  var targetUri by remember { mutableStateOf<Uri?>(null) }
  var videoUri by remember { mutableStateOf<Uri?>(null) }
  var upscaleUri by remember { mutableStateOf<Uri?>(null) }
  var upscaleVideoUri by remember { mutableStateOf<Uri?>(null) }
  var cropSize by remember { mutableIntStateOf(savedUpscaleSettings.optInt("cropSize", 224)) }
  var useMask by remember { mutableStateOf(savedUpscaleSettings.optBoolean("useMask", false)) }
  var upscaleAfterSwap by remember { mutableStateOf(savedUpscaleSettings.optBoolean("upscaleAfterSwap", false)) }
  var upscaleScale by remember { mutableIntStateOf(savedUpscaleSettings.optInt("upscaleScale", 2)) }
  var faceStrength by remember { mutableFloatStateOf(savedUpscaleSettings.optDouble("faceStrength", 0.5).toFloat()) }
  var upscaleInputMode by remember { mutableStateOf(savedUpscaleSettings.optString("upscaleInputMode", "image")) }
  var temporalSmooth by remember { mutableFloatStateOf(savedUpscaleSettings.optDouble("temporalSmooth", 0.35).toFloat()) }
  var upscalePreset by remember { mutableStateOf(savedUpscaleSettings.optString("upscalePreset", "Balanced Fast")) }
  var sourceMode by remember { mutableStateOf(savedSettings.optString("sourceMode", "photo")) }
  var selectedFaceModel by remember { mutableStateOf(savedSettings.optString("faceModelName", "")) }
  var swapModel by remember { mutableStateOf(savedSettings.optString("swapModel", "inswapper_128 - Standard (fast)")) }
  var swapStrength by remember { mutableFloatStateOf(savedSettings.optDouble("swapStrength", 1.0).toFloat()) }
  var faceIndex by remember { mutableStateOf(savedSettings.optString("faceIndex", "0")) }
  var keepOriginalEyes by remember { mutableStateOf(savedSettings.optBoolean("keepOriginalEyes", true)) }
  var preserveObstructions by remember { mutableStateOf(savedSettings.optBoolean("preserveObstructions", false)) }
  var retargetEyeMotion by remember { mutableStateOf(savedSettings.optBoolean("retargetEyeMotion", false)) }
  var staticExpressionEnabled by remember { mutableStateOf(savedSettings.optBoolean("staticExpressionEnabled", false)) }
  var staticExpressionUri by remember {
    mutableStateOf(prefs.getString(KEY_STATIC_EXPRESSION_URI, "").orEmpty().takeIf(String::isNotBlank)?.let(Uri::parse))
  }
  var eyeMotionStrength by remember { mutableFloatStateOf(savedSettings.optDouble("eyeMotionStrength", 0.85).toFloat()) }
  var enableRestore by remember { mutableStateOf(savedSettings.optBoolean("enableRestore", true)) }
  var restoreModel by remember { mutableStateOf(savedSettings.optString("restoreModel", "CodeFormer (Best Quality)")) }
  var fidelity by remember { mutableFloatStateOf(savedSettings.optDouble("fidelity", 0.75).toFloat()) }
  var blendMode by remember { mutableStateOf(savedSettings.optString("blendMode", "CodeFormer - sharpen and enhance (may remove wrinkles)")) }
  var colourMatchStrength by remember { mutableFloatStateOf(savedSettings.optDouble("colourMatchStrength", 0.8).toFloat()) }
  var sharpenStrength by remember { mutableFloatStateOf(savedSettings.optDouble("sharpenStrength", 0.3).toFloat()) }
  var useTextureBank by remember { mutableStateOf(savedSettings.optBoolean("useTextureBank", false)) }
  var textureTransferStrength by remember { mutableFloatStateOf(savedSettings.optDouble("textureTransferStrength", 0.35).toFloat()) }
  var videoSwapAll by remember { mutableStateOf(savedSettings.optBoolean("videoSwapAll", false)) }
  var videoTargetIndexes by remember { mutableStateOf(savedSettings.optString("videoTargetIndexes", "0")) }
  var genderFilter by remember {
    mutableStateOf(savedSettings.optString("genderFilter", "Any gender").replace("All faces", "Any gender"))
  }
  var restoreVisibility by remember { mutableFloatStateOf(savedSettings.optDouble("restoreVisibility", 1.0).toFloat()) }
  var encoder by remember { mutableStateOf(savedSettings.optString("encoder", "libx264 (best compatibility)")) }
  var crf by remember { mutableIntStateOf(savedSettings.optInt("crf", 18)) }
  var videoBackend by remember { mutableStateOf(savedSettings.optString("videoBackend", "Automatic")) }
  var lowVramMode by remember { mutableStateOf(savedSettings.optBoolean("lowVramMode", false)) }
  var outputName by remember { mutableStateOf(savedSettings.optString("outputName", "")) }
  var videoPeople by remember { mutableStateOf<List<DetectedPerson>>(emptyList()) }
  var personModels by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
  var videoPeopleToken by remember { mutableLongStateOf(0L) }
  var compareBeforeBytes by remember { mutableStateOf<ByteArray?>(null) }
  var resultBytes by remember { mutableStateOf<ByteArray?>(null) }
  var resultMime by remember { mutableStateOf("image/png") }
  var resultPath by remember { mutableStateOf("") }
  var message by remember { mutableStateOf(prefs.getString(KEY_SERVICE_MESSAGE, "").orEmpty()) }
  var activeVideoJobId by remember { mutableStateOf(prefs.getString(KEY_ACTIVE_VIDEO_JOB, "") ?: "") }
  var activeUpscaleVideoJobId by remember { mutableStateOf(prefs.getString(KEY_ACTIVE_UPSCALE_VIDEO_JOB, "") ?: "") }
  var completedJobId by remember { mutableStateOf("") }
  var bridgeJobs by remember { mutableStateOf<List<BridgeJob>>(emptyList()) }
  var savedJobIds by remember { mutableStateOf(prefs.getStringSet(KEY_AUTO_SAVED_JOB_IDS, emptySet()).orEmpty()) }
  val attemptedAutoSaveIds = remember { mutableSetOf<String>() }
  val autoSaveCutoff = remember {
    prefs.getLong(KEY_AUTO_SAVE_CUTOFF, 0L).takeIf { it > 0L }
      ?: ((System.currentTimeMillis() / 1000L) - 6L * 60L * 60L).also {
        prefs.edit().putLong(KEY_AUTO_SAVE_CUTOFF, it).apply()
      }
  }
  var videoProgress by remember { mutableStateOf(prefs.getString(KEY_SERVICE_MESSAGE, "").orEmpty()) }
  var videoLogs by remember { mutableStateOf<List<String>>(emptyList()) }
  var imageResultToken by remember { mutableLongStateOf(0L) }
  val scope = rememberCoroutineScope()
  val queuedVideoJobs = bridgeJobs.count {
    (it.state == "queued" || it.state == "running") && it.kind in setOf("video_swap", "video_upscale")
  }
  val queuedImageSwapJobs = bridgeJobs.count {
    (it.state == "queued" || it.state == "running") && it.kind == "image_swap"
  }

  fun client() = FaceForgeBridgeClient(laptopIp.trim(), portText.toIntOrNull() ?: 8777)
  fun clearImageResultPreview() {
    resultBytes = null
    compareBeforeBytes = null
    prefs.edit()
      .putString(KEY_RESULT_KIND, "video")
      .remove(KEY_IMAGE_RESULT_FILE)
      .remove(KEY_IMAGE_BEFORE_FILE)
      .remove(KEY_IMAGE_RESULT_PATH)
      .remove(KEY_IMAGE_RESULT_TOKEN)
      .apply()
  }
  fun currentSettings() =
    FaceForgeSettings(
      sourceMode = sourceMode,
      faceModelName = selectedFaceModel,
      swapModel = swapModel,
      swapStrength = swapStrength,
      faceIndex = faceIndex,
      keepOriginalEyes = keepOriginalEyes,
      preserveObstructions = preserveObstructions,
      retargetEyeMotion = retargetEyeMotion,
      eyeMotionStrength = eyeMotionStrength,
      enableRestore = enableRestore,
      restoreModel = restoreModel,
      fidelity = fidelity,
      blendMode = blendMode,
      colourMatchStrength = colourMatchStrength,
      sharpenStrength = sharpenStrength,
      useTextureBank = useTextureBank,
      textureTransferStrength = textureTransferStrength,
      videoSwapAll = videoSwapAll,
      videoTargetIndexes = videoTargetIndexes,
      genderFilter = genderFilter,
      restoreVisibility = restoreVisibility,
      encoder = encoder,
      crf = crf,
      videoBackend = videoBackend,
      lowVramMode = lowVramMode,
      outputName = outputName,
      staticExpressionEnabled = staticExpressionEnabled,
      personAssignments = if (staticExpressionEnabled) emptyList() else videoPeople.map { person ->
        PersonAssignment(person.slotId, personModels[person.slotId].orEmpty())
      },
    )

  LaunchedEffect(
    sourceMode, selectedFaceModel, swapModel, swapStrength, faceIndex,
    keepOriginalEyes, preserveObstructions, retargetEyeMotion, eyeMotionStrength,
    enableRestore, restoreModel, fidelity, blendMode, colourMatchStrength,
    sharpenStrength, useTextureBank, textureTransferStrength, videoSwapAll,
    videoTargetIndexes, genderFilter, restoreVisibility, encoder, crf, videoBackend,
    lowVramMode, outputName, staticExpressionEnabled,
  ) {
    prefs.edit().putString(KEY_PROCESSING_SETTINGS, currentSettings().toJsonString()).apply()
  }

  LaunchedEffect(
    cropSize, useMask, upscaleAfterSwap, upscaleScale, faceStrength,
    upscaleInputMode, temporalSmooth, upscalePreset,
  ) {
    val saved = JSONObject()
      .put("cropSize", cropSize)
      .put("useMask", useMask)
      .put("upscaleAfterSwap", upscaleAfterSwap)
      .put("upscaleScale", upscaleScale)
      .put("faceStrength", faceStrength.toDouble())
      .put("upscaleInputMode", upscaleInputMode)
      .put("temporalSmooth", temporalSmooth.toDouble())
      .put("upscalePreset", upscalePreset)
    prefs.edit().putString(KEY_UPSCALE_SETTINGS, saved.toString()).apply()
  }

  fun refresh() {
    scope.launch {
      val next = withContext(Dispatchers.IO) { client().status() }
      status = next
      if (selectedFaceModel.isBlank() && next.faceModels.isNotEmpty()) selectedFaceModel = next.faceModels.first()
      if (next.swapModels.isNotEmpty() && swapModel !in next.swapModels) swapModel = next.swapModels.first()
      if (next.restoreModels.isNotEmpty() && restoreModel !in next.restoreModels) restoreModel = next.restoreModels.first()
      if (next.blendModes.isNotEmpty() && blendMode !in next.blendModes) blendMode = next.blendModes.first()
      if (next.videoBackends.isNotEmpty() && videoBackend !in next.videoBackends) videoBackend = next.videoBackends.first()
      statusText = when {
        !next.reachable -> "WiFi bridge offline"
        next.simswapReady && next.upscaleReady -> "WiFi Save Active"
        next.simswapReady -> "FaceSwap ready"
        next.upscaleReady -> "Upscale ready"
        else -> "Bridge online, models missing"
      }
      prefs.edit()
        .putString(KEY_LAST_STATUS_TEXT, statusText)
        .putBoolean(KEY_LAST_REACHABLE, next.reachable)
        .apply()
    }
  }

  fun refreshJobs() {
    scope.launch {
      bridgeJobs = withContext(Dispatchers.IO) { client().listJobs() }
    }
  }

  val sourcePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    uri?.let { persistReadPermission(context, it); sourceUri = it }
  }
  val expressionPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    uri?.let {
      persistReadPermission(context, it)
      staticExpressionUri = it
      prefs.edit().putString(KEY_STATIC_EXPRESSION_URI, it.toString()).apply()
    }
  }
  val targetPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    uri?.let { persistReadPermission(context, it); targetUri = it }
  }
  val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    uri?.let {
      persistReadPermission(context, it)
      videoUri = it
      videoPeople = emptyList()
      personModels = emptyMap()
      prefs.edit().remove(KEY_VIDEO_PEOPLE_JSON).remove(KEY_VIDEO_PEOPLE_TOKEN).apply()
    }
  }
  val upscalePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    uri?.let { persistReadPermission(context, it); upscaleUri = it }
  }
  val upscaleVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    uri?.let { persistReadPermission(context, it); upscaleVideoUri = it }
  }

  LaunchedEffect(laptopIp, portText) {
    refresh()
    refreshJobs()
  }

  LaunchedEffect(Unit) {
    while (true) {
      val swapJob = prefs.getString(KEY_ACTIVE_VIDEO_JOB, "").orEmpty()
      val upscaleJob = prefs.getString(KEY_ACTIVE_UPSCALE_VIDEO_JOB, "").orEmpty()
      val serviceMessage = prefs.getString(KEY_SERVICE_MESSAGE, "").orEmpty()
      val serviceTitle = prefs.getString(KEY_SERVICE_TITLE, "").orEmpty()
      val activeTaskCount = prefs.getInt(KEY_ACTIVE_TASK_COUNT, 0)
      val activeJobIds = prefs.getStringSet(KEY_ACTIVE_JOB_IDS, emptySet()).orEmpty()
      val nextImageToken = prefs.getLong(KEY_IMAGE_RESULT_TOKEN, 0L)
      if (nextImageToken > imageResultToken && prefs.getString(KEY_RESULT_KIND, "image") != "video") {
        val resultFile = prefs.getString(KEY_IMAGE_RESULT_FILE, "").orEmpty()
        val beforeFile = prefs.getString(KEY_IMAGE_BEFORE_FILE, "").orEmpty()
        resultBytes = withContext(Dispatchers.IO) { java.io.File(resultFile).takeIf { it.isFile }?.readBytes() }
        compareBeforeBytes = withContext(Dispatchers.IO) { java.io.File(beforeFile).takeIf { it.isFile }?.readBytes() }
        resultMime = prefs.getString(KEY_IMAGE_RESULT_MIME, "image/png").orEmpty()
        resultPath = prefs.getString(KEY_IMAGE_RESULT_PATH, "").orEmpty()
        completedJobId = ""
        imageResultToken = nextImageToken
        busy = false
      }
      val nextPeopleToken = prefs.getLong(KEY_VIDEO_PEOPLE_TOKEN, 0L)
      if (nextPeopleToken > videoPeopleToken) {
        val parsedPeople = parseDetectedPeople(prefs.getString(KEY_VIDEO_PEOPLE_JSON, "[]").orEmpty())
        videoPeople = parsedPeople
        personModels = parsedPeople.associate { person ->
          person.slotId to personModels[person.slotId].orEmpty().ifBlank { selectedFaceModel }
        }
        videoPeopleToken = nextPeopleToken
      }
      if (activeVideoJobId.isBlank() && swapJob.isNotBlank()) activeVideoJobId = swapJob
      if (activeUpscaleVideoJobId.isBlank() && upscaleJob.isNotBlank()) activeUpscaleVideoJobId = upscaleJob
      if (serviceTitle.isNotBlank()) progressLabel = serviceTitle
      if (activeTaskCount > 0 || activeJobIds.isNotEmpty()) busy = true
      if (serviceMessage.isNotBlank() && resultBytes == null) {
        message = serviceMessage
        videoProgress = serviceMessage
        if (serviceMessage.startsWith("Error:") && activeVideoJobId.isBlank() && activeUpscaleVideoJobId.isBlank() && swapJob.isBlank() && upscaleJob.isBlank()) {
          busy = false
        }
      }
      delay(1500)
    }
  }

  LaunchedEffect(laptopIp, portText) {
    while (true) {
      val jobs = withContext(Dispatchers.IO) { client().listJobs() }
      bridgeJobs = jobs
      val newestVideoCompletion = jobs
        .filter { it.state == "done" && (it.kind == "video_swap" || it.kind == "video_upscale") }
        .maxOfOrNull { it.completedAt * 1000L } ?: 0L
      if (newestVideoCompletion > prefs.getLong(KEY_IMAGE_RESULT_TOKEN, 0L) && resultBytes != null) {
        clearImageResultPreview()
      }
      savedJobIds = prefs.getStringSet(KEY_AUTO_SAVED_JOB_IDS, emptySet()).orEmpty()
      val serviceManagedIds = prefs.getStringSet(KEY_ACTIVE_JOB_IDS, emptySet()).orEmpty()
      val recoverable = jobs.firstOrNull { job ->
        job.state == "done" &&
          job.kind in setOf("video_swap", "video_upscale") &&
          job.completedAt >= autoSaveCutoff &&
          job.jobId !in savedJobIds &&
          job.jobId !in serviceManagedIds &&
          attemptedAutoSaveIds.add(job.jobId)
      }
      if (recoverable != null) {
        val saveMessage = withContext(Dispatchers.IO) { saveRemoteOutput(context, client(), recoverable) }
        if (saveMessage.startsWith("Saved to ")) {
          savedJobIds = savedJobIds + recoverable.jobId
          prefs.edit().putStringSet(KEY_AUTO_SAVED_JOB_IDS, savedJobIds).apply()
        }
        message = saveMessage
      }
      val active = jobs.firstOrNull { it.state == "running" } ?: jobs.firstOrNull { it.state == "queued" }
      if (active != null) {
        busy = true
        progressLabel = when (active.kind) {
          "video_upscale" -> "Video Upscale"
          "image_swap" -> "Image FaceSwap"
          else -> "Video FaceSwap"
        }
        videoProgress = active.progress.ifBlank { active.state }
        message = videoProgress
      } else {
        val heartbeat = prefs.getLong(KEY_SERVICE_HEARTBEAT, 0L)
        val serviceIsFresh = heartbeat > 0L && System.currentTimeMillis() - heartbeat < 10L * 60L * 1000L
        if (status.reachable && !serviceIsFresh) {
          prefs.edit()
            .remove(KEY_ACTIVE_VIDEO_JOB)
            .remove(KEY_ACTIVE_UPSCALE_VIDEO_JOB)
            .remove(KEY_ACTIVE_JOB_IDS)
            .putInt(KEY_ACTIVE_TASK_COUNT, 0)
            .apply()
          activeVideoJobId = ""
          activeUpscaleVideoJobId = ""
          busy = false
        } else if (
          prefs.getInt(KEY_ACTIVE_TASK_COUNT, 0) == 0 &&
          prefs.getStringSet(KEY_ACTIVE_JOB_IDS, emptySet()).orEmpty().isEmpty()
        ) {
          busy = false
        }
      }
      delay(2000)
    }
  }

  LaunchedEffect(activeVideoJobId, laptopIp, portText) {
    val jobId = activeVideoJobId
    if (jobId.isBlank()) return@LaunchedEffect
    busy = true
    progressLabel = "Video FaceSwap"
    while (activeVideoJobId == jobId) {
      val status = withContext(Dispatchers.IO) { client().videoJobStatus(jobId, fetchResult = false) }
      videoProgress = status.progress.ifBlank { status.state }
      videoLogs = status.logs
      message = buildVideoMessage(videoProgress, videoLogs)
      when (status.state) {
        "done" -> {
          completedJobId = jobId
          resultMime = status.mimeType
          resultPath = status.resultPath
          message = buildVideoMessage("Video swap complete. Ready to save.", videoLogs)
          busy = false
          activeVideoJobId = ""
          prefs.edit().remove(KEY_ACTIVE_VIDEO_JOB).apply()
          return@LaunchedEffect
        }
        "failed" -> {
          message = "Error: ${status.error ?: status.progress.ifBlank { "Video swap failed." }}"
          busy = false
          activeVideoJobId = ""
          prefs.edit().remove(KEY_ACTIVE_VIDEO_JOB).apply()
          return@LaunchedEffect
        }
        "canceled" -> {
          message = "Canceled"
          busy = false
          activeVideoJobId = ""
          prefs.edit().remove(KEY_ACTIVE_VIDEO_JOB).apply()
          return@LaunchedEffect
        }
      }
      delay(2500)
    }
  }

  LaunchedEffect(activeUpscaleVideoJobId, laptopIp, portText) {
    val jobId = activeUpscaleVideoJobId
    if (jobId.isBlank()) return@LaunchedEffect
    busy = true
    progressLabel = "Video Upscale"
    while (activeUpscaleVideoJobId == jobId) {
      val status = withContext(Dispatchers.IO) { client().videoJobStatus(jobId, fetchResult = false) }
      videoProgress = status.progress.ifBlank { status.state }
      videoLogs = status.logs
      message = buildVideoMessage(videoProgress, videoLogs)
      when (status.state) {
        "done" -> {
          completedJobId = jobId
          resultMime = status.mimeType
          resultPath = status.resultPath
          message = buildVideoMessage("Video upscale complete. Ready to save.", videoLogs)
          busy = false
          activeUpscaleVideoJobId = ""
          prefs.edit().remove(KEY_ACTIVE_UPSCALE_VIDEO_JOB).apply()
          return@LaunchedEffect
        }
        "failed" -> {
          message = "Error: ${status.error ?: status.progress.ifBlank { "Video upscale failed." }}"
          busy = false
          activeUpscaleVideoJobId = ""
          prefs.edit().remove(KEY_ACTIVE_UPSCALE_VIDEO_JOB).apply()
          return@LaunchedEffect
        }
        "canceled" -> {
          message = "Canceled"
          busy = false
          activeUpscaleVideoJobId = ""
          prefs.edit().remove(KEY_ACTIVE_UPSCALE_VIDEO_JOB).apply()
          return@LaunchedEffect
        }
      }
      delay(2500)
    }
  }

  Scaffold(containerColor = Ink) { padding ->
    Box(
      modifier
        .fillMaxSize()
        .background(Brush.verticalGradient(listOf(Color(0xFF0E1424), Ink)))
        .padding(padding)
    ) {
      Column(
        Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Header(
          statusText = statusText,
          laptopIp = laptopIp,
          reachable = status.reachable,
          onSettings = {
            draftIp = laptopIp
            draftPort = portText
            settingsReturnMode = mode
            mode = Mode.Settings
          },
        )
        WifiCard(statusText, laptopIp, status.reachable, onClick = { refresh() })

        when (mode) {
          Mode.Swap -> SwapStudio(
            sourceUri = sourceUri,
            targetUri = targetUri,
            sourceMode = sourceMode,
            faceModelName = selectedFaceModel,
            upscaleAfterSwap = upscaleAfterSwap,
            upscaleScale = upscaleScale,
            faceStrength = faceStrength,
            busy = busy,
            queueCount = queuedImageSwapJobs,
            onPickSource = { sourcePicker.launch(arrayOf("image/*")) },
            onPickTarget = { targetPicker.launch(arrayOf("image/*")) },
            onOpenSettings = {
              draftIp = laptopIp
              draftPort = portText
              settingsReturnMode = Mode.Swap
              mode = Mode.Settings
            },
            onUpscaleAfter = { upscaleAfterSwap = it },
            onScale = { upscaleScale = it },
            onStrength = { faceStrength = it },
            onRun = {
              val source = sourceUri
              val target = targetUri
              if (target == null || (sourceMode == "photo" && source == null)) {
                message = if (sourceMode == "model") "Choose a target image." else "Choose both a source face and target image."
                return@SwapStudio
              }
              busy = true
              progressLabel = if (upscaleAfterSwap) "Swapping, then upscaling" else "Swapping faces"
              message = "Sending images to FaceForge over WiFi..."
              resultBytes = null
              completedJobId = ""
              resultPath = ""
              ContextCompat.startForegroundService(
                context,
                Intent(context, VideoJobService::class.java)
                  .putExtra(VideoJobService.EXTRA_KIND, VideoJobService.KIND_IMAGE_SWAP)
                  .putExtra(VideoJobService.EXTRA_IP, laptopIp.trim())
                  .putExtra(VideoJobService.EXTRA_PORT, portText.toIntOrNull() ?: 8777)
                  .putExtra(VideoJobService.EXTRA_TARGET_URI, target.toString())
                  .putExtra(VideoJobService.EXTRA_SOURCE_URI, if (sourceMode == "photo") source?.toString().orEmpty() else "")
                  .putExtra(VideoJobService.EXTRA_SETTINGS_JSON, currentSettings().toJsonString())
                  .putExtra(VideoJobService.EXTRA_UPSCALE_AFTER, upscaleAfterSwap)
                  .putExtra(VideoJobService.EXTRA_SCALE, upscaleScale)
                  .putExtra(VideoJobService.EXTRA_FACE_STRENGTH, faceStrength)
                  .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
              )
            },
          )

          Mode.Video -> VideoStudio(
            videoUri = videoUri,
            sourceUri = sourceUri,
            sourceMode = sourceMode,
            faceModelName = selectedFaceModel,
            videoSwapAll = videoSwapAll,
            videoTargetIndexes = videoTargetIndexes,
            genderFilter = genderFilter,
            videoBackend = videoBackend,
            staticExpressionEnabled = staticExpressionEnabled,
            staticExpressionUri = staticExpressionUri,
            detectedPeople = videoPeople,
            personModels = personModels,
            availableModels = status.faceModels,
            busy = busy,
            queueCount = queuedVideoJobs,
            onPickVideo = { videoPicker.launch(arrayOf("video/*")) },
            onPickSource = { sourcePicker.launch(arrayOf("image/*")) },
            onPickExpression = { expressionPicker.launch(arrayOf("image/*")) },
            onExpressionMode = { enabled ->
              staticExpressionEnabled = enabled
              if (enabled) {
                keepOriginalEyes = false
                retargetEyeMotion = false
                videoSwapAll = false
                genderFilter = "Any gender"
                videoTargetIndexes = videoTargetIndexes.substringBefore(',').filter(Char::isDigit).ifBlank { "0" }
                personModels = emptyMap()
              }
            },
            onClearExpression = {
              staticExpressionUri = null
              prefs.edit().remove(KEY_STATIC_EXPRESSION_URI).apply()
            },
            onOpenSettings = {
              draftIp = laptopIp
              draftPort = portText
              settingsReturnMode = Mode.Video
              mode = Mode.Settings
            },
            onAnalyzePeople = {
              val video = videoUri ?: return@VideoStudio
              busy = true
              progressLabel = "Scanning people"
              videoProgress = "Uploading video for person detection..."
              message = videoProgress
              ContextCompat.startForegroundService(
                context,
                Intent(context, VideoJobService::class.java)
                  .putExtra(VideoJobService.EXTRA_KIND, VideoJobService.KIND_ANALYZE)
                  .putExtra(VideoJobService.EXTRA_IP, laptopIp.trim())
                  .putExtra(VideoJobService.EXTRA_PORT, portText.toIntOrNull() ?: 8777)
                  .putExtra(VideoJobService.EXTRA_VIDEO_URI, video.toString())
                  .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
              )
            },
            onAssignModel = { slotId, modelName -> personModels = personModels + (slotId to modelName) },
            onAssignAll = { modelName -> personModels = videoPeople.associate { it.slotId to modelName } },
            onRun = {
              val video = videoUri
              if (video == null || (videoPeople.isEmpty() && sourceMode == "photo" && sourceUri == null) || (staticExpressionEnabled && staticExpressionUri == null)) {
                message = when {
                  video == null -> "Choose a target video."
                  sourceMode == "photo" && sourceUri == null -> "Choose a source face."
                  staticExpressionEnabled && staticExpressionUri == null -> "Choose an expression reference."
                  else -> "Complete the required inputs."
                }
                return@VideoStudio
              }
              busy = true
              progressLabel = "Swapping video"
              message = "Uploading video to FaceForge over WiFi..."
              videoProgress = "Uploading video to FaceForge over WiFi..."
              videoLogs = emptyList()
              clearImageResultPreview()
              completedJobId = ""
              resultPath = ""
              prefs.edit().putString(KEY_SERVICE_MESSAGE, "Adding video to FaceSwap queue...").apply()
              ContextCompat.startForegroundService(
                context,
                Intent(context, VideoJobService::class.java)
                  .putExtra(VideoJobService.EXTRA_KIND, VideoJobService.KIND_SWAP)
                  .putExtra(VideoJobService.EXTRA_IP, laptopIp.trim())
                  .putExtra(VideoJobService.EXTRA_PORT, portText.toIntOrNull() ?: 8777)
                  .putExtra(VideoJobService.EXTRA_VIDEO_URI, video.toString())
                  .putExtra(VideoJobService.EXTRA_SOURCE_URI, if (sourceMode == "photo") sourceUri?.toString().orEmpty() else "")
                  .putExtra(VideoJobService.EXTRA_EXPRESSION_URI, if (staticExpressionEnabled) staticExpressionUri?.toString().orEmpty() else "")
                  .putExtra(VideoJobService.EXTRA_SETTINGS_JSON, currentSettings().toJsonString())
                  .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
              )
            },
          )

          Mode.Upscale -> UpscaleStudio(
            imageUri = upscaleUri,
            videoUri = upscaleVideoUri,
            inputMode = upscaleInputMode,
            upscaleScale = upscaleScale,
            faceStrength = faceStrength,
            temporalSmooth = temporalSmooth,
            preset = upscalePreset,
            busy = busy,
            queueCount = queuedVideoJobs,
            onPick = { upscalePicker.launch(arrayOf("image/*")) },
            onPickVideo = { upscaleVideoPicker.launch(arrayOf("video/*")) },
            onInputMode = { upscaleInputMode = it },
            onScale = { upscaleScale = it },
            onStrength = { faceStrength = it },
            onTemporalSmooth = { temporalSmooth = it },
            onPreset = { upscalePreset = it },
            onRun = {
              val image = upscaleUri
              val video = upscaleVideoUri
              if (upscaleInputMode == "video" && video == null) {
                message = "Choose a video to upscale."
                return@UpscaleStudio
              }
              if (upscaleInputMode == "image" && image == null) {
                message = "Choose an image to upscale."
                return@UpscaleStudio
              }
              busy = true
              progressLabel = if (upscaleInputMode == "video") "Video Upscale" else "Enhancing quality"
              message = if (upscaleInputMode == "video") "Uploading video to AI Upscale over WiFi..." else "Sending image to AI Upscale over WiFi..."
              videoProgress = message
              videoLogs = emptyList()
              resultBytes = null
              completedJobId = ""
              resultPath = ""
              scope.launch {
                if (upscaleInputMode == "video" && video != null) {
                  clearImageResultPreview()
                  prefs.edit().putString(KEY_SERVICE_MESSAGE, "Adding video to upscale queue...").apply()
                  ContextCompat.startForegroundService(
                    context,
                    Intent(context, VideoJobService::class.java)
                      .putExtra(VideoJobService.EXTRA_KIND, VideoJobService.KIND_UPSCALE)
                      .putExtra(VideoJobService.EXTRA_IP, laptopIp.trim())
                      .putExtra(VideoJobService.EXTRA_PORT, portText.toIntOrNull() ?: 8777)
                      .putExtra(VideoJobService.EXTRA_VIDEO_URI, video.toString())
                      .putExtra(VideoJobService.EXTRA_SCALE, upscaleScale)
                      .putExtra(VideoJobService.EXTRA_FACE_STRENGTH, faceStrength)
                      .putExtra(VideoJobService.EXTRA_TEMPORAL_SMOOTH, temporalSmooth)
                      .putExtra(VideoJobService.EXTRA_UPSCALE_PRESET, upscalePreset)
                      .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                  )
                } else if (image != null) {
                  ContextCompat.startForegroundService(
                    context,
                    Intent(context, VideoJobService::class.java)
                      .putExtra(VideoJobService.EXTRA_KIND, VideoJobService.KIND_IMAGE_UPSCALE)
                      .putExtra(VideoJobService.EXTRA_IP, laptopIp.trim())
                      .putExtra(VideoJobService.EXTRA_PORT, portText.toIntOrNull() ?: 8777)
                      .putExtra(VideoJobService.EXTRA_TARGET_URI, image.toString())
                      .putExtra(VideoJobService.EXTRA_SCALE, upscaleScale)
                      .putExtra(VideoJobService.EXTRA_FACE_STRENGTH, faceStrength)
                      .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                  )
                }
              }
            },
          )

          Mode.Settings -> SettingsStudio(
            ip = draftIp,
            port = draftPort,
            status = status,
            sourceMode = sourceMode,
            selectedFaceModel = selectedFaceModel,
            swapModel = swapModel,
            swapStrength = swapStrength,
            faceIndex = faceIndex,
            keepOriginalEyes = keepOriginalEyes,
            preserveObstructions = preserveObstructions,
            retargetEyeMotion = retargetEyeMotion,
            eyeMotionStrength = eyeMotionStrength,
            enableRestore = enableRestore,
            restoreModel = restoreModel,
            fidelity = fidelity,
            blendMode = blendMode,
            colourMatchStrength = colourMatchStrength,
            sharpenStrength = sharpenStrength,
            useTextureBank = useTextureBank,
            textureTransferStrength = textureTransferStrength,
            videoSwapAll = videoSwapAll,
            videoTargetIndexes = videoTargetIndexes,
            genderFilter = genderFilter,
            restoreVisibility = restoreVisibility,
            encoder = encoder,
            crf = crf,
            videoBackend = videoBackend,
            lowVramMode = lowVramMode,
            outputName = outputName,
            staticExpressionEnabled = staticExpressionEnabled,
            staticExpressionUri = staticExpressionUri,
            onIp = { draftIp = it },
            onPort = { draftPort = it.filter(Char::isDigit).take(5) },
            onSourceMode = { sourceMode = it },
            onFaceModel = { selectedFaceModel = it },
            onSwapModel = { swapModel = it },
            onSwapStrength = { swapStrength = it },
            onFaceIndex = { faceIndex = it.filter(Char::isDigit).ifBlank { "0" }.take(2) },
            onKeepOriginalEyes = { keepOriginalEyes = it },
            onPreserveObstructions = { preserveObstructions = it },
            onRetargetEyeMotion = { retargetEyeMotion = it },
            onEyeMotionStrength = { eyeMotionStrength = it },
            onEnableRestore = { enableRestore = it },
            onRestoreModel = { restoreModel = it },
            onFidelity = { fidelity = it },
            onBlendMode = { blendMode = it },
            onColourMatchStrength = { colourMatchStrength = it },
            onSharpenStrength = { sharpenStrength = it },
            onUseTextureBank = { useTextureBank = it },
            onTextureTransferStrength = { textureTransferStrength = it },
            onVideoSwapAll = { videoSwapAll = it },
            onVideoTargetIndexes = {
              val cleaned = it.filter { char -> char.isDigit() || char == ',' }.ifBlank { "0" }.take(12)
              videoTargetIndexes = if (staticExpressionEnabled) cleaned.substringBefore(',') else cleaned
            },
            onGenderFilter = { genderFilter = it },
            onRestoreVisibility = { restoreVisibility = it },
            onEncoder = { encoder = it },
            onCrf = { crf = it.coerceIn(0, 51) },
            onVideoBackend = { videoBackend = it },
            onLowVramMode = { lowVramMode = it },
            onOutputName = { outputName = it.take(48) },
            onPickExpression = { expressionPicker.launch(arrayOf("image/*")) },
            onClearExpression = {
              staticExpressionUri = null
              prefs.edit().remove(KEY_STATIC_EXPRESSION_URI).apply()
            },
            onStaticExpression = { enabled ->
              staticExpressionEnabled = enabled
              if (enabled) {
                keepOriginalEyes = false
                retargetEyeMotion = false
                videoSwapAll = false
                genderFilter = "Any gender"
                videoTargetIndexes = videoTargetIndexes.substringBefore(',').filter(Char::isDigit).ifBlank { "0" }
                personModels = emptyMap()
              }
            },
            onRefreshModels = {
              val nextIp = draftIp.trim().ifBlank { DEFAULT_LAPTOP_IP }
              val nextPort = draftPort.trim().ifBlank { DEFAULT_PORT }
              laptopIp = nextIp
              portText = nextPort
              prefs.edit().putString(KEY_IP, nextIp).putString(KEY_PORT, nextPort).apply()
              refresh()
            },
            onSave = {
              laptopIp = draftIp.trim().ifBlank { DEFAULT_LAPTOP_IP }
              portText = draftPort.trim().ifBlank { DEFAULT_PORT }
              prefs.edit().putString(KEY_IP, laptopIp).putString(KEY_PORT, portText).apply()
              mode = settingsReturnMode
              refresh()
            },
          )

          Mode.Jobs -> JobsStudio(
            jobs = bridgeJobs,
            savedJobIds = savedJobIds,
            laptopIp = laptopIp,
            port = portText.toIntOrNull() ?: 8777,
            onRefresh = { refreshJobs() },
            onOpen = { job ->
              if (job.state == "done") {
                completedJobId = job.jobId
                resultBytes = null
                resultMime = job.mimeType
                resultPath = job.resultPath
                message = "Recovered ${job.kind.replace('_', ' ')} result. Ready to save."
              }
            },
            onCancel = { job ->
              scope.launch {
                withContext(Dispatchers.IO) { client().cancelJob(job.jobId) }
                refreshJobs()
              }
            },
            onSave = { job ->
              scope.launch {
                val saveMessage = withContext(Dispatchers.IO) { saveRemoteOutput(context, client(), job) }
                if (saveMessage.startsWith("Saved to ")) {
                  savedJobIds = savedJobIds + job.jobId
                  prefs.edit().putStringSet(KEY_AUTO_SAVED_JOB_IDS, savedJobIds).apply()
                }
                message = saveMessage
              }
            },
          )
        }

        if (busy) ProcessingCard(progressLabel, videoProgress, videoLogs, onAbort = {
          val jobIds = buildSet {
            bridgeJobs.filter { it.state == "running" || it.state == "queued" }.forEach { add(it.jobId) }
            addAll(prefs.getStringSet(KEY_ACTIVE_JOB_IDS, emptySet()).orEmpty())
            if (activeVideoJobId.isNotBlank()) add(activeVideoJobId)
            if (activeUpscaleVideoJobId.isNotBlank()) add(activeUpscaleVideoJobId)
          }
          scope.launch {
            prefs.edit()
              .putLong(KEY_CANCEL_REQUESTED_AT, System.currentTimeMillis())
              .remove(KEY_ACTIVE_VIDEO_JOB)
              .remove(KEY_ACTIVE_UPSCALE_VIDEO_JOB)
              .remove(KEY_ACTIVE_JOB_IDS)
              .putInt(KEY_ACTIVE_TASK_COUNT, 0)
              .putString(KEY_SERVICE_TITLE, "Canceled")
              .putString(KEY_SERVICE_MESSAGE, "Canceled")
              .apply()
            if (jobIds.isNotEmpty()) withContext(Dispatchers.IO) {
              jobIds.forEach { client().cancelJob(it) }
            }
            activeVideoJobId = ""
            activeUpscaleVideoJobId = ""
            busy = false
            videoProgress = "Canceled"
            videoLogs = emptyList()
            message = "Canceled"
          }
        })
        ResultStudio(compareBeforeBytes, resultBytes, completedJobId, resultMime, resultPath, message, busy, onSave = {
          val bytes = resultBytes ?: return@ResultStudio
          message = saveOutput(context, bytes, resultMime)
        }, onSaveRemote = {
          val jobId = completedJobId
          if (jobId.isBlank()) return@ResultStudio
          scope.launch {
            message = "Saving result to phone..."
            message = withContext(Dispatchers.IO) { saveRemoteOutput(context, client(), jobId, resultMime) }
          }
        })
        if (status.missing.isNotEmpty()) MissingPane(status.missing)
        Spacer(Modifier.height(76.dp))
      }

      BottomDock(
        selected = mode,
        modifier = Modifier.align(Alignment.BottomCenter),
        onSwap = { mode = Mode.Swap },
        onVideo = { mode = Mode.Video },
        onUpscale = { mode = Mode.Upscale },
        onJobs = { mode = Mode.Jobs },
      )
    }
  }
}

@Composable
private fun Header(statusText: String, laptopIp: String, reachable: Boolean, onSettings: () -> Unit) {
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
      Row {
        Text("FaceSwap", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.width(4.dp))
        Text("Studio", color = Glow, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
      }
      Text("AI face swap and upscale", color = Muted, style = MaterialTheme.typography.bodyMedium)
    }
    StatusChip(if (reachable) "WiFi Save" else "Offline", laptopIp, reachable)
    Spacer(Modifier.width(8.dp))
    SquareButton("S", onSettings)
  }
}

@Composable
private fun WifiCard(text: String, laptopIp: String, reachable: Boolean, onClick: () -> Unit) {
  StudioCard(modifier = Modifier.clickable(onClick = onClick), contentPadding = PaddingValues(14.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      GlowDot(if (reachable) Green else Amber)
      Spacer(Modifier.width(12.dp))
      Column(Modifier.weight(1f)) {
        Text(text, color = if (reachable) Green else Amber, fontWeight = FontWeight.Bold)
        Text("Connected to $laptopIp", color = Muted, style = MaterialTheme.typography.bodySmall)
      }
      Text(">", color = Muted, style = MaterialTheme.typography.titleLarge)
    }
  }
}

@Composable
private fun SwapStudio(
  sourceUri: Uri?,
  targetUri: Uri?,
  sourceMode: String,
  faceModelName: String,
  upscaleAfterSwap: Boolean,
  upscaleScale: Int,
  faceStrength: Float,
  busy: Boolean,
  queueCount: Int,
  onPickSource: () -> Unit,
  onPickTarget: () -> Unit,
  onOpenSettings: () -> Unit,
  onUpscaleAfter: (Boolean) -> Unit,
  onScale: (Int) -> Unit,
  onStrength: (Float) -> Unit,
  onRun: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
      Text("Choose Your Source", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      Text("Upload a face and target image to get started", color = Muted, style = MaterialTheme.typography.bodyMedium)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      UploadTile(
        if (sourceMode == "model") "Face Model" else "Source Face",
        if (sourceMode == "model") faceModelName.ifBlank { "Select in settings" } else if (sourceUri == null) "JPG, PNG, WEBP" else "Ready",
        if (sourceMode == "model") "MDL" else "IMG",
        sourceMode == "model" && faceModelName.isNotBlank() || sourceUri != null,
        Modifier.weight(1f),
        if (sourceMode == "model") onOpenSettings else onPickSource,
      )
      UploadTile("Target Image", if (targetUri == null) "JPG, PNG, WEBP" else "Ready", "TGT", targetUri != null, Modifier.weight(1f), onPickTarget)
    }
    StudioCard {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text("FaceForge settings", color = TextMain, fontWeight = FontWeight.Bold)
          Text(
            if (sourceMode == "model") "Using saved model: ${faceModelName.ifBlank { "none selected" }}" else "Using source photo directly",
            color = Muted,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Button(
          onClick = onOpenSettings,
          shape = RoundedCornerShape(8.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Panel2, contentColor = TextMain),
        ) { Text("Settings") }
      }
      CheckRow("Upscale after FaceSwap", upscaleAfterSwap, onUpscaleAfter)
      if (upscaleAfterSwap) UpscaleControls(upscaleScale, faceStrength, onScale, onStrength)
    }
    PrivacyPanel()
    HeroAction(
      if (queueCount > 0) "Add Another FaceSwap" else "Queue FaceSwap",
      if (queueCount > 0) "$queueCount image face swap(s) active or queued" else "Runs safely in the background",
      false,
      targetUri != null && (sourceMode == "model" || sourceUri != null),
      onRun,
    )
  }
}

@Composable
private fun UpscaleStudio(
  imageUri: Uri?,
  videoUri: Uri?,
  inputMode: String,
  upscaleScale: Int,
  faceStrength: Float,
  temporalSmooth: Float,
  preset: String,
  busy: Boolean,
  queueCount: Int,
  onPick: () -> Unit,
  onPickVideo: () -> Unit,
  onInputMode: (String) -> Unit,
  onScale: (Int) -> Unit,
  onStrength: (Float) -> Unit,
  onTemporalSmooth: (Float) -> Unit,
  onPreset: (String) -> Unit,
  onRun: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
      Text("Upscaling", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      Text("Enhance images or videos over WiFi", color = Muted, style = MaterialTheme.typography.bodyMedium)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      UploadTile("Image Upscale", if (imageUri == null) "Choose image" else "Ready", "IMG", inputMode == "image" && imageUri != null, Modifier.weight(1f)) {
        onInputMode("image")
        onPick()
      }
      UploadTile("Video Upscale", if (videoUri == null) "MP4, MOV, MKV" else "Ready", "VID", inputMode == "video" && videoUri != null, Modifier.weight(1f)) {
        onInputMode("video")
        onPickVideo()
      }
    }
    StudioCard {
      UpscaleControls(upscaleScale, faceStrength, onScale, onStrength)
      if (inputMode == "video") {
        Text("Performance preset", color = Muted, fontWeight = FontWeight.Bold)
        listOf("Balanced Fast", "Best Quality", "Maximum Speed").forEach { option ->
          SettingChoice(
            option,
            when (option) {
              "Best Quality" -> "Full-frame AI upscale; slowest"
              "Maximum Speed" -> "Face-focused at original resolution"
              else -> "Face-focused with fast 2x output"
            },
            preset == option,
          ) { onPreset(option) }
        }
        SliderLine("Video temporal consistency", temporalSmooth, onTemporalSmooth)
        Text("Uses AI Upscaler Next with tracking, resume cache, hardware encoding, and original audio.", color = Muted, style = MaterialTheme.typography.bodySmall)
      }
    }
    HeroAction(
      if (inputMode == "video") if (queueCount > 0) "Add Another Upscale" else "Queue Video Upscale" else "Upscale Image",
      if (inputMode == "video" && queueCount > 0) "$queueCount video job(s) active or queued" else "Enhance quality and details",
      if (inputMode == "video") false else busy,
      if (inputMode == "video") videoUri != null else imageUri != null,
      onRun,
    )
  }
}

@Composable
private fun VideoStudio(
  videoUri: Uri?,
  sourceUri: Uri?,
  sourceMode: String,
  faceModelName: String,
  videoSwapAll: Boolean,
  videoTargetIndexes: String,
  genderFilter: String,
  videoBackend: String,
  staticExpressionEnabled: Boolean,
  staticExpressionUri: Uri?,
  detectedPeople: List<DetectedPerson>,
  personModels: Map<Int, String>,
  availableModels: List<String>,
  busy: Boolean,
  queueCount: Int,
  onPickVideo: () -> Unit,
  onPickSource: () -> Unit,
  onPickExpression: () -> Unit,
  onExpressionMode: (Boolean) -> Unit,
  onClearExpression: () -> Unit,
  onOpenSettings: () -> Unit,
  onAnalyzePeople: () -> Unit,
  onAssignModel: (Int, String) -> Unit,
  onAssignAll: (String) -> Unit,
  onRun: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
      Text("Video FaceSwap", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      Text("Uses FaceForge native video swap on your PC", color = Muted, style = MaterialTheme.typography.bodyMedium)
    }
    UploadTile("Target Video", if (videoUri == null) "MP4, MOV, MKV" else "Ready", "VID", videoUri != null, Modifier.fillMaxWidth(), onPickVideo)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      UploadTile(
        if (sourceMode == "model") "Face Model" else "Source Face",
        if (sourceMode == "model") faceModelName.ifBlank { "Select in settings" } else if (sourceUri == null) "JPG, PNG, WEBP" else "Ready",
        if (sourceMode == "model") "MDL" else "IMG",
        sourceMode == "model" && faceModelName.isNotBlank() || sourceUri != null,
        Modifier.weight(1f),
        if (sourceMode == "model") onOpenSettings else onPickSource,
      )
      StudioCard(modifier = Modifier.weight(1f).height(148.dp).clickable(onClick = onOpenSettings)) {
        Text("Settings", color = TextMain, fontWeight = FontWeight.Bold)
          Text(
            when {
              !videoSwapAll -> "Targets $videoTargetIndexes"
              genderFilter == "Male faces only" -> "All male faces"
              genderFilter == "Female faces only" -> "All female faces"
              else -> "All detected faces"
            },
            color = Muted,
            maxLines = 1,
          )
        Text(if (staticExpressionEnabled) "Expression locked" else genderFilter, color = Green, style = MaterialTheme.typography.bodySmall)
        Text(videoBackend, color = Glow, style = MaterialTheme.typography.bodySmall, maxLines = 1)
      }
    }
    StudioCard {
      Text("Expression", color = TextMain, fontWeight = FontWeight.Bold)
      ExpressionModeControl(staticExpressionEnabled, onExpressionMode)
      if (staticExpressionEnabled) {
        ExpressionReferencePicker(staticExpressionUri, onPickExpression, onClearExpression)
      }
    }
    StudioCard {
      Text("Video settings", color = TextMain, fontWeight = FontWeight.Bold)
      if (queueCount > 0) Text("$queueCount video job(s) active or queued", color = Green, fontWeight = FontWeight.Bold)
      Text("Open Settings to change target indexes, gender filter, encoder, CRF quality, low VRAM, and all FaceForge quality controls.", color = Muted)
      Button(
        onClick = onOpenSettings,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Panel2, contentColor = TextMain),
        modifier = Modifier.fillMaxWidth(),
      ) { Text("Open Video Settings") }
    }
    if (!staticExpressionEnabled) StudioCard {
      Text("Person assignments", color = TextMain, fontWeight = FontWeight.Bold)
      Text(
        if (detectedPeople.isEmpty()) "Scan the video to assign a different saved model to each person."
        else "${detectedPeople.size} unique people detected",
        color = Muted,
      )
      SecondaryAction(
        if (detectedPeople.isEmpty()) "Scan People" else "Scan Again",
        "Uses FaceForge identity tracking",
        Modifier.fillMaxWidth(),
        onAnalyzePeople,
      )
      if (detectedPeople.isNotEmpty() && faceModelName.isNotBlank()) {
        TextButton(onClick = { onAssignAll(faceModelName) }) { Text("Use selected model for all") }
      }
    }
    detectedPeople.forEach { person ->
      PersonAssignmentCard(
        person = person,
        selectedModel = personModels[person.slotId].orEmpty(),
        models = availableModels,
        onModel = { onAssignModel(person.slotId, it) },
      )
    }
    HeroAction(
      if (queueCount > 0) "Add Another FaceSwap" else "Queue Video FaceSwap",
      if (queueCount > 0) "$queueCount video job(s) already in queue" else "Runs safely in the background",
      false,
      videoUri != null && (detectedPeople.isNotEmpty() || sourceMode == "model" || sourceUri != null),
      onRun,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonAssignmentCard(
  person: DetectedPerson,
  selectedModel: String,
  models: List<String>,
  onModel: (String) -> Unit,
) {
  val bitmap = remember(person.cropBytes) {
    BitmapFactory.decodeByteArray(person.cropBytes, 0, person.cropBytes.size)?.asImageBitmap()
  }
  var expanded by remember(person.slotId) { mutableStateOf(false) }
  StudioCard {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
      if (bitmap != null) {
        Image(
          bitmap = bitmap,
          contentDescription = "Detected person ${person.slotId + 1}",
          modifier = Modifier.size(84.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black),
          contentScale = ContentScale.Crop,
        )
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Person ${person.slotId + 1}", color = TextMain, fontWeight = FontWeight.Bold)
        Text("Found near frame ${person.frameNumber}", color = Muted, style = MaterialTheme.typography.bodySmall)
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
          OutlinedTextField(
            value = selectedModel.ifBlank { "Leave unchanged" },
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text("Face model") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth(),
          )
          DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
              text = { Text("Leave unchanged") },
              onClick = { onModel(""); expanded = false },
            )
            models.forEach { model ->
              DropdownMenuItem(
                text = { Text(model, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                onClick = { onModel(model); expanded = false },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun OptionsPanel(
  cropSize: Int,
  useMask: Boolean,
  upscaleAfterSwap: Boolean,
  upscaleScale: Int,
  faceStrength: Float,
  onCrop: (Int) -> Unit,
  onUseMask: (Boolean) -> Unit,
  onUpscaleAfter: (Boolean) -> Unit,
  onScale: (Int) -> Unit,
  onStrength: (Float) -> Unit,
) {
  StudioCard {
    Text("Settings", color = TextMain, fontWeight = FontWeight.Bold)
    Row(verticalAlignment = Alignment.CenterVertically) {
      RadioButton(selected = cropSize == 224, onClick = { onCrop(224) }, colors = radioColors())
      Text("224 fast", color = TextMain, modifier = Modifier.weight(1f))
      RadioButton(selected = cropSize == 512, onClick = { onCrop(512) }, colors = radioColors())
      Text("512 detail", color = TextMain, modifier = Modifier.weight(1f))
    }
    CheckRow("Use parsing mask", useMask, onUseMask)
    CheckRow("Upscale after FaceSwap", upscaleAfterSwap, onUpscaleAfter)
    if (upscaleAfterSwap) UpscaleControls(upscaleScale, faceStrength, onScale, onStrength)
  }
}

@Composable
private fun UpscaleControls(scale: Int, faceStrength: Float, onScale: (Int) -> Unit, onStrength: (Float) -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    RadioButton(selected = scale == 2, onClick = { onScale(2) }, colors = radioColors())
    Text("2x", color = TextMain, modifier = Modifier.weight(1f))
    RadioButton(selected = scale == 4, onClick = { onScale(4) }, colors = radioColors())
    Text("4x", color = TextMain, modifier = Modifier.weight(1f))
  }
  Text("Face strength ${"%.2f".format(faceStrength)}", color = Muted, style = MaterialTheme.typography.bodySmall)
  Slider(
    value = faceStrength,
    onValueChange = onStrength,
    valueRange = 0.0f..1.0f,
    colors = SliderDefaults.colors(thumbColor = Glow, activeTrackColor = Purple, inactiveTrackColor = Color(0xFF24324E)),
  )
}

@Composable
private fun ResultStudio(beforeBytes: ByteArray?, resultBytes: ByteArray?, remoteJobId: String, resultMime: String, resultPath: String, message: String, busy: Boolean, onSave: () -> Unit, onSaveRemote: () -> Unit) {
  StudioCard {
    Row(verticalAlignment = Alignment.CenterVertically) {
      GlowDot(if (resultBytes != null) Green else if (busy) Purple else Stroke)
      Spacer(Modifier.width(10.dp))
      Column(Modifier.weight(1f)) {
        Text(if (resultBytes != null) "Result Preview" else "Output", color = TextMain, fontWeight = FontWeight.Bold)
        Text(if (resultBytes != null) "Your file is ready" else "Preview appears after processing", color = Muted, style = MaterialTheme.typography.bodySmall)
      }
      if (busy) CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp, color = Glow)
    }
    val beforeBitmap = remember(beforeBytes) { beforeBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
    val bitmap = remember(resultBytes) { resultBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
    if (bitmap != null) {
      var compare by remember(resultBytes, beforeBytes) { mutableFloatStateOf(0.5f) }
      var zoom by remember(resultBytes, beforeBytes) { mutableFloatStateOf(1f) }
      var pan by remember(resultBytes, beforeBytes) { mutableStateOf(Offset.Zero) }
      if (beforeBitmap != null) {
        val ratio = (bitmap.width.toFloat() / bitmap.height.toFloat()).coerceIn(0.55f, 2.0f)
        val gestureModifier = Modifier.pointerInput(resultBytes, beforeBytes) {
          detectTransformGestures { _, panChange, zoomChange, _ ->
            val nextZoom = (zoom * zoomChange).coerceIn(1f, 6f)
            pan = if (nextZoom <= 1.01f) Offset.Zero else pan + panChange
            zoom = nextZoom
          }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 520.dp).aspectRatio(ratio).clip(RoundedCornerShape(8.dp)).background(Color.Black).then(gestureModifier)) {
          BeforeAfterCanvas(beforeBitmap, bitmap, compare, zoom, pan, Modifier.fillMaxSize())
          Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Before", color = TextMain, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0x99070B16)).padding(horizontal = 8.dp, vertical = 4.dp))
            Text("After", color = TextMain, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0x99070B16)).padding(horizontal = 8.dp, vertical = 4.dp))
          }
        }
        SliderLine("Before / After", compare, { compare = it })
        if (zoom > 1.01f || pan != Offset.Zero) {
          TextButton(onClick = { zoom = 1f; pan = Offset.Zero }) { Text("Reset view") }
        }
      } else {
        Image(
          bitmap = bitmap,
          contentDescription = null,
          modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 520.dp).aspectRatio((bitmap.width.toFloat() / bitmap.height.toFloat()).coerceIn(0.55f, 2.0f)).clip(RoundedCornerShape(8.dp)).background(Color.Black),
          contentScale = ContentScale.Fit,
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryAction("Save to Gallery", "Save to your phone", Modifier.weight(1f), onSave)
        if (resultPath.isNotBlank()) PathPill(resultPath, Modifier.weight(1f))
      }
    } else if (remoteJobId.isNotBlank()) {
      StudioCard(container = Color(0xFF111A2C)) {
        Text("Video output ready", color = TextMain, fontWeight = FontWeight.Bold)
        Text("The result remains recoverable in Jobs. Saving streams it directly to your phone without loading the full video into memory.", color = Muted)
        SecondaryAction("Save Video", "Save to Movies/ForgeUpscale", Modifier.fillMaxWidth(), onSaveRemote)
        if (resultPath.isNotBlank()) PathPill(resultPath, Modifier.fillMaxWidth())
      }
    }
    if (message.isNotBlank()) Text(message.take(650), color = if (message.startsWith("Error")) Red else Muted, style = MaterialTheme.typography.bodySmall)
  }
}

@Composable
private fun BeforeAfterCanvas(before: ImageBitmap, after: ImageBitmap, compare: Float, zoom: Float, pan: Offset, modifier: Modifier = Modifier) {
  Canvas(modifier) {
    val canvasW = size.width.roundToInt().coerceAtLeast(1)
    val canvasH = size.height.roundToInt().coerceAtLeast(1)
    fun fittedDest(image: ImageBitmap): Pair<IntOffset, IntSize> {
      val imageRatio = image.width.toFloat() / image.height.toFloat()
      val canvasRatio = canvasW.toFloat() / canvasH.toFloat()
      val destW: Int
      val destH: Int
      if (imageRatio > canvasRatio) {
        destW = canvasW
        destH = (canvasW / imageRatio).roundToInt().coerceAtLeast(1)
      } else {
        destH = canvasH
        destW = (canvasH * imageRatio).roundToInt().coerceAtLeast(1)
      }
      return IntOffset((canvasW - destW) / 2, (canvasH - destH) / 2) to IntSize(destW, destH)
    }
    val afterDest = fittedDest(after)
    val beforeDest = fittedDest(before)
    withTransform({
      translate(pan.x, pan.y)
      scale(zoom, zoom, pivot = center)
    }) {
      drawImage(
        image = after,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(after.width, after.height),
        dstOffset = afterDest.first,
        dstSize = afterDest.second,
      )
    }
    val divider = (canvasW * compare.coerceIn(0f, 1f)).roundToInt()
    clipRect(left = 0f, top = 0f, right = divider.toFloat(), bottom = canvasH.toFloat()) {
      withTransform({
        translate(pan.x, pan.y)
        scale(zoom, zoom, pivot = center)
      }) {
        drawImage(
          image = before,
          srcOffset = IntOffset.Zero,
          srcSize = IntSize(before.width, before.height),
          dstOffset = beforeDest.first,
          dstSize = beforeDest.second,
        )
      }
    }
    drawLine(TextMain, start = androidx.compose.ui.geometry.Offset(divider.toFloat(), 0f), end = androidx.compose.ui.geometry.Offset(divider.toFloat(), canvasH.toFloat()), strokeWidth = 3f)
  }
}

@Composable
private fun ExpressionModeControl(enabled: Boolean, onModeChange: (Boolean) -> Unit) {
  val options = listOf("Follow video", "Lock expression")
  SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
    options.forEachIndexed { index, label ->
      val selected = enabled == (index == 1)
      SegmentedButton(
        selected = selected,
        onClick = { onModeChange(index == 1) },
        shape = SegmentedButtonDefaults.itemShape(index, options.size),
        label = { Text(label, color = if (selected) Ink else TextMain, maxLines = 1) },
      )
    }
  }
}

@Composable
private fun ExpressionReferencePicker(uri: Uri?, onPick: () -> Unit, onClear: () -> Unit) {
  val context = LocalContext.current
  var thumbnail by remember(uri) { mutableStateOf<ImageBitmap?>(null) }
  LaunchedEffect(uri) {
    thumbnail = if (uri == null) null else withContext(Dispatchers.IO) { decodeUriThumbnail(context, uri) }
  }
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(8.dp))
      .background(Panel2)
      .clickable(onClick = onPick)
      .padding(12.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (thumbnail != null) {
      Image(
        bitmap = thumbnail!!,
        contentDescription = "Expression reference",
        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black),
        contentScale = ContentScale.Crop,
      )
    } else {
      Box(
        Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF28105B)),
        contentAlignment = Alignment.Center,
      ) { Text("EXP", color = Glow, fontWeight = FontWeight.ExtraBold) }
    }
    Column(Modifier.weight(1f)) {
      Text("Expression reference", color = TextMain, fontWeight = FontWeight.Bold)
      Text(if (uri == null) "Choose an image" else "Ready", color = if (uri == null) Muted else Green, style = MaterialTheme.typography.bodySmall)
    }
    if (uri != null) TextButton(onClick = onClear) { Text("Remove", color = Red) }
  }
}

@Composable
private fun SettingChoice(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
  Row(
    Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(8.dp))
      .background(if (selected) Color(0xFF201A45) else Panel2)
      .clickable(onClick = onClick)
      .padding(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected = selected, onClick = onClick, colors = radioColors())
    Column(Modifier.weight(1f)) {
      Text(title, color = TextMain, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
      Text(subtitle, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun SliderLine(label: String, value: Float, onValue: (Float) -> Unit) {
  Text("$label ${"%.2f".format(value)}", color = Muted, style = MaterialTheme.typography.bodySmall)
  Slider(
    value = value,
    onValueChange = onValue,
    valueRange = 0.0f..1.0f,
    colors = SliderDefaults.colors(thumbColor = Glow, activeTrackColor = Purple, inactiveTrackColor = Color(0xFF24324E)),
  )
}

@Composable
private fun ProcessingCard(label: String, detail: String = "", logs: List<String> = emptyList(), onAbort: () -> Unit = {}) {
  val progress = parseProcessingProgress(detail, logs)
  StudioCard {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
        Modifier.size(46.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Purple, Purple2))),
        contentAlignment = Alignment.Center,
      ) { Text("*", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
      Spacer(Modifier.width(14.dp))
      Column(Modifier.weight(1f)) {
        Text("$label...", color = TextMain, fontWeight = FontWeight.Bold)
        Text(detail.ifBlank { "This may take a few moments." }, color = Muted, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        if (progress == null) {
          LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
            color = Glow,
            trackColor = Color(0xFF1D2942),
          )
        } else {
          LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
            color = Glow,
            trackColor = Color(0xFF1D2942),
          )
        }
      }
      Spacer(Modifier.width(10.dp))
      Button(
        onClick = onAbort,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3A1720), contentColor = TextMain),
      ) { Text("Abort") }
    }
    logs.takeLast(4).forEach { item ->
      Text(item, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
  }
}

private fun parseProcessingProgress(detail: String, logs: List<String>): Float? {
  val text = (listOf(detail) + logs.takeLast(8)).joinToString("\n")
  val frame = Regex("(?:frame|frames?)\\s+(\\d+)\\s*/\\s*(\\d+)", RegexOption.IGNORE_CASE)
    .findAll(text).lastOrNull()
  if (frame != null) {
    val current = frame.groupValues[1].toFloatOrNull() ?: return null
    val total = frame.groupValues[2].toFloatOrNull()?.takeIf { it > 0f } ?: return null
    return (current / total).coerceIn(0f, 1f)
  }
  val percent = Regex("(\\d{1,3}(?:\\.\\d+)?)\\s*%").findAll(text).lastOrNull()
    ?.groupValues?.get(1)?.toFloatOrNull()
  return percent?.let { (it / 100f).coerceIn(0f, 1f) }
}

@Composable
private fun SettingsStudio(
  ip: String,
  port: String,
  status: BridgeStatus,
  sourceMode: String,
  selectedFaceModel: String,
  swapModel: String,
  swapStrength: Float,
  faceIndex: String,
  keepOriginalEyes: Boolean,
  preserveObstructions: Boolean,
  retargetEyeMotion: Boolean,
  eyeMotionStrength: Float,
  enableRestore: Boolean,
  restoreModel: String,
  fidelity: Float,
  blendMode: String,
  colourMatchStrength: Float,
  sharpenStrength: Float,
  useTextureBank: Boolean,
  textureTransferStrength: Float,
  videoSwapAll: Boolean,
  videoTargetIndexes: String,
  genderFilter: String,
  restoreVisibility: Float,
  encoder: String,
  crf: Int,
  videoBackend: String,
  lowVramMode: Boolean,
  outputName: String,
  staticExpressionEnabled: Boolean,
  staticExpressionUri: Uri?,
  onIp: (String) -> Unit,
  onPort: (String) -> Unit,
  onSourceMode: (String) -> Unit,
  onFaceModel: (String) -> Unit,
  onSwapModel: (String) -> Unit,
  onSwapStrength: (Float) -> Unit,
  onFaceIndex: (String) -> Unit,
  onKeepOriginalEyes: (Boolean) -> Unit,
  onPreserveObstructions: (Boolean) -> Unit,
  onRetargetEyeMotion: (Boolean) -> Unit,
  onEyeMotionStrength: (Float) -> Unit,
  onEnableRestore: (Boolean) -> Unit,
  onRestoreModel: (String) -> Unit,
  onFidelity: (Float) -> Unit,
  onBlendMode: (String) -> Unit,
  onColourMatchStrength: (Float) -> Unit,
  onSharpenStrength: (Float) -> Unit,
  onUseTextureBank: (Boolean) -> Unit,
  onTextureTransferStrength: (Float) -> Unit,
  onVideoSwapAll: (Boolean) -> Unit,
  onVideoTargetIndexes: (String) -> Unit,
  onGenderFilter: (String) -> Unit,
  onRestoreVisibility: (Float) -> Unit,
  onEncoder: (String) -> Unit,
  onCrf: (Int) -> Unit,
  onVideoBackend: (String) -> Unit,
  onLowVramMode: (Boolean) -> Unit,
  onOutputName: (String) -> Unit,
  onPickExpression: () -> Unit,
  onClearExpression: () -> Unit,
  onStaticExpression: (Boolean) -> Unit,
  onRefreshModels: () -> Unit,
  onSave: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    StudioCard {
      Text("WiFi bridge", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      OutlinedTextField(value = ip, onValueChange = onIp, label = { Text("Laptop WiFi IP") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(value = port, onValueChange = onPort, label = { Text("Bridge port") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
    StudioCard {
      Text("Face source", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      SettingChoice("Use source photo", "Upload a replacement face from phone", sourceMode == "photo") { onSourceMode("photo") }
      SettingChoice("Use saved FaceForge model", "Use models already trained on PC", sourceMode == "model") { onSourceMode("model") }
      if (sourceMode == "model") {
        SecondaryAction("Refresh Face Models", "Scan both FaceForge model folders", Modifier.fillMaxWidth(), onRefreshModels)
        if (status.faceModels.isEmpty()) {
          Text("No saved face models found on the laptop", color = Amber, style = MaterialTheme.typography.bodySmall)
        } else {
          Text("Select face model", color = Muted, fontWeight = FontWeight.Bold)
          status.faceModels.forEach { model -> SettingChoice(model, "Saved on PC", selectedFaceModel == model) { onFaceModel(model) } }
        }
      }
    }
    StudioCard {
      Text("Swap model", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      (status.swapModels.ifEmpty { listOf("inswapper_128 - Standard (fast)", "inswapper_128_fp16 - Standard FP16 (faster)", "reswapper_256 - High Fidelity (Experimental, more texture)") })
        .forEach { model -> SettingChoice(model, "FaceForge swapper", swapModel == model) { onSwapModel(model) } }
      SliderLine("Swap strength", swapStrength, onSwapStrength)
      OutlinedTextField(value = faceIndex, onValueChange = onFaceIndex, label = { Text("Face index, 0 is largest") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
    StudioCard {
      Text("Eyes and obstructions", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      if (!staticExpressionEnabled) CheckRow("Keep original eyes", keepOriginalEyes, onKeepOriginalEyes)
      CheckRow("Preserve foreground obstructions (XSeg)", preserveObstructions, onPreserveObstructions)
      if (!staticExpressionEnabled) {
        CheckRow("Retarget eye motion", retargetEyeMotion, onRetargetEyeMotion)
        if (retargetEyeMotion) SliderLine("Eye motion strength", eyeMotionStrength, onEyeMotionStrength)
      }
    }
    StudioCard {
      Text("Video expression", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      ExpressionModeControl(staticExpressionEnabled, onStaticExpression)
      if (staticExpressionEnabled) {
        ExpressionReferencePicker(staticExpressionUri, onPickExpression, onClearExpression)
        Text("Uses one selected target face. Eye preservation and retargeting are disabled.", color = Muted, style = MaterialTheme.typography.bodySmall)
      }
    }
    StudioCard {
      Text("Enhancement and blending", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      CheckRow("Enhance face quality after swap", enableRestore, onEnableRestore)
      (status.restoreModels.ifEmpty { listOf("CodeFormer (Best Quality)", "GFPGAN (Faster)", "GPEN (Texture Boost)") })
        .forEach { model -> SettingChoice(model, "Face restoration model", restoreModel == model) { onRestoreModel(model) } }
      SliderLine("CodeFormer fidelity", fidelity, onFidelity)
      SliderLine("Enhancement blend", restoreVisibility, onRestoreVisibility)
      Text("Post-swap blending", color = Muted, fontWeight = FontWeight.Bold)
      (status.blendModes.ifEmpty {
        listOf(
          "CodeFormer - sharpen and enhance (may remove wrinkles)",
          "DFL Style - colour match only, preserve all texture",
          "Raw - no post-processing (fastest)",
        )
      }).forEach { mode -> SettingChoice(mode, "Desktop FaceForge blend mode", blendMode == mode) { onBlendMode(mode) } }
      if (blendMode.startsWith("DFL")) {
        SliderLine("Colour match strength", colourMatchStrength, onColourMatchStrength)
        SliderLine("Texture sharpening", sharpenStrength, onSharpenStrength)
      }
    }
    StudioCard {
      Text("Texture transfer", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      CheckRow("Use stored texture bank from face model", useTextureBank, onUseTextureBank)
      if (useTextureBank) SliderLine("Texture transfer strength", textureTransferStrength, onTextureTransferStrength)
      Text("Texture bank only works when the selected FaceForge model was built with stored texture crops.", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
    StudioCard {
      Text("Face targeting", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      Text(if (staticExpressionEnabled) "Static Expression uses one video target" else "Applies to both image and video FaceSwap", color = Muted, style = MaterialTheme.typography.bodySmall)
      Text("Faces to replace", color = Muted, fontWeight = FontWeight.Bold)
      if (!staticExpressionEnabled) {
        SettingChoice("Selected face numbers", "Use the image and video face-number fields", !videoSwapAll) {
          onVideoSwapAll(false)
          onGenderFilter("Any gender")
        }
        SettingChoice("All detected faces", "Replace every face found", videoSwapAll && genderFilter == "Any gender") {
          onVideoSwapAll(true)
          onGenderFilter("Any gender")
        }
        SettingChoice("All male faces", "Replace every detected male face", videoSwapAll && genderFilter == "Male faces only") {
          onVideoSwapAll(true)
          onGenderFilter("Male faces only")
        }
        SettingChoice("All female faces", "Replace every detected female face", videoSwapAll && genderFilter == "Female faces only") {
          onVideoSwapAll(true)
          onGenderFilter("Female faces only")
        }
      }
      if (!videoSwapAll) {
        OutlinedTextField(
          value = videoTargetIndexes,
          onValueChange = onVideoTargetIndexes,
          label = { Text(if (staticExpressionEnabled) "Target face number, e.g. 0" else "Target face numbers, e.g. 0 or 0,1") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
      Text("Face number 0 is the largest detected face in an image.", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
    StudioCard {
      Text("Video output", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      Text("Video format", color = Muted, fontWeight = FontWeight.Bold)
      listOf("libx264 (best compatibility)", "libx265 (smaller file)").forEach { option ->
        SettingChoice(option, "FaceForge encoder", encoder == option) { onEncoder(option) }
      }
      Text("Performance backend", color = Muted, fontWeight = FontWeight.Bold)
      (status.videoBackends.ifEmpty { listOf("Automatic", "Diskless Fast", "PNG Compatibility") }).forEach { option ->
        val detail = when (option) {
          "Diskless Fast" -> "Fast path; avoids PNG frame folders when supported"
          "PNG Compatibility" -> "Polished fallback for variable-frame-rate or unsupported videos"
          else -> "FaceForge chooses the fastest compatible backend"
        }
        SettingChoice(option, detail, videoBackend == option) { onVideoBackend(option) }
      }
      Text("CRF quality: $crf", color = Muted, style = MaterialTheme.typography.bodySmall)
      Slider(
        value = crf.toFloat(),
        onValueChange = { onCrf(it.toInt()) },
        valueRange = 0f..51f,
        colors = SliderDefaults.colors(thumbColor = Glow, activeTrackColor = Purple, inactiveTrackColor = Color(0xFF24324E)),
      )
      CheckRow("Low VRAM mode", lowVramMode, onLowVramMode)
      OutlinedTextField(value = outputName, onValueChange = onOutputName, label = { Text("Output filename optional") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
    HeroAction("Save Settings", "Apply FaceForge controls", false, true, onSave)
  }
}

@Composable
private fun AboutStudio() {
  StudioCard {
    Text("About", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Text("FaceForge Mobile sends images to your local laptop bridge on WiFi. Results come back to your phone and can be saved to Gallery.", color = Muted)
    PrivacyPanel()
  }
}

@Composable
private fun JobsStudio(
  jobs: List<BridgeJob>,
  savedJobIds: Set<String>,
  laptopIp: String,
  port: Int,
  onRefresh: () -> Unit,
  onOpen: (BridgeJob) -> Unit,
  onCancel: (BridgeJob) -> Unit,
  onSave: (BridgeJob) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text("Jobs", color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Running, queued, and completed laptop work", color = Muted, style = MaterialTheme.typography.bodySmall)
      }
      Button(
        onClick = onRefresh,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Panel2, contentColor = TextMain),
      ) { Text("Refresh") }
    }
    if (jobs.isEmpty()) {
      StudioCard {
        Text("No recoverable jobs", color = TextMain, fontWeight = FontWeight.Bold)
        Text("Jobs appear here after the bridge accepts them.", color = Muted)
      }
    }
    jobs.forEach { job ->
      val operation = when (job.kind) {
        "video_swap" -> buildString {
          append("Face swap")
          if (job.sourceName.isNotBlank()) append(" | ${job.sourceName.substringBeforeLast('.')}")
        }
        "video_upscale" -> buildString {
          append("Video upscale")
          if (job.scale > 0) append(" | ${job.scale}x")
          if (job.preset.isNotBlank()) append(" | ${job.preset}")
        }
        "image_swap" -> buildString {
          append("Image face swap")
          if (job.sourceName.isNotBlank()) append(" | ${job.sourceName.substringBeforeLast('.')}")
        }
        else -> job.kind.replace('_', ' ').replaceFirstChar { it.uppercase() }
      }
      val title = job.inputName.ifBlank {
        job.outputName.ifBlank { operation }
      }
      StudioCard(modifier = Modifier.clickable(enabled = job.state == "done") { onOpen(job) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (job.inputPreviewUrl.isNotBlank()) {
            JobInputPreview(job, laptopIp, port)
            Spacer(Modifier.width(10.dp))
          }
          GlowDot(when (job.state) {
            "done" -> Green
            "failed", "canceled" -> Red
            "queued" -> Amber
            else -> Purple
          })
          Spacer(Modifier.width(10.dp))
          Column(Modifier.weight(1f)) {
            Text(title, color = TextMain, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
              when (job.origin) {
                "scail_studio" -> "SCAIL Studio"
                "forgeupscale" -> "ForgeUpscale app"
                else -> "External client"
              },
              color = Muted,
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
            )
            if (title != operation) {
              Text(operation, color = TextMain, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(job.progress.ifBlank { job.state }, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("Job ...${job.jobId.takeLast(8)}", color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          if (job.state == "queued" || job.state == "running") {
            TextButton(onClick = { onCancel(job) }) { Text("Abort", color = Red) }
          } else if (job.state == "done") {
            if (job.jobId in savedJobIds) {
              Text("Saved", color = Green, fontWeight = FontWeight.Bold)
            } else {
              TextButton(onClick = { onSave(job) }) { Text("Save", color = Green, fontWeight = FontWeight.Bold) }
            }
          }
        }
        if (!job.error.isNullOrBlank()) Text(job.error, color = Red, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
      }
    }
    AboutStudio()
  }
}

@Composable
private fun JobInputPreview(job: BridgeJob, laptopIp: String, port: Int) {
  var preview by remember(job.jobId, job.inputPreviewUrl) { mutableStateOf<ImageBitmap?>(null) }
  LaunchedEffect(job.jobId, job.inputPreviewUrl, laptopIp, port) {
    preview = withContext(Dispatchers.IO) {
      runCatching {
        FaceForgeBridgeClient(laptopIp.trim(), port)
          .downloadJobInputPreview(job.jobId)
          .let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }
      }.getOrNull()
    }
  }
  preview?.let { bitmap ->
    Image(
      bitmap = bitmap,
      contentDescription = "Queued input preview for ${job.inputName}",
      modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black),
      contentScale = ContentScale.Crop,
    )
  }
}

@Composable
private fun PrivacyPanel() {
  StudioCard(container = Color(0xFF111A2C)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text("P", color = Glow, fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
      Column(Modifier.weight(1f)) {
        Text("Privacy First", color = TextMain, fontWeight = FontWeight.Bold)
        Text("Your files are processed locally on your laptop bridge.", color = Muted, style = MaterialTheme.typography.bodySmall)
      }
      Box(Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF28105B)), contentAlignment = Alignment.Center) {
        Text("LOCK", color = Glow, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun MissingPane(items: List<String>) {
  StudioCard(container = Color(0xFF21182B), border = BorderStroke(1.dp, Color(0xFF5B3A1C))) {
    Text("Backend files missing", color = Amber, fontWeight = FontWeight.Bold)
    items.take(5).forEach { Text(it, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
  }
}

@Composable
private fun BottomDock(selected: Mode, modifier: Modifier, onSwap: () -> Unit, onVideo: () -> Unit, onUpscale: () -> Unit, onJobs: () -> Unit) {
  Row(
    modifier
      .fillMaxWidth()
      .background(Color(0xEE070B16))
      .padding(horizontal = 24.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    DockItem("Home", selected == Mode.Swap, onSwap)
    DockItem("Video", selected == Mode.Video, onVideo)
    DockItem("Upscale", selected == Mode.Upscale, onUpscale)
    DockItem("Jobs", selected == Mode.Jobs, onJobs)
  }
}

@Composable
private fun DockItem(label: String, selected: Boolean, onClick: () -> Unit) {
  Column(
    Modifier.widthIn(min = 76.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(Modifier.size(24.dp).clip(CircleShape).background(if (selected) Purple else Color.Transparent), contentAlignment = Alignment.Center) {
      Text(label.take(1), color = if (selected) TextMain else Muted, fontWeight = FontWeight.Bold)
    }
    Text(label, color = if (selected) Glow else Muted, style = MaterialTheme.typography.labelSmall)
  }
}

@Composable
private fun UploadTile(title: String, subtitle: String, mark: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
  Card(
    modifier = modifier.height(148.dp).clickable(onClick = onClick),
    shape = RoundedCornerShape(8.dp),
    colors = CardDefaults.cardColors(containerColor = Panel),
    border = BorderStroke(1.dp, if (selected) Purple else Stroke),
  ) {
    Column(Modifier.fillMaxSize().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
      Box(
        Modifier.size(54.dp).clip(RoundedCornerShape(8.dp)).background(Brush.verticalGradient(listOf(Glow, Purple2))),
        contentAlignment = Alignment.Center,
      ) { Text(mark, color = TextMain, fontWeight = FontWeight.ExtraBold) }
      Spacer(Modifier.height(12.dp))
      Text(title, color = TextMain, fontWeight = FontWeight.Bold, maxLines = 1)
      Text(subtitle, color = if (selected) Green else Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
    }
  }
}

@Composable
private fun HeroAction(title: String, subtitle: String, busy: Boolean, enabled: Boolean, onClick: () -> Unit) {
  Button(
    onClick = onClick,
    enabled = enabled && !busy,
    modifier = Modifier.fillMaxWidth().height(74.dp),
    shape = RoundedCornerShape(8.dp),
    contentPadding = PaddingValues(0.dp),
    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, disabledContainerColor = Color(0xFF273047)),
  ) {
    Box(
      Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Purple, Purple2))),
      contentAlignment = Alignment.Center,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0x33202020)), contentAlignment = Alignment.Center) {
          Text("*", color = TextMain, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column {
          Text(if (busy) "Working..." else title, color = TextMain, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(subtitle, color = TextMain.copy(alpha = 0.76f), style = MaterialTheme.typography.bodySmall)
        }
      }
    }
  }
}

@Composable
private fun SecondaryAction(title: String, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
  StudioCard(modifier = modifier.clickable(onClick = onClick), contentPadding = PaddingValues(12.dp)) {
    Text("DL", color = TextMain, fontWeight = FontWeight.Bold)
    Text(title, color = TextMain, fontWeight = FontWeight.Bold)
    Text(subtitle, color = Muted, style = MaterialTheme.typography.bodySmall)
  }
}

@Composable
private fun PathPill(path: String, modifier: Modifier) {
  StudioCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
    Text("Saved over WiFi", color = Green, fontWeight = FontWeight.Bold)
    Text(path, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
  }
}

@Composable
private fun StatusChip(title: String, subtitle: String, reachable: Boolean) {
  Row(
    Modifier.clip(RoundedCornerShape(8.dp)).background(if (reachable) Color(0xFF151D35) else Color(0xFF221B22)).padding(horizontal = 10.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    GlowDot(if (reachable) Glow else Amber)
    Spacer(Modifier.width(8.dp))
    Column {
      Text(title, color = TextMain, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
      Text(subtitle, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
  }
}

@Composable
private fun SquareButton(label: String, onClick: () -> Unit) {
  Box(
    Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(Panel).clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) { Text(label, color = TextMain, fontWeight = FontWeight.Bold) }
}

@Composable
private fun CheckRow(text: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Checkbox(
      checked = checked,
      onCheckedChange = onChecked,
      colors = CheckboxDefaults.colors(checkedColor = Purple, uncheckedColor = Muted, checkmarkColor = TextMain),
    )
    Text(text, color = TextMain)
  }
}

@Composable
private fun StudioCard(
  modifier: Modifier = Modifier,
  container: Color = Panel,
  border: BorderStroke = BorderStroke(1.dp, Stroke),
  contentPadding: PaddingValues = PaddingValues(14.dp),
  content: @Composable ColumnScope.() -> Unit,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(8.dp),
    colors = CardDefaults.cardColors(containerColor = container),
    border = border,
  ) {
    Column(Modifier.padding(contentPadding), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
  }
}

@Composable
private fun GlowDot(color: Color) {
  Box(Modifier.size(22.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
    Box(Modifier.size(11.dp).clip(CircleShape).background(color))
  }
}

@Composable
private fun radioColors() = RadioButtonDefaults.colors(selectedColor = Glow, unselectedColor = Muted)

private fun readBytes(context: Context, uri: Uri): ByteArray = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)

private fun parseDetectedPeople(value: String): List<DetectedPerson> = runCatching {
  val items = JSONArray(value.ifBlank { "[]" })
  buildList {
    for (index in 0 until items.length()) {
      val item = items.optJSONObject(index) ?: continue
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
}.getOrDefault(emptyList())

private fun persistReadPermission(context: Context, uri: Uri) {
  try {
    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
  } catch (_: SecurityException) {
    // Providers without persistable grants are protected by immediate foreground-service staging.
  }
}

private fun decodeUriThumbnail(context: Context, uri: Uri): ImageBitmap? = runCatching {
  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
  var sample = 1
  while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) sample *= 2
  val options = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
  context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options)?.asImageBitmap() }
}.getOrNull()

private fun applyResult(result: ProcessResult, onBytes: (ByteArray) -> Unit, onMime: (String) -> Unit, onPath: (String) -> Unit, onMessage: (String) -> Unit) {
  if (result.ok && result.resultBytes != null) {
    onBytes(result.resultBytes)
    onMime(result.mimeType)
    onPath(result.resultPath)
    onMessage(result.message.ifBlank { "Done." })
  } else {
    onMessage("Error: ${result.error ?: "No result returned."}")
  }
}

private fun buildVideoMessage(progress: String, logs: List<String>): String {
  val lines = buildList {
    if (progress.isNotBlank()) add(progress)
    logs.takeLast(8).forEach { if (it.isNotBlank() && it !in this) add(it) }
  }
  return lines.joinToString("\n")
}

private fun extensionFromUri(context: Context, uri: Uri): String {
  val type = context.contentResolver.getType(uri).orEmpty().lowercase()
  return when {
    "quicktime" in type -> ".mov"
    "matroska" in type -> ".mkv"
    "webm" in type -> ".webm"
    else -> ".mp4"
  }
}

private fun saveOutput(context: Context, bytes: ByteArray, mimeType: String): String {
  val isVideo = mimeType.startsWith("video")
  val extension = if (isVideo) ".mp4" else ".png"
  val name = "ForgeUpscale_${System.currentTimeMillis()}$extension"
  val values = ContentValues().apply {
    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
    put(MediaStore.MediaColumns.MIME_TYPE, if (isVideo) "video/mp4" else "image/png")
    put(MediaStore.MediaColumns.RELATIVE_PATH, if (isVideo) "Movies/ForgeUpscale" else "Pictures/ForgeUpscale")
  }
  val collection = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
  val uri = context.contentResolver.insert(collection, values) ?: return "Error: could not create gallery item."
  context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return "Error: could not write gallery item."
  return "Saved to ${if (isVideo) "Movies" else "Pictures"}/ForgeUpscale/$name"
}

private fun saveRemoteOutput(context: Context, client: FaceForgeBridgeClient, jobId: String, mimeType: String): String {
  val isVideo = mimeType.startsWith("video")
  val extension = if (isVideo) ".mp4" else ".png"
  val name = "ForgeUpscale_${System.currentTimeMillis()}$extension"
  return saveRemoteOutput(context, client, jobId, mimeType, name)
}

private fun saveRemoteOutput(context: Context, client: FaceForgeBridgeClient, job: BridgeJob): String {
  val pathName = job.resultPath.replace('\\', '/').substringAfterLast('/').trim()
  val suggested = job.outputName.ifBlank { pathName }.ifBlank {
    val stem = job.inputName.substringBeforeLast('.').toSafeFilePart("video")
    "${stem}_${job.kind.replace("video_", "")}.mp4"
  }
  val extension = suggested.substringAfterLast('.', "mp4").toSafeFilePart("mp4")
  val stem = suggested.substringBeforeLast('.').toSafeFilePart("FaceForge")
  val name = "${stem}_${job.jobId.takeLast(8)}.$extension"
  return saveRemoteOutput(context, client, job.jobId, job.mimeType, name)
}

private fun saveRemoteOutput(
  context: Context,
  client: FaceForgeBridgeClient,
  jobId: String,
  mimeType: String,
  name: String,
): String {
  val isVideo = mimeType.startsWith("video")
  val values = ContentValues().apply {
    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
    put(MediaStore.MediaColumns.MIME_TYPE, if (isVideo) "video/mp4" else "image/png")
    put(MediaStore.MediaColumns.RELATIVE_PATH, if (isVideo) "Movies/ForgeUpscale" else "Pictures/ForgeUpscale")
    put(MediaStore.MediaColumns.IS_PENDING, 1)
  }
  val collection = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
  val uri = context.contentResolver.insert(collection, values) ?: return "Error: could not create gallery item."
  return try {
    context.contentResolver.openOutputStream(uri)?.use { client.downloadJob(jobId, it) }
      ?: throw IllegalStateException("Could not open gallery output.")
    context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    "Saved to ${if (isVideo) "Movies" else "Pictures"}/ForgeUpscale/$name"
  } catch (error: Exception) {
    context.contentResolver.delete(uri, null, null)
    "Error: ${error.message ?: "could not save result."}"
  }
}

private fun String.toSafeFilePart(fallback: String): String =
  trim().replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_', '.').ifBlank { fallback }
