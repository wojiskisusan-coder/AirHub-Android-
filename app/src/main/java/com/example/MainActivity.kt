package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BadgeTier
import com.example.notifications.NotificationChannels
import com.example.realtime.AirHubCompanionService
import com.example.ui.AuthScreen
import com.example.ui.PermissionOnboardingModal
import com.example.ui.screens.MainShellScreen
import com.example.ui.theme.AirHubLiteTheme
import com.example.ui.viewmodel.AirHubViewModel
import com.example.ui.viewmodel.MainNavTab
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: AirHubViewModel by viewModels()
    private var pendingRouteTarget by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingRouteTarget = runCatching { extractTargetFromIntent(intent) }.getOrNull()

        setContent {
            AirHubNativeApp(
                viewModel = viewModel,
                pendingRouteTarget = pendingRouteTarget,
                onConsumeRouteTarget = { pendingRouteTarget = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        runCatching { extractTargetFromIntent(intent) }.getOrNull()?.let { target ->
            pendingRouteTarget = target
        }
    }

    private fun extractTargetFromIntent(intent: Intent?): String? {
        if (intent == null) return null

        val notifId = intent.getIntExtra(NotificationChannels.EXTRA_NOTIFICATION_ID, -1)
        if (notifId != -1) {
            NotificationManagerCompat.from(this).cancel(notifId)
        }

        val callId = intent.getStringExtra(NotificationChannels.EXTRA_CALL_ID)
        if (!callId.isNullOrBlank()) {
            return "https://air-hub-chats.vercel.app/?callId=${Uri.encode(callId)}"
        }

        val groupId = intent.getStringExtra(NotificationChannels.EXTRA_GROUP_ID)
        if (!groupId.isNullOrBlank()) {
            return "https://air-hub-chats.vercel.app/?chatId=${Uri.encode(groupId)}"
        }

        val chatId = intent.getStringExtra(NotificationChannels.EXTRA_CHAT_ID)
        if (!chatId.isNullOrBlank()) {
            return "https://air-hub-chats.vercel.app/?chatId=${Uri.encode(chatId)}"
        }

        val section = intent.getStringExtra(NotificationChannels.EXTRA_SECTION)
        if (section == "calls") {
            return "airhub://calls"
        }

        val dataUri = intent.data
        if (dataUri != null && (dataUri.host == "air-hub-chats.vercel.app" || dataUri.scheme == "airhub")) {
            return dataUri.toString()
        }
        return null
    }
}

@Composable
private fun AirHubNativeApp(
    viewModel: AirHubViewModel,
    pendingRouteTarget: String?,
    onConsumeRouteTarget: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val firebaseUser by viewModel.firebaseUser.collectAsStateWithLifecycle()
    val effectiveMe by viewModel.effectiveMe.collectAsStateWithLifecycle()
    val profileLoaded by viewModel.profileLoaded.collectAsStateWithLifecycle()
    val isGuest by viewModel.isGuestMode.collectAsStateWithLifecycle()
    val signingIn by viewModel.signingIn.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val toastEvent by viewModel.toastEvent.collectAsStateWithLifecycle()

    var manualPermissionsModalOpen by remember { mutableStateOf(false) }

    val loadedPrefs by viewModel.userPrefs.preferencesFlow.collectAsStateWithLifecycle(initialValue = null)
    val shouldAutoShowOnboarding = (effectiveMe != null) &&
        (loadedPrefs?.let { !it.hasCompletedPermissionOnboarding } == true)

    val darkTheme = when (prefs.colorMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    LaunchedEffect(toastEvent) {
        if (!toastEvent.isNullOrBlank()) {
            delay(2800)
            viewModel.clearToast()
        }
    }

    AirHubLiteTheme(
        darkTheme = darkTheme,
        themeId = prefs.appThemeId,
        fontId = prefs.fontId,
        verifiedBadge = effectiveMe?.verifiedBadge ?: BadgeTier.NONE
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val me = effectiveMe
            when {
                firebaseUser != null && !profileLoaded && me == null -> {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        CircularProgressIndicator()
                    }
                }
                me == null -> {
                    AuthScreen(
                        firebaseUser = firebaseUser,
                        signingIn = signingIn,
                        authError = authError,
                        onGoogleSignIn = { viewModel.signInWithGoogle(context) },
                        onGuestSignIn = { nick -> viewModel.enterGuestMode(nick) },
                        onSignOut = { viewModel.signOut(context) },
                        onProfileSubmitted = { displayName, handle, accountType, role, company, industry, skills, website, openToCollab, location, bio, avatarUrl, accentColor ->
                            viewModel.completeOnboarding(
                                displayName = displayName,
                                handle = handle,
                                accountType = accountType,
                                role = role,
                                company = company,
                                industry = industry,
                                skills = skills,
                                website = website,
                                openToCollab = openToCollab,
                                location = location,
                                bio = bio,
                                avatarUrl = avatarUrl,
                                accentColor = accentColor
                            )
                        }
                    )
                }
                else -> {
                    LaunchedEffect(me.uid, pendingRouteTarget) {
                        val route = pendingRouteTarget ?: return@LaunchedEffect
                        if (route == "airhub://calls") {
                            viewModel.selectTab(MainNavTab.CALLS)
                        } else {
                            viewModel.handleDeepLinkOrQr(route)
                        }
                        onConsumeRouteTarget()
                    }

                    MainShellScreen(
                        vm = viewModel,
                        me = me,
                        email = if (isGuest) "" else firebaseUser?.email.orEmpty(),
                        onOpenPermissionsModal = { manualPermissionsModalOpen = true }
                    )
                }
            }

            // Floating Toast pill
            toastEvent?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.inverseSurface,
                    shape = CircleShape,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 84.dp)
                ) {
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }

            if (shouldAutoShowOnboarding || manualPermissionsModalOpen) {
                val isAuto = shouldAutoShowOnboarding && !manualPermissionsModalOpen
                PermissionOnboardingModal(
                    isFirstTimeAutoPrompt = isAuto,
                    onDismiss = {
                        manualPermissionsModalOpen = false
                        if (!prefs.hasCompletedPermissionOnboarding) {
                            scope.launch { viewModel.userPrefs.setPermissionOnboardingCompleted(true) }
                        }
                    },
                    onCompleted = {
                        manualPermissionsModalOpen = false
                        scope.launch { viewModel.userPrefs.setPermissionOnboardingCompleted(true) }
                        AirHubCompanionService.syncServiceState(context, prefs.liveRelayEnabled)
                    }
                )
            }
        }
    }
}
