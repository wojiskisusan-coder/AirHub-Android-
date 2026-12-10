package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Exact 1-to-1 thin-stroke Lucide icon vectors and micro-animated composables
 * ported from `src/components/ui/AnimatedIcons.tsx` & Lucide React (`strokeWidth = 2`, `round` caps/joins).
 */
object LucideIcons {
    private fun vec(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(pathData: String, strokeWidth: Float = 2f) {
        addPath(
            pathData = addPathNodes(pathData),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
    }

    val ArrowLeft: ImageVector by lazy {
        vec("LucideArrowLeft") {
            strokePath("M 19 12 H 5")
            strokePath("M 12 19 L 5 12 L 12 5")
        }
    }

    val ChevronDown: ImageVector by lazy {
        vec("LucideChevronDown") { strokePath("M 6 9 L 12 15 L 18 9") }
    }

    val ChevronRight: ImageVector by lazy {
        vec("LucideChevronRight") { strokePath("M 9 18 L 15 12 L 9 6") }
    }

    val MoreVertical: ImageVector by lazy {
        vec("LucideMoreVertical") {
            strokePath("M 12 12 m -1 0 a 1 1 0 1 0 2 0 a 1 1 0 1 0 -2 0")
            strokePath("M 12 5 m -1 0 a 1 1 0 1 0 2 0 a 1 1 0 1 0 -2 0")
            strokePath("M 12 19 m -1 0 a 1 1 0 1 0 2 0 a 1 1 0 1 0 -2 0")
        }
    }

    val Search: ImageVector by lazy {
        vec("LucideSearch") {
            strokePath("M 11 11 m -7.5 0 a 7.5 7.5 0 1 0 15 0 a 7.5 7.5 0 1 0 -15 0")
            strokePath("M 20.5 20.5 L 16.7 16.7")
        }
    }

    val QrCode: ImageVector by lazy {
        vec("LucideQrCode") {
            strokePath("M 3 3 H 9.5 V 9.5 H 3 Z")
            strokePath("M 14.5 3 H 21 V 9.5 H 14.5 Z")
            strokePath("M 3 14.5 H 9.5 V 21 H 3 Z")
            strokePath("M 14.5 14.5 H 17.5 V 17.5 H 14.5 Z")
            strokePath("M 19.5 19.5 H 21")
        }
    }

    val ScanLine: ImageVector by lazy {
        vec("LucideScanLine") {
            strokePath("M 3 7 V 5 A 2 2 0 0 1 5 3 H 7")
            strokePath("M 17 3 H 19 A 2 2 0 0 1 21 5 V 7")
            strokePath("M 21 17 V 19 A 2 2 0 0 1 19 21 H 17")
            strokePath("M 7 21 H 5 A 2 2 0 0 1 3 19 V 17")
            strokePath("M 7 12 H 17")
        }
    }

    val Plus: ImageVector by lazy {
        vec("LucidePlus") {
            strokePath("M 12 5 V 19", 2.2f)
            strokePath("M 5 12 H 19", 2.2f)
        }
    }

    val Close: ImageVector by lazy {
        vec("LucideClose") {
            strokePath("M 18 6 L 6 18")
            strokePath("M 6 6 L 18 18")
        }
    }

    val Check: ImageVector by lazy {
        vec("LucideCheck") { strokePath("M 20 6 L 9 17 L 4 12", 2.2f) }
    }

    val CheckCheck: ImageVector by lazy {
        vec("LucideCheckCheck") {
            strokePath("M 18 6 L 7 17 L 2 12")
            strokePath("M 22 10 L 14.5 17.5 L 13 16")
        }
    }

    val Phone: ImageVector by lazy {
        vec("LucidePhone") {
            strokePath("M 22 16.92 V 19.92 A 2 2 0 0 1 19.82 21.92 A 19.79 19.79 0 0 1 11.19 18.85 A 19.5 19.5 0 0 1 5.19 12.85 A 19.79 19.79 0 0 1 2.12 4.18 A 2 2 0 0 1 4.11 2 H 7.11 A 2 2 0 0 1 9.11 3.72 A 12.84 12.84 0 0 0 9.81 6.53 A 2 2 0 0 1 9.36 8.64 L 8.09 9.91 A 16 16 0 0 0 14.09 15.91 L 15.36 14.64 A 2 2 0 0 1 17.47 14.19 A 12.84 12.84 0 0 0 20.28 14.89 A 2 2 0 0 1 22 16.92 Z")
        }
    }

    val PhoneOff: ImageVector by lazy {
        vec("LucidePhoneOff") {
            strokePath("M 10.68 13.31 A 16 16 0 0 0 14.09 15.91 L 15.36 14.64 A 2 2 0 0 1 17.47 14.19 A 12.84 12.84 0 0 0 20.28 14.89 A 2 2 0 0 1 22 16.89 V 19.89 A 2 2 0 0 1 19.82 21.89 A 19.79 19.79 0 0 1 11.19 18.82")
            strokePath("M 5.19 12.82 A 19.79 19.79 0 0 1 2.12 4.19 A 2 2 0 0 1 4.11 2 H 7.11 A 2 2 0 0 1 9.11 3.72 A 12.84 12.84 0 0 0 9.81 6.53 A 2 2 0 0 1 9.36 8.64 L 8.09 9.91")
            strokePath("M 22 2 L 2 22")
        }
    }

    val Video: ImageVector by lazy {
        vec("LucideVideo") {
            strokePath("M 16 13 L 21.22 16.48 A 0.5 0.5 0 0 0 22 16.06 V 7.87 A 0.5 0.5 0 0 0 21.25 7.44 L 16 10.5")
            strokePath("M 4 6 H 14 A 2 2 0 0 1 16 8 V 16 A 2 2 0 0 1 14 18 H 4 A 2 2 0 0 1 2 16 V 8 A 2 2 0 0 1 4 6 Z")
        }
    }

    val VideoOff: ImageVector by lazy {
        vec("LucideVideoOff") {
            strokePath("M 10.66 6 H 14 A 2 2 0 0 1 16 8 V 10.5 L 21.25 7.44 A 0.5 0.5 0 0 1 22 7.87 V 16.06")
            strokePath("M 16 16 A 2 2 0 0 1 14 18 H 4 A 2 2 0 0 1 2 16 V 8 A 2 2 0 0 1 4 6 H 6")
            strokePath("M 2 2 L 22 22")
        }
    }

    val Mic: ImageVector by lazy {
        vec("LucideMic") {
            strokePath("M 12 2 A 3 3 0 0 0 9 5 V 11 A 3 3 0 0 0 15 11 V 5 A 3 3 0 0 0 12 2 Z")
            strokePath("M 19 10 V 11 A 7 7 0 0 1 5 11 V 10")
            strokePath("M 12 19 V 22")
        }
    }

    val MicOff: ImageVector by lazy {
        vec("LucideMicOff") {
            strokePath("M 2 2 L 22 22")
            strokePath("M 18.89 13.23 A 7.12 7.12 0 0 0 19 12 V 10")
            strokePath("M 5 10 V 12 A 7 7 0 0 0 17 17")
            strokePath("M 15 9.34 V 5 A 3 3 0 0 0 9.32 3.67")
            strokePath("M 9 9 V 12 A 3 3 0 0 0 14.12 14.12")
            strokePath("M 12 19 V 22")
        }
    }

    val Camera: ImageVector by lazy {
        vec("LucideCamera") {
            strokePath("M 14.5 4 H 9.5 L 7 7 H 4 A 2 2 0 0 0 2 9 V 18 A 2 2 0 0 0 4 20 H 20 A 2 2 0 0 0 22 18 V 9 A 2 2 0 0 0 20 7 H 17 L 14.5 4 Z")
            strokePath("M 12 13 m -3 0 a 3 3 0 1 0 6 0 a 3 3 0 1 0 -6 0")
        }
    }

    val SwitchCamera: ImageVector by lazy {
        vec("LucideSwitchCamera") {
            strokePath("M 11 19 H 4 A 2 2 0 0 1 2 17 V 7 A 2 2 0 0 1 4 5 H 9")
            strokePath("M 13 5 H 20 A 2 2 0 0 1 22 7 V 17 A 2 2 0 0 1 20 19 H 15")
            strokePath("M 12 12 m -3 0 a 3 3 0 1 0 6 0 a 3 3 0 1 0 -6 0")
            strokePath("M 18 22 L 15 19 L 18 16")
            strokePath("M 6 2 L 9 5 L 6 8")
        }
    }

    val Paperclip: ImageVector by lazy {
        vec("LucidePaperclip") {
            strokePath("M 21.44 11.05 L 12.25 20.24 A 6 6 0 0 1 3.76 11.75 L 12.33 3.18 A 4 4 0 1 1 18 8.84 L 9.41 17.41 A 2 2 0 0 1 6.58 14.58 L 15.07 6.1")
        }
    }

    val Smile: ImageVector by lazy {
        vec("LucideSmile") {
            strokePath("M 12 12 m -9.5 0 a 9.5 9.5 0 1 0 19 0 a 9.5 9.5 0 1 0 -19 0")
            strokePath("M 8 14.2 C 9.1 15.8 10.5 16.4 12 16.4 C 13.5 16.4 14.9 15.8 16 14.2")
            strokePath("M 9 9.8 H 9.05")
            strokePath("M 15 9.8 H 15.05")
        }
    }

    val SmilePlus: ImageVector by lazy {
        vec("LucideSmilePlus") {
            strokePath("M 22 11 V 12 A 10 10 0 1 1 13 2")
            strokePath("M 8 14 C 9.1 15.5 10.5 16 12 16 C 13.5 16 14.9 15.5 16 14")
            strokePath("M 9 9 H 9.05")
            strokePath("M 15 9 H 15.05")
            strokePath("M 16 5 H 22")
            strokePath("M 19 2 V 8")
        }
    }

    val SendPlane: ImageVector by lazy {
        vec("LucideSendPlane") {
            strokePath("M 22 2 L 15 22 L 11 13 L 2 9 Z")
            strokePath("M 22 2 L 11 13")
        }
    }

    val Users: ImageVector by lazy {
        vec("LucideUsers") {
            strokePath("M 16 21 V 19 A 4 4 0 0 0 12 15 H 6 A 4 4 0 0 0 2 19 V 21")
            strokePath("M 9 7 m -4 0 a 4 4 0 1 0 8 0 a 4 4 0 1 0 -8 0")
            strokePath("M 22 21 V 19 A 4 4 0 0 0 19 15.13")
            strokePath("M 16 3.13 A 4 4 0 0 1 16 10.88")
        }
    }

    val UserPlus: ImageVector by lazy {
        vec("LucideUserPlus") {
            strokePath("M 16 21 V 19 A 4 4 0 0 0 12 15 H 6 A 4 4 0 0 0 2 19 V 21")
            strokePath("M 9 7 m -4 0 a 4 4 0 1 0 8 0 a 4 4 0 1 0 -8 0")
            strokePath("M 19 8 V 14")
            strokePath("M 22 11 H 16")
        }
    }

    val Megaphone: ImageVector by lazy {
        vec("LucideMegaphone") {
            strokePath("M 3 11 L 21 6 V 18 L 3 14 V 11 Z")
            strokePath("M 11.6 16.8 A 3 3 0 1 1 5.8 15.2")
        }
    }

    val Globe: ImageVector by lazy {
        vec("LucideGlobe") {
            strokePath("M 12 12 m -9.5 0 a 9.5 9.5 0 1 0 19 0 a 9.5 9.5 0 1 0 -19 0")
            strokePath("M 2.8 12 H 21.2")
            strokePath("M 12 2.5 C 14.8 5.2 16.2 8.4 16.2 12 C 16.2 15.6 14.8 18.8 12 21.5 C 9.2 18.8 7.8 15.6 7.8 12 C 7.8 8.4 9.2 5.2 12 2.5 Z")
        }
    }

    val ShieldCheck: ImageVector by lazy {
        vec("LucideShieldCheck") {
            strokePath("M 12 22 C 12 22 20 18 20 12 V 5 L 12 2 L 4 5 V 12 C 4 18 12 22 12 22 Z")
            strokePath("M 9.5 12 L 11.3 13.8 L 14.9 10")
        }
    }

    val Lock: ImageVector by lazy {
        vec("LucideLock") {
            strokePath("M 5 11 H 19 A 2 2 0 0 1 21 13 V 20 A 2 2 0 0 1 19 22 H 5 A 2 2 0 0 1 3 20 V 13 A 2 2 0 0 1 5 11 Z")
            strokePath("M 7 11 V 7 A 5 5 0 0 1 17 7 V 11")
        }
    }

    val Trash2: ImageVector by lazy {
        vec("LucideTrash2") {
            strokePath("M 3 6 H 21")
            strokePath("M 19 6 V 20 A 2 2 0 0 1 17 22 H 7 A 2 2 0 0 1 5 20 V 6")
            strokePath("M 8 6 V 4 A 2 2 0 0 1 10 2 H 14 A 2 2 0 0 1 16 4 V 6")
            strokePath("M 10 11 V 17")
            strokePath("M 14 11 V 17")
        }
    }

    val Pencil: ImageVector by lazy {
        vec("LucidePencil") {
            strokePath("M 17 3 A 2.83 2.83 0 1 1 21 7 L 7.5 20.5 L 2 22 L 3.5 16.5 Z")
            strokePath("M 15 5 L 19 9")
        }
    }

    val Pin: ImageVector by lazy {
        vec("LucidePin") {
            strokePath("M 12 17 V 22")
            strokePath("M 9 10.76 A 2 2 0 0 1 7.89 12.55 L 6.11 13.45 A 2 2 0 0 0 5 15.24 V 16 H 19 V 15.24 A 2 2 0 0 0 17.89 13.45 L 16.11 12.55 A 2 2 0 0 1 15 10.76 V 7 H 16 A 2 2 0 0 0 16 3 H 8 A 2 2 0 0 0 8 7 H 9 Z")
        }
    }

    val Forward: ImageVector by lazy {
        vec("LucideForward") {
            strokePath("M 15 17 L 20 12 L 15 7")
            strokePath("M 4 18 V 16 A 4 4 0 0 1 8 12 H 20")
        }
    }

    val Reply: ImageVector by lazy {
        vec("LucideReply") {
            strokePath("M 9 17 L 4 12 L 9 7")
            strokePath("M 20 18 V 16 A 4 4 0 0 0 16 12 H 4")
        }
    }

    val Copy: ImageVector by lazy {
        vec("LucideCopy") {
            strokePath("M 10 8 H 20 A 2 2 0 0 1 22 10 V 20 A 2 2 0 0 1 20 22 H 10 A 2 2 0 0 1 8 20 V 10 A 2 2 0 0 1 10 8 Z")
            strokePath("M 4 16 C 2.9 16 2 15.1 2 14 V 4 C 2 2.9 2.9 2 4 2 H 14 C 15.1 2 16 2.9 16 4")
        }
    }

    val Share2: ImageVector by lazy {
        vec("LucideShare2") {
            strokePath("M 18 5 m -3 0 a 3 3 0 1 0 6 0 a 3 3 0 1 0 -6 0")
            strokePath("M 6 12 m -3 0 a 3 3 0 1 0 6 0 a 3 3 0 1 0 -6 0")
            strokePath("M 18 19 m -3 0 a 3 3 0 1 0 6 0 a 3 3 0 1 0 -6 0")
            strokePath("M 8.59 13.51 L 15.42 17.49")
            strokePath("M 15.41 6.51 L 8.59 10.49")
        }
    }

    val Calendar: ImageVector by lazy {
        vec("LucideCalendar") {
            strokePath("M 5 4 H 19 A 2 2 0 0 1 21 6 V 20 A 2 2 0 0 1 19 22 H 5 A 2 2 0 0 1 3 20 V 6 A 2 2 0 0 1 5 4 Z")
            strokePath("M 16 2 V 6")
            strokePath("M 8 2 V 6")
            strokePath("M 3 10 H 21")
        }
    }

    val Grid3x3: ImageVector by lazy {
        vec("LucideGrid3x3") {
            strokePath("M 5 3 H 19 A 2 2 0 0 1 21 5 V 19 A 2 2 0 0 1 19 21 H 5 A 2 2 0 0 1 3 19 V 5 A 2 2 0 0 1 5 3 Z")
            strokePath("M 3 9 H 21")
            strokePath("M 3 15 H 21")
            strokePath("M 9 3 V 21")
            strokePath("M 15 3 V 21")
        }
    }

    val Heart: ImageVector by lazy {
        vec("LucideHeart") {
            strokePath("M 19 14 C 20.49 12.54 22 10.79 22 8.5 A 5.5 5.5 0 0 0 16.5 3 C 14.76 3 13.5 3.5 12 5 C 10.5 3.5 9.26 3 7.5 3 A 5.5 5.5 0 0 0 2 8.5 C 2 10.8 3.5 12.55 5 14 L 12 21 Z")
        }
    }

    val Sparkles: ImageVector by lazy {
        vec("LucideSparkles") {
            strokePath("M 12 3 L 13.9 7.6 L 18.5 9.5 L 13.9 11.4 L 12 16 L 10.1 11.4 L 5.5 9.5 L 10.1 7.6 Z")
            strokePath("M 19 16 V 19")
            strokePath("M 17.5 17.5 H 20.5")
        }
    }

    val Settings: ImageVector by lazy {
        vec("LucideSettings") {
            strokePath("M 12 12 m -3 0 a 3 3 0 1 0 6 0 a 3 3 0 1 0 -6 0")
            strokePath("M 12 2 V 4.5")
            strokePath("M 12 19.5 V 22")
            strokePath("M 4.93 4.93 L 6.7 6.7")
            strokePath("M 17.3 17.3 L 19.07 19.07")
            strokePath("M 2 12 H 4.5")
            strokePath("M 19.5 12 H 22")
            strokePath("M 4.93 19.07 L 6.7 17.3")
            strokePath("M 17.3 6.7 L 19.07 4.93")
            strokePath("M 12 12 m -7 0 a 7 7 0 1 0 14 0 a 7 7 0 1 0 -14 0", 1.8f)
        }
    }

    val MonitorUp: ImageVector by lazy {
        vec("LucideMonitorUp") {
            strokePath("M 9 10 L 12 7 L 15 10")
            strokePath("M 12 13 V 7")
            strokePath("M 4 3 H 20 A 2 2 0 0 1 22 5 V 15 A 2 2 0 0 1 20 17 H 4 A 2 2 0 0 1 2 15 V 5 A 2 2 0 0 1 4 3 Z")
            strokePath("M 12 17 V 21")
            strokePath("M 8 21 H 16")
        }
    }

    val Cast: ImageVector by lazy {
        vec("LucideCast") {
            strokePath("M 2 8 V 6 A 2 2 0 0 1 4 4 H 20 A 2 2 0 0 1 22 6 V 18 A 2 2 0 0 1 20 20 H 14")
            strokePath("M 2 12 A 9 9 0 0 1 10 20")
            strokePath("M 2 16 A 5 5 0 0 1 6 20")
            strokePath("M 2 20 H 2.05")
        }
    }

    val Volume2: ImageVector by lazy {
        vec("LucideVolume2") {
            strokePath("M 11 5 L 6 9 H 2 V 15 H 6 L 11 19 V 5 Z")
            strokePath("M 15.54 8.46 A 5 5 0 0 1 15.54 15.53")
            strokePath("M 19.07 4.93 A 10 10 0 0 1 19.07 19.07")
        }
    }

    val SlidersHorizontal: ImageVector by lazy {
        vec("LucideSlidersHorizontal") {
            strokePath("M 21 4 H 14")
            strokePath("M 10 4 H 3")
            strokePath("M 21 12 H 12")
            strokePath("M 8 12 H 3")
            strokePath("M 21 20 H 16")
            strokePath("M 12 20 H 3")
            strokePath("M 14 2 V 6")
            strokePath("M 8 10 V 14")
            strokePath("M 16 18 V 22")
        }
    }

    val CallMade: ImageVector by lazy {
        vec("LucideArrowUpRight") {
            strokePath("M 7 17 L 17 7")
            strokePath("M 7 7 H 17 V 17")
        }
    }

    val CallReceived: ImageVector by lazy {
        vec("LucideArrowDownLeft") {
            strokePath("M 17 7 L 7 17")
            strokePath("M 17 17 H 7 V 7")
        }
    }

    val Clock: ImageVector by lazy {
        vec("LucideClock") {
            strokePath("M 12 12 m -9 0 a 9 9 0 1 0 18 0 a 9 9 0 1 0 -18 0")
            strokePath("M 12 7 V 12 L 15 14")
        }
    }

    val User: ImageVector by lazy {
        vec("LucideUser") {
            strokePath("M 19 21 V 19 A 4 4 0 0 0 15 15 H 9 A 4 4 0 0 0 5 19 V 21")
            strokePath("M 12 7 m -4 0 a 4 4 0 1 0 8 0 a 4 4 0 1 0 -8 0")
        }
    }

    val Coffee: ImageVector by lazy {
        vec("LucideCoffee") {
            strokePath("M 10 2 V 4")
            strokePath("M 14 2 V 4")
            strokePath("M 6 2 V 4")
            strokePath("M 16 8 H 18 A 3 3 0 1 1 18 14 H 16")
            strokePath("M 4 8 H 16 V 16 A 4 4 0 0 1 12 20 H 8 A 4 4 0 0 1 4 16 V 8 Z")
        }
    }

    val MapPin: ImageVector by lazy {
        vec("LucideMapPin") {
            strokePath("M 20 10 C 20 16 12 22 12 22 C 12 22 4 16 4 10 A 8 8 0 0 1 20 10 Z")
            strokePath("M 12 10 m -3 0 a 3 3 0 1 0 6 0 a 3 3 0 1 0 -6 0")
        }
    }

    val Activity: ImageVector by lazy {
        vec("LucideActivity") {
            strokePath("M 22 12 H 18 L 15 21 L 9 3 L 6 12 H 2")
        }
    }

    val Lightbulb: ImageVector by lazy {
        vec("LucideLightbulb") {
            strokePath("M 15 14 C 15.2 13 15.7 12.3 16.5 11.5 C 17.5 10.6 18 9.3 18 8 A 6 6 0 0 0 6 8 C 6 9 6.2 10.2 7.5 11.5 C 8.2 12.2 8.8 13 9 14")
            strokePath("M 9 18 H 15")
            strokePath("M 10 22 H 14")
        }
    }

    val Hash: ImageVector by lazy {
        vec("LucideHash") {
            strokePath("M 4 9 H 20")
            strokePath("M 4 15 H 20")
            strokePath("M 10 3 L 8 21")
            strokePath("M 16 3 L 14 21")
        }
    }

    val Palette: ImageVector by lazy {
        vec("LucidePalette") {
            strokePath("M 12 2 A 10 10 0 1 0 12 22 A 2 2 0 0 0 14 20 V 19.5 A 2 2 0 0 1 16 17.5 H 18.5 A 3.5 3.5 0 0 0 22 14 C 22 7.46 17.52 2 12 2 Z")
        }
    }

    val KeyRound: ImageVector by lazy {
        vec("LucideKeyRound") {
            strokePath("M 16.5 7.5 m -1 0 a 1 1 0 1 0 2 0 a 1 1 0 1 0 -2 0")
            strokePath("M 11.5 12.5 L 2.5 21.5 H 6 V 18.5 H 9 V 15.5 L 11.5 13")
            strokePath("M 15 9 m -5.5 0 a 5.5 5.5 0 1 0 11 0 a 5.5 5.5 0 1 0 -11 0")
        }
    }

    val LogOut: ImageVector by lazy {
        vec("LucideLogOut") {
            strokePath("M 9 21 H 5 A 2 2 0 0 1 3 19 V 5 A 2 2 0 0 1 5 3 H 9")
            strokePath("M 16 17 L 21 12 L 16 7")
            strokePath("M 21 12 H 9")
        }
    }

    val Mail: ImageVector by lazy {
        vec("LucideMail") {
            strokePath("M 4 4 H 20 A 2 2 0 0 1 22 6 V 18 A 2 2 0 0 1 20 20 H 4 A 2 2 0 0 1 2 18 V 6 A 2 2 0 0 1 4 4 Z")
            strokePath("M 22 7 L 12 13 L 2 7")
        }
    }

    val Sun: ImageVector by lazy {
        vec("LucideSun") {
            strokePath("M 12 12 m -4 0 a 4 4 0 1 0 8 0 a 4 4 0 1 0 -8 0")
            strokePath("M 12 2 V 4")
            strokePath("M 12 20 V 22")
            strokePath("M 4.93 4.93 L 6.34 6.34")
            strokePath("M 17.66 17.66 L 19.07 19.07")
            strokePath("M 2 12 H 4")
            strokePath("M 20 12 H 22")
            strokePath("M 6.34 17.66 L 4.93 19.07")
            strokePath("M 19.07 4.93 L 17.66 6.34")
        }
    }

    val Moon: ImageVector by lazy {
        vec("LucideMoon") {
            strokePath("M 12 3 A 6 6 0 0 0 21 12 A 9 9 0 1 1 12 3 Z")
        }
    }

    val Image: ImageVector by lazy {
        vec("LucideImage") {
            strokePath("M 5 3 H 19 A 2 2 0 0 1 21 5 V 19 A 2 2 0 0 1 19 21 H 5 A 2 2 0 0 1 3 19 V 5 A 2 2 0 0 1 5 3 Z")
            strokePath("M 9 9 m -2 0 a 2 2 0 1 0 4 0 a 2 2 0 1 0 -4 0")
            strokePath("M 21 15 L 16 10 L 5 21")
        }
    }

    val BarChart2: ImageVector by lazy {
        vec("LucideBarChart2") {
            strokePath("M 18 20 V 10")
            strokePath("M 12 20 V 4")
            strokePath("M 6 20 V 14")
        }
    }

    val Info: ImageVector by lazy {
        vec("LucideInfo") {
            strokePath("M 12 12 m -9.5 0 a 9.5 9.5 0 1 0 19 0 a 9.5 9.5 0 1 0 -19 0")
            strokePath("M 12 16 V 12")
            strokePath("M 12 8 H 12.05")
        }
    }

    val Briefcase: ImageVector by lazy {
        vec("LucideBriefcase") {
            strokePath("M 16 20 V 4 A 2 2 0 0 0 14 2 H 10 A 2 2 0 0 0 8 4 V 20")
            strokePath("M 4 6 H 20 A 2 2 0 0 1 22 8 V 18 A 2 2 0 0 1 20 20 H 4 A 2 2 0 0 1 2 18 V 8 A 2 2 0 0 1 4 6 Z")
        }
    }

    val Building2: ImageVector by lazy {
        vec("LucideBuilding2") {
            strokePath("M 6 22 V 4 A 2 2 0 0 1 8 2 H 16 A 2 2 0 0 1 18 4 V 22 Z")
            strokePath("M 6 12 H 4 A 2 2 0 0 0 2 14 V 20 A 2 2 0 0 0 4 22 H 6")
            strokePath("M 18 9 H 20 A 2 2 0 0 1 22 11 V 20 A 2 2 0 0 1 20 22 H 18")
            strokePath("M 10 6 H 14")
            strokePath("M 10 10 H 14")
            strokePath("M 10 14 H 14")
            strokePath("M 10 18 H 14")
        }
    }

    val Upload: ImageVector by lazy {
        vec("LucideUpload") {
            strokePath("M 21 15 V 19 A 2 2 0 0 1 19 21 H 5 A 2 2 0 0 1 3 19 V 15")
            strokePath("M 17 8 L 12 3 L 7 8")
            strokePath("M 12 3 V 15")
        }
    }

    val Bell: ImageVector by lazy {
        vec("LucideBell") {
            strokePath("M 18 8 A 6 6 0 0 0 6 8 C 6 15 3 17 3 17 H 21 C 21 17 18 15 18 8 Z")
            strokePath("M 10.3 21 A 1.94 1.94 0 0 0 13.7 21")
        }
    }

    val Ban: ImageVector by lazy {
        vec("LucideBan") {
            strokePath("M 12 12 m -9.5 0 a 9.5 9.5 0 1 0 19 0 a 9.5 9.5 0 1 0 -19 0")
            strokePath("M 5.3 5.3 L 18.7 18.7")
        }
    }

    val RefreshCw: ImageVector by lazy {
        vec("LucideRefreshCw") {
            strokePath("M 21 12 A 9 9 0 0 0 6.7 5.7 L 3 9")
            strokePath("M 3 3 V 9 H 9")
            strokePath("M 3 12 A 9 9 0 0 0 17.3 18.3 L 21 15")
            strokePath("M 15 15 H 21 V 21")
        }
    }

    val Link2: ImageVector by lazy {
        vec("LucideLink2") {
            strokePath("M 9 17 H 7 A 5 5 0 0 1 7 7 H 9")
            strokePath("M 15 7 H 17 A 5 5 0 1 1 17 17 H 15")
            strokePath("M 8 12 H 16")
        }
    }

    val Star: ImageVector by lazy {
        vec("LucideStar") {
            strokePath("M 12 2 L 15.09 8.26 L 22 9.27 L 17 14.14 L 18.18 21.02 L 12 17.77 L 5.82 21.02 L 7 14.14 L 2 9.27 L 8.91 8.26 Z")
        }
    }

    val BatteryCharging: ImageVector by lazy {
        vec("LucideBatteryCharging") {
            strokePath("M 15 7 H 17 A 2 2 0 0 1 19 9 V 15 A 2 2 0 0 1 17 17 H 14.5")
            strokePath("M 6 7 H 4 A 2 2 0 0 0 2 9 V 15 A 2 2 0 0 0 4 17 H 7")
            strokePath("M 11 7 L 8 12 H 12 L 9 17")
            strokePath("M 22 11 V 13")
        }
    }

    val Shield: ImageVector by lazy {
        vec("LucideShield") {
            strokePath("M 12 22 C 12 22 20 18 20 12 V 5 L 12 2 L 4 5 V 12 C 4 18 12 22 12 22 Z")
        }
    }
}

/**
 * Exact Canvas port of `AnimatedMessageIcon` from `AnimatedIcons.tsx`.
 */
@Composable
fun AnimatedMessageLucideIcon(
    active: Boolean,
    tint: Color,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "msg_dots")
    val dotPulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
        label = "pulse"
    )
    val liftY by animateFloatAsState(
        targetValue = if (active) -0.9f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "lift"
    )

    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val bubblePath = Path().apply {
            moveTo(21f * s, (11.5f + liftY) * s)
            arcTo(
                rect = Rect(3.5f * s, (3f + liftY) * s, 21f * s, (20f + liftY) * s),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 115f,
                forceMoveTo = false
            )
            lineTo(3f * s, (21f + liftY) * s)
            lineTo(4.9f * s, (15.3f + liftY) * s)
            arcTo(
                rect = Rect(3.5f * s, (3f + liftY) * s, 21f * s, (20f + liftY) * s),
                startAngleDegrees = 152f,
                sweepAngleDegrees = 208f,
                forceMoveTo = false
            )
            close()
        }
        drawPath(path = bubblePath, color = tint, style = stroke)

