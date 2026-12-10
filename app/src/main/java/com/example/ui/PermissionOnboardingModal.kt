package com.example.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.notifications.CallNotificationManager
import com.example.ui.components.AirHubCard
import com.example.ui.components.AirHubLogoMark
import com.example.ui.theme.AirHubAmber
import com.example.ui.theme.AirHubLogoEmerald
import com.example.ui.theme.LocalAirHubColors

/**
 * First-time onboarding permission modal styled 1-to-1 after AirHub's BackgroundPermissionModal.tsx.
 */
@Composable
fun PermissionOnboardingModal(
    isFirstTimeAutoPrompt: Boolean,
    onDismiss: () -> Unit,
    onCompleted: () -> Unit
) {
    val airColors = LocalAirHubColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasNotifPermission by remember {
        mutableStateOf(CallNotificationManager.hasNotificationPermission(context))
    }
    var canFullScreen by remember {
        mutableStateOf(CallNotificationManager.canUseFullScreenIntent(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = CallNotificationManager.hasNotificationPermission(context)
                canFullScreen = CallNotificationManager.canUseFullScreenIntent(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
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
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        AirHubLogoMark(size = 32.dp)
                        Text(
                            text = stringResource(id = R.string.permissions_popup_title),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = airColors.foreground
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("permission_modal_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close permission dialog",
                            tint = airColors.mutedForeground
                        )
                    }
                }

                Text(
                    text = stringResource(id = R.string.permissions_popup_body),
                    fontSize = 13.sp,
                    color = airColors.mutedForeground,
                    lineHeight = 19.sp
                )

                AirHubCard(
                    cornerRadius = 18.dp,
                    containerColor = airColors.secondary.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PermissionChecklistRow(
                            icon = Icons.Default.NotificationsActive,
                            title = "Message & Call Alerts",
                            statusText = if (hasNotifPermission) "Allowed" else "Action Needed",
                            isPositive = hasNotifPermission,
                            buttonLabel = if (hasNotifPermission) "Allowed" else "Allow",
                            testTag = "modal_grant_notifications_button",
                            onAction = {
                                if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                    context.startActivity(intent)
                                }
                            }
                        )

                        PermissionChecklistRow(
                            icon = Icons.Default.PhoneInTalk,
                            title = "Lockscreen Call Wake-Up",
                            statusText = if (canFullScreen) "Allowed" else "Off",
                            isPositive = canFullScreen,
                            buttonLabel = if (canFullScreen) "Verify" else "Enable",
                            testTag = "modal_fullscreen_call_button",
                            onAction = {
                                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                    Intent(
                                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                } else {
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                }
                                context.startActivity(intent)
                            }
                        )

                        PermissionChecklistRow(
                            icon = Icons.Default.BatteryChargingFull,
                            title = "Background Wake Delivery",
                            statusText = "App Settings",
                            isPositive = true,
                            buttonLabel = "Configure",
                            testTag = "modal_background_settings_button",
                            onAction = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            }
                        )
                    }
                }

                Button(
                    onClick = {
                        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onCompleted()
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = airColors.primary,
                        contentColor = airColors.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("modal_primary_permission_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            "Allow Notification & Call Alerts"
                        } else {
                            "Done · Continue to AirHub"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                if (isFirstTimeAutoPrompt) {
                    TextButton(
                        onClick = onCompleted,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .height(44.dp)
                            .testTag("modal_skip_later_button")
                    ) {
                        Text(
                            text = "Set up later in Settings",
                            style = MaterialTheme.typography.labelMedium,
                            color = airColors.mutedForeground
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionChecklistRow(
    icon: ImageVector,
    title: String,
    statusText: String,
    isPositive: Boolean,
    buttonLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    val airColors = LocalAirHubColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = airColors.primary,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = airColors.foreground
                )
                Surface(
                    color = if (isPositive) AirHubLogoEmerald.copy(alpha = 0.15f) else AirHubAmber.copy(alpha = 0.16f),
                    shape = CircleShape
                ) {
                    Text(
                        text = statusText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isPositive) AirHubLogoEmerald else AirHubAmber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Box(contentAlignment = Alignment.CenterEnd) {
            TextButton(
                onClick = onAction,
                modifier = Modifier
                    .height(44.dp)
                    .testTag(testTag)
            ) {
                Text(
                    text = buttonLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isPositive) airColors.primary else Color(0xFFF59E0B)
                )
            }
        }
    }
}
