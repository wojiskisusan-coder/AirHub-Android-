package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.CallBackgroundId
import com.example.data.CallSessionDoc
import com.example.data.CallTransportStats
import com.example.data.RemotePeerState
import com.example.data.UserPublicProfile
import com.example.rtc.CallTransportManager
import com.example.ui.components.AirHubLogoMark
import com.example.ui.components.AvatarMediaView
import com.example.ui.components.LucideIcons
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.CallStageBackdrop
import com.example.ui.theme.LocalAirHubColors
import kotlinx.coroutines.delay
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

/**
 * Exact 1-to-1 replication of `CallOverlay.tsx` & `airhub-call-stage` (PDF Page 7):
 * - Responsive top bar (`BoxWithConstraints`): clean circular controls on compact phones, expanded E2EE/Invite pills on wide screens
 * - `148.dp` `rounded-[36px]` portrait caller tile with pulsing emerald dot status pill
 * - 4-item hairline-divided utility pill (`Speaker · Share · Mesh · Audio`) + floating Flip button when camera active
 * - Sculpted primary thumb dock (`Mute | End Call | Camera`)
 */
@Composable
fun CallOverlayScreen(
    call: CallSessionDoc,
    myUid: String,
    users: List<UserPublicProfile>,
    callBackgroundId: String,
    callTransport: CallTransportManager,
    stats: CallTransportStats,
    remotePeers: List<RemotePeerState>,
    localVideoTrack: VideoTrack?,
    isMicMuted: Boolean,
    isCamMuted: Boolean,
    isScreenSharing: Boolean,
    isSpeakerOn: Boolean,
    onAcceptCall: () -> Unit,
    onDeclineCall: () -> Unit,
    onHangUp: () -> Unit,
    onInvitePeer: (String) -> Unit,
    onRequestPermissionsAndEnableCam: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val airColors = LocalAirHubColors.current
    val isRingingForMe = call.status == "ringing" && call.callerId != myUid && myUid !in call.activeParticipantIds
    var elapsedSec by remember(call.id, call.status) { mutableLongStateOf(0L) }
    var inviteDialogOpen by remember { mutableStateOf(false) }
    var routeDialogOpen by remember { mutableStateOf(false) }

    LaunchedEffect(call.status) {
        if (call.status == "active") {
            elapsedSec = 0L
            while (true) { delay(1000); elapsedSec += 1 }
        }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            callTransport.startScreenShare(result.resultCode, result.data!!)
        }
    }

    val bgEnum = remember(callBackgroundId) { CallBackgroundId.fromWire(callBackgroundId) }
    val otherIds = call.participantIds.filter { it != myUid }
    val primaryPeer = otherIds.firstOrNull()?.let { id -> users.firstOrNull { it.uid == id } }
    val callTitle = if (call.isGroupCall && !call.groupName.isNullOrBlank()) {
        call.groupName
    } else {
        primaryPeer?.displayName ?: "AirHub Contact"
    }

    val statusSubtitle = when {
        isRingingForMe -> "Incoming ${call.mode} call…"
        call.status == "ringing" -> "Calling…"
        else -> "${formatDuration(elapsedSec)} · ${stats.statusLabel}"
    }

    CallStageBackdrop(bgId = bgEnum, modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            val isWide = maxWidth >= 600.dp

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Header matching PDF Page 7 (clean circular pill controls on compact screens)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .widthIn(max = if (isWide) 320.dp else 280.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.10f))
                            ) {
                                Icon(
                                    imageVector = LucideIcons.ChevronDown,
                                    contentDescription = "Minimize",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            AirHubLogoMark(size = 24.dp)
                            Column(Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = callTitle,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (!call.isGroupCall) {
                                        primaryPeer?.let { VerifiedBadge(it.verifiedBadge, size = 14.dp, interactive = false) }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = LucideIcons.ShieldCheck,
                                        contentDescription = null,
                                        tint = Color(0xFF34D399),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = statusSubtitle,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color.White.copy(alpha = 0.74f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isWide) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF10B981).copy(alpha = 0.15f),
                                border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.28f))
                            ) {
                                Text(
                                    text = if (stats.relayed == true) "Relay" else "P2P E2EE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF6EE7B7),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            if (!isRingingForMe) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.10f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                    modifier = Modifier
                                        .height(42.dp)
                                        .clip(CircleShape)
                                        .clickable { inviteDialogOpen = true }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Icon(LucideIcons.UserPlus, contentDescription = "Invite", tint = Color.White, modifier = Modifier.size(16.dp))
                                        Text("Invite", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                    }
                                }
                            }
                        } else if (!isRingingForMe) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .clickable { inviteDialogOpen = true }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(LucideIcons.UserPlus, contentDescription = "Invite peer", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // Center Video Grid OR Rounded-36px Portrait Stage
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                ) {
                    if (isRingingForMe || (remotePeers.isEmpty() && localVideoTrack == null)) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(164.dp)
                                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(40.dp))
                                    .padding(8.dp)
                            ) {
                                AvatarMediaView(
                                    name = callTitle,
                                    avatarUrl = primaryPeer?.avatarUrl,
                                    accentColor = primaryPeer?.accentColor ?: "#10B981",
                                    size = 148.dp,
                                    shape = RoundedCornerShape(36.dp)
                                )
                            }
                            Spacer(Modifier.height(22.dp))
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                                ) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF34D399)))
                                    Text(
                                        text = statusSubtitle,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.84f)
                                    )
                                }
                            }
                        }
                    } else {
                        val gridIds = (otherIds + remotePeers.map { it.uid }).distinct().take(12)
                        val cols = when {
                            gridIds.size <= 1 -> 1
                            gridIds.size <= 4 -> 2
                            else -> 3
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cols),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(gridIds, key = { it }) { peerId ->
                                val peerProfile = users.firstOrNull { it.uid == peerId }
                                val peerState = remotePeers.firstOrNull { it.uid == peerId }
                                val track = remember(peerId, peerState?.mediaVersion, peerState?.hasVideoTrack) {
                                    callTransport.getRemoteVideoTrack(peerId)
                                }
                                Surface(
                                    color = Color(0xFF0F172A).copy(alpha = 0.75f),
                                    shape = RoundedCornerShape(22.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (gridIds.size <= 2) 320.dp else 185.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        if (track != null && peerState?.camMuted != true) {
                                            WebRtcVideoSurface(
                                                eglContext = callTransport.eglBaseContext,
                                                track = track,
                                                mirror = false,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                AvatarMediaView(
                                                    name = peerProfile?.displayName ?: "Peer",
                                                    avatarUrl = peerProfile?.avatarUrl,
                                                    accentColor = peerProfile?.accentColor,
                                                    size = 76.dp
                                                )
                                                Text(
                                                    peerProfile?.displayName ?: peerId.take(10),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = Color.White
                                                )
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF020617).copy(alpha = 0.70f))
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                peerProfile?.displayName ?: peerId.take(10),
                                                fontSize = 11.sp,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (peerState?.micMuted == true) {
                                                Icon(LucideIcons.MicOff, contentDescription = "Muted", tint = Color(0xFFF43F5E), modifier = Modifier.size(12.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Local Camera / ScreenShare PiP + quick SwitchCamera button
                    if (!isRingingForMe && localVideoTrack != null && !isCamMuted) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                shadowElevation = 10.dp,
                                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.38f)),
                                modifier = Modifier.size(width = 104.dp, height = 148.dp)
                            ) {
                                WebRtcVideoSurface(
                                    eglContext = callTransport.eglBaseContext,
                                    track = localVideoTrack,
                                    mirror = !isScreenSharing,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (!isScreenSharing) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF020617).copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable { callTransport.switchCamera() }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(LucideIcons.SwitchCamera, contentDescription = "Switch camera", tint = Color.White, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Control Dock matching PDF Page 7
                if (isRingingForMe) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp)
                    ) {
                        Button(
                            onClick = onDeclineCall,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF43F5E), contentColor = Color.White),
                            modifier = Modifier.weight(1f).height(56.dp).testTag("call_overlay_decline")
                        ) {
                            Icon(LucideIcons.PhoneOff, contentDescription = null, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Decline", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onAcceptCall,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = Color(0xFF020617)),
                            modifier = Modifier.weight(1f).height(56.dp).testTag("call_overlay_accept")
                        ) {
                            Icon(if (call.mode == "video") LucideIcons.Video else LucideIcons.Phone, contentDescription = null, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Accept", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // 4-item hairline-divided utility pill (`Speaker | Share | Mesh | Audio`)
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF020617).copy(alpha = 0.68f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                UtilityPillChip(
                                    icon = LucideIcons.Volume2,
                                    label = if (isSpeakerOn) "Speaker" else "Earpiece",
                                    active = isSpeakerOn,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    callTransport.toggleSpeakerphone()
                                }
                                Box(Modifier.width(1.dp).height(18.dp).background(Color.White.copy(alpha = 0.12f)))
                                UtilityPillChip(
                                    icon = LucideIcons.MonitorUp,
                                    label = if (isScreenSharing) "Stop" else "Share",
                                    active = isScreenSharing,
                                    activeColor = Color(0xFF10B981),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (isScreenSharing) {
                                        callTransport.stopScreenShare(restoreCamera = !isCamMuted)
                                    } else {
                                        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                        screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
                                    }
                                }
                                Box(Modifier.width(1.dp).height(18.dp).background(Color.White.copy(alpha = 0.12f)))
                                UtilityPillChip(
                                    icon = LucideIcons.Cast,
                                    label = if (stats.relayed == true) "TURN" else "Mesh",
                                    active = stats.relayed == true,
                                    activeColor = Color(0xFFFBBF24),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    callTransport.forceRelayEscalation()
                                }
                                Box(Modifier.width(1.dp).height(18.dp).background(Color.White.copy(alpha = 0.12f)))
                                UtilityPillChip(
                                    icon = LucideIcons.SlidersHorizontal,
                                    label = "Audio",
                                    active = routeDialogOpen,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    routeDialogOpen = true
                                }
                            }
                        }

                        // Sculpted Primary Thumb Action Dock (`Mute | End Call | Camera`)
                        Surface(
                            color = Color(0xFF020617).copy(alpha = 0.78f),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                            shadowElevation = 16.dp,
                            modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                IconButton(
                                    onClick = { callTransport.toggleMic() },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (isMicMuted) Color.White else Color.White.copy(alpha = 0.12f))
                                ) {
                                    Icon(
                                        imageVector = if (isMicMuted) LucideIcons.MicOff else LucideIcons.Mic,
                                        contentDescription = if (isMicMuted) "Unmute microphone" else "Mute microphone",
                                        tint = if (isMicMuted) Color(0xFF020617) else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Button(
                                    onClick = onHangUp,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF43F5E), contentColor = Color.White),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("call_overlay_hangup")
                                ) {
                                    Icon(LucideIcons.PhoneOff, contentDescription = null, modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("End Call", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }

                                IconButton(
                                    onClick = onRequestPermissionsAndEnableCam,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (!isCamMuted || isScreenSharing) Color.White else Color.White.copy(alpha = 0.12f))
                                ) {
                                    Icon(
                                        imageVector = if (isCamMuted && !isScreenSharing) LucideIcons.VideoOff else LucideIcons.Video,
                                        contentDescription = if (isCamMuted) "Turn camera on" else "Turn camera off",
                                        tint = if (!isCamMuted || isScreenSharing) Color(0xFF020617) else Color.White.copy(alpha = 0.85f),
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

    if (routeDialogOpen) {
        AlertDialog(
            onDismissRequest = { routeDialogOpen = false },
            containerColor = airColors.popover,
            title = { Text("Audio & Transport Controls", color = airColors.foreground, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Transport: ${stats.statusLabel} (${if (stats.relayed == true) "TURN Relay" else "Direct P2P"})",
                        fontSize = 13.sp,
                        color = airColors.mutedForeground
                    )
                    Button(
                        onClick = { callTransport.toggleSpeakerphone() },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = airColors.secondary, contentColor = airColors.foreground),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(LucideIcons.Volume2, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isSpeakerOn) "Switch to Earpiece" else "Switch to Speakerphone")
                    }
                    if (!isCamMuted && !isScreenSharing) {
                        Button(
                            onClick = { callTransport.switchCamera() },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = airColors.secondary, contentColor = airColors.foreground),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(LucideIcons.SwitchCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Flip Front / Back Camera")
                        }
                    }
                    Button(
                        onClick = { callTransport.forceRelayEscalation(); routeDialogOpen = false },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(LucideIcons.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Force TURN Relay Fallback")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { routeDialogOpen = false }) { Text("Done", color = airColors.primary) } }
        )
    }

    if (inviteDialogOpen) {
        val candidates = users.filter { it.uid != myUid && it.uid !in call.participantIds }.take(10)
        AlertDialog(
            onDismissRequest = { inviteDialogOpen = false },
            containerColor = airColors.popover,
            title = { Text("Add Person to Call", color = airColors.foreground) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (candidates.isEmpty()) Text("No additional contacts available", color = airColors.mutedForeground)
                    candidates.forEach { u ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().clickable {
                                onInvitePeer(u.uid)
                                inviteDialogOpen = false
                            }.padding(vertical = 6.dp)
                        ) {
                            Text("${u.displayName} (${u.handle})", style = MaterialTheme.typography.bodyMedium, color = airColors.foreground)
                            Text("Invite", color = airColors.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { inviteDialogOpen = false }) { Text("Close", color = airColors.primary) } }
        )
    }
}

@Composable
private fun UtilityPillChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color = Color.White,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) activeColor else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color(0xFF020617) else Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) Color(0xFF020617) else Color.White.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun WebRtcVideoSurface(
    eglContext: EglBase.Context,
    track: VideoTrack,
    mirror: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember(context) {
        SurfaceViewRenderer(context).apply {
            init(eglContext, null)
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            setEnableHardwareScaler(true)
        }
    }

    LaunchedEffect(mirror) {
        renderer.setMirror(mirror)
    }

    DisposableEffect(track) {
        runCatching { track.addSink(renderer) }
        onDispose {
            runCatching { track.removeSink(renderer) }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { renderer.release() }
        }
    }

    AndroidView(factory = { renderer }, modifier = modifier)
}

private fun formatDuration(sec: Long): String {
    val m = sec / 60
    val s = sec % 60
    return String.format("%02d:%02d", m, s)
}
