package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.crypto.E2eeCryptoManager
import com.example.data.BadgeTier
import com.example.data.ConversationDoc
import com.example.data.GroupDoc
import com.example.data.UserPublicProfile
import com.example.ui.components.AirHubFilterPill
import com.example.ui.components.AirHubSearchPill
import com.example.ui.components.AnimatedMessageLucideIcon
import com.example.ui.components.AvatarMediaView
import com.example.ui.components.LucideIcons
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.LocalAirHubColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed class UnifiedChatItem(
    open val sortKey: String,
    open val activityMs: Long,
    open val pinned: Boolean
) {
    data class Direct(
        val peer: UserPublicProfile,
        val conv: ConversationDoc,
        val isOnline: Boolean,
        val activityLabel: String,
        val sentByMe: Boolean,
        val hasStatus: Boolean,
        val unreadCount: Int,
        override val pinned: Boolean,
        override val activityMs: Long
    ) : UnifiedChatItem("dm_${conv.id}", activityMs, pinned)

    data class Group(
        val group: GroupDoc,
        val onlineCount: Int,
        val unreadCount: Int,
        override val pinned: Boolean,
        override val activityMs: Long
    ) : UnifiedChatItem("grp_${group.id}", activityMs, pinned)
}

/**
 * Exact 1-to-1 Kotlin/Compose port of `ChatList.tsx`.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatListScreen(
    myUid: String,
    users: List<UserPublicProfile>,
    conversations: List<ConversationDoc>,
    groups: List<GroupDoc>,
    onlineUids: Set<String>,
    typingPeers: Map<String, String>,
    activityByPeer: Map<String, String>,
    pinnedChatIds: List<String>,
    selectedPeerUid: String?,
    selectedGroupId: String?,
    activeStatusAuthorIds: Set<String> = emptySet(),
    onSelectPeer: (String) -> Unit,
    onSelectGroup: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onOpenDirectory: () -> Unit,
    onOpenNewGroup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val airColors = LocalAirHubColors.current
    var filterChip by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    val now = System.currentTimeMillis()

    val unifiedItems = remember(
        myUid, users, conversations, groups, onlineUids, typingPeers, activityByPeer, pinnedChatIds, filterChip, searchQuery, activeStatusAuthorIds
    ) {
        val list = ArrayList<UnifiedChatItem>()

        for (conv in conversations) {
            val peerUid = conv.participants.firstOrNull { it != myUid } ?: continue
            val peer = users.firstOrNull { it.uid == peerUid } ?: UserPublicProfile(
                uid = peerUid,
                displayName = "AirHub Contact",
                handle = "@${peerUid.take(8)}"
            )
            val wsTarget = typingPeers[peerUid]
            val wsAct = activityByPeer[peerUid]
            val isTyping = (if (conv.participantA == peerUid) conv.typingAUntil else conv.typingBUntil) > now ||
                (wsTarget == myUid && wsAct == "typing")
            val isRecording = (if (conv.participantA == peerUid) conv.recordingAUntil else conv.recordingBUntil) > now ||
                (wsTarget == myUid && wsAct == "recording")

            val activityLabel = when {
                isRecording -> "recording voice…"
                isTyping -> "typing…"
                conv.requestStatus == "declined" -> "Request declined · Unverified"
                conv.requestStatus == "pending" && conv.requesterId == peerUid -> "Message request · Unverified"
                conv.requestStatus == "pending" -> "Request sent · Unverified"
                conv.lastMessagePreview.isNotBlank() -> conv.lastMessagePreview
                else -> peer.handle
            }
            val pendingUnread = if (conv.requestStatus == "pending" && conv.requesterId == peerUid) 1 else 0
            val pinKey = "dm:${peer.uid}"
            list.add(
                UnifiedChatItem.Direct(
                    peer = peer,
                    conv = conv,
                    isOnline = peerUid in onlineUids,
                    activityLabel = activityLabel,
                    sentByMe = conv.requesterId == myUid && conv.lastMessagePreview.isNotBlank(),
                    hasStatus = peer.uid in activeStatusAuthorIds,
                    unreadCount = pendingUnread,
                    pinned = pinKey in pinnedChatIds,
                    activityMs = maxOf(conv.updatedAtMs, conv.createdAtMs)
                )
            )
        }

        for (grp in groups) {
            val pinKey = "grp:${grp.id}"
            val onlineCount = grp.memberIds.count { it in onlineUids || it == myUid }
            list.add(
                UnifiedChatItem.Group(
                    group = grp,
                    onlineCount = onlineCount,
                    unreadCount = 0,
                    pinned = pinKey in pinnedChatIds,
                    activityMs = maxOf(grp.updatedAtMs, grp.createdAtMs)
                )
            )
        }

        val q = searchQuery.trim().lowercase()
        list.filter { item ->
            val passesFilter = when (filterChip) {
                "unread" -> when (item) {
                    is UnifiedChatItem.Direct -> item.unreadCount > 0
                    is UnifiedChatItem.Group -> item.unreadCount > 0
                }
                "direct" -> item is UnifiedChatItem.Direct
                "groups" -> item is UnifiedChatItem.Group
                "verified" -> when (item) {
                    is UnifiedChatItem.Direct -> item.peer.verifiedBadge != BadgeTier.NONE
                    is UnifiedChatItem.Group -> item.group.kind == "community"
                }
                else -> true
            }
            val passesSearch = if (q.isBlank()) true else when (item) {
                is UnifiedChatItem.Direct ->
                    item.peer.displayName.lowercase().contains(q) ||
                        item.peer.handle.lowercase().contains(q) ||
                        item.conv.lastMessagePreview.lowercase().contains(q)
                is UnifiedChatItem.Group ->
                    item.group.name.lowercase().contains(q) ||
                        item.group.category.lowercase().contains(q) ||
                        item.group.lastMessagePreview.lowercase().contains(q)
            }
            passesFilter && passesSearch
        }.sortedWith(
            compareByDescending<UnifiedChatItem> { it.pinned }
                .thenByDescending { it.activityMs }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(airColors.card)
    ) {
        // Full-width Search Pill matching Page 2 & 12 (`ChatList.tsx`)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 8.dp)
        ) {
            AirHubSearchPill(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Search or start a new chat",
                testTagName = "chat_list_search_input",
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Exact 5 Filter Chips matching `ChatList.tsx`
        val filters = listOf(
            "all" to "All",
            "unread" to "Unread",
            "direct" to "Direct",
            "groups" to "Groups",
            "verified" to "Verified"
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            items(filters) { (key, label) ->
                AirHubFilterPill(
                    label = label,
                    selected = filterChip == key,
                    onClick = { filterChip = key },
                    modifier = Modifier.testTag("chat_filter_$key")
                )
            }
        }

        val groupItems = remember(unifiedItems) { unifiedItems.filterIsInstance<UnifiedChatItem.Group>() }
        val directItems = remember(unifiedItems) { unifiedItems.filterIsInstance<UnifiedChatItem.Direct>() }

        if (unifiedItems.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 36.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(airColors.secondary)
                    ) {
                        AnimatedMessageLucideIcon(
                            active = true,
                            tint = airColors.primary,
                            size = 26.dp
                        )
                    }
                    Text(
                        text = "No chats yet",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = airColors.foreground
                    )
                    Text(
                        text = if (filterChip != "all") {
                            "Try switching back to \"All\" or searching by name."
                        } else {
                            "Only people you message or request appear here. Find someone using their UID or @handle."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = airColors.mutedForeground,
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onOpenDirectory,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                            modifier = Modifier.testTag("empty_find_people_btn")
                        ) {
                            Text("Find by UID or @handle", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onOpenNewGroup,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, airColors.border),
                            modifier = Modifier.testTag("new_group_button")
                        ) {
                            Text("New Group", fontSize = 12.sp, color = airColors.foreground)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 2.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (filterChip != "direct") {
                    item(key = "section_groups_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Users,
                                    contentDescription = null,
                                    tint = airColors.mutedForeground,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "GROUPS & ROOMS",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    color = airColors.mutedForeground
                                )
                            }
                            Text(
                                text = "+ New",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = airColors.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onOpenNewGroup)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("new_group_button")
                            )
                        }
                    }
                    items(groupItems, key = { it.sortKey }) { item ->
                        val selected = selectedGroupId == item.group.id
                        ChatRowSurface(
                            title = item.group.name,
                            subtitle = item.group.lastMessagePreview.ifBlank {
                                "${item.group.memberIds.size} members · ${item.onlineCount} active"
                            },
                            avatarName = item.group.name,
                            avatarUrl = item.group.photoUrl,
                            accentColor = item.group.accentColor,
                            badgeTier = if (item.group.kind == "community") BadgeTier.BLUE else BadgeTier.NONE,
                            isOnline = false,
                            hasStatusRing = false,
                            isTypingOrRecording = false,
                            sentByMe = false,
                            isGroupEncrypted = true,
                            isCommunity = item.group.kind == "community",
                            timeText = formatCompactTime(item.activityMs),
                            unreadCount = item.unreadCount,
                            tagLabel = if (item.group.kind == "community") "Community" else null,
                            pinned = item.pinned,
                            selected = selected,
                            onClick = { onSelectGroup(item.group.id) },
                            onLongClick = { onTogglePin("grp:${item.group.id}") },
                            testTag = "group_row_${item.group.id}"
                        )
                    }
                }

                if (directItems.isNotEmpty()) {
                    item(key = "section_chats_header") {
                        Text(
                            text = "CHATS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = airColors.mutedForeground,
                            modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp)
                        )
                    }
                    items(directItems, key = { it.sortKey }) { item ->
                        val selected = selectedPeerUid == item.peer.uid && selectedGroupId == null
                        ChatRowSurface(
                            title = item.peer.displayName,
                            subtitle = item.activityLabel,
                            avatarName = item.peer.displayName,
                            avatarUrl = item.peer.avatarUrl,
                            accentColor = item.peer.accentColor,
                            badgeTier = item.peer.verifiedBadge,
                            isOnline = item.isOnline,
                            hasStatusRing = item.hasStatus,
                            isTypingOrRecording = item.activityLabel == "typing…" || item.activityLabel.startsWith("recording"),
                            sentByMe = item.sentByMe,
                            isGroupEncrypted = false,
                            isCommunity = false,
                            timeText = formatCompactTime(item.activityMs),
                            unreadCount = item.unreadCount,
                            tagLabel = null,
                            pinned = item.pinned,
                            selected = selected,
                            onClick = { onSelectPeer(item.peer.uid) },
                            onLongClick = { onTogglePin("dm:${item.peer.uid}") },
                            testTag = "chat_row_${item.peer.uid}"
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRowSurface(
    title: String,
    subtitle: String,
    avatarName: String,
    avatarUrl: String?,
    accentColor: String?,
    badgeTier: BadgeTier,
    isOnline: Boolean,
    hasStatusRing: Boolean,
    isTypingOrRecording: Boolean,
    sentByMe: Boolean,
    isGroupEncrypted: Boolean,
    isCommunity: Boolean,
    timeText: String,
    unreadCount: Int,
    tagLabel: String?,
    pinned: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    testTag: String
) {
    val airColors = LocalAirHubColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) airColors.secondary else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = if (hasStatusRing) {
                    Modifier
                        .border(2.dp, airColors.primary, CircleShape)
                        .padding(2.dp)
                } else Modifier
            ) {
                AvatarMediaView(
                    name = avatarName,
                    avatarUrl = avatarUrl,
                    accentColor = accentColor,
                    size = 48.dp,
                    shape = CircleShape,
                    isOnline = if (isOnline) true else null
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = airColors.foreground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        VerifiedBadge(tier = badgeTier, size = 14.dp, interactive = false)
                    }
                    if (timeText.isNotBlank()) {
                        Text(
                            text = timeText,
                            fontSize = 11.sp,
                            fontWeight = if (unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (unreadCount > 0) airColors.primary else airColors.mutedForeground
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!isTypingOrRecording && sentByMe) {
                            Icon(
                                imageVector = LucideIcons.CheckCheck,
                                contentDescription = null,
                                tint = airColors.readTick,
                                modifier = Modifier.size(14.dp)
                            )
                        } else if (isGroupEncrypted) {
                            Icon(
                                imageVector = if (isCommunity) LucideIcons.ShieldCheck else LucideIcons.Lock,
                                contentDescription = null,
                                tint = airColors.primary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        val prettySubtitle = remember(subtitle) {
                            val gif = E2eeCryptoManager.parseGifMessage(subtitle)
                            if (gif != null) "GIF · ${gif.title ?: "Animated"}" else subtitle
                        }
                        Text(
                            text = prettySubtitle,
                            fontSize = 13.sp,
                            color = if (isTypingOrRecording) airColors.primary else airColors.mutedForeground,
                            fontWeight = if (isTypingOrRecording) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (pinned) {
                            Icon(
                                imageVector = LucideIcons.Pin,
                                contentDescription = "Pinned",
                                tint = airColors.mutedForeground,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        if (tagLabel != null) {
                            Surface(
                                shape = CircleShape,
                                color = airColors.accent,
                                modifier = Modifier.padding(start = 2.dp)
                            ) {
                                Text(
                                    text = tagLabel,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = airColors.accentForeground,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (unreadCount > 0) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(airColors.primary)
                            ) {
                                Text(
                                    text = unreadCount.toString(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = airColors.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatCompactTime(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    val diff = System.currentTimeMillis() - epochMs
    val fmt = if (diff < 24 * 60 * 60 * 1000L) {
        SimpleDateFormat("h:mm a", Locale.getDefault())
    } else {
        SimpleDateFormat("MMM d", Locale.getDefault())
    }
    return fmt.format(Date(epochMs))
}
