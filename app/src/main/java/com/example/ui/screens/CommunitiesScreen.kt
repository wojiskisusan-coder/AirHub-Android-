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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.BadgeTier
import com.example.data.GroupDoc
import com.example.ui.components.AirHubCard
import com.example.ui.components.AirHubSearchPill
import com.example.ui.components.AvatarMediaView
import com.example.ui.components.LucideIcons
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.LocalAirHubColors
import kotlinx.coroutines.launch

@Composable
fun CommunitiesScreen(
    myUid: String,
    myGroups: List<GroupDoc>,
    publicCommunities: List<GroupDoc>,
    onOpenGroup: (String) -> Unit,
    onJoinCommunity: (String) -> Unit,
    onCreateCommunity: () -> Unit,
    modifier: Modifier = Modifier
) {
    val airColors = LocalAirHubColors.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    val joined = remember(myGroups, search) {
        val q = search.trim().lowercase()
        myGroups.filter { it.kind == "community" && (q.isBlank() || it.name.lowercase().contains(q) || it.category.lowercase().contains(q)) }
    }
    val discoverable = remember(publicCommunities, myUid, search) {
        val q = search.trim().lowercase()
        publicCommunities.filter {
            it.isPublic && myUid !in it.memberIds && !it.bannedIds.contains(myUid) &&
                (q.isBlank() || it.name.lowercase().contains(q) || it.description.lowercase().contains(q) || it.category.lowercase().contains(q))
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .background(airColors.card)
    ) {
        item {
            AirHubSearchPill(
                value = search,
                onValueChange = { search = it },
                placeholder = "Search communities or categories…"
            )
        }

        // Exact Page 10 hero launcher card ("Stay connected with a community")
        item {
            AirHubCard(
                cornerRadius = 22.dp,
                containerColor = airColors.secondary.copy(alpha = 0.42f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp)
                ) {
                    // Overlapping Lucide badge cluster (amber Users + center Megaphone + sky Globe)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(width = 112.dp, height = 64.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = 8.dp, y = 4.dp)
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF59E0B))
                                .border(2.dp, airColors.card, CircleShape)
                        ) {
                            Icon(LucideIcons.Users, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .offset(x = (-8).dp, y = 4.dp)
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0EA5E9))
                                .border(2.dp, airColors.card, CircleShape)
                        ) {
                            Icon(LucideIcons.Globe, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(airColors.primary)
                                .border(2.5.dp, airColors.card, RoundedCornerShape(16.dp))
                        ) {
                            Icon(LucideIcons.Megaphone, contentDescription = null, tint = airColors.onPrimary, modifier = Modifier.size(23.dp))
                        }
                    }

                    Text(
                        text = "Stay connected with a community",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = airColors.foreground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Bring members together in topic-based groups, send announcements, and organize public or private spaces.",
                        fontSize = 12.5.sp,
                        color = airColors.mutedForeground,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )

                    Button(
                        onClick = onCreateCommunity,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("create_community_button")
                    ) {
                        Text("Start your community", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Text(
                        text = "Browse public communities",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = airColors.primary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                search = ""
                                scope.launch { listState.animateScrollToItem(2) }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (joined.isNotEmpty()) {
            item {
                Text(
                    "YOUR COMMUNITIES · ${joined.size}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    color = airColors.mutedForeground
                )
            }
            items(joined, key = { "my_${it.id}" }) { grp ->
                CommunityCard(
                    group = grp,
                    isMember = true,
                    onAction = { onOpenGroup(grp.id) }
                )
            }
        }

        item {
            Text(
                "DISCOVER · ${discoverable.size}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp,
                color = airColors.mutedForeground
            )
        }

        if (discoverable.isEmpty()) {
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
                        Icon(LucideIcons.Users, contentDescription = null, modifier = Modifier.size(34.dp), tint = airColors.primary)
                        Text("No open communities found right now", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = airColors.mutedForeground)
                    }
                }
            }
        } else {
            items(discoverable, key = { "pub_${it.id}" }) { grp ->
                CommunityCard(
                    group = grp,
                    isMember = false,
                    onAction = { onJoinCommunity(grp.id) }
                )
            }
        }
    }
}

@Composable
private fun CommunityCard(
    group: GroupDoc,
    isMember: Boolean,
    onAction: () -> Unit
) {
    val airColors = LocalAirHubColors.current
    AirHubCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            AvatarMediaView(
                name = group.name,
                avatarUrl = group.photoUrl,
                accentColor = group.accentColor,
                size = 48.dp,
                shape = RoundedCornerShape(14.dp)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        group.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = airColors.foreground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    VerifiedBadge(BadgeTier.BLUE, size = 14.dp, interactive = false)
                }
                if (group.category.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(LucideIcons.Globe, contentDescription = null, modifier = Modifier.size(12.dp), tint = airColors.primary)
                        Text(group.category, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = airColors.primary)
                    }
                }
                Text(
                    text = group.description.ifBlank { "${group.memberIds.size} active members" },
                    fontSize = 12.sp,
                    color = airColors.mutedForeground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isMember) {
                OutlinedButton(
                    onClick = onAction,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, airColors.border),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp).testTag("open_community_${group.id}")
                ) {
                    Text("Open", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = airColors.foreground)
                }
            } else {
                Button(
                    onClick = onAction,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp).testTag("join_community_${group.id}")
                ) {
                    Text("Join", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
