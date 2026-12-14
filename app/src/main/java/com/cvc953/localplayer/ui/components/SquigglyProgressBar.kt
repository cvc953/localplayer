package com.cvc953.localplayer.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.cvc953.localplayer.util.progressFractionAt
import com.cvc953.localplayer.util.progressTrackInset
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

private const val TRANSITION_PERIODS = 1.5f
private val WAVE_LENGTH = 100.dp
private val LINE_AMPLITUDE = 5.dp
private val PHASE_SPEED = 60.dp
private val STROKE_WIDTH = 5.dp

// Lado del thumb cuadrado, en dp. Girado 45° se ve como rombo.
private val THUMB_SIZE = 12.dp
private const val THUMB_ROTATION_DEGREES = -45f
private const val SQRT2_OVER_2 = 0.7071068f
private const val DISABLED_ALPHA = 77f / 255f
private const val BAR_HEIGHT = 28

@Composable
fun SquigglyProgressBar(
    progress: Float,
    duration: Long,
    isPlaying: Boolean,
    onSeek: (Long) -> Unit,
    onSeekStart: () -> Unit,
    onSeekEnd: () -> Unit,
    color: Color,
    modifier: Modifier,
) {
    val density = LocalDensity.current
    val waveLengthPx = with(density) { WAVE_LENGTH.toPx() }
    val lineAmplitudePx = with(density) { LINE_AMPLITUDE.toPx() }
    val phaseSpeedPx = with(density) { PHASE_SPEED.toPx() }
    val strokeWidthPx = with(density) { STROKE_WIDTH.toPx() }
    val thumbSizePx = with(density) { THUMB_SIZE.toPx() }

    // Al girarlo 45°, el cuadrado sobresale media diagonal a cada costado: ese
    // es el margen que necesita el recorrido en las puntas.
    val trackEndRadiusPx = maxOf(strokeWidthPx / 2f, thumbSizePx * SQRT2_OVER_2)

    val periodPx = 2f * waveLengthPx / 5f
    val infiniteTransition = rememberInfiniteTransition(label = "squiggly-phase")
    val phaseOffsetNormalized by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0.4f,
        animationSpec =
            infiniteRepeatable(
                animation =
                    tween(
                        durationMillis = ((periodPx / phaseSpeedPx) * 1000).toInt().coerceAtLeast(16),
                        easing = LinearEasing,
                    ),
                repeatMode = RepeatMode.Restart,
            ),
        label = "squiggly-phase",
    )

    var heightTarget by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            delay(60)
            heightTarget = 1f
        } else {
            heightTarget = 0.6f
        }
    }
    val heightFraction by animateFloatAsState(
        targetValue = heightTarget,
        animationSpec =
            if (isPlaying) {
                tween(durationMillis = 800, easing = FastOutSlowInEasing)
            } else {
                tween(durationMillis = 550, easing = LinearOutSlowInEasing)
            },
        label = "squiggly-height",
    )

    val path = remember { Path() }
    val strokeStyle =
        remember(strokeWidthPx) {
            Stroke(
                width = strokeWidthPx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
        }

    Box(
        modifier =
            modifier
                .height(BAR_HEIGHT.dp)
                .pointerInput(duration) {
                    detectTapGestures(
                        onTap = { offset ->
                            if (duration <= 0L) return@detectTapGestures
                            val fraction = progressFractionAt(offset.x, size.width.toFloat(), trackEndRadiusPx)
                            onSeek((fraction * duration).toLong())
                        },
                    )
                }.pointerInput(duration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (duration <= 0L) return@detectHorizontalDragGestures
                            onSeekStart()
                            val fraction = progressFractionAt(offset.x, size.width.toFloat(), trackEndRadiusPx)
                            onSeek((fraction * duration).toLong())
                        },
                        onHorizontalDrag = { change, _ ->
                            if (duration <= 0L) return@detectHorizontalDragGestures
                            change.consume()
                            val fraction = progressFractionAt(change.position.x, size.width.toFloat(), trackEndRadiusPx)
                            onSeek((fraction * duration).toLong())
                        },
                        onDragEnd = {
                            onSeekEnd()
                        },
                        onDragCancel = {
                            onSeekEnd()
                        },
                    )
                },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val phaseOffset = phaseOffsetNormalized * waveLengthPx
            val amplitudePx = lineAmplitudePx * heightFraction
            val barCenter = size.height / 2f

            // El thumb ocupa las puntas, así que el recorrido arranca y termina
            // media diagonal adentro (mismo margen que usa el mapeo del toque).
            val inset = progressTrackInset(trackEndRadiusPx, size.width)
            val trackWidth = (size.width - inset * 2f).coerceAtLeast(0f)
            val playedX = inset + trackWidth * progress.coerceIn(0f, 1f)
            val waveStart = -phaseOffset - waveLengthPx / 5f

            path.rewind()
            buildWavePath(
                path = path,
                waveStart = waveStart,
                waveEnd = size.width,
                waveLengthPx = waveLengthPx,
                amplitudePx = amplitudePx,
                progressPx = playedX,
            )

            val clipHalfHeight = amplitudePx + strokeWidthPx

            clipRect(
                left = 0f,
                top = (barCenter - clipHalfHeight).coerceAtLeast(0f),
                right = playedX,
                bottom = (barCenter + clipHalfHeight).coerceAtMost(size.height),
            ) {
                translate(top = barCenter) {
                    drawPath(path, color = color, style = strokeStyle)
                }
            }

            clipRect(
                left = playedX,
                top = (barCenter - clipHalfHeight).coerceAtLeast(0f),
                right = size.width,
                bottom = (barCenter + clipHalfHeight).coerceAtMost(size.height),
            ) {
                translate(top = barCenter) {
                    drawPath(
                        path = path,
                        color = color.copy(alpha = DISABLED_ALPHA),
                        style = strokeStyle,
                    )
                }
            }

            // Thumb: cuadrado perfecto girado 45° en sentido antihorario, o sea
            // un rombo. Gira alrededor de su centro, que es el borde del
            // progreso, así el vértice izquierdo cae justo en el inicio.
            rotate(degrees = THUMB_ROTATION_DEGREES, pivot = Offset(playedX, barCenter)) {
                drawRect(
                    color = color,
                    topLeft = Offset(playedX - thumbSizePx / 2f, barCenter - thumbSizePx / 2f),
                    size = Size(thumbSizePx, thumbSizePx),
                )
            }
        }
    }
}

