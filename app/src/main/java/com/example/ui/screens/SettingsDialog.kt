package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.crypto.E2eeCryptoManager
import com.example.data.AccountType
import com.example.data.BadgeTier
import com.example.data.CallBackgroundId
import com.example.data.CompanionPreferences
import com.example.data.UserPublicProfile
import com.example.data.VrtDotTone
import com.example.data.VrtPrefs
import com.example.data.VrtStatusItem
import com.example.ui.components.AirHubCard
import com.example.ui.components.AirHubFilterPill
import com.example.ui.components.LucideIcons
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VerticalReelTransition
import com.example.ui.theme.AirHubThemes
import com.example.ui.theme.LocalAirHubColors

@Composable
fun SettingsDialog(
    profile: UserPublicProfile,
    prefs: CompanionPreferences,
    isGuestMode: Boolean,
    recoveryBackupJson: String?,
    onSaveProfile: (displayName: String, handle: String, role: String, company: String, location: String, bio: String) -> Unit,
    onUpdateVrt: (VrtPrefs) -> Unit,
    onUpdateColorMode: (String) -> Unit,
    onUpdateAppTheme: (String) -> Unit,
    onUpdateCallBackground: (String) -> Unit,
    onUpdateFont: (String) -> Unit,
    onToggleLiveRelay: (Boolean) -> Unit,
    onImportRecoveryKey: (String) -> Unit,
    onRotateKeys: () -> Unit,
    onRequestPhoneVerification: (String) -> Unit,
    onOpenPermissions: () -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val airColors = LocalAirHubColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var displayName by remember(profile.uid) { mutableStateOf(profile.displayName) }
    var handle by remember(profile.uid) { mutableStateOf(profile.handle) }
    var role by remember(profile.uid) { mutableStateOf(profile.role) }
    var company by remember(profile.uid) { mutableStateOf(profile.company) }
    var location by remember(profile.uid) { mutableStateOf(profile.location) }
    var bio by remember(profile.uid) { mutableStateOf(profile.bio) }
    var phoneInput by remember { mutableStateOf("") }
    var recoveryImportInput by remember { mutableStateOf("") }

    var vrt by remember(prefs.vrtPrefs) { mutableStateOf(prefs.vrtPrefs) }

    val isBatteryIgnoring = remember(context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = airColors.card,
            border = BorderStroke(1.dp, airColors.border),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .heightIn(max = 710.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(LucideIcons.Settings, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(20.dp))
                        Text("AirHub Settings", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(LucideIcons.Close, contentDescription = "Close", tint = airColors.mutedForeground, modifier = Modifier.size(18.dp))
                    }
                }

                // Verified Perks Card (Pages 15-16)
                if (profile.verifiedBadge != BadgeTier.NONE) {
                    val perks = profile.badgePerks.ifEmpty { profile.verifiedBadge.defaultPerks }
                    AirHubCard(
                        cornerRadius = 18.dp,
                        containerColor = airColors.accent.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VerifiedBadge(profile.verifiedBadge, size = 20.dp, interactive = false)
                                Column {
                                    Text(profile.verifiedBadge.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                                    Text(profile.verifiedBadge.tagline, fontSize = 11.sp, color = airColors.mutedForeground)
                                }
                            }
                            perks.take(3).forEach { perk ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Icon(LucideIcons.Check, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(14.dp))
                                    Text(perk, fontSize = 12.sp, color = airColors.foreground)
                                }
                            }
                        }
                    }
                }

                // Account Identity Badge Mode Card (Pages 15-16)
                AirHubCard(cornerRadius = 16.dp, containerColor = airColors.secondary.copy(alpha = 0.45f), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Account Identity", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = airColors.mutedForeground)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(
                                Triple(AccountType.PERSONAL, "Personal", LucideIcons.User),
                                Triple(AccountType.HYBRID, "Hybrid", LucideIcons.Briefcase),
                                Triple(AccountType.ENTERPRISE, "Enterprise", LucideIcons.Building2)
                            ).forEach { (type, label, icon) ->
                                val active = profile.accountType == type
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) airColors.accent else airColors.card,
                                    border = BorderStroke(1.dp, if (active) airColors.primary else airColors.border),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                    ) {
                                        Icon(icon, contentDescription = null, tint = if (active) airColors.primary else airColors.mutedForeground, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(label, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = if (active) airColors.accentForeground else airColors.mutedForeground)
                                    }
                                }
                            }
                        }
                    }
                }

                // 1. Profile Edit
                if (!isGuestMode) {
                    Text("Profile Details", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = handle, onValueChange = { handle = it }, label = { Text("@handle") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("Role") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { onSaveProfile(displayName, handle, role, company, location, bio) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_profile_btn")
                    ) { Text("Save Profile Changes", fontWeight = FontWeight.SemiBold) }
                    HorizontalDivider(color = airColors.border)
                }

                // 2. Color Mode & 3x2 Wallpaper Swatches + 2x2 Call Stage Cards (Pages 17-18)
                Text("Appearance & Wallpaper", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                Surface(
                    shape = CircleShape,
                    color = airColors.secondary.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, airColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            Triple("light", "Light", LucideIcons.Sun),
                            Triple("dark", "Dark", LucideIcons.Moon),
                            Triple("system", "System", LucideIcons.Palette)
                        ).forEach { (id, label, icon) ->
                            val active = prefs.colorMode == id
                            Surface(
                                shape = CircleShape,
                                color = if (active) airColors.card else Color.Transparent,
                                shadowElevation = if (active) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(CircleShape)
                                    .clickable { onUpdateColorMode(id) }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(icon, contentDescription = null, tint = if (active) airColors.primary else airColors.mutedForeground, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(label, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium, color = if (active) airColors.foreground else airColors.mutedForeground)
                                }
                            }
                        }
                    }
                }

                // 3x2 Wallpaper Gradient Swatch Cards
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AirHubThemes.palettes.chunked(3).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            rowItems.forEach { pal ->
                                val active = prefs.appThemeId == pal.id.wireId
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(if (active) 2.dp else 1.dp, if (active) airColors.primary else airColors.border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onUpdateAppTheme(pal.id.wireId) }
                                ) {
                                    Column {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(42.dp)
                                                .background(Brush.linearGradient(listOf(pal.swatchStart, pal.swatchEnd)))
                                        ) {
                                            if (active) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(airColors.primary)
                                                ) {
                                                    Icon(LucideIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                }
                                            }
                                        }
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(airColors.card)
                                                .padding(vertical = 6.dp)
                                        ) {
                                            Text(pal.label, fontSize = 11.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = airColors.foreground)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Text("Call Stage Background", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CallBackgroundId.entries.chunked(2).forEach { rowBgs ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            rowBgs.forEach { bg ->
                                val active = prefs.callBackgroundId == bg.wireId
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(if (active) 2.dp else 1.dp, if (active) airColors.primary else airColors.border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onUpdateCallBackground(bg.wireId) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(54.dp)
                                            .background(AirHubThemes.callBackgroundBrush(bg))
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = bg.label,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.align(Alignment.BottomStart)
                                        )
                                        if (active) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(airColors.primary)
                                            ) {
                                                Icon(LucideIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Text("App Font Family", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        "default" to "Jakarta",
                        "sans" to "Sans",
                        "mono" to "Mono",
                        "editorial" to "Editorial",
                        "compact" to "Compact"
                    ).forEach { (id, label) ->
                        AirHubFilterPill(
                            label = label,
                            selected = prefs.fontId == id,
                            onClick = { onUpdateFont(id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = airColors.border)

                // 3. Status Reel Animation (VRT) Studio (Pages 18-19)
                Text("Status Reel Animation (VRT)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                AirHubCard(
                    cornerRadius = 16.dp,
                    containerColor = airColors.secondary.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF10B981)))
                            Text("LIVE PREVIEW", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp, color = airColors.mutedForeground)
                        }
                        VerticalReelTransition(
                            items = listOf(
                                VrtStatusItem("p1", VrtDotTone.GREEN, "Active · Sarah Jenkins", true),
                                VrtStatusItem("p2", VrtDotTone.PRIMARY, "End-to-End Encrypted", true)
                            ),
                            prefs = vrt
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Enable Vertical Reel Rolling", fontSize = 13.sp, color = airColors.foreground)
                    Switch(checked = vrt.enabled, onCheckedChange = { vrt = vrt.copy(enabled = it); onUpdateVrt(vrt) })
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Opacity Fade Transition", fontSize = 13.sp, color = airColors.foreground)
                    Switch(checked = vrt.opacityFade, onCheckedChange = { vrt = vrt.copy(opacityFade = it); onUpdateVrt(vrt) })
                }
                Text("Roll Speed: ${vrt.clampedDurationMs} ms", fontSize = 12.sp, color = airColors.mutedForeground)
                Slider(
                    value = vrt.clampedDurationMs.toFloat(),
                    onValueChange = { vrt = vrt.copy(durationMs = it.toInt()) },
                    onValueChangeFinished = { onUpdateVrt(vrt) },
                    valueRange = 450f..650f
                )
                Text("Cycle Pace: ${vrt.clampedIntervalMs} ms", fontSize = 12.sp, color = airColors.mutedForeground)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(2200 to "Fast", 3600 to "Balanced", 5500 to "Relaxed").forEach { (ms, label) ->
                        AirHubFilterPill(
                            label = label,
                            selected = kotlin.math.abs(vrt.clampedIntervalMs - ms) < 500,
                            onClick = {
                                vrt = vrt.copy(intervalMs = ms)
                                onUpdateVrt(vrt)
                            }
                        )
                    }
                }

                HorizontalDivider(color = airColors.border)

                // 4. Delivery, Notifications & Battery
                Text("Background Alerts & Battery", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("Live Background Relay", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = airColors.foreground)
                        Text("Instant wake-on-call & unread catch-up", fontSize = 11.sp, color = airColors.mutedForeground)
                    }
                    Switch(checked = prefs.liveRelayEnabled, onCheckedChange = onToggleLiveRelay)
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            val intent = Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        }.onFailure {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    },
                    shape = CircleShape,
                    border = BorderStroke(1.dp, airColors.border),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("request_unrestricted_battery_btn")
                ) {
                    Icon(LucideIcons.BatteryCharging, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isBatteryIgnoring) "Unrestricted Battery Granted" else "Set Battery to Unrestricted",
                        color = airColors.foreground
                    )
                }
                TextButton(onClick = onOpenPermissions, modifier = Modifier.fillMaxWidth()) {
                    Text("Review Notifications & Lockscreen Call Permissions", color = airColors.primary)
                }

                // 5. Account UID Pill, E2EE Keyring & Phone Verification (Page 20)
                HorizontalDivider(color = airColors.border)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = airColors.secondary.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, airColors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            clipboard.setText(AnnotatedString(profile.uid))
                            onShowToast("Account ID copied")
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Account UID", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = airColors.mutedForeground)
                            Text(profile.uid, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, color = airColors.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(LucideIcons.Copy, contentDescription = "Copy UID", tint = airColors.primary, modifier = Modifier.size(16.dp))
                    }
                }

                if (!isGuestMode) {
                    Text("E2EE Keyring Backup & Recovery", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                    Text("Active Fingerprint: ${E2eeCryptoManager.keyFingerprint(profile.publicKeyJwk)}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = airColors.mutedForeground)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            shape = CircleShape,
                            border = BorderStroke(1.dp, airColors.border),
                            onClick = {
                                if (!recoveryBackupJson.isNullOrBlank()) {
                                    clipboard.setText(AnnotatedString(recoveryBackupJson))
                                    onShowToast("Recovery key JSON copied to clipboard")
                                }
                            },
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Icon(LucideIcons.Copy, contentDescription = null, tint = airColors.foreground, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export Key", color = airColors.foreground, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            shape = CircleShape,
                            border = BorderStroke(1.dp, airColors.border),
                            onClick = onRotateKeys,
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Icon(LucideIcons.RefreshCw, contentDescription = null, tint = airColors.foreground, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Rotate Key", color = airColors.foreground, fontSize = 12.sp)
                        }
                    }
                    OutlinedTextField(
                        value = recoveryImportInput,
                        onValueChange = { recoveryImportInput = it },
                        label = { Text("Paste Recovery Key JSON") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = recoveryImportInput.isNotBlank(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                        onClick = { onImportRecoveryKey(recoveryImportInput); recoveryImportInput = "" },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(LucideIcons.KeyRound, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import Recovery Key")
                    }

                    HorizontalDivider(color = airColors.border)
                    Text("Phone Verification Request", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = airColors.foreground)
                    Text(
                        if (profile.phoneVerified) "Phone status: Verified"
                        else if (profile.phoneVerificationRequested) "Phone status: Pending Admin Approval"
                        else "Request manual admin verification for your phone number.",
                        fontSize = 12.sp,
                        color = airColors.mutedForeground
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { phoneInput = it },
                            label = { Text("+1 555 0199") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            enabled = phoneInput.isNotBlank(),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
                            onClick = { onRequestPhoneVerification(phoneInput); phoneInput = "" }
                        ) {
                            Text("Submit")
                        }
                    }
                }
            }
        }
    }
}
