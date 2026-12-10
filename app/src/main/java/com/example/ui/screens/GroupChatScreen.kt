package com.example.ui.screens

import android.Manifest
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.crypto.E2eeCryptoManager
import com.example.data.AirHubThemeId
import com.example.data.BadgeTier
import com.example.data.DecryptedGroupMessage
import com.example.data.GroupDoc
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
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VerticalReelTransition
import com.example.ui.components.TelegramLiquidGlassBox
import com.example.ui.theme.AirHubThemes
import com.example.ui.theme.LocalAirHubColors
import com.example.ui.theme.TelegramDoodleBackdrop
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GroupChatScreen(
    myProfile: UserPublicProfile,
    group: GroupDoc,
    onlineCount: Int,
    messages: List<DecryptedGroupMessage>,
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
    onDecryptAttachment: suspend (DecryptedGroupMessage) -> File?,
    onEditMessage: (String, String, ReplyQuote?) -> Unit,
    onDeleteMessages: (List<String>) -> Unit,
    onToggleReaction: (String, String, String?) -> Unit,
    onTogglePinMessage: (String?, String?) -> Unit,
    onForwardMessage: (String) -> Unit,
    onStartGroupCall: (String) -> Unit,
    onOpenGroupInfo: () -> Unit,
    onRecordRecentEmoji: (String) -> Unit,
    onSkinToneChanged: (String) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val airColors = LocalAirHubColors.current
    val dark = airColors.isDark
    val palette = AirHubThemes.paletteFor(perChatThemeId ?: appThemeId)
    val canvasColor = palette.canvasColor(dark)

    val isAdmin = group.ownerId == myProfile.uid || myProfile.uid in group.adminIds
    val isRestricted = myProfile.uid in group.restrictedMemberIds && !isAdmin
    val canSend = !isRestricted && (isAdmin || group.permissions.sendMessages)
    val canSendMedia = canSend && (isAdmin || group.permissions.sendMedia)
    val canPin = isAdmin || group.permissions.pinMessages

    var inputText by remember { mutableStateOf("") }
    var expressionTrayOpen by remember { mutableStateOf(false) }
    var attachmentSheetOpen by remember { mutableStateOf(false) }
    var pollDialogOpen by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<ReplyQuote?>(null) }
    var editTarget by remember { mutableStateOf<DecryptedGroupMessage?>(null) }
    var actionTarget by remember { mutableStateOf<DecryptedGroupMessage?>(null) }
    val selectedIds = remember { mutableStateListOf<String>() }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var slowModeCooldown by remember { mutableLongStateOf(0L) }

    var isRecording by remember { mutableStateOf(false) }
    var recordingSec by remember { mutableLongStateOf(0L) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var activeAudioFile by remember { mutableStateOf<File?>(null) }
    var cameraTempFile by remember { mutableStateOf<File?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, expressionTrayOpen) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }
    LaunchedEffect(slowModeCooldown) {
        if (slowModeCooldown > 0) {
            delay(1000)
            slowModeCooldown -= 1
        }
    }
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSec = 0L
            while (isRecording) { delay(1000); recordingSec += 1 }
        }
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { activeRecorder?.stop(); activeRecorder?.release() } }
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
            onSendAttachment(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file), inputText.trim(), replyTarget)
            inputText = ""
            replyTarget = null
        }
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val file = File(context.cacheDir, "gcam_${System.currentTimeMillis()}.jpg")
            cameraTempFile = file
            cameraCaptureLauncher.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
        }
    }
    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            runCatching {
                val out = File(context.cacheDir, "gvoice_${System.currentTimeMillis()}.m4a")
                val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
                rec.setAudioSource(MediaRecorder.AudioSource.MIC)
                rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                rec.setOutputFile(out.absolutePath)
                rec.prepare()
                rec.start()
                activeAudioFile = out
                activeRecorder = rec
                isRecording = true
            }
        }
    }

    val vrtItems = remember(group.name, group.memberIds.size, onlineCount) {
        if (onlineCount > 0) {
            listOf(
                VrtStatusItem("g1", VrtDotTone.GREEN, "Active · ${group.name}", true),
                VrtStatusItem("g2", VrtDotTone.PRIMARY, "${group.memberIds.size} members · $onlineCount online", true)
            )
        } else {
            listOf(
                VrtStatusItem("g1", VrtDotTone.RED, "${group.name} · Currently Offline", false),
                VrtStatusItem("g2", VrtDotTone.SLATE, "${group.memberIds.size} members · Encrypted", true)
            )
        }
    }

    Column(modifier = modifier.fillMaxSize().background(canvasColor).imePadding()) {
        // Exact `.airhub-glass-header` matching `GroupChatView.tsx`
        Surface(color = airColors.card.copy(alpha = 0.88f), modifier = Modifier.fillMaxWidth()) {
            Column {
                if (selectedIds.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(onClick = { selectedIds.clear() }) {
                                Icon(LucideIcons.Close, contentDescription = "Clear", tint = airColors.foreground, modifier = Modifier.size(20.dp))
                            }
                            Surface(shape = CircleShape, color = airColors.destructive.copy(alpha = 0.12f)) {
                                Text(
                                    text = "${selectedIds.size} selected",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = airColors.destructive,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        IconButton(onClick = { confirmBatchDelete = true }) {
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
                            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                                Icon(LucideIcons.ArrowLeft, contentDescription = "Back", tint = airColors.foreground, modifier = Modifier.size(20.dp))
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenGroupInfo)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            AvatarMediaView(
                                name = group.name,
                                avatarUrl = group.photoUrl,
                                accentColor = group.accentColor,
                                size = 40.dp,
                                isOnline = onlineCount > 0
                            )
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(
                                        text = group.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                                        color = airColors.foreground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (group.kind == "community") VerifiedBadge(BadgeTier.BLUE, size = 14.dp, interactive = false)
                                }
                                VerticalReelTransition(items = vrtItems, prefs = vrtPrefs)
                            }
                        }
                        IconButton(onClick = { onStartGroupCall("audio") }, modifier = Modifier.size(42.dp).testTag("group_audio_call_button")) {
                            Icon(LucideIcons.Phone, contentDescription = "Group Voice Call", tint = airColors.foreground, modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = { onStartGroupCall("video") }, modifier = Modifier.size(42.dp).testTag("group_video_call_button")) {
                            Icon(LucideIcons.Video, contentDescription = "Group Video Call", tint = airColors.foreground, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onOpenGroupInfo, modifier = Modifier.size(40.dp)) {
                            Icon(LucideIcons.Info, contentDescription = "Group Info", tint = airColors.foreground, modifier = Modifier.size(19.dp))
                        }
                    }
                }
                HorizontalDivider(color = airColors.border.copy(alpha = 0.8f))
            }
        }

        if (!group.pinnedPreview.isNullOrBlank()) {
            Surface(color = airColors.card.copy(alpha = 0.92f), modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(airColors.primary.copy(alpha = 0.14f))
                            ) {
                                Icon(LucideIcons.Pin, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(14.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text("Pinned Announcement", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = airColors.primary)
                                Text(group.pinnedPreview, fontSize = 12.sp, color = airColors.mutedForeground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (canPin) {
                            IconButton(onClick = { onTogglePinMessage(null, null) }, modifier = Modifier.size(30.dp)) {
                                Icon(LucideIcons.Close, contentDescription = "Unpin", tint = airColors.mutedForeground, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                    HorizontalDivider(color = airColors.border.copy(alpha = 0.7f))
                }
            }
        }

        TelegramDoodleBackdrop(
            canvasColor = canvasColor,
            isDark = dark || palette.id == AirHubThemeId.MIDNIGHT,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            val (outBg, outFg) = palette.outgoingBubble(dark)
            val (inBg, inFg) = palette.incomingBubble(dark)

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
                        val showDateBadge = index == 0 || !sameCalendarDay(messages[index - 1].createdAtMs, msg.createdAtMs)

                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (showDateBadge) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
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
                                    .let { if (isSelected) it.background(airColors.primary.copy(alpha = 0.14f), RoundedCornerShape(14.dp)) else it }
                                    .combinedClickable(
                                        onClick = {
                                            if (selectedIds.isNotEmpty()) {
                                                if (isSelected) selectedIds.remove(msg.id) else selectedIds.add(msg.id)
                                            } else {
                                                actionTarget = msg
                                            }
                                        },
                                        onLongClick = { if (isSelected) selectedIds.remove(msg.id) else selectedIds.add(msg.id) }
                                    )
                            ) {
                                if (!isMine) {
                                    AvatarMediaView(msg.senderName, msg.senderAvatarUrl, null, size = 30.dp)
                                    Spacer(Modifier.width(7.dp))
                                } else {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(airColors.card.copy(alpha = 0.82f))
                                            .border(1.dp, airColors.border.copy(alpha = 0.65f), CircleShape)
                                            .clickable { actionTarget = msg }
                                    ) {
                                        Icon(LucideIcons.SmilePlus, contentDescription = "React or actions", tint = airColors.mutedForeground, modifier = Modifier.size(13.dp))
                                    }
                                }
                                Surface(
                                    color = if (isMine) outBg else inBg,
                                    shape = RoundedCornerShape(
                                        topStart = if (!isMine) 4.dp else 16.dp,
                                        topEnd = if (isMine) 4.dp else 16.dp,
                                        bottomStart = 16.dp,
                                        bottomEnd = 16.dp
                                    ),
                                    border = if (!isMine) BorderStroke(1.dp, airColors.border.copy(alpha = 0.55f)) else null,
                                    shadowElevation = 1.dp,
                                    modifier = Modifier.widthIn(min = 90.dp, max = if (isMine) 288.dp else 258.dp)
                                ) {
                                    Column(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (!isMine) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(msg.senderName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = airColors.primary)
                                                VerifiedBadge(msg.senderBadge, size = 13.dp, interactive = false)
                                            }
                                        }
                                        msg.replyTo?.let { rq ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(IntrinsicSize.Min)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (dark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f))
                                            ) {
                                                Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(airColors.primary))
                                                Column(Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                                    Text(rq.senderName, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = airColors.primary)
                                                    Text(rq.snippet, fontSize = 12.sp, color = (if (isMine) outFg else inFg).copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                        if (msg.text.isNotBlank()) MessageBodyOrPoll(msg.text, textColor = if (isMine) outFg else inFg)
                                        if (msg.reactions.isNotEmpty()) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                msg.reactions.values.groupingBy { it }.eachCount().forEach { (emoji, count) ->
                                                    Surface(
                                                        color = airColors.card.copy(alpha = 0.86f),
                                                        border = BorderStroke(1.dp, airColors.border),
                                                        shape = CircleShape,
                                                        modifier = Modifier.clickable { onToggleReaction(msg.id, emoji, msg.reactions[myProfile.uid]) }
                                                    ) {
                                                        Text(if (count > 1) "$emoji $count" else emoji, fontSize = 12.sp, color = airColors.foreground, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                                                    }
                                                }
                                            }
                                        }
                                        val metaColor = (if (isMine) outFg else inFg).copy(alpha = 0.62f)
                                        Text(
                                            text = (if (msg.editedAtMs != null) "edited · " else "") + formatCompactTime(msg.createdAtMs),
                                            fontSize = 10.5.sp,
                                            color = metaColor,
                                            modifier = Modifier.align(Alignment.End)
                                        )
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
                                            .clickable { actionTarget = msg }
                                    ) {
                                        Icon(LucideIcons.SmilePlus, contentDescription = "React or actions", tint = airColors.mutedForeground, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                if (replyTarget != null || editTarget != null) {
                    Surface(color = airColors.card.copy(alpha = 0.94f), modifier = Modifier.fillMaxWidth()) {
                        Column {
                            HorizontalDivider(color = airColors.border)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Box(modifier = Modifier.width(3.dp).height(30.dp).background(airColors.primary, CircleShape))
                                Column(Modifier.weight(1f)) {
                                    Text(if (editTarget != null) "Editing message" else "Replying to ${replyTarget?.senderName}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = airColors.primary)
                                    Text(editTarget?.text ?: replyTarget?.snippet.orEmpty(), fontSize = 12.sp, color = airColors.mutedForeground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { replyTarget = null; editTarget = null }, modifier = Modifier.size(32.dp)) {
                                    Icon(LucideIcons.Close, contentDescription = "Cancel", tint = airColors.mutedForeground, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { if (!expressionTrayOpen) it.navigationBarsPadding() else it }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    when {
                        !canSend -> Surface(
                            shape = CircleShape,
                            color = airColors.card.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, airColors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (isRestricted) "You are restricted from sending messages in this group." else "Only admins can send messages in this group.",
                                fontSize = 12.sp,
                                color = airColors.mutedForeground,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                        isRecording -> {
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
                                    modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 8.dp)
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
                                            Icon(LucideIcons.Trash2, contentDescription = "Discard", tint = airColors.mutedForeground, modifier = Modifier.size(18.dp))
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
                                            Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(Color.White))
                                        }
                                    }
                                }
                            }
                        }
                        else -> Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TelegramLiquidGlassBox(
                                isDark = dark,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 46.dp, max = 128.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                                    IconButton(onClick = { expressionTrayOpen = !expressionTrayOpen }, modifier = Modifier.size(36.dp)) {
                                        Icon(LucideIcons.Smile, contentDescription = "Emojis and GIFs", tint = if (expressionTrayOpen) airColors.primary else airColors.mutedForeground, modifier = Modifier.size(20.dp))
                                    }
                                    Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.weight(1f).padding(horizontal = 4.dp, vertical = 6.dp)) {
                                        if (inputText.isEmpty()) {
                                            Text(
                                                text = if (slowModeCooldown > 0) "Slow mode: ${slowModeCooldown}s" else "Message ${group.name}",
                                                fontSize = 15.sp,
                                                color = airColors.mutedForeground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = inputText,
                                            onValueChange = { inputText = it },
                                            maxLines = 4,
                                            textStyle = LocalTextStyle.current.copy(color = airColors.foreground, fontSize = 15.sp),
                                            cursorBrush = SolidColor(airColors.primary),
                                            modifier = Modifier.fillMaxWidth().testTag("group_message_input")
                                        )
                                    }
                                    if (canSendMedia) {
                                        IconButton(onClick = { attachmentSheetOpen = true }, modifier = Modifier.size(36.dp)) {
                                            Icon(LucideIcons.Paperclip, contentDescription = "Attachments", tint = airColors.mutedForeground, modifier = Modifier.size(19.dp))
                                        }
                                    }
                                }
                            }

                            if (inputText.isNotBlank()) {
                                IconButton(
                                    enabled = slowModeCooldown <= 0L,
                                    onClick = {
                                        val txt = inputText.trim()
                                        val editing = editTarget
                                        if (editing != null) {
                                            onEditMessage(editing.id, txt, editing.replyTo)
                                            editTarget = null
                                        } else {
                                            onSendText(txt, replyTarget, null)
                                            replyTarget = null
                                            if (group.slowModeSec > 0 && !isAdmin) slowModeCooldown = group.slowModeSec.toLong()
                                        }
                                        inputText = ""
                                    },
                                    modifier = Modifier.size(46.dp).clip(CircleShape).background(airColors.primary).testTag("group_send_button")
                                ) {
                                    Icon(
                                        if (editTarget != null) LucideIcons.Check else LucideIcons.SendPlane,
                                        contentDescription = "Send",
                                        tint = airColors.onPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            } else if (canSendMedia) {
                                IconButton(
                                    onClick = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                    modifier = Modifier.size(46.dp).clip(CircleShape).background(airColors.primary)
                                ) {
                                    Icon(LucideIcons.Mic, contentDescription = "Voice note", tint = airColors.onPrimary, modifier = Modifier.size(20.dp))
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
                onSelectEmoji = { inputText += it; onRecordRecentEmoji(it) },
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

    actionTarget?.let { msg ->
        ModalBottomSheet(onDismissRequest = { actionTarget = null }, containerColor = airColors.card) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                    listOf("👍", "❤️", "😂", "😮", "😢", "🙏").forEach { emoji ->
                        Text(emoji, fontSize = 26.sp, modifier = Modifier.clickable {
                            onToggleReaction(msg.id, emoji, msg.reactions[myProfile.uid])
                            actionTarget = null
                        }.padding(8.dp))
                    }
                }
                HorizontalDivider(color = airColors.border)
                ActionSheetRow(LucideIcons.Reply, "Reply") {
                    replyTarget = ReplyQuote(msg.id, msg.senderName, msg.text.ifBlank { msg.attachment?.fileName ?: "Attachment" })
                    actionTarget = null
                }
                if (canPin) {
                    ActionSheetRow(LucideIcons.Pin, "Pin to Top") {
                        onTogglePinMessage(msg.id, msg.text.ifBlank { msg.attachment?.fileName ?: "Attachment" }.take(80))
                        actionTarget = null
                    }
                }
                ActionSheetRow(LucideIcons.Forward, "Forward") {
                    onForwardMessage(msg.text.ifBlank { msg.attachment?.fileName.orEmpty() })
                    actionTarget = null
                }
                if (msg.senderId == myProfile.uid && msg.attachment == null) {
                    ActionSheetRow(LucideIcons.Pencil, "Edit") { editTarget = msg; inputText = msg.text; actionTarget = null }
                }
                if (msg.senderId == myProfile.uid || isAdmin) {
                    ActionSheetRow(LucideIcons.Trash2, "Delete", isDestructive = true) {
                        onDeleteMessages(listOf(msg.id)); actionTarget = null
                    }
                }
            }
        }
    }

    if (attachmentSheetOpen) {
        ModalBottomSheet(onDismissRequest = { attachmentSheetOpen = false }, containerColor = airColors.card) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Share to ${group.name}", style = MaterialTheme.typography.titleMedium, color = airColors.foreground)
                ActionSheetRow(LucideIcons.Image, "Photo or Video") {
                    attachmentSheetOpen = false
                    mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                }
                ActionSheetRow(LucideIcons.Camera, "Take Photo") {
                    attachmentSheetOpen = false
                    cameraPermLauncher.launch(Manifest.permission.CAMERA)
                }
                ActionSheetRow(LucideIcons.Paperclip, "Document / File") {
                    attachmentSheetOpen = false
                    docPicker.launch(arrayOf("*/*"))
                }
                ActionSheetRow(LucideIcons.BarChart2, "Create Group Poll") {
                    attachmentSheetOpen = false
                    pollDialogOpen = true
                }
            }
        }
    }

    if (pollDialogOpen) {
        CreatePollDialog(
            onDismiss = { pollDialogOpen = false },
            onCreate = { q, opts ->
                val obj = JSONObject().apply { put("question", q); put("options", JSONArray(opts)) }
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
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = airColors.destructive, contentColor = Color.White),
                    onClick = { onDeleteMessages(selectedIds.toList()); selectedIds.clear(); confirmBatchDelete = false }
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmBatchDelete = false }) { Text("Cancel") } }
        )
    }
}

private fun sameCalendarDay(aMs: Long, bMs: Long): Boolean {
    if (aMs <= 0L || bMs <= 0L) return true
    val calA = Calendar.getInstance().apply { timeInMillis = aMs }
    val calB = Calendar.getInstance().apply { timeInMillis = bMs }
    return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
        calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
}
