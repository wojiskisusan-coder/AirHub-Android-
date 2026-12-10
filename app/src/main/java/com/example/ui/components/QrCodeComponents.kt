package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.UserPublicProfile
import com.example.ui.theme.LocalAirHubColors
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.util.concurrent.Executors

/**
 * Exact 1-to-1 replication of `ProfileQrModal.tsx` (PDF Page 13):
 * - Header `[ AnimatedQrMatrixLucideIcon + "QR Code & Connect" | Close ]`
 * - Segmented pill `[ My code | Connect by code ]`
 * - Overlapping `-28.dp` avatar above crisp QR matrix card
 * - Bottom `[ Copy link | Share ]` action pills
 */
@Composable
fun ProfileQrModal(
    profile: UserPublicProfile,
    onDismiss: () -> Unit,
    onResolveScannedTarget: (String) -> Unit
) {
    val airColors = LocalAirHubColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var tab by remember { mutableIntStateOf(0) }
    var manualInput by remember { mutableStateOf("") }
    var copiedFeedback by remember { mutableStateOf(false) }

    val shareUrl = remember(profile.uid) { "https://air-hub-chats.vercel.app/?chatId=${profile.uid}" }
    val qrBitmap = remember(shareUrl) { generateQrBitmap(shareUrl, 512) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = airColors.card,
            border = BorderStroke(1.dp, airColors.border),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(airColors.accent)
                        ) {
                            AnimatedQrMatrixLucideIcon(tint = airColors.accentForeground, size = 19.dp)
                        }
                        Text(
                            text = "QR Code & Connect",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = airColors.foreground
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(LucideIcons.Close, contentDescription = "Close", tint = airColors.mutedForeground, modifier = Modifier.size(18.dp))
                    }
                }

                // Segmented pill: My code | Connect by code
                Surface(
                    shape = CircleShape,
                    color = airColors.secondary.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, airColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            Triple(0, "My code", "qr_tab_share"),
                            Triple(1, "Connect by code", "qr_tab_scan")
                        ).forEach { (idx, label, tag) ->
                            val selected = tab == idx
                            Surface(
                                shape = CircleShape,
                                color = if (selected) airColors.card else Color.Transparent,
                                shadowElevation = if (selected) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(CircleShape)
                                    .clickable { tab = idx }
                                    .testTag(tag)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) airColors.foreground else airColors.mutedForeground
                                    )
                                }
                            }
                        }
                    }
                }

                if (tab == 0) {
                    // Overlapping avatar on top of QR card
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = airColors.secondary.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, airColors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 40.dp, bottom = 18.dp, start = 16.dp, end = 16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(profile.displayName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                                    VerifiedBadge(profile.verifiedBadge, size = 16.dp, interactive = false)
                                }
                                Text(profile.handle, fontSize = 12.sp, color = airColors.mutedForeground)

                                if (qrBitmap != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(204.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(Color.White)
                                            .border(1.dp, airColors.border, RoundedCornerShape(18.dp))
                                            .padding(12.dp)
                                    ) {
                                        Image(
                                            bitmap = qrBitmap.asImageBitmap(),
                                            contentDescription = "Profile QR Code",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .offset(y = (-28).dp)
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(airColors.card)
                                .border(3.dp, airColors.card, CircleShape)
                        ) {
                            AvatarMediaView(
                                name = profile.displayName,
                                avatarUrl = profile.avatarUrl,
                                accentColor = profile.accentColor,
                                size = 54.dp,
                                shape = CircleShape
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(shareUrl))
                                copiedFeedback = true
                            },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, airColors.border),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(LucideIcons.Copy, contentDescription = null, tint = airColors.foreground, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (copiedFeedback) "Copied" else "Copy link", color = airColors.foreground, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Connect with me on AirHub (${profile.handle}): $shareUrl")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share AirHub Contact"))
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(LucideIcons.Share2, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share", fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    var hasCamPerm by remember {
                        mutableStateOf(
                            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        )
                    }
                    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                        hasCamPerm = granted
                    }

                    if (hasCamPerm) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black)
                        ) {
                            CameraQrScannerPreview(
                                onBarcodeDetected = { raw ->
                                    onResolveScannedTarget(raw)
                                    onDismiss()
                                }
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                        ) {
                            Icon(LucideIcons.ScanLine, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(28.dp))
                            Text("Camera permission is needed to scan QR codes.", style = MaterialTheme.typography.bodySmall, color = airColors.mutedForeground)
                            Button(
                                onClick = { permLauncher.launch(Manifest.permission.CAMERA) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary)
                            ) {
                                Text("Grant Camera")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = manualInput,
                        onValueChange = { manualInput = it },
                        label = { Text("Or paste link, @handle, or UID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = manualInput.isNotBlank(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                        onClick = {
                            onResolveScannedTarget(manualInput.trim())
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Find User", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@Composable
private fun CameraQrScannerPreview(onBarcodeDetected: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    var detected by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val future = ProcessCameraProvider.getInstance(ctx)
            future.addListener({
                val provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val scanner = BarcodeScanning.getClient()
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build().also { ia ->
                        ia.setAnalyzer(executor) { imageProxy ->
                            val mediaImage = imageProxy.image
                            if (mediaImage != null && !detected) {
                                val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                scanner.process(input)
                                    .addOnSuccessListener { barcodes ->
                                        val first = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                        if (!first.isNullOrBlank() && !detected) {
                                            detected = true
                                            onBarcodeDetected(first)
                                        }
                                    }
                                    .addOnCompleteListener { imageProxy.close() }
                            } else {
                                imageProxy.close()
                            }
                        }
                    }
                runCatching {
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
        modifier = Modifier.fillMaxSize()
    )
}

fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
    return runCatching {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
            }
        }
        bmp
    }.getOrNull()
}
