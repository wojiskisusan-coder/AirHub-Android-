package com.example.ui.components

import android.content.Intent
import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.AttachmentMeta
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AttachmentCardView(
    attachment: AttachmentMeta,
    isMine: Boolean,
    cachedFile: File?,
    onRequestDecrypt: suspend () -> File?,
    onCancelUpload: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var localFile by remember(attachment.id, cachedFile) {
        mutableStateOf(
            cachedFile ?: attachment.localTempPath?.let { File(it) }?.takeIf { it.exists() }
        )
    }
    var downloading by remember { mutableStateOf(false) }
    var playingAudio by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    val isImage = attachment.mimeType.startsWith("image/", ignoreCase = true)
    val isAudio = attachment.mimeType.startsWith("audio/", ignoreCase = true)
    val isVideo = attachment.mimeType.startsWith("video/", ignoreCase = true)

    // Auto-decrypt compact images (<= 5 MB) just like AttachmentCard.tsx
    LaunchedEffect(attachment.id, attachment.status) {
        if (attachment.status == "complete" &&
            isImage &&
            attachment.totalBytes <= 5L * 1024L * 1024L &&
            localFile == null
        ) {
            downloading = true
            localFile = runCatching { onRequestDecrypt() }.getOrNull()
            downloading = false
        }
    }

    DisposableEffect(attachment.id) {
        onDispose {
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
            mediaPlayer = null
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (isImage && localFile != null) {
                AsyncImage(
                    model = localFile,
                    contentDescription = attachment.fileName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { openFileWithSystem(context, localFile!!, attachment.mimeType) }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .clickable(enabled = attachment.status == "complete" && !downloading) {
                            scope.launch {
                                val file = localFile ?: run {
                                    downloading = true
                                    val decrypted = runCatching { onRequestDecrypt() }.getOrNull()
                                    downloading = false
                                    localFile = decrypted
                                    decrypted
                                }
                                if (file != null) {
                                    if (isAudio) {
                                        if (playingAudio) {
                                            runCatching { mediaPlayer?.pause() }
                                            playingAudio = false
                                        } else {
                                            runCatching {
                                                mediaPlayer?.release()
                                                mediaPlayer = MediaPlayer().apply {
                                                    setDataSource(file.absolutePath)
                                                    setOnCompletionListener { playingAudio = false }
                                                    prepare()
                                                    start()
                                                }
                                                playingAudio = true
                                            }
                                        }
                                    } else {
                                        openFileWithSystem(context, file, attachment.mimeType)
                                    }
                                }
                            }
                        }
                ) {
                    when {
                        downloading -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        attachment.status == "uploading" -> Icon(Icons.Default.AttachFile, contentDescription = "Uploading", tint = MaterialTheme.colorScheme.primary)
                        isAudio && playingAudio -> Icon(Icons.Default.Pause, contentDescription = "Pause audio", tint = MaterialTheme.colorScheme.primary)
                        isAudio -> Icon(Icons.Default.PlayArrow, contentDescription = "Play audio", tint = MaterialTheme.colorScheme.primary)
                        localFile != null -> Icon(
                            imageVector = when {
                                isImage -> Icons.Default.Image
                                isVideo -> Icons.Default.VideoFile
                                else -> Icons.Default.AttachFile
                            },
                            contentDescription = "Open file",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        else -> Icon(Icons.Default.Download, contentDescription = "Decrypt and download", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = attachment.fileName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaText = buildString {
                        append(formatBytes(attachment.totalBytes))
                        if (attachment.status == "uploading") {
                            append(" · ${attachment.progress}%")
                            if (attachment.speedBps > 0) append(" · ${formatBytes(attachment.speedBps)}/s")
                        } else if (isAudio) {
                            append(" · Voice Note")
                        } else if (localFile != null) {
                            append(" · Ready to open")
                        } else {
                            append(" · Tap to decrypt")
                        }
                    }
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                if (attachment.status == "uploading" && isMine && onCancelUpload != null) {
                    IconButton(onClick = onCancelUpload, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel upload", modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (attachment.status == "uploading") {
                LinearProgressIndicator(
                    progress = { (attachment.progress / 100f).coerceIn(0.03f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                )
            }
        }
    }
}

private fun openFileWithSystem(context: android.content.Context, file: File, mimeType: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Open ${file.name}"))
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format("%.1f MB", mb)
}
