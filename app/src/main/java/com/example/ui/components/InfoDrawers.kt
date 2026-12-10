package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.crypto.E2eeCryptoManager
import com.example.data.BadgeTier
import com.example.data.ConversationTrustState
import com.example.data.GroupDoc
import com.example.data.GroupPermissions
import com.example.data.UserPublicProfile
import com.example.ui.theme.LocalAirHubColors
import com.example.ui.theme.parseHexColorOrDefault

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ContactInfoDrawerSheet(
    peer: UserPublicProfile,
    trustState: ConversationTrustState,
    isOnline: Boolean,
    sharedPhoneFromPeer: String?,
    isSharingMyPhoneWithPeer: Boolean,
    myPhoneVerified: Boolean,
    mutualGroups: List<GroupDoc>,
    onDismiss: () -> Unit,
    onStartAudioCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onToggleShareMyPhone: (Boolean) -> Unit,
    onSelectGroup: (GroupDoc) -> Unit
) {
    val airColors = LocalAirHubColors.current
    val fingerprint = remember(peer.publicKeyJwk) { E2eeCryptoManager.keyFingerprint(peer.publicKeyJwk) }
    val accent = remember(peer.accentColor) { parseHexColorOrDefault(peer.accentColor, airColors.primary) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = airColors.card) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Header + 80.dp Tinted Gradient Banner (PDF Page 8)
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.35f))
                            )
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Contact Info",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.28f))
                        ) {
                            Icon(LucideIcons.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Overlapping -40.dp 80.dp Circular Avatar + Identity
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-44).dp)
                    .padding(horizontal = 20.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(airColors.card)
                        .border(4.dp, airColors.card, CircleShape)
                ) {
                    AvatarMediaView(
                        peer.displayName,
                        peer.avatarUrl,
                        peer.accentColor,
                        size = 80.dp,
                        shape = CircleShape,
                        isOnline = isOnline
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(peer.displayName, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                    VerifiedBadge(peer.verifiedBadge, size = 19.dp, customPerks = peer.badgePerks)
                }
                if (peer.verifiedBadge != BadgeTier.NONE) {
                    Text(
                        text = peer.verifiedBadge.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = airColors.primary
                    )
                }
                Text(
                    text = listOf(peer.handle, peer.role, peer.company).filter { it.isNotBlank() }.joinToString(" · "),
                    fontSize = 12.5.sp,
                    color = airColors.mutedForeground
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-28).dp)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Full-width Audio & Video action pills
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onStartAudioCall,
                        enabled = trustState.canCall,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("contact_drawer_audio_call")
                    ) {
                        Icon(LucideIcons.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Audio", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onStartVideoCall,
                        enabled = trustState.canCall,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, airColors.border),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("contact_drawer_video_call")
                    ) {
                        Icon(LucideIcons.Video, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Video", color = airColors.foreground, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (peer.bio.isNotBlank()) {
                    AirHubCard(cornerRadius = 14.dp, containerColor = airColors.secondary.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Bio", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = airColors.mutedForeground)
                            Text(peer.bio, fontSize = 13.sp, color = airColors.foreground)
                        }
                    }
                }

                if (peer.skills.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        peer.skills.forEach { skill ->
                            AssistChip(onClick = {}, label = { Text(skill, fontSize = 11.sp) })
                        }
                    }
                }

                // Trusted Verified Perks Card (PDF Page 8)
                if (peer.verifiedBadge != BadgeTier.NONE) {
                    val perks = peer.badgePerks.ifEmpty { peer.verifiedBadge.defaultPerks }
                    AirHubCard(cornerRadius = 16.dp, containerColor = airColors.secondary.copy(alpha = 0.45f), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(LucideIcons.Sparkles, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(15.dp))
                                Text("Trusted ${peer.verifiedBadge.shortLabel} Perks", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                            }
                            perks.take(4).forEach { perk ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(LucideIcons.Check, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(14.dp))
                                    Text(perk, fontSize = 12.sp, color = airColors.mutedForeground)
                                }
                            }
                        }
                    }
                }

                // ECDH Fingerprint Card
                AirHubCard(cornerRadius = 14.dp, containerColor = airColors.secondary.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(LucideIcons.KeyRound, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(18.dp))
                        Column {
                            Text("ECDH P-256 Fingerprint", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = airColors.foreground)
                            Text(fingerprint, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = airColors.mutedForeground)
                        }
                    }
                }

                // Phone Privacy Section
                if (!sharedPhoneFromPeer.isNullOrBlank()) {
                    Surface(color = airColors.accent, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, airColors.primary.copy(alpha = 0.25f)), modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(12.dp)) {
                            Icon(LucideIcons.Phone, contentDescription = null, tint = airColors.accentForeground, modifier = Modifier.size(17.dp))
                            Column {
                                Text("Shared Verified Phone", fontSize = 11.sp, color = airColors.accentForeground)
                                Text(sharedPhoneFromPeer, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = airColors.accentForeground)
                            }
                        }
                    }
                }

                if (myPhoneVerified) {
                    AirHubCard(cornerRadius = 14.dp, containerColor = airColors.secondary.copy(alpha = 0.45f), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Phone Privacy", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = airColors.foreground)
                                Text("Allow ${peer.displayName} to see your verified number", fontSize = 11.sp, color = airColors.mutedForeground)
                            }
                            Switch(checked = isSharingMyPhoneWithPeer, onCheckedChange = onToggleShareMyPhone)
                        }
                    }
                }

                if (mutualGroups.isNotEmpty()) {
                    HorizontalDivider(color = airColors.border)
                    Text("Mutual Groups (${mutualGroups.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = airColors.mutedForeground)
                    mutualGroups.forEach { grp ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectGroup(grp); onDismiss() }
                                .padding(vertical = 6.dp)
                        ) {
                            AvatarMediaView(grp.name, grp.photoUrl, grp.accentColor, size = 36.dp, shape = CircleShape)
                            Text(grp.name, fontSize = 14.sp, color = airColors.foreground)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupInfoDrawerSheet(
    group: GroupDoc,
    myUid: String,
    allUsers: List<UserPublicProfile>,
    onDismiss: () -> Unit,
    onUpdateDetails: (name: String, desc: String, slowModeSec: Int, perms: GroupPermissions, isPublic: Boolean, photoUrl: String?) -> Unit,
    onToggleAdmin: (targetUid: String, makeAdmin: Boolean) -> Unit,
    onToggleRestrict: (targetUid: String, restrict: Boolean) -> Unit,
    onRemoveMember: (targetUid: String) -> Unit,
    onAddMembers: (List<String>) -> Unit,
    onLeaveGroup: () -> Unit
) {
    val airColors = LocalAirHubColors.current
    val isOwner = group.ownerId == myUid
    val isAdmin = isOwner || group.adminIds.contains(myUid)

    var name by remember(group.id) { mutableStateOf(group.name) }
    var desc by remember(group.id) { mutableStateOf(group.description) }
    var slowMode by remember(group.id) { mutableIntStateOf(group.slowModeSec) }
    var perms by remember(group.id) { mutableStateOf(group.permissions) }
    var isPublic by remember(group.id) { mutableStateOf(group.isPublic) }
    var photoUrl by remember(group.id) { mutableStateOf(group.photoUrl) }
    var avatarModalOpen by remember { mutableStateOf(false) }
    var addPickerOpen by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = airColors.card) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("${if (group.kind == "community") "Community" else "Group"} Info", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                IconButton(onClick = onDismiss) { Icon(LucideIcons.Close, contentDescription = "Close", tint = airColors.mutedForeground, modifier = Modifier.size(18.dp)) }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                AvatarMediaView(name, photoUrl, group.accentColor, size = 64.dp, shape = CircleShape, modifier = Modifier.clickable(enabled = isAdmin) { avatarModalOpen = true })
                Column(Modifier.weight(1f)) {
                    if (isAdmin) {
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    } else {
                        Text(group.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                    }
                    Text("${group.memberIds.size} members · ${group.kind}", fontSize = 12.sp, color = airColors.mutedForeground)
                }
            }

            if (isAdmin) {
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 3, modifier = Modifier.fillMaxWidth())

                if (group.kind == "community") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Public Discoverable Community", fontSize = 13.sp, color = airColors.foreground)
                        Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                    }
                }

                Text("Slow Mode", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = airColors.mutedForeground)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Off", 5 to "5s", 15 to "15s", 30 to "30s", 60 to "60s").forEach { (sec, label) ->
                        AirHubFilterPill(label, slowMode == sec, { slowMode = sec })
                    }
                }

                Text("Member Permissions", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = airColors.mutedForeground)
                PermRow("Send Messages", perms.sendMessages) { perms = perms.copy(sendMessages = it) }
                PermRow("Send Media & Files", perms.sendMedia) { perms = perms.copy(sendMedia = it) }
                PermRow("Members Can Add Others", perms.addMembers) { perms = perms.copy(addMembers = it) }
                PermRow("Members Can Pin", perms.pinMessages) { perms = perms.copy(pinMessages = it) }

                Button(
                    onClick = { onUpdateDetails(name.trim(), desc.trim(), slowMode, perms, isPublic, photoUrl) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Save Group Settings", fontWeight = FontWeight.SemiBold)
                }
            } else if (group.description.isNotBlank()) {
                Text(group.description, fontSize = 13.sp, color = airColors.foreground)
            }

            HorizontalDivider(color = airColors.border)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Members (${group.memberIds.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = airColors.mutedForeground)
                if (isAdmin || group.permissions.addMembers) {
                    TextButton(onClick = { addPickerOpen = !addPickerOpen }) {
                        Icon(LucideIcons.UserPlus, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", color = airColors.primary)
                    }
                }
            }

            if (addPickerOpen) {
                val nonMembers = allUsers.filter { it.uid !in group.memberIds && !group.bannedIds.contains(it.uid) }
                nonMembers.take(8).forEach { candidate ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Text("${candidate.displayName} (${candidate.handle})", fontSize = 13.sp, color = airColors.foreground)
                        TextButton(onClick = { onAddMembers(listOf(candidate.uid)) }) { Text("Add", color = airColors.primary) }
                    }
                }
            }

            group.memberIds.forEach { memberUid ->
                val user = allUsers.firstOrNull { it.uid == memberUid }
                val label = user?.displayName ?: memberUid.take(12)
                val roleBadge = when {
                    memberUid == group.ownerId -> "Owner"
                    memberUid in group.adminIds -> "Admin"
                    memberUid in group.restrictedMemberIds -> "Muted"
                    else -> null
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        AvatarMediaView(label, user?.avatarUrl, user?.accentColor, size = 34.dp, shape = CircleShape)
                        Column {
                            Text(label, fontSize = 14.sp, color = airColors.foreground)
                            if (roleBadge != null) Text(roleBadge, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = airColors.primary)
                        }
                    }
                    if (isAdmin && memberUid != myUid && memberUid != group.ownerId) {
                        Row {
                            IconButton(onClick = { onToggleAdmin(memberUid, memberUid !in group.adminIds) }) {
                                Icon(LucideIcons.ShieldCheck, contentDescription = "Toggle admin", tint = airColors.primary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onToggleRestrict(memberUid, memberUid !in group.restrictedMemberIds) }) {
                                Icon(LucideIcons.Ban, contentDescription = "Mute member", tint = airColors.mutedForeground, modifier = Modifier.size(18.dp))
                            }
                            TextButton(onClick = { onRemoveMember(memberUid) }) { Text("Kick", color = airColors.destructive) }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { onLeaveGroup(); onDismiss() },
                shape = CircleShape,
                border = BorderStroke(1.dp, airColors.destructive.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(LucideIcons.LogOut, contentDescription = null, tint = airColors.destructive, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Leave Group", color = airColors.destructive)
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (avatarModalOpen) {
        AvatarMediaEditorDialog(
            uid = myUid,
            title = "Group Photo or 5s Video",
            onDismiss = { avatarModalOpen = false },
            onAvatarUploaded = { url -> photoUrl = url }
        )
    }
}

@Composable
private fun PermRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val airColors = LocalAirHubColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, fontSize = 13.sp, color = airColors.foreground)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
