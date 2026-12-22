package ai.antigem.ui.components

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Interactive Bongo Cat state for AntiGem Mod.
 * Responds to every touch and key press in MainActivity without consuming input events.
 */
object BongoCatState {
    private const val PREFS = "anti_gem_mod_bongo_cat"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_COUNTER = "show_counter"
    private const val KEY_SCALE = "size_scale"
    private const val KEY_TAPS = "tap_count"
    private const val KEY_OFFSET_X = "offset_x_frac"
    private const val KEY_OFFSET_Y = "offset_y_frac"

    private var sp: SharedPreferences? = null
    private var nextLeft = true

    var enabled by mutableStateOf(true)
        private set
    var showCounter by mutableStateOf(true)
        private set
    var sizeScale by mutableFloatStateOf(1.0f)
        private set
    var tapCount by mutableLongStateOf(0L)
        private set

    /** 0 = resting, 1 = left paw down, 2 = right paw down */
    var activePaw by mutableIntStateOf(0)
        private set
    var tapSeq by mutableLongStateOf(0L)
        private set

    var offsetXFrac by mutableFloatStateOf(0.76f)
        private set
    var offsetYFrac by mutableFloatStateOf(0.78f)
        private set

    fun init(context: Context) {
        if (sp != null) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        sp = prefs
        enabled = prefs.getBoolean(KEY_ENABLED, true)
        showCounter = prefs.getBoolean(KEY_COUNTER, true)
        sizeScale = prefs.getFloat(KEY_SCALE, 1.0f).coerceIn(0.6f, 1.6f)
        tapCount = prefs.getLong(KEY_TAPS, 0L).coerceAtLeast(0L)
        offsetXFrac = prefs.getFloat(KEY_OFFSET_X, 0.76f).coerceIn(0f, 1f)
        offsetYFrac = prefs.getFloat(KEY_OFFSET_Y, 0.78f).coerceIn(0f, 1f)
    }

    fun onTap() {
        if (!enabled) return
        activePaw = if (nextLeft) 1 else 2
        nextLeft = !nextLeft
        tapCount += 1L
        tapSeq += 1L
        if (tapCount % 5L == 0L) {
            sp?.edit()?.putLong(KEY_TAPS, tapCount)?.apply()
        }
    }

    fun rest() {
        activePaw = 0
        sp?.edit()?.putLong(KEY_TAPS, tapCount)?.apply()
    }

    fun updateEnabled(value: Boolean) {
        enabled = value
        sp?.edit()?.putBoolean(KEY_ENABLED, value)?.apply()
    }

    fun updateShowCounter(value: Boolean) {
        showCounter = value
        sp?.edit()?.putBoolean(KEY_COUNTER, value)?.apply()
    }

    fun updateSizeScale(value: Float) {
        val clamped = value.coerceIn(0.6f, 1.6f)
        sizeScale = clamped
        sp?.edit()?.putFloat(KEY_SCALE, clamped)?.apply()
    }

    fun resetCounter() {
        tapCount = 0L
        sp?.edit()?.putLong(KEY_TAPS, 0L)?.apply()
    }

    fun saveOffset(xFrac: Float, yFrac: Float) {
        offsetXFrac = xFrac.coerceIn(0f, 1f)
        offsetYFrac = yFrac.coerceIn(0f, 1f)
        sp?.edit()
            ?.putFloat(KEY_OFFSET_X, offsetXFrac)
            ?.putFloat(KEY_OFFSET_Y, offsetYFrac)
            ?.apply()
    }

    fun resetPosition() {
        saveOffset(0.76f, 0.78f)
    }
}

