package com.cvc953.localplayer.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LongState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cvc953.localplayer.model.TtmlAlignment
import com.cvc953.localplayer.model.TtmlSyllable
import com.cvc953.localplayer.util.countGraphemes
import com.cvc953.localplayer.util.fillMaskStops
import com.cvc953.localplayer.util.isRtlText
import com.cvc953.localplayer.util.wordEmphasisSample

data class WordEmphasisParams(
    val wordStartMs: Long,
    val wordDurationMs: Long,
    val charIndex: Int,
    val charCount: Int,
)

private fun rawFillProgress(
    position: Long,
    timeMs: Long,
    durationMs: Long,
): Float = if (durationMs <= 0L) 2f else (position - timeMs).toFloat() / durationMs.toFloat()

@Suppress("ktlint:standard:function-naming")
/*
 * Componente para mostrar una silaba individual con highlight animado
 * Inspirado en Apple Music para mostrar sincronizacion palabra por palabra
 */
@Composable
fun SyllableLyric(
    syllable: TtmlSyllable,
    positionState: LongState,
    baseColor: Color,
    activeColor: Color,
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 30f, // Tamaño absoluto en sp; el default 30f conserva el render actual
    isActiveLine: Boolean = true,
    emphasis: WordEmphasisParams? = null,
) {
    val horizontalPadding = if (syllable.continuesWord) 0.dp else 3.dp

    Row(
        modifier =
            modifier
                .graphicsLayer {
                    // Lectura en fase de dibujo: elevación y énfasis se recalculan cada frame sin recomponer.
                    val pos = positionState.longValue
                    val fontSizePx = fontSizeSp.sp.toPx()
                    var ty = 0f
                    var tx = 0f
                    var s = 1f
                    if (emphasis != null) {
                        val sample =
                            wordEmphasisSample(
                                pos,
                                emphasis.wordStartMs,
                                emphasis.wordDurationMs,
                                emphasis.charIndex,
                                emphasis.charCount,
                            )
                        ty = -(sample.liftEm + sample.riseEm) * fontSizePx
                        tx = sample.shiftEm * fontSizePx
                        s = sample.scale
                    } else if (isActiveLine) {
                        val elapsed = pos - syllable.timeMs
                        if (elapsed > 0L) {
                            val t = (elapsed / 1000f).coerceIn(0f, 1f)
                            ty = -0.05f * fontSizePx * FastOutSlowInEasing.transform(t)
                        }
                    }
                    translationY = ty
                    translationX = tx
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(0.5f, 0.8f)
                }
                .padding(end = horizontalPadding),
    ) {
        ProgressiveFillSyllableText(
            text = syllable.text,
            timeMs = syllable.timeMs,
            durationMs = syllable.durationMs,
            positionState = positionState,
            baseColor = baseColor,
            activeColor = activeColor,
            fontSizeSp = fontSizeSp,
            lineHeightSp = fontSizeSp + 10f,
        )
    }
}

@Suppress("ktlint:standard:function-naming")
/*
 * Componente para mostrar una silaba de fondo (entre parentesis) mas pequeña
 */
