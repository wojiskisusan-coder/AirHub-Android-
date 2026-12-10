package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ConversationDoc
import com.example.data.GroupDoc
import com.example.data.UserPublicProfile
import com.example.ui.components.AirHubFilterPill
import com.example.ui.components.AirHubSearchPill
import com.example.ui.components.AvatarMediaView
import com.example.ui.components.LucideIcons
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.LocalAirHubColors

@Composable
fun FriendsAndDirectoryDialog(
    myUid: String,
    users: List<UserPublicProfile>,
    conversations: List<ConversationDoc>,
    onlineUids: Set<String>,
    onRemoteSearch: suspend (String) -> List<UserPublicProfile>,
    onOpenDirectChat: (UserPublicProfile) -> Unit,
    onAcceptRequest: (String) -> Unit,
    onDeclineRequest: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val airColors = LocalAirHubColors.current
    var query by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf("all") } // all | requests | online
    var remoteResults by remember { mutableStateOf<List<UserPublicProfile>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        val clean = query.trim()
        if (clean.length >= 2) {
            searching = true
            remoteResults = runCatching { onRemoteSearch(clean) }.getOrDefault(emptyList())
            searching = false
        } else {
            remoteResults = emptyList()
        }
    }

    val pendingIncoming = remember(conversations, myUid, users) {
        conversations.filter { it.requestStatus == "pending" && it.requesterId != myUid }
            .mapNotNull { conv ->
                val peerId = conv.requesterId ?: return@mapNotNull null
                users.firstOrNull { it.uid == peerId }
            }
    }

    val mergedUsers = remember(users, remoteResults, myUid, query, filterTab, onlineUids) {
        val all = (users + remoteResults).distinctBy { it.uid }.filter { it.uid != myUid }
        val q = query.trim().lowercase()
        all.filter { u ->
            val tabMatch = when (filterTab) {
                "online" -> u.uid in onlineUids
                else -> true
            }
            val queryMatch = q.isBlank() ||
                u.displayName.lowercase().contains(q) ||
                u.handle.lowercase().contains(q) ||
                u.uid.equals(query.trim(), ignoreCase = true) ||
                u.role.lowercase().contains(q) ||
                u.company.lowercase().contains(q)
            tabMatch && queryMatch
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = airColors.card,
            border = BorderStroke(1.dp, airColors.border),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 640.dp)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("AirHub Directory & Requests", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                    IconButton(onClick = onDismiss) { Icon(LucideIcons.Close, contentDescription = "Close", tint = airColors.mutedForeground, modifier = Modifier.size(18.dp)) }
                }

                AirHubSearchPill(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Lookup name, @handle, role, or exact UID…",
                    testTagName = "global_search_input"
                )
                if (searching) {
                    LinearProgressIndicator(color = airColors.primary, modifier = Modifier.fillMaxWidth().height(2.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AirHubFilterPill("Everyone (${mergedUsers.size})", filterTab == "all", { filterTab = "all" })
                    AirHubFilterPill("Online", filterTab == "online", { filterTab = "online" })
                    AirHubFilterPill("Requests (${pendingIncoming.size})", filterTab == "requests", { filterTab = "requests" })
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f, fill = false)) {
                    if (filterTab == "requests") {
                        if (pendingIncoming.isEmpty()) {
                            item {
                                Text(
                                    "No pending message requests.",
                                    fontSize = 13.sp,
                                    color = airColors.mutedForeground,
                                    modifier = Modifier.padding(vertical = 18.dp)
                                )
                            }
                        } else {
                            items(pendingIncoming, key = { "req_${it.uid}" }) { peer ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                                ) {
                                    AvatarMediaView(peer.displayName, peer.avatarUrl, peer.accentColor, size = 44.dp, shape = CircleShape)
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(peer.displayName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = airColors.foreground)
                                            VerifiedBadge(peer.verifiedBadge, size = 14.dp, interactive = false)
                                        }
                                        Text(peer.handle, fontSize = 12.sp, color = airColors.mutedForeground)
                                    }
                                    TextButton(onClick = { onDeclineRequest(peer.uid) }) { Text("Decline", color = airColors.mutedForeground) }
                                    Button(
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                                        onClick = { onAcceptRequest(peer.uid); onOpenDirectChat(peer); onDismiss() }
                                    ) { Text("Accept") }
                                }
                            }
                        }
                    } else {
                        items(mergedUsers, key = { it.uid }) { user ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenDirectChat(user); onDismiss() }
                                    .padding(horizontal = 6.dp, vertical = 7.dp)
                                    .testTag("directory_user_${user.uid}")
                            ) {
                                AvatarMediaView(user.displayName, user.avatarUrl, user.accentColor, size = 44.dp, shape = CircleShape, isOnline = user.uid in onlineUids)
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(user.displayName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = airColors.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        VerifiedBadge(user.verifiedBadge, size = 14.dp, interactive = false)
                                    }
                                    Text(
                                        listOf(user.handle, user.role, user.company).filter { it.isNotBlank() }.joinToString(" · "),
                                        fontSize = 12.sp,
                                        color = airColors.mutedForeground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onOpenDirectChat(user); onDismiss() },
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, airColors.border),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text("Chat", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = airColors.foreground)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GroupCreateDialog(
    myUid: String,
    users: List<UserPublicProfile>,
    initialKind: String = "group",
    onDismiss: () -> Unit,
    onCreate: (name: String, kind: String, description: String, category: String, isPublic: Boolean, memberIds: List<String>) -> Unit
) {
    val airColors = LocalAirHubColors.current
    var kind by remember { mutableStateOf(initialKind) }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var isPublic by remember { mutableStateOf(initialKind == "community") }
    val selectedMemberIds = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = airColors.popover,
        title = {
            Text(
                if (kind == "community") "Create Community" else "Create Encrypted Group",
                color = airColors.foreground,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 460.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AirHubFilterPill("Private Group", kind == "group", { kind = "group"; isPublic = false })
                    AirHubFilterPill("Community", kind == "community", { kind = "community"; isPublic = true })
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (kind == "community") "Community Name *" else "Group Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("group_create_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (kind == "community") {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category (e.g. Tech, Design)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Publicly Discoverable", fontSize = 13.sp, color = airColors.foreground)
                        Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                    }
                }

                Text("Add Members (${selectedMemberIds.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = airColors.mutedForeground)
                LazyColumn(modifier = Modifier.heightIn(max = 170.dp)) {
                    items(users.filter { it.uid != myUid }.take(30), key = { it.uid }) { u ->
                        val checked = u.uid in selectedMemberIds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedMemberIds.remove(u.uid) else selectedMemberIds.add(u.uid)
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { if (checked) selectedMemberIds.remove(u.uid) else selectedMemberIds.add(u.uid) }
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("${u.displayName} (${u.handle})", fontSize = 13.sp, color = airColors.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                onClick = {
                    onCreate(name.trim(), kind, description.trim(), category.trim(), isPublic, selectedMemberIds.toList())
                },
                modifier = Modifier.testTag("group_create_submit")
            ) {
                Text("Create")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ForwardMessageDialog(
    myUid: String,
    users: List<UserPublicProfile>,
    groups: List<GroupDoc>,
    onForwardToUser: (UserPublicProfile) -> Unit,
    onForwardToGroup: (GroupDoc) -> Unit,
    onDismiss: () -> Unit
) {
    val airColors = LocalAirHubColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = airColors.popover,
        title = { Text("Forward Message To…", color = airColors.foreground, fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(groups, key = { "fg_${it.id}" }) { grp ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().clickable { onForwardToGroup(grp); onDismiss() }.padding(vertical = 6.dp)
                    ) {
                        AvatarMediaView(grp.name, grp.photoUrl, grp.accentColor, size = 38.dp, shape = CircleShape)
                        Text(grp.name, fontSize = 14.sp, color = airColors.foreground)
                    }
                }
                items(users.filter { it.uid != myUid }, key = { "fu_${it.uid}" }) { u ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().clickable { onForwardToUser(u); onDismiss() }.padding(vertical = 6.dp)
                    ) {
                        AvatarMediaView(u.displayName, u.avatarUrl, u.accentColor, size = 38.dp, shape = CircleShape)
                        Column {
                            Text(u.displayName, fontSize = 14.sp, color = airColors.foreground)
                            Text(u.handle, fontSize = 12.sp, color = airColors.mutedForeground)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = airColors.primary) } }
    )
}
