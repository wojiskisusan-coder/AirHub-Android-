package com.example.notifications

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ui.theme.AirHubBgDark
import com.example.ui.theme.AirHubCyan
import com.example.ui.theme.AirHubDestructiveDark
import com.example.ui.theme.AirHubLiteTheme
import com.example.ui.theme.AirHubLogoEmerald
import com.example.ui.theme.TelegramCallStageBackdrop

class IncomingCallActivity : ComponentActivity() {

    private var activeCallId: String = ""
    private var activeNotifId: Int = -1
    private var isTestCall: Boolean = false
    private var ringPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    private val dismissReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val targetId = intent.getStringExtra(NotificationChannels.EXTRA_CALL_ID).orEmpty()
            if (targetId.isBlank() || targetId == activeCallId) {
                stopRingingAndVibration()
                finishAndRemoveTask()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenWakeUp()

        activeCallId = intent.getStringExtra(NotificationChannels.EXTRA_CALL_ID).orEmpty()
        activeNotifId = intent.getIntExtra(NotificationChannels.EXTRA_NOTIFICATION_ID, -1)
        isTestCall = intent.getBooleanExtra(NotificationChannels.EXTRA_IS_TEST_CALL, false)
        val callerName = intent.getStringExtra(NotificationChannels.EXTRA_CALLER_NAME).orEmpty().ifBlank { "AirHub Contact" }
        val callType = intent.getStringExtra(NotificationChannels.EXTRA_CALL_TYPE).orEmpty()

        ContextCompat.registerReceiver(
            this,
            dismissReceiver,
            IntentFilter(NotificationChannels.ACTION_DISMISS_CALL_UI),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        startRingingAndVibration()

        setContent {
            AirHubLiteTheme(darkTheme = true) {
                AirHubCallStageScreen(
                    callerName = callerName,
                    isVideo = callType.equals("video", ignoreCase = true),
                    isTestCall = isTestCall,
                    onAccept = { acceptCall() },
                    onDecline = { declineCall() }
                )
            }
        }
    }

    override fun onDestroy() {
        stopRingingAndVibration()
        try {
            unregisterReceiver(dismissReceiver)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    private fun configureLockScreenWakeUp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun startRingingAndVibration() {
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(applicationContext, NotificationChannels.ringtoneSoundUri(applicationContext))
                isLooping = true
                setOnPreparedListener { it.start() }
                setOnErrorListener { mp, _, _ ->
                    mp.release()
                    true
                }
                prepareAsync()
            }
            ringPlayer = player
        } catch (e: Exception) {
            Log.w(TAG, "Unable to play AirHub ringtone MP3", e)
        }

        try {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator = vib
            val pattern = longArrayOf(0, 650, 400, 650, 700)
            if (vib != null && vib.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
                } else {
                    @Suppress("DEPRECATION")
                    vib.vibrate(pattern, 0)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start call vibration", e)
        }
    }

    private fun stopRingingAndVibration() {
        try {
            ringPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (_: Exception) {
        } finally {
            ringPlayer = null
        }

        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        }
    }

    private fun acceptCall() {
        stopRingingAndVibration()
        if (activeNotifId != -1) {
            NotificationManagerCompat.from(this).cancel(activeNotifId)
        }
        if (isTestCall) {
            finishAndRemoveTask()
            return
        }
        val launchMain = {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(NotificationChannels.EXTRA_CALL_ID, activeCallId)
                    putExtra(NotificationChannels.EXTRA_NOTIFICATION_ID, activeNotifId)
                    putExtra(NotificationChannels.EXTRA_SECTION, "accept_call")
                }
            )
            finish()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val km = getSystemService(KeyguardManager::class.java)
            if (km != null && km.isKeyguardLocked) {
                km.requestDismissKeyguard(
                    this,
                    object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() = launchMain()
                        override fun onDismissCancelled() = launchMain()
                        override fun onDismissError() = launchMain()
                    }
                )
                return
            }
        }
        launchMain()
    }

    private fun declineCall() {
        stopRingingAndVibration()
        if (activeNotifId != -1) {
            NotificationManagerCompat.from(this).cancel(activeNotifId)
        }
        if (!isTestCall && activeCallId.isNotBlank()) {
            sendBroadcast(
                Intent(this, CallActionReceiver::class.java).apply {
                    action = NotificationChannels.ACTION_DECLINE_CALL
                    putExtra(NotificationChannels.EXTRA_CALL_ID, activeCallId)
                    putExtra(NotificationChannels.EXTRA_NOTIFICATION_ID, activeNotifId)
                }
            )
        }
        finishAndRemoveTask()
    }

    private companion object {
        const val TAG = "IncomingCallAct"
    }
}

/**
 * Matches AirHub web CallOverlay.tsx proprietary `.airhub-call-stage` incoming call screen.
 */
@Composable
private fun AirHubCallStageScreen(
    callerName: String,
    isVideo: Boolean,
    isTestCall: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "call_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val initialChar = callerName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"

    TelegramCallStageBackdrop {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top frosted pill matching CallOverlay.tsx line 802
            Surface(
                color = Color.White.copy(alpha = 0.08f),
                shape = CircleShape,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_airhub_logo),
                        contentDescription = "AirHub mark",
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = buildString {
                            append(if (isVideo) "Incoming Encrypted Video Call" else "Incoming Encrypted Voice Call")
                            if (isTestCall) append(" · Test")
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }
            }

            // Center squircle avatar + verified badge + P2P verification subtitle
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 360.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(168.dp)
                            .scale(pulseScale)
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(42.dp)
                            )
                    )
                    Surface(
                        modifier = Modifier
                            .size(148.dp)
                            .border(2.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(36.dp)),
                        shape = RoundedCornerShape(36.dp),
                        color = AirHubLogoEmerald,
                        shadowElevation = 20.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = initialChar,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 52.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = callerName,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = "Verified contact",
                        tint = AirHubCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Zero-trust P2P verification",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            }

            // Bottom 2-column pill buttons matching CallOverlay.tsx line 850
            Row(
                modifier = Modifier
                    .widthIn(max = 340.dp)
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onDecline,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AirHubDestructiveDark.copy(alpha = 0.92f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("decline_call_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = "Decline call",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "Decline",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = onAccept,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AirHubLogoEmerald,
                        contentColor = AirHubBgDark
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("answer_call_button")
                ) {
                    Icon(
                        imageVector = if (isVideo) Icons.Default.Videocam else Icons.Default.Call,
                        contentDescription = "Accept call",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "Accept",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}
