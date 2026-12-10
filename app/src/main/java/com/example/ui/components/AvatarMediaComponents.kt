package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.util.Base64
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.realtime.RelayConfig
import com.example.realtime.RelayUploadClient
import com.example.ui.theme.parseHexColorOrDefault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Renders an AirHub avatar matching `ui/avatar.tsx`:
 * - Supports static images (URL or compact Base64 data URL)
 * - Supports 5s looping animated video avatars (resolved from Relay or Firestore `airhub-avatar://` chunks)
 * - Falls back smoothly to poster frame or styled initials using `accentColor`
 */
@Composable
fun AvatarMediaView(
    name: String,
    avatarUrl: String?,
    accentColor: String? = null,
    size: Dp = 46.dp,
    shape: Shape = CircleShape,
    isOnline: Boolean? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val airColors = com.example.ui.theme.LocalAirHubColors.current
    val parsed = remember(avatarUrl) { RelayConfig.parseAvatarUrl(avatarUrl) }
    var resolvedVideoFile by remember(avatarUrl) { mutableStateOf<File?>(null) }
    var resolvedImageFile by remember(avatarUrl) { mutableStateOf<File?>(null) }

    LaunchedEffect(avatarUrl) {
        resolvedVideoFile = null
        resolvedImageFile = null
        if (parsed.mediaId != null && !avatarUrl.isNullOrBlank()) {
            val file = RelayUploadClient.resolveAvatarToLocalFile(context, avatarUrl)
            if (parsed.isVideo) resolvedVideoFile = file else resolvedImageFile = file
        }
    }

    val bg = parseHexColorOrDefault(accentColor)
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"

    Box(modifier = modifier.size(size)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(bg)
        ) {
            Text(
                text = initial,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = (size.value * 0.38f).sp
            )

            val staticModel: Any? = when {
                resolvedImageFile != null -> resolvedImageFile
                !parsed.posterUrl.isNullOrBlank() -> parsed.posterUrl
                !parsed.isVideo && !parsed.httpOrDataUrl.isNullOrBlank() -> parsed.httpOrDataUrl
                else -> null
            }
            if (staticModel != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(staticModel)
                        .crossfade(true)
                        .build(),
                    contentDescription = "$name avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            val videoSource: String? = when {
                resolvedVideoFile != null -> resolvedVideoFile?.absolutePath
                parsed.isVideo && !parsed.httpOrDataUrl.isNullOrBlank() -> parsed.httpOrDataUrl
                else -> null
            }
            if (!videoSource.isNullOrBlank()) {
                LoopingMutedVideoSurface(
                    source = videoSource,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (isOnline == true) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size * 0.27f).coerceIn(10.dp, 13.dp))
                    .clip(CircleShape)
                    .background(airColors.primary)
                    .border(2.dp, airColors.card, CircleShape)
            )
        }
    }
}

@Composable
private fun LoopingMutedVideoSurface(
    source: String,
    modifier: Modifier = Modifier
) {
    val playerHolder = remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(source) {
        onDispose {
            runCatching {
                playerHolder.value?.stop()
                playerHolder.value?.release()
            }
            playerHolder.value = null
        }
    }

    AndroidView(
        factory = { ctx ->
            FrameLayout(ctx).apply {
                val tv = TextureView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                            runCatching {
                                val mp = MediaPlayer().apply {
                                    setSurface(android.view.Surface(st))
                                    setDataSource(source)
                                    isLooping = true
                                    setVolume(0f, 0f)
                                    setOnPreparedListener { it.start() }
                                    setOnErrorListener { m, _, _ -> m.release(); true }
                                    prepareAsync()
                                }
                                playerHolder.value = mp
                            }
                        }
                        override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) {}
                        override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean {
                            runCatching { playerHolder.value?.release() }
                            playerHolder.value = null
                            return true
                        }
                        override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}
                    }
                }
                addView(tv)
            }
        },
        modifier = modifier
    )
}

