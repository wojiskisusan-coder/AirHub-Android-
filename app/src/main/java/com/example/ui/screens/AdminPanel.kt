package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BadgeTier
import com.example.data.UserPublicProfile
import com.example.ui.components.AirHubCard
import com.example.ui.components.AirHubFilterPill
import com.example.ui.components.AirHubSearchPill
import com.example.ui.components.AvatarMediaView
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.LocalAirHubColors

@Composable
fun AdminPanelDialog(
    users: List<UserPublicProfile>,
    onGrantBadge: (targetUid: String, tier: BadgeTier) -> Unit,
    onApprovePhone: (targetUid: String) -> Unit,
    onDismiss: () -> Unit
) {
    val airColors = LocalAirHubColors.current
    var search by remember { mutableStateOf("") }
    var tierFilter by remember { mutableStateOf("all") } // all | pending_phone | gold | silver | blue

    val filtered = remember(users, search, tierFilter) {
        val q = search.trim().lowercase()
        users.filter { u ->
            val f = when (tierFilter) {
                "pending_phone" -> u.phoneVerificationRequested && !u.phoneVerified
                "gold" -> u.verifiedBadge == BadgeTier.GOLD
                "silver" -> u.verifiedBadge == BadgeTier.SILVER
                "blue" -> u.verifiedBadge == BadgeTier.BLUE
                else -> true
            }
            val match = q.isBlank() || u.displayName.lowercase().contains(q) || u.handle.lowercase().contains(q) || u.uid == q
            f && match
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
                .padding(14.dp)
                .heightIn(max = 660.dp)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = airColors.primary)
                        Text("Super Admin Console", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close", tint = airColors.mutedForeground) }
                }

                AirHubSearchPill(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = "Search users by name, @handle, or UID…"
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("all" to "All", "pending_phone" to "Phone", "gold" to "Gold", "silver" to "Silver", "blue" to "Blue").forEach { (k, label) ->
                        AirHubFilterPill(label, tierFilter == k, { tierFilter = k })
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f, fill = false)) {
                    items(filtered, key = { it.uid }) { user ->
                        AirHubCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    AvatarMediaView(user.displayName, user.avatarUrl, user.accentColor, size = 42.dp, shape = CircleShape)
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Text(user.displayName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                                            VerifiedBadge(user.verifiedBadge, size = 16.dp, interactive = false)
                                        }
                                        Text("${user.handle} · ${user.uid.take(10)}…", fontSize = 11.sp, color = airColors.mutedForeground)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BadgeTier.entries.forEach { tier ->
                                        AirHubFilterPill(
                                            label = tier.shortLabel,
                                            selected = user.verifiedBadge == tier,
                                            onClick = { onGrantBadge(user.uid, tier) }
                                        )
                                    }
                                }
                                if (user.phoneVerificationRequested && !user.phoneVerified) {
                                    Button(
                                        onClick = { onApprovePhone(user.uid) },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Approve Phone Verification Request")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
