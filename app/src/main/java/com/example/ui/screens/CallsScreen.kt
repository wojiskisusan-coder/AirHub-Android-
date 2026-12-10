package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CallSessionDoc
import com.example.data.UserPublicProfile
import com.example.ui.components.AirHubCard
import com.example.ui.components.AvatarMediaView
import com.example.ui.components.LucideIcons
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.LocalAirHubColors

/**
 * Exact 1-to-1 replication of `CallsView.tsx` (PDF Page 11):
 * - 4-column round quick actions: Call (Phone) · Invite (Calendar) · Keypad (Grid3x3) · Favorites (Heart)
 * - Horizontal Favorites / Quick contacts strip
 * - Clean flat recent call history list with single trailing Phone redial button
 */
@Composable
fun CallsScreen(
    myUid: String,
    users: List<UserPublicProfile>,
    calls: List<CallSessionDoc>,
    onlineUids: Set<String>,
    onPlaceCall: (calleeIds: List<String>, mode: String) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val airColors = LocalAirHubColors.current
    val clipboard = LocalClipboardManager.current
    var dialpadOpen by remember { mutableStateOf(false) }
    var favoritesOnly by remember { mutableStateOf(false) }

    val quickContacts = remember(users, myUid, onlineUids) {
        users.filter { it.uid != myUid }
            .sortedByDescending { it.uid in onlineUids }
            .take(12)
    }

    val displayedCalls = remember(calls, favoritesOnly, users, myUid) {
        if (!favoritesOnly) calls
        else calls.filter { call ->
            val targetIds = call.participantIds.filter { it != myUid }
            targetIds.any { id -> users.firstOrNull { it.uid == id }?.verifiedBadge?.wireValue?.isNotBlank() == true }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .background(airColors.card)
    ) {
        // Exact 4-column circular quick action bar matching PDF Page 11
        item {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                CallQuickActionItem(
                    icon = LucideIcons.Phone,
                    label = "Call",
                    active = false,
                    testTagName = "calls_dialpad_button",
                    onClick = { dialpadOpen = true }
                )
                CallQuickActionItem(
                    icon = LucideIcons.Calendar,
                    label = "Invite",
                    active = false,
                    onClick = {
                        clipboard.setText(AnnotatedString("https://air-hub-chats.vercel.app/?chatId=$myUid"))
                        onShowToast("Personal AirHub call link copied")
                    }
                )
                CallQuickActionItem(
                    icon = LucideIcons.Grid3x3,
                    label = "Keypad",
                    active = dialpadOpen,
                    onClick = { dialpadOpen = true }
                )
                CallQuickActionItem(
                    icon = LucideIcons.Heart,
                    label = "Favorites",
                    active = favoritesOnly,
                    onClick = { favoritesOnly = !favoritesOnly }
                )
            }
        }

        if (quickContacts.isNotEmpty()) {
            item {
                Text(
                    text = "QUICK CALL CONTACTS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    color = airColors.mutedForeground
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(quickContacts, key = { it.uid }) { peer ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(68.dp)
                                .clickable { onPlaceCall(listOf(peer.uid), "audio") }
                        ) {
                            AvatarMediaView(
                                name = peer.displayName,
                                avatarUrl = peer.avatarUrl,
                                accentColor = peer.accentColor,
                                size = 50.dp,
                                shape = CircleShape,
                                isOnline = peer.uid in onlineUids
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = peer.displayName,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = airColors.foreground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "RECENT (${displayedCalls.size})",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp,
                color = airColors.mutedForeground
            )
        }

        if (displayedCalls.isEmpty()) {
            item {
                AirHubCard(
                    cornerRadius = 20.dp,
                    containerColor = airColors.secondary.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(28.dp)
                    ) {
                        Icon(LucideIcons.Phone, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(30.dp))
                        Text("No encrypted calls yet", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = airColors.foreground)
                        Text(
                            "Tap Call or pick a contact to start an E2EE voice or video call.",
                            fontSize = 12.sp,
                            color = airColors.mutedForeground
                        )
                    }
                }
            }
        } else {
            itemsIndexed(displayedCalls, key = { _, it -> it.id }) { idx, call ->
                val outgoing = call.callerId == myUid
                val missed = !outgoing && call.endReason in setOf("missed", "timeout", "declined")
                val targetIds = call.participantIds.filter { it != myUid }
                val primaryPeer = targetIds.firstOrNull()?.let { id -> users.firstOrNull { it.uid == id } }
                val title = if (call.isGroupCall && !call.groupName.isNullOrBlank()) {
                    call.groupName
                } else {
                    primaryPeer?.displayName ?: "AirHub Contact"
                }

                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (targetIds.isNotEmpty()) {
                                    onPlaceCall(targetIds, if (call.mode == "video") "video" else "audio")
                                }
                            }
                            .padding(vertical = 10.dp)
                    ) {
                        AvatarMediaView(title, primaryPeer?.avatarUrl, primaryPeer?.accentColor, size = 44.dp, shape = CircleShape)
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = title,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (missed) airColors.destructive else airColors.foreground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                primaryPeer?.let { VerifiedBadge(it.verifiedBadge, size = 14.dp, interactive = false) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(
                                    imageVector = when {
                                        missed -> LucideIcons.PhoneOff
                                        outgoing -> LucideIcons.CallMade
                                        else -> LucideIcons.CallReceived
                                    },
                                    contentDescription = null,
                                    tint = if (missed) airColors.destructive else airColors.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${if (call.mode == "video") "Video" else "Voice"} · ${call.endReason ?: call.status} · ${formatCompactTime(call.createdAtMs)}",
                                    fontSize = 12.sp,
                                    color = airColors.mutedForeground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                if (targetIds.isNotEmpty()) {
                                    onPlaceCall(targetIds, if (call.mode == "video") "video" else "audio")
                                }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (call.mode == "video") LucideIcons.Video else LucideIcons.Phone,
                                contentDescription = "Redial call",
                                tint = airColors.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    if (idx < displayedCalls.lastIndex) {
                        HorizontalDivider(
                            color = airColors.border.copy(alpha = 0.55f),
                            modifier = Modifier.padding(start = 56.dp)
                        )
                    }
                }
            }
        }
    }

    if (dialpadOpen) {
        var targetInput by remember { mutableStateOf("") }
        val matched = remember(targetInput, users, myUid) {
            val q = targetInput.trim().lowercase()
            if (q.isBlank()) emptyList()
            else users.filter { it.uid != myUid && (it.handle.lowercase().contains(q) || it.displayName.lowercase().contains(q) || it.uid == q) }.take(5)
        }
        AlertDialog(
            onDismissRequest = { dialpadOpen = false },
            containerColor = airColors.popover,
            title = { Text("Start Encrypted Call", color = airColors.foreground, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = targetInput,
                        onValueChange = { targetInput = it },
                        label = { Text("@handle, Name, or UID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    matched.forEach { peer ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(peer.displayName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = airColors.foreground)
                                Text(peer.handle, fontSize = 12.sp, color = airColors.mutedForeground)
                            }
                            Row {
                                IconButton(onClick = { dialpadOpen = false; onPlaceCall(listOf(peer.uid), "audio") }) {
                                    Icon(LucideIcons.Phone, contentDescription = "Audio call", tint = airColors.foreground, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { dialpadOpen = false; onPlaceCall(listOf(peer.uid), "video") }) {
                                    Icon(LucideIcons.Video, contentDescription = "Video call", tint = airColors.primary, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialpadOpen = false }) { Text("Close", color = airColors.primary) } }
        )
    }
}

@Composable
private fun CallQuickActionItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    testTagName: String? = null,
    onClick: () -> Unit
) {
    val airColors = LocalAirHubColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .let { if (testTagName != null) it.testTag(testTagName) else it }
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = if (active) airColors.primary else airColors.secondary,
            border = BorderStroke(1.dp, airColors.border.copy(alpha = 0.6f)),
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) airColors.onPrimary else airColors.foreground,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = if (active) airColors.primary else airColors.mutedForeground
        )
    }
}