@Composable
fun BongoCatOverlay() {
    if (!BongoCatState.enabled) return

    val tapSeq = BongoCatState.tapSeq
    LaunchedEffect(tapSeq) {
        if (tapSeq > 0L) {
            delay(135L)
            BongoCatState.rest()
        }
    }

    var blinking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3800L)
            blinking = true
            delay(130L)
            blinking = false
        }
    }

    val scale = BongoCatState.sizeScale
    val baseW = 104.dp * scale
    val baseH = (if (BongoCatState.showCounter) 96.dp else 76.dp) * scale
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxW = with(density) { (maxWidth - baseW).toPx().coerceAtLeast(1f) }
        val maxH = with(density) { (maxHeight - baseH).toPx().coerceAtLeast(1f) }

        var dragX by remember(maxW) { mutableFloatStateOf(BongoCatState.offsetXFrac * maxW) }
        var dragY by remember(maxH) { mutableFloatStateOf(BongoCatState.offsetYFrac * maxH) }

        LaunchedEffect(BongoCatState.offsetXFrac, BongoCatState.offsetYFrac, maxW, maxH) {
            dragX = BongoCatState.offsetXFrac * maxW
            dragY = BongoCatState.offsetYFrac * maxH
        }

        Column(
            modifier = Modifier
                .offset { IntOffset(dragX.roundToInt(), dragY.roundToInt()) }
                .width(baseW)
                .pointerInput(maxW, maxH) {
                    detectDragGestures(
                        onDragEnd = { BongoCatState.saveOffset(dragX / maxW, dragY / maxH) },
                        onDragCancel = { BongoCatState.saveOffset(dragX / maxW, dragY / maxH) },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragX = (dragX + dragAmount.x).coerceIn(0f, maxW)
                            dragY = (dragY + dragAmount.y).coerceIn(0f, maxH)
                        }
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BongoCatArtwork(
                activePaw = BongoCatState.activePaw,
                blinking = blinking,
                modifier = Modifier
                    .width(baseW)
                    .height(74.dp * scale)
            )
            if (BongoCatState.showCounter) {
                val colors = MaterialTheme.colorScheme
                Box(
                    modifier = Modifier
                        .offset(y = (-4).dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.primaryContainer.copy(alpha = 0.88f))
                        .border(1.dp, colors.primary.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${BongoCatState.tapCount}",
                        color = colors.onPrimaryContainer,
                        fontSize = (11f * scale.coerceAtMost(1.25f)).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun BongoCatArtwork(
    activePaw: Int,
    blinking: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val deskColor = colors.surfaceContainerHighest.copy(alpha = 0.94f)
    val accentColor = colors.primary
    val accentSoft = colors.primaryContainer

    val bounce by animateFloatAsState(
        targetValue = if (activePaw != 0) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "bongoBounce"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = (w * 0.026f).coerceIn(1.5f, 4.5f)
        val outline = Color(0xFF23232A)
        val fur = Color(0xFFFFFCFA)
        val blush = Color(0xFFFF9EB5)
        val innerEar = Color(0xFFFFB8C8)
        val bobY = bounce * h * 0.035f

        // Cat ears + head + torso silhouette
        val bodyPath = Path().apply {
            val headLeft = w * 0.24f
            val headRight = w * 0.76f
            val headTop = h * 0.22f + bobY
            val deskY = h * 0.74f

            moveTo(headLeft - w * 0.04f, deskY)
            // left cheek up to left ear
            cubicTo(
                headLeft - w * 0.03f, h * 0.44f + bobY,
                headLeft, headTop + h * 0.06f,
                headLeft + w * 0.04f, headTop
            )
            // left ear
            lineTo(headLeft + w * 0.07f, h * 0.05f + bobY)
            lineTo(headLeft + w * 0.17f, headTop - h * 0.02f)
            // crown between ears
            quadraticTo(w * 0.50f, headTop - h * 0.06f, headRight - w * 0.17f, headTop - h * 0.02f)
            // right ear
            lineTo(headRight - w * 0.07f, h * 0.05f + bobY)
            lineTo(headRight - w * 0.04f, headTop)
            // right cheek down to desk
            cubicTo(
                headRight, headTop + h * 0.06f,
                headRight + w * 0.03f, h * 0.44f + bobY,
                headRight + w * 0.04f, deskY
            )
            close()
        }
        drawPath(bodyPath, color = fur)
        drawPath(bodyPath, color = outline, style = Stroke(width = stroke, join = StrokeJoin.Round, cap = StrokeCap.Round))

        // Inner ears
        val leftInner = Path().apply {
            moveTo(w * 0.305f, h * 0.11f + bobY)
            lineTo(w * 0.29f, h * 0.20f + bobY)
            lineTo(w * 0.37f, h * 0.19f + bobY)
            close()
        }
        val rightInner = Path().apply {
            moveTo(w * 0.695f, h * 0.11f + bobY)
            lineTo(w * 0.71f, h * 0.20f + bobY)
            lineTo(w * 0.63f, h * 0.19f + bobY)
            close()
        }
        drawPath(leftInner, color = innerEar)
        drawPath(rightInner, color = innerEar)

        // Rosy cheeks
        drawOval(
            color = blush.copy(alpha = 0.55f),
            topLeft = Offset(w * 0.29f, h * 0.39f + bobY),
            size = Size(w * 0.09f, h * 0.065f)
        )
        drawOval(
            color = blush.copy(alpha = 0.55f),
            topLeft = Offset(w * 0.62f, h * 0.39f + bobY),
            size = Size(w * 0.09f, h * 0.065f)
        )

        // Eyes
        val eyeY = h * 0.36f + bobY
        if (blinking) {
            drawLine(outline, Offset(w * 0.36f, eyeY), Offset(w * 0.42f, eyeY), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(outline, Offset(w * 0.58f, eyeY), Offset(w * 0.64f, eyeY), strokeWidth = stroke, cap = StrokeCap.Round)
        } else {
            val eyeR = w * 0.032f
            drawCircle(outline, radius = eyeR, center = Offset(w * 0.39f, eyeY))
            drawCircle(outline, radius = eyeR, center = Offset(w * 0.61f, eyeY))
            // Eye sparkle
            drawCircle(Color.White, radius = eyeR * 0.36f, center = Offset(w * 0.382f, eyeY - eyeR * 0.28f))
            drawCircle(Color.White, radius = eyeR * 0.36f, center = Offset(w * 0.602f, eyeY - eyeR * 0.28f))
        }

        // Cute ":3" cat mouth
        val mouthY = h * 0.415f + bobY
        val mouth = Path().apply {
            moveTo(w * 0.455f, mouthY)
            quadraticTo(w * 0.478f, mouthY + h * 0.045f, w * 0.50f, mouthY + h * 0.006f)
            quadraticTo(w * 0.522f, mouthY + h * 0.045f, w * 0.545f, mouthY)
        }
        drawPath(mouth, color = outline, style = Stroke(width = stroke * 0.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Desk surface
        val deskTop = h * 0.68f
        val deskH = h * 0.24f
        drawRoundRect(
            color = deskColor,
            topLeft = Offset(w * 0.05f, deskTop),
            size = Size(w * 0.90f, deskH),
            cornerRadius = CornerRadius(h * 0.10f, h * 0.10f)
        )
        drawRoundRect(
            color = accentColor.copy(alpha = 0.72f),
            topLeft = Offset(w * 0.05f, deskTop),
            size = Size(w * 0.90f, deskH),
            cornerRadius = CornerRadius(h * 0.10f, h * 0.10f),
            style = Stroke(width = stroke)
        )

        // Two bongo pads on desk (glow when slapped)
        val leftPadActive = activePaw == 1
        val rightPadActive = activePaw == 2
        drawOval(
            color = if (leftPadActive) accentColor else accentSoft.copy(alpha = 0.75f),
            topLeft = Offset(w * 0.18f, deskTop + deskH * 0.20f),
            size = Size(w * 0.24f, deskH * 0.58f)
        )
        drawOval(
            color = if (rightPadActive) accentColor else accentSoft.copy(alpha = 0.75f),
            topLeft = Offset(w * 0.58f, deskTop + deskH * 0.20f),
            size = Size(w * 0.24f, deskH * 0.58f)
        )

        // Left Paw
        if (leftPadActive) {
            // Slapped down on left bongo pad
            drawOval(
                color = fur,
                topLeft = Offset(w * 0.19f, deskTop + deskH * 0.08f),
                size = Size(w * 0.19f, h * 0.16f)
            )
            drawOval(
                color = outline,
                topLeft = Offset(w * 0.19f, deskTop + deskH * 0.08f),
                size = Size(w * 0.19f, h * 0.16f),
                style = Stroke(width = stroke)
            )
            // Impact motion lines
            drawLine(accentColor, Offset(w * 0.12f, deskTop - h * 0.02f), Offset(w * 0.17f, deskTop + h * 0.03f), strokeWidth = stroke * 0.9f, cap = StrokeCap.Round)
            drawLine(accentColor, Offset(w * 0.17f, deskTop - h * 0.09f), Offset(w * 0.21f, deskTop - h * 0.02f), strokeWidth = stroke * 0.9f, cap = StrokeCap.Round)
        } else {
            // Raised in air
            rotate(degrees = -18f, pivot = Offset(w * 0.22f, h * 0.56f)) {
                drawOval(
                    color = fur,
                    topLeft = Offset(w * 0.13f, h * 0.43f + bobY),
                    size = Size(w * 0.16f, h * 0.21f)
                )
                drawOval(
                    color = outline,
                    topLeft = Offset(w * 0.13f, h * 0.43f + bobY),
                    size = Size(w * 0.16f, h * 0.21f),
                    style = Stroke(width = stroke)
                )
                drawCircle(blush.copy(alpha = 0.75f), radius = w * 0.028f, center = Offset(w * 0.21f, h * 0.53f + bobY))
            }
        }

        // Right Paw
        if (rightPadActive) {
            drawOval(
                color = fur,
                topLeft = Offset(w * 0.62f, deskTop + deskH * 0.08f),
                size = Size(w * 0.19f, h * 0.16f)
            )
            drawOval(
                color = outline,
                topLeft = Offset(w * 0.62f, deskTop + deskH * 0.08f),
                size = Size(w * 0.19f, h * 0.16f),
                style = Stroke(width = stroke)
            )
            drawLine(accentColor, Offset(w * 0.88f, deskTop - h * 0.02f), Offset(w * 0.83f, deskTop + h * 0.03f), strokeWidth = stroke * 0.9f, cap = StrokeCap.Round)
            drawLine(accentColor, Offset(w * 0.83f, deskTop - h * 0.09f), Offset(w * 0.79f, deskTop - h * 0.02f), strokeWidth = stroke * 0.9f, cap = StrokeCap.Round)
        } else {
            rotate(degrees = 18f, pivot = Offset(w * 0.78f, h * 0.56f)) {
                drawOval(
                    color = fur,
                    topLeft = Offset(w * 0.71f, h * 0.43f + bobY),
                    size = Size(w * 0.16f, h * 0.21f)
                )
                drawOval(
                    color = outline,
                    topLeft = Offset(w * 0.71f, h * 0.43f + bobY),
                    size = Size(w * 0.16f, h * 0.21f),
                    style = Stroke(width = stroke)
                )
                drawCircle(blush.copy(alpha = 0.75f), radius = w * 0.028f, center = Offset(w * 0.79f, h * 0.53f + bobY))
            }
        }
    }
}

@Composable
fun BongoCatSettingsDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bongo Cat") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable { BongoCatState.onTap() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        BongoCatArtwork(
                            activePaw = BongoCatState.activePaw,
                            blinking = false,
                            modifier = Modifier.size(120.dp, 86.dp)
                        )
                        Text(
                            text = "Tap to test • Total: ${BongoCatState.tapCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show Bongo Cat", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = BongoCatState.enabled, onCheckedChange = BongoCatState::updateEnabled)
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show tap counter", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = BongoCatState.showCounter,
                        onCheckedChange = BongoCatState::updateShowCounter,
                        enabled = BongoCatState.enabled
                    )
                }

                Column {
                    Text(
                        "Size: ${(BongoCatState.sizeScale * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = BongoCatState.sizeScale,
                        onValueChange = BongoCatState::updateSizeScale,
                        valueRange = 0.6f..1.6f,
                        enabled = BongoCatState.enabled
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { BongoCatState.resetCounter() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Reset count") }
                    OutlinedButton(
                        onClick = { BongoCatState.resetPosition() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Reset pos") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