@Composable
fun BackgroundSyllableLyric(
    syllable: TtmlSyllable,
    positionState: LongState,
    isLineActive: Boolean,
    baseColor: Color,
    activeColor: Color,
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 20f, // Tamaño absoluto en sp; el default 20f conserva el render actual
) {
    // Solo mostrar si la línea está activa
    if (!isLineActive) return
    val horizontalPadding = if (syllable.continuesWord) 0.dp else 3.dp

    Row(
        modifier =
            modifier
                .graphicsLayer {
                    // Lectura en fase de dibujo: la elevación se recalcula cada frame sin recomponer.
                    val pos = positionState.longValue
                    val fontSizePx = fontSizeSp.sp.toPx()
                    var ty = 0f
                    if (isLineActive) {
                        val elapsed = pos - syllable.timeMs
                        if (elapsed > 0L) {
                            val t = (elapsed / 1000f).coerceIn(0f, 1f)
                            ty = -0.05f * fontSizePx * FastOutSlowInEasing.transform(t)
                        }
                    }
                    translationY = ty
                    transformOrigin = TransformOrigin(0.5f, 0.8f)
                }
                .padding(end = horizontalPadding),
    ) {
        ProgressiveFillSyllableText(
            text = syllable.text,
            timeMs = syllable.timeMs,
            durationMs = syllable.durationMs,
            positionState = positionState,
            baseColor = baseColor,
            activeColor = activeColor,
            fontSizeSp = fontSizeSp,
            lineHeightSp = fontSizeSp + 8f,
        )
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun ProgressiveFillSyllableText(
    text: String,
    timeMs: Long,
    durationMs: Long,
    positionState: LongState,
    baseColor: Color,
    activeColor: Color,
    fontSizeSp: Float,
    lineHeightSp: Float,
) {
    Box {
        Text(
            text = text,
            color = baseColor,
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = lineHeightSp.sp,
            softWrap = true,
        )
        Text(
            text = text,
            color = activeColor,
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = lineHeightSp.sp,
            softWrap = true,
            modifier =
                Modifier.graphicsLayer {
                    // Offscreen solo mientras la banda de barrido puede estar tocando el
                    // texto (progreso crudo en (0, 2)); así el DstIn no afecta a otras sílabas.
                    val raw = rawFillProgress(positionState.longValue, timeMs, durationMs)
                    compositingStrategy =
                        if (raw > 0f && raw < 2f) {
                            CompositingStrategy.Offscreen
                        } else {
                            CompositingStrategy.Auto
                        }
                }.drawWithContent {
                    // Lectura en fase de dibujo: el progreso crudo se recalcula cada
                    // frame sin recomponer ni re-medir el texto. El relleno
                    // depende solo del tiempo de la sílaba, así que dos voces
                    // simultáneas avanzan cada una en su momento.
                    val raw = rawFillProgress(positionState.longValue, timeMs, durationMs)
                    if (raw <= 0f) return@drawWithContent
                    if (size.width <= 0f) {
                        drawContent()
                        return@drawWithContent
                    }
                    val feather = (fontSizeSp.sp.toPx() / size.width).coerceIn(0.05f, 2f)
                    val stops = fillMaskStops(raw, feather)
                    if (stops == null) {
                        drawContent()
                        return@drawWithContent
                    }
                    drawContent()
                    drawRect(
                        brush =
                            Brush.horizontalGradient(
                                colorStops =
                                    stops
                                        .map { (pos, alpha) ->
                                            pos to Color.White.copy(alpha = alpha)
                                        }.toTypedArray(),
                            ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        )
    }
}

@Suppress("ktlint:standard:function-naming")
/*
 * Componente para mostrar una linea completa con palabras sincronizadas
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordByWordLine(
    modifier: Modifier = Modifier,
    syllables: List<TtmlSyllable>,
    positionState: LongState,
    isActive: Boolean,
    baseColor: Color = Color(0xFF707070),
    activeColor: Color = Color.White,
    horizontalAlignment: TtmlAlignment = TtmlAlignment.LEFT,
    maxWidthFraction: Float = 1f, // 1 = 100%, 0.666f = 2/3
    fontSizeScale: Float = 1f, // 1f = tamaño base (30sp/20sp); <1f para letra secundaria
) {
    // Separar sílabas principales de las de fondo (entre paréntesis)
    val mainSyllables = syllables.filter { !it.isBackground }
    val backgroundSyllables = syllables.filter { it.isBackground }

    // Determinar alineación horizontal para FlowRow
    val flowHorizontalArrangement =
        when (horizontalAlignment) {
            TtmlAlignment.LEFT -> Arrangement.Start
            TtmlAlignment.RIGHT -> Arrangement.End
        }

    val transition = updateTransition(targetState = isActive, label = "lyricLine")

    val scale by transition.animateFloat(
        label = "scale",
        transitionSpec = {
            if (targetState) {
                spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)
            } else {
                spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)
            }
        },
    ) { isActive -> if (isActive) 1.05f else 1f }

    val pivotX =
        when (horizontalAlignment) {
            TtmlAlignment.LEFT -> 0f
            TtmlAlignment.RIGHT -> 1f
        }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 0.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin =
                        TransformOrigin(pivotFractionX = pivotX, pivotFractionY = 0.5f)
                },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment =
            when (horizontalAlignment) {
                TtmlAlignment.LEFT -> Alignment.Start
                TtmlAlignment.RIGHT -> Alignment.End
            },
    ) {
        // Agrupar sílabas que forman una palabra
        FlowRow(
            horizontalArrangement = flowHorizontalArrangement,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(maxWidthFraction),
        ) {
            var wordBuffer = mutableListOf<TtmlSyllable>()

            fun isJapanese(text: String) = text.any { it in '\u3040'..'\u9FAF' }

            @Composable
            fun flushWord() {
                if (wordBuffer.isNotEmpty()) {
                    // si la palabra es japonesa, NO usar Row (para que se pueda partir)
                    // si el latina, SÍ unar Row
                    val japanese = wordBuffer.any { isJapanese(it.text) }
                    val wordStartMs = wordBuffer.first().timeMs
                    val wordEndMs = wordBuffer.maxOf { it.timeMs + it.durationMs }
                    val wordDurationMs = wordEndMs - wordStartMs
                    val wordText = wordBuffer.joinToString("") { it.text }.filterNot { it.isWhitespace() }
                    val charCount = countGraphemes(wordText)
                    val emphasisEnabled =
                        !japanese && wordDurationMs >= 1000L && charCount in 1..7 && !isRtlText(wordText)
                    var charIndex = 0
                    if (japanese) {
                        wordBuffer.forEach { syllable ->
                            SyllableLyric(
                                syllable = syllable,
                                positionState = positionState,
                                baseColor = baseColor,
                                activeColor = activeColor,
                                fontSizeSp = 30f * fontSizeScale,
                                isActiveLine = isActive,
                                emphasis =
                                    if (emphasisEnabled) {
                                        WordEmphasisParams(wordStartMs, wordDurationMs, charIndex, charCount)
                                    } else {
                                        null
                                    },
                            )
                            charIndex += countGraphemes(syllable.text.filterNot { it.isWhitespace() })
                        }
                    } else {
                        Row {
                            wordBuffer.forEach { syllable ->
                                SyllableLyric(
                                    syllable = syllable,
                                    positionState = positionState,
                                    baseColor = baseColor,
                                    activeColor = activeColor,
                                    fontSizeSp = 30f * fontSizeScale,
                                    isActiveLine = isActive,
                                    emphasis =
                                        if (emphasisEnabled) {
                                            WordEmphasisParams(wordStartMs, wordDurationMs, charIndex, charCount)
                                        } else {
                                            null
                                        },
                                )
                                charIndex += countGraphemes(syllable.text.filterNot { it.isWhitespace() })
                            }
                        }
                    }
                    wordBuffer = mutableListOf()
                }
            }
            mainSyllables.forEach { syllable ->
                wordBuffer.add(syllable)
                if (!syllable.continuesWord) {
                    flushWord()
                    // Espacio entre palabras
                    if (wordBuffer.isNotEmpty() && !isJapanese(syllable.text)) {
                        Spacer(Modifier.width(4.dp))
                    }
                }
            }
            flushWord()

            // Línea de fondo (más pequeña, debajo) - solo visible cuando la línea está activa
            if (backgroundSyllables.isNotEmpty() && isActive) {
                Spacer(modifier = Modifier.padding(top = 2.dp))
                FlowRow(
                    horizontalArrangement = flowHorizontalArrangement,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth(maxWidthFraction),
                ) {
                    backgroundSyllables.forEach { syllable ->
                        BackgroundSyllableLyric(
                            syllable = syllable,
                            positionState = positionState,
                            isLineActive = isActive,
                            baseColor = baseColor,
                            activeColor = activeColor.copy(alpha = 0.6f),
                            fontSizeSp = 20f * fontSizeScale,
                        )
                    }
                }
            }
        }
    }
}

@Suppress("ktlint:standard:function-naming")
/*
 * Animacion de tres puntos como Apple Music para pausas/instrumentales
 */
@Composable
fun LoadingDotsAnimation(
    modifier: Modifier = Modifier,
    isVisible: Boolean = true,
    durationMs: Long = 1000L, // Duración total del gap instrumental
    elapsedMs: Long = 0L, // Tiempo transcurrido actual
    brightColor: Color = MaterialTheme.extendedColors.brightColor,
    // brightColor: Color = Color.White,
) {
    if (!isVisible) return

    val dotCount = 3
    val colorSteps = MaterialTheme.extendedColors.dotsColors

    val minSize = 20f
    val maxSize = 25f
    val appearDuration = durationMs / (dotCount + 1)
    val lastDotWhiteThreshold = 500L

    Box(
        modifier =
            modifier
                .padding(horizontal = 24.dp, vertical = 0.dp)
                .fillMaxWidth(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (i in 0 until dotCount) {
                // Cada punto tiene su propio tiempo de aparición y animación
                val dotAppear = appearDuration * (i + 1)
                val dotElapsed = (elapsedMs - dotAppear).coerceAtLeast(0L)
                val dotProgress = (dotElapsed.toFloat() / appearDuration).coerceIn(0f, 1f)

                // Color animado: de gris oscuro a blanco
                val colorIndex = (dotProgress * (colorSteps.lastIndex)).toInt().coerceIn(0, colorSteps.lastIndex)
                val baseColor = colorSteps[colorIndex]
                // El último punto se vuelve blanco 500ms antes del final
                val dotColor = if (i == dotCount - 1 && durationMs - elapsedMs <= lastDotWhiteThreshold) brightColor else baseColor

                // Tamaño animado: de min a max
                val dotSize = minSize + (maxSize - minSize) * dotProgress

                // Animación fluida
                val animatedSize by animateFloatAsState(
                    targetValue = dotSize,
                    animationSpec =
                        tween(durationMillis = 180),
                    label = "dotSize$i",
                )
                val animatedColor by androidx.compose.animation.animateColorAsState(
                    targetValue = dotColor,
                    animationSpec =
                        tween(durationMillis = 180),
                    label = "dotColor$i",
                )
                Text(
                    text = "●",
                    color = animatedColor,
                    fontSize = animatedSize.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}