private fun computeEnvelope(
    x: Float,
    progressPx: Float,
    waveLengthPx: Float,
    amplitudePx: Float,
): Float {
    // La onda se aplana exactamente en el borde del progreso, que es donde
    // vive el thumb: la parte ya reproducida entra en fase con la línea recta
    // y el tramo no reproducido queda plano, igual que en Metrolist.
    val fadeLength = TRANSITION_PERIODS * waveLengthPx / 2f
    val coeff = lerpInvSat(start = progressPx, end = progressPx - fadeLength, value = x)
    return amplitudePx * coeff
}

private fun lerpInvSat(
    start: Float,
    end: Float,
    value: Float,
): Float = ((value - start) / (end - start)).coerceIn(0f, 1f)

private fun buildWavePath(
    path: Path,
    waveStart: Float,
    waveEnd: Float,
    waveLengthPx: Float,
    amplitudePx: Float,
    progressPx: Float,
) {
    val period = 2f * waveLengthPx / 5f
    val k = 2f * PI.toFloat() / period
    val step = period / 16f

    path.moveTo(waveStart, 0f)
    var x = waveStart
    while (x < waveEnd) {
        val env = computeEnvelope(x, progressPx, waveLengthPx, amplitudePx)
        val y = if (env > 0f) env * sin(k * (x - waveStart)) else 0f
        path.lineTo(x, y)
        x += step
    }
}