        val xs = listOf(9f, 12.2f, 15.4f)
        xs.forEachIndexed { idx, cx ->
            val phase = ((dotPulse + idx * 0.25f) % 1f)
            val alpha = if (active) (0.45f + 0.55f * sin(phase * PI).toFloat()) else 0.78f
            val dy = if (active) (-1.1f * sin(phase * PI).toFloat()) else 0f
            drawCircle(
                color = tint.copy(alpha = alpha),
                radius = 1.05f * s,
                center = Offset(cx * s, (11.6f + liftY + dy) * s)
            )
        }
    }
}

/**
 * Exact Canvas port of `AnimatedStatusOrbitIcon` from `AnimatedIcons.tsx`.
 */
@Composable
fun AnimatedStatusOrbitLucideIcon(
    active: Boolean,
    tint: Color,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "orbit")
    val angle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing)),
        label = "orbit_rot"
    )
    val dotScale by inf.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.22f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "orbit_dot"
    )

    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val arcRect = Rect(2.5f * s, 2.5f * s, 21.5f * s, 21.5f * s)

        rotate(degrees = if (active) angle else 0f, pivot = Offset(12f * s, 12f * s)) {
            drawArc(tint, startAngle = -90f, sweepAngle = 62f, useCenter = false, topLeft = arcRect.topLeft, size = arcRect.size, style = stroke)
            drawArc(tint, startAngle = 28f, sweepAngle = 62f, useCenter = false, topLeft = arcRect.topLeft, size = arcRect.size, style = stroke)
            drawArc(tint, startAngle = 148f, sweepAngle = 62f, useCenter = false, topLeft = arcRect.topLeft, size = arcRect.size, style = stroke)
        }
        drawCircle(
            color = tint,
            radius = (if (active) 3.1f * dotScale else 3.0f) * s,
            center = Offset(12f * s, 12f * s)
        )
    }
}

