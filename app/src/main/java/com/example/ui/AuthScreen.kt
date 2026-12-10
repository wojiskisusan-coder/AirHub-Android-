package com.example.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AccountType
import com.example.data.BadgeTier
import com.example.data.BlueprintLimits
import com.example.data.FirebaseProvider
import com.example.ui.components.AirHubLogoMark
import com.example.ui.components.AvatarMediaEditorDialog
import com.example.ui.components.AvatarMediaView
import com.example.ui.components.GoogleGIcon
import com.example.ui.components.LucideIcons
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.GoogleButtonBg
import com.example.ui.theme.GoogleButtonBorder
import com.example.ui.theme.GoogleButtonText
import com.example.ui.theme.LocalAirHubColors
import com.example.ui.theme.TelegramDoodleBackdrop
import com.example.ui.theme.parseHexColorOrDefault
import com.google.firebase.auth.FirebaseUser

private val ACCENT_OPTIONS = listOf(
    "Emerald" to "#10B981",
    "Cobalt" to "#2563EB",
    "Indigo" to "#4F46E5",
    "Slate" to "#0F172A",
    "Amber" to "#D97706"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    firebaseUser: FirebaseUser?,
    signingIn: Boolean,
    authError: String?,
    onGoogleSignIn: () -> Unit,
    onGuestSignIn: (String) -> Unit,
    onSignOut: () -> Unit,
    onProfileSubmitted: (
        displayName: String,
        handle: String,
        accountType: AccountType,
        role: String,
        company: String,
        industry: String,
        skills: List<String>,
        website: String,
        openToCollab: Boolean,
        location: String,
        bio: String,
        avatarUrl: String?,
        accentColor: String
    ) -> Unit
) {
    val airColors = LocalAirHubColors.current

    TelegramDoodleBackdrop(
        canvasColor = airColors.background
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(airColors.primary.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(size.width * 0.28f, size.height * 0.14f),
                            radius = size.maxDimension * 0.45f
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(airColors.primary.copy(alpha = 0.26f), Color.Transparent),
                            center = Offset(size.width * 0.72f, size.height * 0.86f),
                            radius = size.maxDimension * 0.45f
                        )
                    )
                }
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = airColors.card.copy(alpha = 0.94f),
                shadowElevation = 18.dp,
                border = BorderStroke(1.dp, airColors.border),
                modifier = Modifier
                    .widthIn(max = if (firebaseUser == null) 448.dp else 560.dp)
                    .fillMaxWidth()
            ) {
                if (firebaseUser == null) {
                    SignInWelcomeContent(
                        signingIn = signingIn,
                        authError = authError,
                        onGoogleSignIn = onGoogleSignIn,
                        onGuestSignIn = onGuestSignIn
                    )
                } else {
                    OnboardingProfileContent(
                        firebaseUser = firebaseUser,
                        signingIn = signingIn,
                        authError = authError,
                        onSignOut = onSignOut,
                        onProfileSubmitted = onProfileSubmitted
                    )
                }
            }
        }
    }
}