/**
 * Interactive Avatar Image Pan/Zoom Crop + 5-second Video Avatar Trimmer (up to 100 MB).
 */
@Composable
fun AvatarMediaEditorDialog(
    uid: String,
    title: String = "Customize Avatar",
    onDismiss: () -> Unit,
    onAvatarUploaded: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var isVideo by remember { mutableStateOf(false) }
    var rawBytes by remember { mutableStateOf<ByteArray?>(null) }
    var mimeType by remember { mutableStateOf("image/jpeg") }
    var fileName by remember { mutableStateOf("avatar") }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var zoom by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    var videoDurationSec by remember { mutableFloatStateOf(5f) }
    var trimRange by remember { mutableStateOf(0f..5f) }

    var uploading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        selectedUri = uri
        errorMsg = null
        scope.launch(Dispatchers.IO) {
            val type = context.contentResolver.getType(uri).orEmpty()
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes == null) {
                errorMsg = "Could not read selected file"
                return@launch
            }
            if (bytes.size > 100 * 1024 * 1024) {
                errorMsg = "Media must be under 100 MB"
                return@launch
            }
            val videoSelected = type.startsWith("video/", ignoreCase = true)
            mimeType = type.ifBlank { if (videoSelected) "video/mp4" else "image/jpeg" }
            fileName = if (videoSelected) "avatar.mp4" else "avatar.jpg"
            isVideo = videoSelected
            rawBytes = bytes
            zoom = 1f
            offsetX = 0f
            offsetY = 0f

            if (videoSelected) {
                val retriever = MediaMetadataRetriever()
                runCatching {
                    retriever.setDataSource(context, uri)
                    val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
                    val durSec = (durMs / 1000f).coerceAtLeast(1f)
                    videoDurationSec = durSec
                    trimRange = 0f..minOf(5f, durSec)
                    previewBitmap = retriever.getFrameAtTime(0L)
                }
                runCatching { retriever.release() }
            } else {
                previewBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }
    }

    Dialog(onDismissRequest = { if (!uploading) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    "Pick any photo or up to 5-second animated video (max 100 MB).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !uploading,
                        modifier = Modifier.weight(1f).testTag("pick_avatar_image")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Photo")
                    }
                    OutlinedButton(
                        onClick = {
                            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        enabled = !uploading,
                        modifier = Modifier.weight(1f).testTag("pick_avatar_video")
                    ) {
                        Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("5s Video")
                    }
                }

                previewBitmap?.let { bmp ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(210.dp)
                            .align(Alignment.CenterHorizontally)
                            .clip(CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    offsetX = (offsetX + dragAmount.x).coerceIn(-160f, 160f)
                                    offsetY = (offsetY + dragAmount.y).coerceIn(-160f, 160f)
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val scale = maxOf(size.width / bmp.width, size.height / bmp.height) * zoom
                            val drawW = bmp.width * scale
                            val drawH = bmp.height * scale
                            val left = (size.width - drawW) / 2f + offsetX
                            val top = (size.height - drawH) / 2f + offsetY
                            drawContext.canvas.nativeCanvas.drawBitmap(
                                bmp,
                                null,
                                RectF(left, top, left + drawW, top + drawH),
                                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom", modifier = Modifier.size(18.dp))
                        Slider(
                            value = zoom,
                            onValueChange = { zoom = it },
                            valueRange = 1f..3f,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${String.format("%.1f", zoom)}x", style = MaterialTheme.typography.labelMedium)
                    }

                    if (isVideo && videoDurationSec > 5f) {
                        val loopLen = (trimRange.endInclusive - trimRange.start).coerceIn(0.5f, 5f)
                        Text(
                            "Loop segment: ${String.format("%.1f", trimRange.start)}s – ${String.format("%.1f", trimRange.start + loopLen)}s (max 5s)",
                            style = MaterialTheme.typography.labelSmall
                        )
                        RangeSlider(
                            value = trimRange,
                            onValueChange = { next ->
                                val clampedEnd = minOf(next.start + 5f, next.endInclusive)
                                trimRange = next.start..clampedEnd.coerceAtLeast(next.start + 0.5f)
                            },
                            valueRange = 0f..videoDurationSec
                        )
                    }
                }

                if (uploading) {
                    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                    Text("Uploading avatar media ($progress%)…", style = MaterialTheme.typography.labelSmall)
                }

                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, enabled = !uploading) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = !uploading && rawBytes != null,
                        onClick = {
                            val sourceBytes = rawBytes ?: return@Button
                            uploading = true
                            errorMsg = null
                            scope.launch {
                                runCatching {
                                    if (isVideo) {
                                        val posterDataUrl = withContext(Dispatchers.IO) {
                                            previewBitmap?.let { encodeCroppedBitmapDataUrl(it, 192, zoom, offsetX, offsetY) }
                                        }
                                        val uploaded = RelayUploadClient.uploadAvatarMedia(
                                            context = context,
                                            uid = uid,
                                            bytes = sourceBytes,
                                            mimeType = mimeType,
                                            fileName = fileName,
                                            isVideo = true,
                                            posterDataUrl = posterDataUrl,
                                            onProgress = { progress = it }
                                        )
                                        onAvatarUploaded(uploaded)
                                    } else {
                                        val (croppedBytes, compactUrl) = withContext(Dispatchers.IO) {
                                            val bmp = previewBitmap ?: BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size)
                                            encodeCroppedBitmap(bmp, 512, zoom, offsetX, offsetY)
                                        }
                                        val uploaded = RelayUploadClient.uploadAvatarMedia(
                                            context = context,
                                            uid = uid,
                                            bytes = croppedBytes,
                                            mimeType = "image/jpeg",
                                            fileName = "avatar.jpg",
                                            isVideo = false,
                                            compactDataUrl = compactUrl,
                                            onProgress = { progress = it }
                                        )
                                        onAvatarUploaded(uploaded)
                                    }
                                    onDismiss()
                                }.onFailure { err ->
                                    errorMsg = err.message ?: "Avatar upload failed"
                                }
                                uploading = false
                            }
                        },
                        modifier = Modifier.testTag("save_avatar_media_btn")
                    ) {
                        if (uploading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Text("Apply Avatar")
                    }
                }
            }
        }
    }
}

