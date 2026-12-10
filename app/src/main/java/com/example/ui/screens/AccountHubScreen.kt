package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.crypto.E2eeCryptoManager
import com.example.data.AvailabilityStatus
import com.example.data.BadgeTier
import com.example.data.FirebaseProvider
import com.example.data.UserPublicProfile
import com.example.ui.components.AirHubCard
import com.example.ui.components.AnimatedQrMatrixLucideIcon
import com.example.ui.components.AvatarMediaView
import com.example.ui.components.LucideIcons
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.AirHubThemes
import com.example.ui.theme.LocalAirHubColors
import com.example.ui.theme.TelegramDoodleBackdrop

/**
 * Exact 1-to-1 replication of `AccountHubView.tsx` (PDF Page 14):
 * - `144.dp` doodle top banner with circular top-right QR button (`AnimatedQrMatrixLucideIcon`)
 * - Overlapping `-48.dp` `96.dp` circular avatar (`4.dp` `background` ring + verified seal corner badge)
 * - Centered display name, badge, `@handle · bio`, pill `Edit profile` & `Copy UID` buttons
 * - E2EE Key Sync card, Guest 2h card (if guest), Live Availability card, and grouped Lucide chevron settings rows
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountHubScreen(
    profile: UserPublicProfile,
    email: String,
    isGuestMode: Boolean,
    liveRelayEnabled: Boolean,
    fcmSynced: Boolean,
    isDark: Boolean = false,
    activeThemeId: String = "default",
    onToggleColorMode: () -> Unit = {},
    onChangeAvailability: (AvailabilityStatus) -> Unit,
    onOpenAvatarEditor: () -> Unit,
    onOpenQrModal: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val airColors = LocalAirHubColors.current
    val clipboard = LocalClipboardManager.current
    val fingerprint = remember(profile.publicKeyJwk) {
        E2eeCryptoManager.keyFingerprint(profile.publicKeyJwk)
    }
    val palette = AirHubThemes.paletteFor(activeThemeId)
    val isSuperAdmin = FirebaseProvider.isSuperAdminEmail(email)

    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        modifier = modifier
            .fillMaxSize()
            .background(airColors.background)
    ) {
        // Doodle Top Banner + Overlapping Circular Avatar
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(144.dp)
                ) {
                    TelegramDoodleBackdrop(
                        canvasColor = palette.canvasColor(isDark),
                        isDark = isDark,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        IconButton(
                            onClick = onOpenQrModal,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(airColors.card.copy(alpha = 0.90f))
                                .border(1.dp, airColors.border, CircleShape)
                                .testTag("hub_qr_button")
                        ) {
                            AnimatedQrMatrixLucideIcon(tint = airColors.foreground, size = 18.dp)
                        }
                    }
                    HorizontalDivider(color = airColors.border, modifier = Modifier.align(Alignment.BottomCenter))
                }

                // Overlapping 96.dp Circular Avatar
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset(y = (-48).dp)
                        .padding(bottom = 0.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(104.dp)
                            .clip(CircleShape)
                            .background(airColors.background)
                            .padding(4.dp)
                    ) {
                        AvatarMediaView(
                            name = profile.displayName,
                            avatarUrl = profile.avatarUrl,
                            accentColor = profile.accentColor,
                            size = 96.dp,
                            shape = CircleShape,
                            isOnline = false
                        )
                    }
                    if (profile.verifiedBadge != BadgeTier.NONE) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(airColors.card)
                                .border(2.dp, airColors.background, CircleShape)
                        ) {
                            VerifiedBadge(profile.verifiedBadge, size = 20.dp, customPerks = profile.badgePerks)
                        }
                    }
                }

                // Centered Identity & Actions
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .offset(y = (-36).dp)
                        .padding(horizontal = 20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = profile.displayName,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = airColors.foreground
                        )
                        VerifiedBadge(profile.verifiedBadge, size = 18.dp, customPerks = profile.badgePerks)
                    }
                    Text(
                        text = buildString {
                            append(profile.handle)
                            if (profile.bio.isNotBlank()) append(" · ${profile.bio}")
                        },
                        fontSize = 12.sp,
                        color = airColors.mutedForeground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (profile.role.isNotBlank() || profile.company.isNotBlank()) {
                        Text(
                            text = listOf(profile.role, profile.company).filter { it.isNotBlank() }.joinToString(" · "),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = airColors.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onOpenAvatarEditor,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, airColors.border),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.height(38.dp).testTag("hub_edit_avatar_button")
                        ) {
                            Text("Edit profile", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = airColors.foreground)
                        }
                        OutlinedButton(
                            onClick = { clipboard.setText(AnnotatedString(profile.uid)) },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, airColors.border),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Icon(LucideIcons.Copy, contentDescription = null, tint = airColors.foreground, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy UID", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = airColors.foreground)
                        }
                    }
                }
            }
        }

        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .offset(y = (-16).dp)
            ) {
                // E2EE Key Sync Card
                AirHubCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(airColors.accent)
                        ) {
                            Icon(LucideIcons.Lock, contentDescription = null, tint = airColors.accentForeground, modifier = Modifier.size(19.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("End-to-end encryption synced", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                                Text("Active", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = airColors.primary)
                            }
                            Text(
                                text = "Key fingerprint $fingerprint · Push alerts: ${if (fcmSynced) "FCM Registered" else "Syncing"} · Live relay: ${if (liveRelayEnabled) "Active" else "Paused"}",
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = airColors.mutedForeground,
                                lineHeight = 17.sp
                            )
                            Text(
                                text = "Manage backup & recovery key",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = airColors.primary,
                                modifier = Modifier.clickable(onClick = onOpenSettings).padding(top = 2.dp)
                            )
                        }
                    }
                }

                // Guest Banner if Guest Mode
                if (isGuestMode) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFFF59E0B).copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(LucideIcons.Clock, contentDescription = null, tint = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706), modifier = Modifier.size(20.dp))
                            Column(Modifier.weight(1f)) {
                                Text("2-Hour Guest Session", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                                Text("Sign out to link your Google account for permanent cloud sync.", fontSize = 12.sp, color = airColors.mutedForeground)
                            }
                        }
                    }
                } else {
                    // Live Availability Status Card
                    AirHubCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Live Availability Status", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AvailabilityStatus.entries.forEach { st ->
                                    val selected = profile.availability == st
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onChangeAvailability(st) },
                                        label = { Text(st.label, fontSize = 12.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = airColors.accent,
                                            selectedLabelColor = airColors.accentForeground
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // Grouped Settings Rows
                AirHubCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                    HubSettingsRow(
                        icon = if (isDark) LucideIcons.Moon else LucideIcons.Sun,
                        title = "Theme Mode",
                        subtitle = "${if (isDark) "Dark" else "Light"} mode active · Tap to switch",
                        trailingText = if (isDark) "Dark" else "Light",
                        onClick = onToggleColorMode
                    )
                    HorizontalDivider(color = airColors.border.copy(alpha = 0.7f))
                    HubSettingsRow(
                        icon = LucideIcons.Palette,
                        title = "Chat Wallpaper & Profile",
                        subtitle = "Wallpaper: ${palette.label} · ${profile.accountType.label}",
                        onClick = onOpenSettings,
                        testTagName = "hub_settings_button"
                    )
                    HorizontalDivider(color = airColors.border.copy(alpha = 0.7f))
                    HubSettingsRow(
                        icon = LucideIcons.QrCode,
                        title = "Share Profile QR Code",
                        subtitle = "Invite contacts or connect using a handle code",
                        onClick = onOpenQrModal
                    )
                    HorizontalDivider(color = airColors.border.copy(alpha = 0.7f))
                    HubSettingsRow(
                        icon = LucideIcons.Bell,
                        title = "Notifications & Lockscreen Calls",
                        subtitle = "Push alerts, ringtone, battery optimization",
                        onClick = onOpenPermissions,
                        testTagName = "hub_permissions_button"
                    )
                    HorizontalDivider(color = airColors.border.copy(alpha = 0.7f))
                    HubSettingsRow(
                        icon = LucideIcons.Camera,
                        title = "Audio, Camera & Call Routing",
                        subtitle = "Relay mode & WebRTC permissions",
                        onClick = onOpenPermissions
                    )
                    HorizontalDivider(color = airColors.border.copy(alpha = 0.7f))
                    HubSettingsRow(
                        icon = LucideIcons.KeyRound,
                        title = "Privacy & Encryption Keys",
                        subtitle = email.ifBlank { "Guest session" },
                        onClick = onOpenSettings
                    )
                    if (isSuperAdmin) {
                        HorizontalDivider(color = airColors.border.copy(alpha = 0.7f))
                        HubSettingsRow(
                            icon = LucideIcons.ShieldCheck,
                            iconTint = Color(0xFFF59E0B),
                            title = "Super Admin Verification Console",
                            subtitle = "Grant Gold, Silver & Blue verified checkmarks and perks",
                            onClick = onOpenAdminPanel,
                            testTagName = "hub_admin_panel_button"
                        )
                    }
                }

                // Destructive Sign Out Outline Button
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, airColors.destructive.copy(alpha = 0.35f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = airColors.destructive),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("hub_signout_button")
                ) {
                    Icon(LucideIcons.LogOut, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isGuestMode) "Exit Guest Sandbox & Sign In with Google" else "Sign out of AirHub",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun HubSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingText: String? = null,
    iconTint: Color = LocalAirHubColors.current.primary,
    testTagName: String? = null,
    onClick: () -> Unit
) {
    val airColors = LocalAirHubColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .let { if (testTagName != null) it.testTag(testTagName) else it }
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = airColors.foreground)
            Text(subtitle, fontSize = 12.sp, color = airColors.mutedForeground, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailingText != null) {
            Text(trailingText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = airColors.primary)
        } else {
            Icon(LucideIcons.ChevronRight, contentDescription = null, tint = airColors.mutedForeground, modifier = Modifier.size(18.dp))
        }
    }
}