@Composable
private fun SignInWelcomeContent(
    signingIn: Boolean,
    authError: String?,
    onGoogleSignIn: () -> Unit,
    onGuestSignIn: (String) -> Unit
) {
    val airColors = LocalAirHubColors.current
    var guestName by remember { mutableStateOf("") }
    var sandboxTab by remember { mutableStateOf("guest") } // guest | email

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(24.dp)
    ) {
        // Brand Header matching AuthScreen.tsx (48dp emblem + AirHub display mark + tagline)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AirHubLogoMark(size = 48.dp)
            Column {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = airColors.foreground)) { append("Air") }
                        withStyle(SpanStyle(color = airColors.primary)) { append("Hub") }
                    },
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "Encrypted personal & hybrid communication",
                    style = MaterialTheme.typography.bodySmall,
                    color = airColors.mutedForeground
                )
            }
        }

        // Info callout card (`rounded-2xl bg-secondary/55 border border-border/80`)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = airColors.secondary.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, airColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = LucideIcons.Sparkles,
                        contentDescription = null,
                        tint = airColors.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Zero-trust E2EE + Up to 100 MB Encrypted Files",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = airColors.foreground
                    )
                }
                Text(
                    text = "Continue with Google or sign up as a live Guest to message and place HD calls with real AirHub users.",
                    style = MaterialTheme.typography.bodySmall,
                    color = airColors.mutedForeground,
                    lineHeight = 18.sp
                )
            }
        }

        if (!authError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, airColors.destructive.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = authError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Exact `.google-signin-button` from src/index.css (#131314 fill, #3F4347 border, #E3E3E3 label)
        Button(
            onClick = onGoogleSignIn,
            enabled = !signingIn,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = GoogleButtonBg,
                contentColor = GoogleButtonText
            ),
            border = BorderStroke(1.dp, GoogleButtonBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("google_sign_in_button")
        ) {
            if (signingIn) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = GoogleButtonText, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Signing in…", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            } else {
                GoogleGIcon(size = 18.dp)
                Spacer(Modifier.width(10.dp))
                Text("Continue with Google", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }

        // Live Guest Sign-Up & Email Account Box matching PDF Page 1
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = airColors.secondary.copy(alpha = 0.48f),
            border = BorderStroke(1.dp, airColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                // Segmented pill: Guest Sign-Up | Email Account
                Surface(
                    shape = CircleShape,
                    color = airColors.background.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, airColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            Triple("guest", "Guest Sign-Up", LucideIcons.User),
                            Triple("email", "Email Account", LucideIcons.Mail)
                        ).forEach { (id, label, icon) ->
                            val selected = sandboxTab == id
                            Surface(
                                shape = CircleShape,
                                color = if (selected) airColors.card else Color.Transparent,
                                shadowElevation = if (selected) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .clickable { sandboxTab = id }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) airColors.primary else airColors.mutedForeground,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) airColors.foreground else airColors.mutedForeground
                                    )
                                }
                            }
                        }
                    }
                }

                if (sandboxTab == "guest") {
                    OutlinedTextField(
                        value = guestName,
                        onValueChange = { guestName = it.take(BlueprintLimits.DISPLAY_NAME_MAX) },
                        placeholder = { Text("Display name (e.g. Alex)", fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = airColors.background.copy(alpha = 0.9f),
                            unfocusedContainerColor = airColors.background.copy(alpha = 0.85f),
                            focusedBorderColor = airColors.primary,
                            unfocusedBorderColor = airColors.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guest_name_input")
                    )

                    Button(
                        onClick = { onGuestSignIn(guestName) },
                        enabled = !signingIn,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = airColors.primary.copy(alpha = 0.14f),
                            contentColor = airColors.foreground
                        ),
                        border = BorderStroke(1.dp, airColors.primary.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("continue_as_guest_button")
                    ) {
                        Icon(
                            imageVector = LucideIcons.UserPlus,
                            contentDescription = null,
                            tint = airColors.primary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Up as Guest · Live Chat", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                } else {
                    Text(
                        text = "Sign in with Google Credential Manager to sync your persistent encrypted identity, ECDH keyring, and contacts across Web and Android.",
                        fontSize = 12.sp,
                        color = airColors.mutedForeground,
                        lineHeight = 17.sp
                    )
                    Button(
                        onClick = onGoogleSignIn,
                        enabled = !signingIn,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = airColors.primary,
                            contentColor = airColors.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Mail,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Use Google Email Account", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }

                // Footer shield note matching PDF Page 1
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Icon(
                        imageVector = LucideIcons.ShieldCheck,
                        contentDescription = null,
                        tint = airColors.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Live 2-hour encrypted Guest accounts can chat with real AirHub users",
                        fontSize = 11.sp,
                        color = airColors.mutedForeground
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingProfileContent(
    firebaseUser: FirebaseUser,
    signingIn: Boolean,
    authError: String?,
    onSignOut: () -> Unit,
    onProfileSubmitted: (
        displayName: String,
        handle: String,
        accountType: AccountType,
        role: String,
        company: String,
        industry: String,
        skills: List<String>,
        website: String,
        openToCollab: Boolean,
        location: String,
        bio: String,
        avatarUrl: String?,
        accentColor: String
    ) -> Unit
) {
    val airColors = LocalAirHubColors.current
    val initName = firebaseUser.displayName.orEmpty().ifBlank { "AirHub User" }
    var accountType by remember { mutableStateOf(AccountType.HYBRID) }
    var displayName by remember { mutableStateOf(initName) }
    var handle by remember { mutableStateOf(FirebaseProvider.normalizeHandle("", initName)) }
    var role by remember { mutableStateOf("") }
    var company by remember { mutableStateOf("") }
    var industry by remember { mutableStateOf("") }
    var skillInput by remember { mutableStateOf("") }
    val skills = remember { mutableStateListOf<String>() }
    var website by remember { mutableStateOf("") }
    var openToCollab by remember { mutableStateOf(true) }
    var location by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var accentColor by remember { mutableStateOf("#10B981") }
    var avatarUrl by remember { mutableStateOf(firebaseUser.photoUrl?.toString()) }
    var avatarEditorOpen by remember { mutableStateOf(false) }

    val isSuperAdmin = FirebaseProvider.isSuperAdminEmail(firebaseUser.email)

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = airColors.background,
        unfocusedContainerColor = airColors.background,
        focusedBorderColor = airColors.primary,
        unfocusedBorderColor = airColors.border
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(22.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AirHubLogoMark(size = 40.dp)
                Column {
                    Text(
                        text = "Complete Your Profile",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = airColors.foreground
                    )
                    Text(
                        text = firebaseUser.email.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = airColors.mutedForeground
                    )
                }
            }
            IconButton(onClick = onSignOut) {
                Icon(LucideIcons.LogOut, contentDescription = "Sign out", tint = airColors.mutedForeground, modifier = Modifier.size(19.dp))
            }
        }

        if (isSuperAdmin) {
            Surface(
                color = Color(0xFFFEF3C7),
                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    VerifiedBadge(BadgeTier.GOLD, size = 20.dp, interactive = false)
                    Text(
                        text = "Super Admin account detected — Gold Verified seal will activate automatically.",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF78350F)
                    )
                }
            }
        }

        Text("Account Mode", style = MaterialTheme.typography.labelLarge, color = airColors.foreground)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(
                Triple(AccountType.PERSONAL, "Personal", LucideIcons.User),
                Triple(AccountType.HYBRID, "Hybrid Pro", LucideIcons.Briefcase),
                Triple(AccountType.ENTERPRISE, "Enterprise", LucideIcons.Building2)
            ).forEach { (type, label, icon) ->
                val selected = accountType == type
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) airColors.accent else airColors.secondary.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, if (selected) airColors.primary else airColors.border),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { accountType = type }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) airColors.accentForeground else airColors.mutedForeground,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = label,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) airColors.accentForeground else airColors.foreground
                        )
                    }
                }
            }
        }

        // Avatar & Accent Swatches Row matching AuthScreen.tsx
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AvatarMediaView(
                name = displayName,
                avatarUrl = avatarUrl,
                accentColor = accentColor,
                size = 64.dp,
                modifier = Modifier.clickable { avatarEditorOpen = true }
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { avatarEditorOpen = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, airColors.border)
                ) {
                    Icon(LucideIcons.Upload, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Photo / 5s Video", fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ACCENT_OPTIONS.forEach { (_, hex) ->
                        val selected = accentColor.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(parseHexColorOrDefault(hex))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) airColors.foreground else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { accentColor = hex }
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it },
            label = { Text("Display name *") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = handle,
            onValueChange = { handle = it },
            label = { Text("Handle *") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = role,
                onValueChange = { role = it },
                label = { Text(if (accountType == AccountType.PERSONAL) "Title" else "Role") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("Location") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
        }

        if (accountType != AccountType.PERSONAL) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = airColors.secondary.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, airColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(LucideIcons.Briefcase, contentDescription = null, tint = airColors.primary, modifier = Modifier.size(15.dp))
                        Text("Hybrid Professional Workspace Identity", style = MaterialTheme.typography.labelLarge, color = airColors.primary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company") }, singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = industry, onValueChange = { industry = it }, label = { Text("Industry") }, singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = website, onValueChange = { website = it }, label = { Text("Portfolio or company URL") }, singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = skillInput, onValueChange = { skillInput = it }, label = { Text("Skill tag") }, singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors, modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                val s = skillInput.trim().take(BlueprintLimits.SKILL_MAX)
                                if (s.isNotBlank() && skills.size < BlueprintLimits.SKILLS_MAX_COUNT && skills.none { it.equals(s, true) }) {
                                    skills.add(s)
                                    skillInput = ""
                                }
                            }
                        ) {
                            Icon(LucideIcons.Plus, contentDescription = "Add skill", tint = airColors.primary, modifier = Modifier.size(19.dp))
                        }
                    }
                    if (skills.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            skills.forEach { s ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = airColors.primary.copy(alpha = 0.14f),
                                    modifier = Modifier.clickable { skills.remove(s) }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(s, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = airColors.primary)
                                        Icon(LucideIcons.Close, contentDescription = "Remove", tint = airColors.primary, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Open to professional collaboration", style = MaterialTheme.typography.bodySmall, color = airColors.foreground)
                        Switch(
                            checked = openToCollab,
                            onCheckedChange = { openToCollab = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = airColors.primary)
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = bio,
            onValueChange = { bio = it.take(BlueprintLimits.BIO_MAX) },
            label = { Text("Bio") },
            maxLines = 2,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        if (!authError.isNullOrBlank()) {
            Text(authError, color = airColors.destructive, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            enabled = !signingIn && displayName.isNotBlank(),
            onClick = {
                onProfileSubmitted(
                    displayName, handle, accountType, role, company, industry,
                    skills.toList(), website, openToCollab, location, bio, avatarUrl, accentColor
                )
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = airColors.primary, contentColor = airColors.onPrimary),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("complete_onboarding_button")
        ) {
            if (signingIn) {
                CircularProgressIndicator(Modifier.size(18.dp), color = airColors.onPrimary, strokeWidth = 2.dp)
            } else {
                Text("Complete Profile Setup", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
    }

    if (avatarEditorOpen) {
        AvatarMediaEditorDialog(
            uid = firebaseUser.uid,
            onDismiss = { avatarEditorOpen = false },
            onAvatarUploaded = { url -> avatarUrl = url }
        )
    }
}