private fun renderCroppedBitmap(src: Bitmap, outSize: Int, zoom: Float, offsetX: Float, offsetY: Float): Bitmap {
    val out = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(out)
    val scale = maxOf(outSize.toFloat() / src.width, outSize.toFloat() / src.height) * zoom
    val drawW = src.width * scale
    val drawH = src.height * scale
    val previewToOut = outSize / 210f
    val left = (outSize - drawW) / 2f + offsetX * previewToOut
    val top = (outSize - drawH) / 2f + offsetY * previewToOut
    canvas.drawBitmap(src, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    return out
}

private fun encodeCroppedBitmap(src: Bitmap, outSize: Int, zoom: Float, offsetX: Float, offsetY: Float): Pair<ByteArray, String> {
    val cropped = renderCroppedBitmap(src, outSize, zoom, offsetX, offsetY)
    val baos = ByteArrayOutputStream()
    cropped.compress(Bitmap.CompressFormat.JPEG, 85, baos)
    val bytes = baos.toByteArray()
    val dataUrl = "data:image/jpeg;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}"
    return bytes to dataUrl
}

private fun encodeCroppedBitmapDataUrl(src: Bitmap, outSize: Int, zoom: Float, offsetX: Float, offsetY: Float): String {
    val cropped = renderCroppedBitmap(src, outSize, zoom, offsetX, offsetY)
    val baos = ByteArrayOutputStream()
    cropped.compress(Bitmap.CompressFormat.JPEG, 70, baos)
    return "data:image/jpeg;base64,${Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)}"
}
