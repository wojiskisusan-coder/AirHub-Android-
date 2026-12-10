package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.crypto.E2eeCryptoManager
import com.example.data.AirHubThemeId
import com.example.data.AvailabilityStatus
import com.example.data.BadgeTier
import com.example.data.ConversationDoc
import com.example.data.ConversationTrustState
import com.example.data.DecryptedMessage
import com.example.data.ReplyQuote
import com.example.data.UserPublicProfile
import com.example.data.VrtDotTone
import com.example.data.VrtPrefs
import com.example.data.VrtStatusItem
import com.example.ui.components.AnimatedVoiceWaveformBars
import com.example.ui.components.AttachmentCardView
import com.example.ui.components.AvatarMediaView
import com.example.ui.components.ExpressionTray
import com.example.ui.components.LucideIcons
import com.example.ui.components.RichEmojiText
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VerticalReelTransition
import com.example.ui.theme.AirHubThemes
import com.example.ui.theme.LocalAirHubColors
import com.example.ui.theme.TelegramDoodleBackdrop
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DirectChatScreen(
    myProfile: UserPublicProfile,
    peer: UserPublicProfile,
    conversation: ConversationDoc?,
    trustState: ConversationTrustState,
    messages: List<DecryptedMessage>,
    isPeerOnline: Boolean,
    isPeerTyping: Boolean,
    isPeerRecording: Boolean,
    vrtPrefs: VrtPrefs,
    appThemeId: String,
    perChatThemeId: String?,
    recentEmojis: List<String>,
    selectedSkinTone: String,
    decryptedCache: Map<String, File>,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSendText: (String, ReplyQuote?, String?) -> Unit,
    onSendAttachment: (Uri, String, ReplyQuote?) -> Unit,
    onSendVoiceNote: (File) -> Unit,
    onDecryptAttachment: suspend (DecryptedMessage) -> File?,
    onEditMessage: (String, String, ReplyQuote?) -> Unit,
    onDeleteMessages: (List<String>) -> Unit,
    onToggleReaction: (String, String, String?) -> Unit,
    onTogglePinMessage: (String?, String?) -> Unit,
    onForwardMessage: (String) -> Unit,
    onTypingSignal: (Boolean, String) -> Unit,
    onAcceptRequest: () -> Unit,
    onDeclineRequest: () -> Unit,
    onSendRequest: () -> Unit,
    onStartAudioCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onOpenContactInfo: () -> Unit,
    onChangeChatTheme: (String?) -> Unit,
    onRecordRecentEmoji: (String) -> Unit,
    onSkinToneChanged: (String) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val airColors = LocalAirHubColors.current
    val dark = airColors.isDark
    val effectivePalette = AirHubThemes.paletteFor(perChatThemeId ?: appThemeId)
    val canvasColor = effectivePalette.canvasColor(dark)

    var inputText by remember { mutableStateOf("") }
    var expressionTrayOpen by remember { mutableStateOf(false) }
    var attachmentSheetOpen by remember { mutableStateOf(false) }
    var themePickerOpen by remember { mutableStateOf(false) }
    var pollDialogOpen by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }

    var replyTarget by remember { mutableStateOf<ReplyQuote?>(null) }
    var editTarget by remember { mutableStateOf<DecryptedMessage?>(null) }
    var actionTargetMsg by remember { mutableStateOf<DecryptedMessage?>(null) }
    val selectedIds = remember { mutableStateListOf<String>() }
    var confirmBatchDelete by remember { mutableStateOf(false) }

    var isRecording by remember { mutableStateOf(false) }
    var recordingSec by remember { mutableLongStateOf(0L) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var activeAudioFile by remember { mutableStateOf<File?>(null) }
    var cameraTempFile by remember { mutableStateOf<File?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, expressionTrayOpen) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    LaunchedEffect(inputText) {
        if (inputText.isNotBlank()) {
            onTypingSignal(true, "typing")
            delay(2500)
            onTypingSignal(false, "typing")
        } else {
            onTypingSignal(false, "typing")
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            onTypingSignal(true, "recording")
            recordingSec = 0L
            while (isRecording) {
                delay(1000)
                recordingSec += 1
            }
        } else {
            onTypingSignal(false, "recording")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                activeRecorder?.stop()
                activeRecorder?.release()
            }
            activeRecorder = null
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            onSendAttachment(uri, inputText.trim(), replyTarget)
            inputText = ""
            replyTarget = null
        }
    }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            onSendAttachment(uri, inputText.trim(), replyTarget)
            inputText = ""
            replyTarget = null
        }
    }
    val cameraCaptureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = cameraTempFile
        if (ok && file != null && file.exists()) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            onSendAttachment(uri, inputText.trim(), replyTarget)
            inputText = ""
            replyTarget = null
        }
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val file = File(context.cacheDir, "cam_${System.currentTimeMillis()}.jpg")
            cameraTempFile = file
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraCaptureLauncher.launch(uri)
        } else {
            onShowToast("Camera permission required to take a photo")
        }
    }
    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            runCatching {
                val out = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
                val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
                rec.setAudioSource(MediaRecorder.AudioSource.MIC)
                rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                rec.setAudioEncodingBitRate(96000)
                rec.setAudioSamplingRate(44100)
                rec.setOutputFile(out.absolutePath)
                rec.prepare()
                rec.start()
                activeAudioFile = out
                activeRecorder = rec
                isRecording = true
            }.onFailure { onShowToast("Unable to start microphone recorder") }
        } else {
            onShowToast("Microphone permission required for voice notes")
        }
    }
    val locationPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            runCatching {
                LocationServices.getFusedLocationProviderClient(context).lastLocation
                    .addOnSuccessListener { loc ->
                        if (loc != null) {
                            onSendText(
                                "📍 Shared Location (${String.format("%.4f", loc.latitude)}, ${String.format("%.4f", loc.longitude)})\nhttps://maps.google.com/?q=${loc.latitude},${loc.longitude}",
                                replyTarget,
                                null
                            )
                            replyTarget = null
                        } else {
                            onShowToast("Unable to get current GPS fix")
                        }
                    }
            }
        } else {
            onShowToast("Location permission denied")
        }
    }

    val vrtItems = remember(isPeerOnline, isPeerTyping, isPeerRecording, peer.availability, peer.updatedAtMs) {
        when {
            isPeerRecording -> listOf(VrtStatusItem("rec", VrtDotTone.AMBER, "Recording voice note…", false))
            isPeerTyping -> listOf(VrtStatusItem("typ", VrtDotTone.GREEN, "Typing…", false))
            isPeerOnline -> {
                val availLabel = when (peer.availability) {
                    AvailabilityStatus.IN_CALL -> "In a call"
                    AvailabilityStatus.BUSY -> "Busy"
                    AvailabilityStatus.AWAY -> "Away"
                    AvailabilityStatus.AVAILABLE -> "Active"
                }
                listOf(
                    VrtStatusItem("on_1", VrtDotTone.GREEN, availLabel, true),
                    VrtStatusItem("on_2", VrtDotTone.PRIMARY, "End-to-End Encrypted", true)
                )
            }
            else -> {
                val seen = if (peer.updatedAtMs > 0L) "Last seen ${formatCompactTime(peer.updatedAtMs)}" else "Offline"
                listOf(
                    VrtStatusItem("off_1", VrtDotTone.RED, "Currently Offline", false),
                    VrtStatusItem("off_2", VrtDotTone.SLATE, seen, true)
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(canvasColor)
            .imePadding()
    ) {
        // Exact `.airhub-glass-header` from `ChatView.tsx`
        Surface(
            color = airColors.card.copy(alpha = 0.88f),
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                if (selectedIds.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(onClick = { selectedIds.clear() }) {
                                Icon(LucideIcons.Close, contentDescription = "Cancel selection", tint = airColors.foreground, modifier = Modifier.size(20.dp))
                            }
                            Surface(
                                shape = CircleShape,
                                color = airColors.destructive.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = "${selectedIds.size} selected",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = airColors.destructive,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { confirmBatchDelete = true },
                            modifier = Modifier.testTag("batch_delete_button")
                        ) {
                            Icon(LucideIcons.Trash2, contentDescription = "Delete selected", tint = airColors.destructive, modifier = Modifier.size(20.dp))
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .padding(horizontal = 6.dp)
                    ) {
                        if (showBackButton) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("chat_back_button")
                            ) {
                                Icon(
                                    LucideIcons.ArrowLeft,
                                    contentDescription = "Back",
                                    tint = airColors.foreground,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenContactInfo)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            AvatarMediaView(
                                name = peer.displayName,
                                avatarUrl = peer.avatarUrl,
                                accentColor = peer.accentColor,
                                size = 40.dp,
                                isOnline = isPeerOnline
                            )
                            Column(Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = peer.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        ),
                                        color = airColors.foreground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    VerifiedBadge(peer.verifiedBadge, size = 15.dp, customPerks = peer.badgePerks)
                                }
                                VerticalReelTransition(items = vrtItems, prefs = vrtPrefs)
                            }
                        }
                        IconButton(
                            onClick = onStartAudioCall,
                            enabled = trustState.canCall,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("chat_audio_call_button")
                        ) {
                            Icon(
                                LucideIcons.Phone,
                                contentDescription = "Voice Call",
                                tint = if (trustState.canCall) airColors.foreground else airColors.mutedForeground.copy(alpha = 0.4f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = onStartVideoCall,
                            enabled = trustState.canCall,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("chat_video_call_button")
                        ) {
                            Icon(
                                LucideIcons.Video,
                                contentDescription = "Video Call",
                                tint = if (trustState.canCall) airColors.foreground else airColors.mutedForeground.copy(alpha = 0.4f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { moreMenuOpen = true },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    LucideIcons.MoreVertical,
                                    contentDescription = "Chat options",
                                    tint = airColors.foreground,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = moreMenuOpen,
                                onDismissRequest = { moreMenuOpen = false },
                                containerColor = airColors.popover
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Chat Wallpaper & Theme", color = airColors.foreground) },
                                    leadingIcon = { Icon(LucideIcons.Palette, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(18.dp)) },
                                    onClick = { moreMenuOpen = false; themePickerOpen = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Contact Info & Keys", color = airColors.foreground) },
                                    leadingIcon = { Icon(LucideIcons.User, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(18.dp)) },
                                    onClick = { moreMenuOpen = false; onOpenContactInfo() }
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = airColors.border.copy(alpha = 0.8f))
            }
        }

        // Telegram-style Pinned Message Bar from `ChatView.tsx`
        val pinnedPreview = conversation?.pinnedPreview
        if (!pinnedPreview.isNullOrBlank()) {
            Surface(
                color = airColors.card.copy(alpha = 0.92f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(airColors.primary.copy(alpha = 0.14f))
                            ) {
                                Icon(LucideIcons.Pin, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(14.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Pinned Message",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = airColors.primary
                                )
                                Text(
                                    text = pinnedPreview,
                                    fontSize = 12.sp,
                                    color = airColors.mutedForeground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = { onTogglePinMessage(null, null) }, modifier = Modifier.size(30.dp)) {
                            Icon(LucideIcons.Close, contentDescription = "Unpin", tint = airColors.mutedForeground, modifier = Modifier.size(15.dp))
                        }
                    }
                    HorizontalDivider(color = airColors.border.copy(alpha = 0.7f))
                }
            }
        }

        // Message Request / Unverified Banner from `ChatView.tsx`
        if (trustState.isPendingIncoming || trustState.isPendingOutgoing || trustState.needsRequestFirst) {
            Surface(
                color = Color(0xFFF59E0B).copy(alpha = 0.10f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                LucideIcons.ShieldCheck,
                                contentDescription = null,
                                tint = if (dark) Color(0xFFFBBF24) else Color(0xFFD97706),
                                modifier = Modifier.size(17.dp)
                            )
                            Column {
                                Text(
                                    text = "Unverified Contact · Message Request",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = airColors.foreground
                                )
                                Text(
                                    text = when {
                                        trustState.isPendingIncoming -> "${peer.displayName} wants to connect with you."
                                        trustState.isPendingOutgoing -> "Request sent · Waiting for ${peer.displayName} to accept."
                                        else -> "Verified automatically after request acceptance."
                                    },
                                    fontSize = 11.sp,
                                    color = airColors.mutedForeground
                                )
                            }
                        }
                        when {
                            trustState.isPendingIncoming -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = onDeclineRequest,
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, airColors.border),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.height(32.dp)
                                ) { Text("Decline", fontSize = 12.sp, color = airColors.foreground) }
                                Button(
                                    onClick = onAcceptRequest,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                    modifier = Modifier.height(32.dp)
                                ) { Text("Accept", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                            }
                            trustState.needsRequestFirst -> Button(
                                onClick = onSendRequest,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier.height(32.dp)
                            ) { Text("Send Request", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    HorizontalDivider(color = Color(0xFFF59E0B).copy(alpha = 0.30f))
                }
            }
        }

        // Unified Telegram Doodle Backdrop enclosing Message List + Floating Composer (`ChatView.tsx`)
        TelegramDoodleBackdrop(
            canvasColor = canvasColor,
            isDark = dark || effectivePalette.id == AirHubThemeId.MIDNIGHT,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            val useTierOutOverride = effectivePalette.id == AirHubThemeId.DEFAULT && myProfile.verifiedBadge != BadgeTier.NONE
            val (paletteOutBg, paletteOutFg) = effectivePalette.outgoingBubble(dark)
            val outBg = if (useTierOutOverride) airColors.bubbleOut else paletteOutBg
            val outFg = if (useTierOutOverride) airColors.bubbleOutForeground else paletteOutFg
            val (inBg, inFg) = effectivePalette.incomingBubble(dark)

            Column(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    itemsIndexed(messages, key = { _, m -> m.id }) { index, msg ->
                        val isMine = msg.senderId == myProfile.uid
                        val isSelected = msg.id in selectedIds
                        val prevSameSender = index > 0 && messages[index - 1].senderId == msg.senderId
                        val showDateBadge = index == 0 || !isSameDay(messages[index - 1].createdAtMs, msg.createdAtMs)

                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (showDateBadge) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = airColors.card.copy(alpha = 0.92f),
                                        border = BorderStroke(1.dp, airColors.border.copy(alpha = 0.8f)),
                                        shadowElevation = 1.dp
                                    ) {
                                        Text(
                                            text = formatChatDateBadge(msg.createdAtMs),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = airColors.mutedForeground,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .let {
                                        if (isSelected) it.background(airColors.primary.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                                        else it
                                    }
                                    .combinedClickable(
                                        onClick = {
                                            if (selectedIds.isNotEmpty()) {
                                                if (isSelected) selectedIds.remove(msg.id) else selectedIds.add(msg.id)
                                            } else {
                                                actionTargetMsg = msg
                                            }
                                        },
                                        onLongClick = {
                                            if (isSelected) selectedIds.remove(msg.id) else selectedIds.add(msg.id)
                                        }
                                    )
                            ) {
                                if (isMine) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(airColors.card.copy(alpha = 0.82f))
                                            .border(1.dp, airColors.border.copy(alpha = 0.65f), CircleShape)
                                            .clickable { actionTargetMsg = msg }
                                    ) {
                                        Icon(
                                            imageVector = LucideIcons.SmilePlus,
                                            contentDescription = "React or message options",
                                            tint = airColors.mutedForeground,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                val bubbleShape = RoundedCornerShape(
                                    topStart = if (!isMine && !prevSameSender) 4.dp else 16.dp,
                                    topEnd = if (isMine && !prevSameSender) 4.dp else 16.dp,
                                    bottomStart = 16.dp,
                                    bottomEnd = 16.dp
                                )
                                Surface(
                                    color = if (isMine) outBg else inBg,
                                    shape = bubbleShape,
                                    border = if (!isMine) BorderStroke(1.dp, airColors.border.copy(alpha = 0.55f)) else null,
                                    shadowElevation = 1.dp,
                                    modifier = Modifier.widthIn(min = 84.dp, max = 290.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        msg.forwardedFrom?.takeIf { it.isNotBlank() }?.let { fw ->
                                            Text(
                                                text = "Forwarded from $fw",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = airColors.primary
                                            )
                                        }
                                        msg.replyTo?.let { rq ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(IntrinsicSize.Min)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        if (dark) Color.White.copy(alpha = 0.09f)
                                                        else Color.Black.copy(alpha = 0.06f)
                                                    )
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(3.dp)
                                                        .fillMaxHeight()
                                                        .background(airColors.primary)
                                                )
                                                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                                    Text(
                                                        text = rq.senderName,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = airColors.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = rq.snippet,
                                                        fontSize = 12.sp,
                                                        color = (if (isMine) outFg else inFg).copy(alpha = 0.80f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                        msg.attachment?.let { att ->
                                            AttachmentCardView(
                                                attachment = att,
                                                isMine = isMine,
                                                cachedFile = decryptedCache[msg.id],
                                                onRequestDecrypt = { onDecryptAttachment(msg) }
                                            )
                                        }
                                        if (msg.text.isNotBlank()) {
                                            MessageBodyOrPoll(msg.text, textColor = if (isMine) outFg else inFg)
                                        }
                                        if (msg.reactions.isNotEmpty()) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                msg.reactions.values.groupingBy { it }.eachCount().forEach { (emoji, count) ->
                                                    Surface(
                                                        color = airColors.card.copy(alpha = 0.86f),
                                                        border = BorderStroke(1.dp, airColors.border),
                                                        shape = CircleShape,
                                                        modifier = Modifier.clickable {
                                                            onToggleReaction(msg.id, emoji, msg.reactions[myProfile.uid])
                                                        }
                                                    ) {
                                                        Text(
                                                            text = if (count > 1) "$emoji $count" else emoji,
                                                            fontSize = 12.sp,
                                                            color = airColors.foreground,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.End,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.align(Alignment.End)
                                        ) {
                                            val metaColor = (if (isMine) outFg else inFg).copy(alpha = 0.62f)
                                            if (msg.editedAtMs != null) {
                                                Text("edited · ", fontSize = 10.sp, color = metaColor)
                                            }
                                            Text(
                                                text = formatCompactTime(msg.createdAtMs),
                                                fontSize = 10.5.sp,
                                                color = metaColor
                                            )
                                            if (isMine) {
                                                Spacer(Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = LucideIcons.CheckCheck,
                                                    contentDescription = "Read",
                                                    tint = airColors.readTick,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (!isMine) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .padding(start = 6.dp)
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(airColors.card.copy(alpha = 0.82f))
                                            .border(1.dp, airColors.border.copy(alpha = 0.65f), CircleShape)
                                            .clickable { actionTargetMsg = msg }
                                    ) {
                                        Icon(
                                            imageVector = LucideIcons.SmilePlus,
                                            contentDescription = "React or message options",
                                            tint = airColors.mutedForeground,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Reply / Edit preview strip matching `ChatView.tsx`
                if (replyTarget != null || editTarget != null) {
                    Surface(
                        color = airColors.card.copy(alpha = 0.94f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            HorizontalDivider(color = airColors.border)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(30.dp)
                                        .background(airColors.primary, CircleShape)
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = if (editTarget != null) "Editing message" else "Replying to ${replyTarget?.senderName}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = airColors.primary
                                    )
                                    Text(
                                        text = editTarget?.text ?: replyTarget?.snippet.orEmpty(),
                                        fontSize = 12.sp,
                                        color = airColors.mutedForeground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { replyTarget = null; editTarget = null },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(LucideIcons.Close, contentDescription = "Cancel", tint = airColors.mutedForeground, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                // Floating `.airhub-composer-pill` Bottom Composer matching `ChatView.tsx` 1-to-1
                if (trustState.canSendMessages) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .let { if (!expressionTrayOpen) it.navigationBarsPadding() else it }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        if (isRecording) {
                            val formattedRec = remember(recordingSec) {
                                val m = recordingSec / 60
                                val s = recordingSec % 60
                                "$m:${s.toString().padStart(2, '0')}"
                            }
                            Surface(
                                shape = CircleShape,
                                color = airColors.card,
                                border = BorderStroke(1.dp, airColors.destructive.copy(alpha = 0.45f)),
                                shadowElevation = 2.dp,
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 14.dp, end = 8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFF43F5E)))
                                        AnimatedVoiceWaveformBars(color = Color(0xFFF43F5E))
                                        Text(
                                            text = "Recording voice note… $formattedRec",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = airColors.foreground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                runCatching { activeRecorder?.stop(); activeRecorder?.release() }
                                                activeAudioFile?.delete()
                                                activeRecorder = null
                                                isRecording = false
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = LucideIcons.Trash2,
                                                contentDescription = "Discard voice note",
                                                tint = airColors.mutedForeground,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFF43F5E))
                                                .clickable {
                                                    runCatching { activeRecorder?.stop(); activeRecorder?.release() }
                                                    activeRecorder = null
                                                    isRecording = false
                                                    activeAudioFile?.takeIf { it.exists() && it.length() > 0 }?.let(onSendVoiceNote)
                                                }
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(Color.White)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = airColors.card,
                                    border = BorderStroke(1.dp, airColors.border.copy(alpha = 0.9f)),
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 46.dp, max = 128.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                    ) {
                                        IconButton(
                                            onClick = { expressionTrayOpen = !expressionTrayOpen },
                                            modifier = Modifier
                                                .size(36.dp)
                                                .testTag("chat_emoji_button")
                                        ) {
                                            Icon(
                                                imageVector = LucideIcons.Smile,
                                                contentDescription = "Emojis and GIFs",
                                                tint = if (expressionTrayOpen) airColors.primary else airColors.mutedForeground,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Box(
                                            contentAlignment = Alignment.CenterStart,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                        ) {
                                            if (inputText.isEmpty()) {
                                                Text(
                                                    text = "Message",
                                                    fontSize = 15.sp,
                                                    color = airColors.mutedForeground
                                                )
                                            }
                                            BasicTextField(
                                                value = inputText,
                                                onValueChange = { inputText = it },
                                                maxLines = 4,
                                                textStyle = LocalTextStyle.current.copy(
                                                    color = airColors.foreground,
                                                    fontSize = 15.sp
                                                ),
                                                cursorBrush = SolidColor(airColors.primary),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("chat_message_input")
                                            )
                                        }
                                        IconButton(
                                            onClick = { attachmentSheetOpen = true },
                                            modifier = Modifier
                                                .size(36.dp)
                                                .testTag("chat_attach_button")
                                        ) {
                                            Icon(
                                                imageVector = LucideIcons.Paperclip,
                                                contentDescription = "Attachments",
                                                tint = airColors.mutedForeground,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        if (inputText.isBlank()) {
                                            IconButton(
                                                onClick = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    imageVector = LucideIcons.Camera,
                                                    contentDescription = "Camera",
                                                    tint = airColors.mutedForeground,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (inputText.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            val txt = inputText.trim()
                                            val editing = editTarget
                                            if (editing != null) {
                                                onEditMessage(editing.id, txt, editing.replyTo)
                                                editTarget = null
                                            } else {
                                                onSendText(txt, replyTarget, null)
                                                replyTarget = null
                                            }
                                            inputText = ""
                                        },
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(airColors.primary)
                                            .testTag("chat_send_button")
                                    ) {
                                        Icon(
                                            imageVector = if (editTarget != null) LucideIcons.Check else LucideIcons.SendPlane,
                                            contentDescription = "Send",
                                            tint = airColors.onPrimary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = {
                                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        },
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(airColors.primary)
                                            .testTag("chat_mic_button")
                                    ) {
                                        Icon(
                                            imageVector = LucideIcons.Mic,
                                            contentDescription = "Record voice note",
                                            tint = airColors.onPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = expressionTrayOpen) {
            ExpressionTray(
                recentEmojis = recentEmojis,
                selectedSkinTone = selectedSkinTone,
                onSelectEmoji = { emoji ->
                    inputText += emoji
                    onRecordRecentEmoji(emoji)
                },
                onSelectGif = { gif ->
                    onSendText(E2eeCryptoManager.encodeGifMessage(gif.gifUrl, gif.previewUrl, gif.title), replyTarget, null)
                    replyTarget = null
                    expressionTrayOpen = false
                },
                onSkinToneChanged = onSkinToneChanged,
                onClose = { expressionTrayOpen = false }
            )
        }
    }

    // Bubble action sheet
    actionTargetMsg?.let { msg ->
        ModalBottomSheet(
            onDismissRequest = { actionTargetMsg = null },
            containerColor = airColors.card
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                    listOf("👍", "❤️", "😂", "😮", "😢", "🙏").forEach { emoji ->
                        Text(
                            text = emoji,
                            fontSize = 26.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    onToggleReaction(msg.id, emoji, msg.reactions[myProfile.uid])
                                    actionTargetMsg = null
                                }
                                .padding(8.dp)
                        )
                    }
                }
                HorizontalDivider(color = airColors.border)
                ActionSheetRow(LucideIcons.Reply, "Reply") {
                    replyTarget = ReplyQuote(
                        id = msg.id,
                        senderName = if (msg.senderId == myProfile.uid) myProfile.displayName else peer.displayName,
                        snippet = msg.text.ifBlank { msg.attachment?.fileName ?: "Attachment" }
                    )
                    actionTargetMsg = null
                }
                ActionSheetRow(LucideIcons.Pin, "Pin to Top") {
                    onTogglePinMessage(msg.id, msg.text.ifBlank { msg.attachment?.fileName ?: "Attachment" }.take(80))
                    actionTargetMsg = null
                }
                ActionSheetRow(LucideIcons.Forward, "Forward") {
                    onForwardMessage(msg.text.ifBlank { msg.attachment?.fileName.orEmpty() })
                    actionTargetMsg = null
                }
                if (msg.text.isNotBlank()) {
                    ActionSheetRow(LucideIcons.Copy, "Copy Text") {
                        clipboard.setText(AnnotatedString(msg.text))
                        onShowToast("Copied")
                        actionTargetMsg = null
                    }
                }
                if (msg.senderId == myProfile.uid && msg.attachment == null) {
                    ActionSheetRow(LucideIcons.Pencil, "Edit Message") {
                        editTarget = msg
                        inputText = msg.text
                        actionTargetMsg = null
                    }
                }
                if (msg.senderId == myProfile.uid) {
                    ActionSheetRow(LucideIcons.Trash2, "Delete Message", isDestructive = true) {
                        onDeleteMessages(listOf(msg.id))
                        actionTargetMsg = null
                    }
                }
            }
        }
    }

    // Attachments Sheet
    if (attachmentSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { attachmentSheetOpen = false },
            containerColor = airColors.card
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Encrypted Share (up to 100 MB)", style = MaterialTheme.typography.titleMedium, color = airColors.foreground)
                ActionSheetRow(LucideIcons.Image, "Photo or Video (Gallery)") {
                    attachmentSheetOpen = false
                    mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                }
                ActionSheetRow(LucideIcons.Camera, "Take Photo (Camera)") {
                    attachmentSheetOpen = false
                    cameraPermLauncher.launch(Manifest.permission.CAMERA)
                }
                ActionSheetRow(LucideIcons.Paperclip, "Document / Archive / Audio") {
                    attachmentSheetOpen = false
                    docPicker.launch(arrayOf("*/*"))
                }
                ActionSheetRow(LucideIcons.BarChart2, "Create Interactive Poll") {
                    attachmentSheetOpen = false
                    pollDialogOpen = true
                }
                ActionSheetRow(LucideIcons.MapPin, "Share Current Location") {
                    attachmentSheetOpen = false
                    locationPermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
                ActionSheetRow(LucideIcons.User, "Share My Contact Card") {
                    attachmentSheetOpen = false
                    onSendText("🪪 Contact Card: ${myProfile.displayName} (${myProfile.handle})", replyTarget, null)
                    replyTarget = null
                }
            }
        }
    }

    // Per-Chat Theme Picker
    if (themePickerOpen) {
        ModalBottomSheet(
            onDismissRequest = { themePickerOpen = false },
            containerColor = airColors.card
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Chat Theme for ${peer.displayName}", style = MaterialTheme.typography.titleMedium, color = airColors.foreground)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    AirHubThemes.palettes.forEach { pal ->
                        val active = (perChatThemeId ?: appThemeId) == pal.id.wireId
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onChangeChatTheme(pal.id.wireId); themePickerOpen = false }
                                .padding(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(pal.primaryAccent)
                                    .border(if (active) 3.dp else 0.dp, airColors.foreground, CircleShape)
                            )
                            Text(pal.label, style = MaterialTheme.typography.labelSmall, color = airColors.foreground)
                        }
                    }
                }
                TextButton(onClick = { onChangeChatTheme(null); themePickerOpen = false }, modifier = Modifier.align(Alignment.End)) {
                    Text("Reset to App Default", color = airColors.primary)
                }
            }
        }
    }

    if (pollDialogOpen) {
        CreatePollDialog(
            onDismiss = { pollDialogOpen = false },
            onCreate = { question, options ->
                val obj = JSONObject().apply {
                    put("question", question)
                    put("options", JSONArray(options))
                }
                onSendText("AIRHUB_POLL_JSON:$obj", replyTarget, null)
                replyTarget = null
                pollDialogOpen = false
            }
        )
    }

    if (confirmBatchDelete) {
        AlertDialog(
            onDismissRequest = { confirmBatchDelete = false },
            containerColor = airColors.popover,
            title = { Text("Delete ${selectedIds.size} message(s)?", color = airColors.foreground) },
            text = { Text("Selected encrypted messages will be removed for you and synced.", color = airColors.mutedForeground) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = airColors.destructive, contentColor = Color.White),
                    onClick = {
                        onDeleteMessages(selectedIds.toList())
                        selectedIds.clear()
                        confirmBatchDelete = false
                    }
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmBatchDelete = false }) { Text("Cancel") } }
        )
    }
}

private fun isSameDay(aMs: Long, bMs: Long): Boolean {
    if (aMs <= 0L || bMs <= 0L) return true
    val calA = Calendar.getInstance().apply { timeInMillis = aMs }
    val calB = Calendar.getInstance().apply { timeInMillis = bMs }
    return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
        calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
}

internal fun formatChatDateBadge(ms: Long): String {
    if (ms <= 0L) return "Today"
    val cal = Calendar.getInstance().apply { timeInMillis = ms }
    val now = Calendar.getInstance()
    if (cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
        cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
    ) return "Today"
    now.add(Calendar.DAY_OF_YEAR, -1)
    if (cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
        cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
    ) return "Yesterday"
    return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ms))
}

@Composable
fun MessageBodyOrPoll(rawText: String, textColor: Color = LocalAirHubColors.current.foreground) {
    val airColors = LocalAirHubColors.current
    if (rawText.startsWith("AIRHUB_POLL_JSON:")) {
        val parsed = remember(rawText) {
            runCatching {
                val obj = JSONObject(rawText.removePrefix("AIRHUB_POLL_JSON:"))
                val q = obj.optString("question")
                val arr = obj.optJSONArray("options") ?: JSONArray()
                val opts = (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
                q to opts
            }.getOrNull()
        }
        if (parsed != null) {
            var votedIndex by remember(rawText) { mutableStateOf<Int?>(null) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("📊 ${parsed.first}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = textColor)
                parsed.second.forEachIndexed { idx, opt ->
                    Surface(
                        color = if (votedIndex == idx) airColors.accent else airColors.card.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, if (votedIndex == idx) airColors.primary else airColors.border),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().clickable { votedIndex = idx }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(opt, style = MaterialTheme.typography.bodySmall, color = textColor)
                            if (votedIndex == idx) Icon(LucideIcons.Check, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            return
        }
    }
    RichEmojiText(text = rawText, color = textColor)
}

@Composable
fun ActionSheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val airColors = LocalAirHubColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (isDestructive) airColors.destructive else airColors.primary, modifier = Modifier.size(19.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (isDestructive) airColors.destructive else airColors.foreground)
    }
}

@Composable
fun CreatePollDialog(
    onDismiss: () -> Unit,
    onCreate: (String, List<String>) -> Unit
) {
    val airColors = LocalAirHubColors.current
    var question by remember { mutableStateOf("") }
    var opt1 by remember { mutableStateOf("") }
    var opt2 by remember { mutableStateOf("") }
    var opt3 by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = airColors.popover,
        title = { Text("Create Quick Poll", color = airColors.foreground, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = question, onValueChange = { question = it }, label = { Text("Question") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = opt1, onValueChange = { opt1 = it }, label = { Text("Option 1") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = opt2, onValueChange = { opt2 = it }, label = { Text("Option 2") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = opt3, onValueChange = { opt3 = it }, label = { Text("Option 3 (optional)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            val opts = listOf(opt1, opt2, opt3).map { it.trim() }.filter { it.isNotBlank() }
            Button(
                enabled = question.isNotBlank() && opts.size >= 2,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                onClick = { onCreate(question.trim(), opts) }
            ) {
                Text("Send Encrypted Poll")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