/**
 * Exact Canvas port of `AnimatedCommunitiesIcon` from `AnimatedIcons.tsx`.
 */
@Composable
fun AnimatedCommunitiesLucideIcon(
    active: Boolean,
    tint: Color,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "comm")
    val bounce by inf.animateFloat(
        initialValue = -0.6f,
        targetValue = 0.5f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "comm_bounce"
    )
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val dy = if (active) bounce * s else 0f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawCircle(color = tint, radius = 3.2f * s, center = Offset(9f * s, 8f * s + dy), style = stroke)
        drawPath(
            path = Path().apply {
                moveTo(3f * s, 19.5f * s + dy)
                cubicTo(3f * s, 16.5f * s + dy, 5.5f * s, 14.5f * s + dy, 9f * s, 14.5f * s + dy)
                cubicTo(12.5f * s, 14.5f * s + dy, 15f * s, 16.5f * s + dy, 15f * s, 19.5f * s + dy)
            },
            color = tint,
            style = stroke
        )
        drawPath(
            path = Path().apply {
                moveTo(16f * s, 5.5f * s)
                cubicTo(18.2f * s, 6.1f * s, 18.2f * s, 10.3f * s, 16f * s, 10.9f * s)
                moveTo(17.5f * s, 14.8f * s)
                cubicTo(19.7f * s, 15.4f * s, 21f * s, 17f * s, 21f * s, 19.5f * s)
            },
            color = tint,
            style = stroke
        )
    }
}

