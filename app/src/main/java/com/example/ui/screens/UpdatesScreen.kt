package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.GroupDoc
import com.example.data.StatusUpdateDoc
import com.example.data.UserPublicProfile
import com.example.ui.components.AirHubCard
import com.example.ui.components.AvatarMediaView
import com.example.ui.components.LucideIcons
import com.example.ui.components.RichEmojiText
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.LocalAirHubColors
import com.example.ui.theme.parseHexColorOrDefault

private val STATUS_BG_SWATCHES = listOf(
    "#1DAB61",
    "#0284C7",
    "#6366F1",
    "#E11D48",
    "#D97706",
    "#0F172A",
    "#7C3AED"
)

@Composable
fun UpdatesScreen(
    myProfile: UserPublicProfile,
    statuses: List<StatusUpdateDoc>,
    communities: List<GroupDoc>,
    onCreateStatus: (text: String, bgColor: String) -> Unit,
    onDeleteStatus: (statusId: String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onJoinCommunity: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val airColors = LocalAirHubColors.current
    var composerOpen by remember { mutableStateOf(false) }
    var viewingStatus by remember { mutableStateOf<StatusUpdateDoc?>(null) }

    val now = System.currentTimeMillis()
    val activeStatuses = remember(statuses) {
        statuses.filter { it.expiresAtMs == 0L || it.expiresAtMs > now }
    }
    val myStatuses = activeStatuses.filter { it.authorId == myProfile.uid }

    LazyColumn(
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .background(airColors.card)
    ) {
        // Header row matching PDF Page 9: `Status` + trailing `Pencil` "Add" pill
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Status",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = airColors.foreground
                )
                Surface(
                    shape = CircleShape,
                    color = airColors.accent,
                    border = BorderStroke(1.dp, airColors.primary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .height(34.dp)
                        .clip(CircleShape)
                        .clickable { composerOpen = true }
                        .testTag("post_status_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Pencil,
                            contentDescription = null,
                            tint = airColors.accentForeground,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Add",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = airColors.accentForeground
                        )
                    }
                }
            }
        }

        // Compact vertical "Add status" row matching PDF Page 9
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        if (myStatuses.isNotEmpty()) viewingStatus = myStatuses.first()
                        else composerOpen = true
                    }
                    .padding(vertical = 6.dp)
            ) {
                Box(modifier = Modifier.size(54.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .border(
                                width = 2.dp,
                                color = if (myStatuses.isNotEmpty()) airColors.primary else airColors.border,
                                shape = CircleShape
                            )
                            .padding(2.dp)
                    ) {
                        AvatarMediaView(
                            name = myProfile.displayName,
                            avatarUrl = myProfile.avatarUrl,
                            accentColor = myProfile.accentColor,
                            size = 46.dp,
                            shape = CircleShape
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(airColors.primary)
                            .border(2.dp, airColors.card, CircleShape)
                            .clickable { composerOpen = true }
                    ) {
                        Icon(
                            imageVector = LucideIcons.Plus,
                            contentDescription = "Add status",
                            tint = airColors.onPrimary,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (myStatuses.isEmpty()) "Add status" else "My status · ${myStatuses.size} active",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = airColors.foreground
                    )
                    Text(
                        text = if (myStatuses.isEmpty()) "Disappears after 24 hours" else myStatuses.first().text,
                        fontSize = 12.sp,
                        color = airColors.mutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Flat "Recent updates" list rows
        if (activeStatuses.isNotEmpty()) {
            item {
                Text(
                    text = "RECENT UPDATES",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    color = airColors.mutedForeground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            itemsIndexed(activeStatuses, key = { _, it -> "st_${it.id}" }) { idx, status ->
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { viewingStatus = status }
                            .padding(vertical = 8.dp)
                            .testTag("status_tile_${status.id}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(50.dp)
                                .border(2.dp, parseHexColorOrDefault(status.bgColor), CircleShape)
                                .padding(3.dp)
                        ) {
                            AvatarMediaView(
                                name = status.authorName,
                                avatarUrl = status.authorAvatarUrl,
                                accentColor = status.bgColor,
                                size = 42.dp,
                                shape = CircleShape
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = status.authorName,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = airColors.foreground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                VerifiedBadge(status.authorBadge, size = 14.dp, interactive = false)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Clock,
                                    contentDescription = null,
                                    tint = airColors.mutedForeground,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "${formatCompactTime(status.createdAtMs)} · ${status.text}",
                                    fontSize = 12.sp,
                                    color = airColors.mutedForeground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (status.authorId == myProfile.uid) {
                            IconButton(
                                onClick = { onDeleteStatus(status.id) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Trash2,
                                    contentDescription = "Delete status",
                                    tint = airColors.destructive,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                    if (idx < activeStatuses.lastIndex) {
                        HorizontalDivider(
                            color = airColors.border.copy(alpha = 0.55f),
                            modifier = Modifier.padding(start = 62.dp)
                        )
                    }
                }
            }
        }

        // Channels header + Explore badge + empty state matching PDF Page 9
        item {
            HorizontalDivider(color = airColors.border.copy(alpha = 0.55f), modifier = Modifier.padding(vertical = 4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Channels",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = airColors.foreground
                )
                Surface(
                    shape = CircleShape,
                    color = airColors.secondary,
                    border = BorderStroke(1.dp, airColors.border)
                ) {
                    Text(
                        text = "Explore",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = airColors.mutedForeground,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }

        if (communities.isEmpty()) {
            item {
                AirHubCard(
                    cornerRadius = 18.dp,
                    containerColor = airColors.secondary.copy(alpha = 0.42f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(24.dp)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Globe,
                            contentDescription = null,
                            tint = airColors.mutedForeground,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "No public channels yet. Create one to broadcast updates.",
                            fontSize = 13.sp,
                            color = airColors.mutedForeground,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            itemsIndexed(communities.take(6), key = { _, it -> "ch_${it.id}" }) { idx, grp ->
                val isMember = myProfile.uid in grp.memberIds
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { if (isMember) onOpenGroup(grp.id) else onJoinCommunity(grp.id) }
                            .padding(vertical = 8.dp)
                    ) {
                        AvatarMediaView(grp.name, grp.photoUrl, grp.accentColor, size = 46.dp, shape = CircleShape)
                        Column(Modifier.weight(1f)) {
                            Text(grp.name, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = airColors.foreground)
                            Text(
                                text = "${grp.memberIds.size} members · ${grp.category.ifBlank { "Channel" }}",
                                fontSize = 12.sp,
                                color = airColors.mutedForeground
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (isMember) airColors.secondary else airColors.accent,
                            border = BorderStroke(1.dp, if (isMember) airColors.border else airColors.primary.copy(alpha = 0.25f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (isMember) "Open" else "Follow",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isMember) airColors.foreground else airColors.accentForeground
                                )
                                Icon(
                                    imageVector = LucideIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = if (isMember) airColors.mutedForeground else airColors.accentForeground,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                    if (idx < communities.take(6).lastIndex) {
                        HorizontalDivider(
                            color = airColors.border.copy(alpha = 0.55f),
                            modifier = Modifier.padding(start = 58.dp)
                        )
                    }
                }
            }
        }
    }

    if (composerOpen) {
        StatusComposerDialog(
            onDismiss = { composerOpen = false },
            onPublish = { txt, color ->
                onCreateStatus(txt, color)
                composerOpen = false
            }
        )
    }

    viewingStatus?.let { st ->
        Dialog(
            onDismissRequest = { viewingStatus = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(parseHexColorOrDefault(st.bgColor))
                    .padding(24.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AvatarMediaView(st.authorName, st.authorAvatarUrl, st.bgColor, size = 42.dp, shape = CircleShape)
                        Column {
                            Text(st.authorName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(formatCompactTime(st.createdAtMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                        }
                    }
                    Row {
                        if (st.authorId == myProfile.uid) {
                            IconButton(onClick = { onDeleteStatus(st.id); viewingStatus = null }) {
                                Icon(LucideIcons.Trash2, contentDescription = "Delete", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                        IconButton(onClick = { viewingStatus = null }) {
                            Icon(LucideIcons.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(20.dp)) {
                    RichEmojiText(
                        text = st.text,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusComposerDialog(
    onDismiss: () -> Unit,
    onPublish: (String, String) -> Unit
) {
    val airColors = LocalAirHubColors.current
    var text by remember { mutableStateOf("") }
    var bgHex by remember { mutableStateOf(STATUS_BG_SWATCHES.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = airColors.popover,
        title = { Text("Share Status Update", color = airColors.foreground, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = parseHexColorOrDefault(bgHex),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().height(130.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = text.ifBlank { "Type your 24h status…" },
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 240) text = it },
                    label = { Text("Status text (max 240 chars)") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("status_text_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    STATUS_BG_SWATCHES.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(parseHexColorOrDefault(hex))
                                .border(if (bgHex == hex) 3.dp else 0.dp, airColors.foreground, CircleShape)
                                .clickable { bgHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = text.isNotBlank(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                onClick = { onPublish(text.trim(), bgHex) }
            ) {
                Text("Publish 24h Status")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