/**
 * Exact Canvas port of `AnimatedPhoneRingIcon` from `AnimatedIcons.tsx`.
 */
@Composable
fun AnimatedPhoneRingLucideIcon(
    active: Boolean,
    tint: Color,
    ringing: Boolean = false,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "phone_ring")
    val waveAlpha by inf.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Reverse),
        label = "wave"
    )
    val swing by inf.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "swing"
    )
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        rotate(degrees = if (ringing) swing else 0f, pivot = Offset(12f * s, 12f * s)) {
            drawLucidePhoneBody(s, tint, stroke)
            val arcAlpha = if (active || ringing) waveAlpha else 0.72f
            drawArc(
                color = tint.copy(alpha = arcAlpha),
                startAngle = -90f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(9.5f * s, 4.5f * s),
                size = Size(10f * s, 10f * s),
                style = stroke
            )
        }
    }
}

private fun DrawScope.drawLucidePhoneBody(s: Float, tint: Color, stroke: Stroke) {
    val path = Path().apply {
        moveTo(21.5f * s, 16.92f * s)
        lineTo(21.5f * s, 19.6f * s)
        cubicTo(21.5f * s, 20.8f * s, 20.4f * s, 21.8f * s, 19.2f * s, 21.7f * s)
        cubicTo(11f * s, 20.8f * s, 3.2f * s, 13f * s, 2.3f * s, 4.8f * s)
        cubicTo(2.2f * s, 3.6f * s, 3.2f * s, 2.5f * s, 4.4f * s, 2.5f * s)
        lineTo(7.1f * s, 2.5f * s)
        cubicTo(8f * s, 2.5f * s, 8.8f * s, 3.2f * s, 9f * s, 4.1f * s)
        lineTo(9.7f * s, 6.8f * s)
        cubicTo(9.8f * s, 7.5f * s, 9.6f * s, 8.2f * s, 9.1f * s, 8.7f * s)
        lineTo(7.9f * s, 9.9f * s)
        cubicTo(9.4f * s, 12.6f * s, 11.4f * s, 14.6f * s, 14.1f * s, 16.1f * s)
        lineTo(15.3f * s, 14.9f * s)
        cubicTo(15.8f * s, 14.4f * s, 16.5f * s, 14.2f * s, 17.2f * s, 14.3f * s)
        lineTo(19.9f * s, 15f * s)
        cubicTo(20.8f * s, 15.2f * s, 21.5f * s, 16f * s, 21.5f * s, 16.92f * s)
        close()
    }
    drawPath(path, color = tint, style = stroke)
}

/**
 * Exact Canvas port of `AnimatedQrMatrixIcon` with gentle scan laser line (`AnimatedIcons.tsx`).
 */
@Composable
fun AnimatedQrMatrixLucideIcon(
    tint: Color,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "qr_scan")
    val scanY by inf.animateFloat(
        initialValue = 5.5f,
        targetValue = 18.5f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "qr_line"
    )
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val stroke = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val r = CornerRadius(1.4f * s, 1.4f * s)
        drawRoundRect(tint, topLeft = Offset(3f * s, 3f * s), size = Size(6.5f * s, 6.5f * s), cornerRadius = r, style = stroke)
        drawRoundRect(tint, topLeft = Offset(14.5f * s, 3f * s), size = Size(6.5f * s, 6.5f * s), cornerRadius = r, style = stroke)
        drawRoundRect(tint, topLeft = Offset(3f * s, 14.5f * s), size = Size(6.5f * s, 6.5f * s), cornerRadius = r, style = stroke)
        drawRect(tint, topLeft = Offset(14.5f * s, 14.5f * s), size = Size(3.2f * s, 3.2f * s), style = stroke)
        drawLine(tint, start = Offset(19.5f * s, 19.8f * s), end = Offset(21f * s, 19.8f * s), strokeWidth = 1.9f * s, cap = StrokeCap.Round)
        drawLine(
            color = tint.copy(alpha = 0.55f),
            start = Offset(2.8f * s, scanY * s),
            end = Offset(21.2f * s, scanY * s),
            strokeWidth = 1.4f * s,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Exact Canvas port of `AnimatedThemeOrbIcon` with crisp Moon + twinkling sparkle (`AnimatedIcons.tsx`).
 */
@Composable
fun AnimatedThemeOrbLucideIcon(
    isDark: Boolean,
    tint: Color,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "theme_orb")
    val twinkle by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "twinkle"
    )
    val rot by animateFloatAsState(
        targetValue = if (isDark) 0f else -12f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 280f),
        label = "orb_rot"
    )
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        rotate(degrees = rot, pivot = Offset(12f * s, 12f * s)) {
            if (isDark) {
                drawCircle(color = tint, radius = 4f * s, center = Offset(12f * s, 12f * s), style = stroke)
                val rays = listOf(
                    Offset(12f, 2f) to Offset(12f, 4.2f),
                    Offset(12f, 19.8f) to Offset(12f, 22f),
                    Offset(4.93f, 4.93f) to Offset(6.5f, 6.5f),
                    Offset(17.5f, 17.5f) to Offset(19.07f, 19.07f),
                    Offset(2f, 12f) to Offset(4.2f, 12f),
                    Offset(19.8f, 12f) to Offset(22f, 12f),
                    Offset(4.93f, 19.07f) to Offset(6.5f, 17.5f),
                    Offset(17.5f, 6.5f) to Offset(19.07f, 4.93f)
                )
                rays.forEach { (a, b) ->
                    drawLine(tint, Offset(a.x * s, a.y * s), Offset(b.x * s, b.y * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                }
            } else {
                val moon = Path().apply {
                    moveTo(12f * s, 3f * s)
                    arcTo(Rect(3f * s, 3f * s, 21f * s, 21f * s), -90f, -270f, forceMoveTo = false)
                    arcTo(Rect(9f * s, 3f * s, 21f * s, 15f * s), 90f, 180f, forceMoveTo = false)
                    close()
                }
                drawPath(moon, color = tint, style = stroke)
                drawLine(tint.copy(alpha = twinkle), Offset(19f * s, 3f * s), Offset(19f * s, 5.4f * s), strokeWidth = 1.8f * s, cap = StrokeCap.Round)
                drawLine(tint.copy(alpha = twinkle), Offset(17.8f * s, 4.2f * s), Offset(20.2f * s, 4.2f * s), strokeWidth = 1.8f * s, cap = StrokeCap.Round)
            }
        }
    }
}

/**
 * Animated 6-bar pulsing voice waveform matching `.voice-wave-bar` from `ChatView.tsx` & `src/index.css`.
 */
@Composable
fun AnimatedVoiceWaveformBars(
    color: Color,
    barCount: Int = 6,
    modifier: Modifier = Modifier.size(width = 30.dp, height = 18.dp)
) {
    val inf = rememberInfiniteTransition(label = "voice_bars")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "bar_phase"
    )
    Canvas(modifier = modifier) {
        val barWidth = (size.width / (barCount * 2f - 1f)).coerceAtLeast(2.2.dp.toPx())
        val step = size.width / barCount
        val baseHeights = floatArrayOf(0.45f, 0.90f, 0.60f, 1.0f, 0.75f, 0.50f)
        for (i in 0 until barCount) {
            val wave = 0.45f + 0.55f * ((sin(phase + i * 0.95f) + 1f) * 0.5f)
            val hFrac = baseHeights[i % baseHeights.size] * wave
            val h = (size.height * hFrac).coerceAtLeast(3.dp.toPx())
            val x = i * step + (step - barWidth) / 2f
            val y = (size.height - h) / 2f
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
