package com.cvc953.localplayer.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cvc953.localplayer.R
import com.cvc953.localplayer.model.TtmlAlignment
import com.cvc953.localplayer.model.TtmlLine
import com.cvc953.localplayer.preferences.AppPrefs
import com.cvc953.localplayer.ui.LoadingDotsAnimation
import com.cvc953.localplayer.ui.LyricLine
import com.cvc953.localplayer.ui.WordByWordLine
import com.cvc953.localplayer.util.darken
import com.cvc953.localplayer.util.resolveLyricsVisibility
import kotlin.math.abs

/**
 * Vista de letras con sincronización palabra por palabra para TTML
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun TtmlLyricsView(
    lines: List<TtmlLine>,
    positionState: LongState,
    modifier: Modifier = Modifier.Companion,
    dominantColor: Color = Color.Companion.Black,
    useDynamicBackground: Boolean = true,
    onLineClick: (Long) -> Unit = {},
    metadata: List<Pair<String, String>> = emptyList(),
) {
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val prefs = remember(context) { AppPrefs(context.applicationContext) }
    var showTranslation by remember { mutableStateOf(prefs.getShowLyricsTranslation()) }
    var showPronunciation by remember { mutableStateOf(prefs.getShowLyricsPronunciation()) }
    var hideOriginal by remember { mutableStateOf(prefs.isLyricsOriginalHidden()) }
    var translationMenuExpanded by remember { mutableStateOf(false) }
    val hasTranslation = remember(lines) { lines.any { !it.translation.isNullOrBlank() } }
    val hasPronunciation =
        remember(lines) {
            lines.any { it.transliterationSyllabus.isNotEmpty() || !it.transliteration.isNullOrBlank() }
        }
    val lyricsVisibility =
        resolveLyricsVisibility(
            showOriginal = !hideOriginal,
            showTranslation = showTranslation,
            showPronunciation = showPronunciation,
            hasTranslation = hasTranslation,
            hasPronunciation = hasPronunciation,
        )
    val forceLightForeground =
        useDynamicBackground &&
            MaterialTheme.colorScheme.background.luminance() > 0.5f
    val activeLyricColor =
        if (forceLightForeground) Color.Companion.White else MaterialTheme.colorScheme.onBackground
	/*val inactiveLyricColor =
		if (forceLightForeground) {
			Color.White.copy(alpha = 0.52f)
		} else {
			LocalExtendedColors.current.textSecondary
		}*/
    val inactiveLyricColor = Color.Companion.White.copy(alpha = 0.4f)

    val hasMultipleVoices =
        remember(lines) {
            lines.mapNotNull { it.agent }.distinct().size > 1
        }
    // Ancho maximo de las letras cuando hay multiples artistas
    val maxWidthFraction = if (hasMultipleVoices) 0.7f else 1f

    // Se recalcula cuando cambia la posición, pero la vista solo se recompone
    // cuando cambia la línea activa: el avance por sílaba se dibuja aparte.
    val currentIndex by remember(lines) {
        derivedStateOf {
            lines.indexOfLast { it.timeMs <= positionState.longValue }.coerceAtLeast(0)
        }
    }

    LaunchedEffect(currentIndex) {
        if (currentIndex < 0) return@LaunchedEffect
        try {
            val visibleItems = listState.layoutInfo.visibleItemsInfo
            val isVisible = visibleItems.any { it.index == currentIndex }

            if (!isVisible) {
                listState.scrollToItem(index = currentIndex)
            }

            val layoutInfo = listState.layoutInfo
            val viewportHeight = layoutInfo.visibleItemsInfo.size
            val itemInfo =
                layoutInfo.visibleItemsInfo
                    .firstOrNull { it.index == currentIndex } ?: return@LaunchedEffect

            // Posición actual del top del item relativa al viewport
            val itemTop = itemInfo.offset
            // Centro del item
            val itemCenter = itemTop + itemInfo.size / 2
            // Donde debe quedar el centro del item (tercio superior)
            val targetCenter = viewportHeight / 3
            // Delta real en pixels
            val delta = itemCenter - targetCenter

            listState.animateScrollBy(
                value = delta.toFloat(),
                animationSpec =
                    spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessLow,
                    ),
            )
        } catch (_: Exception) {
        }
    }

    val gapThreshold = 7000L

    // Derivado fuera del LazyColumn: leer la posición cruda dentro del DSL
    // volvería a recomponer toda la vista en cada frame.
    val firstLineStart = lines.firstOrNull()?.timeMs ?: 0L
    val isIntroGapActive by remember(firstLineStart) {
        derivedStateOf {
            firstLineStart > gapThreshold && positionState.longValue in 0 until firstLineStart
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(
                    if (useDynamicBackground) {
                        Brush.Companion.verticalGradient(
                            listOf(dominantColor.darken(0.5f), dominantColor.darken(0.1f)),
                        )
                    } else {
                        Brush.Companion.verticalGradient(
                            listOf(
                                Color.Companion.Transparent,
                                Color.Companion.Transparent,
                            ),
                        )
                    },
                ),
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(vertical = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.Companion.fillMaxSize(),
        ) {
            if (isIntroGapActive) {
                item {
                    Box(
                        modifier =
                            Modifier.Companion
                                .fillMaxSize()
                                .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Companion.Center,
                    ) {
                        LoadingDotsAnimation(
                            isVisible = true,
                            durationMs = firstLineStart,
                            elapsedMs = positionState.longValue,
                            brightColor = activeLyricColor,
                        )
                    }
                }
            }

            itemsIndexed(lines) { index, line ->
                val distance = abs(index - currentIndex)
                val itemAlpha by animateFloatAsState(
                    targetValue =
                        when {
                            distance == 0 -> 1f
                            // Una línea ya cantada conserva su relleno, así que se
                            // manda más al fondo: sigue habiendo una sola protagonista.
                            index < currentIndex -> 0.35f
                            distance == 1 -> 0.75f
                            distance == 2 -> 0.5f
                            else -> 0.28f
                        },
                    animationSpec = tween(800, easing = FastOutSlowInEasing),
                    label = "itemAlpha_$index",
                )
                val itemScale by animateFloatAsState(
                    targetValue =
                        when (distance) {
                            0 -> 1f
                            1 -> 0.98f
                            2 -> 0.96f
                            else -> 0.94f
                        },
                    animationSpec = tween(800, easing = FastOutSlowInEasing),
                    label = "itemScale_$index",
                )
                val itemPivotX =
                    when (line.alignment) {
                        TtmlAlignment.LEFT -> 0f
                        TtmlAlignment.RIGHT -> 1f
                    }

                val isActive = index == currentIndex
                val horizontalColumnAlignment =
                    when (line.alignment) {
                        TtmlAlignment.LEFT -> Alignment.Start
                        TtmlAlignment.RIGHT -> Alignment.End
                    }
                val translationTextAlign =
                    when (line.alignment) {
                        TtmlAlignment.LEFT -> TextAlign.Left
                        TtmlAlignment.RIGHT -> TextAlign.Right
                    }
                val translationContentAlignment =
                    when (line.alignment) {
                        TtmlAlignment.LEFT -> Alignment.TopStart
                        TtmlAlignment.RIGHT -> Alignment.TopEnd
                    }

                Box(
                    modifier =
                        Modifier.Companion
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = itemAlpha
                                scaleX = itemScale
                                scaleY = itemScale
                                transformOrigin = TransformOrigin(itemPivotX, 0.5f)
                            }
                            .clickable { onLineClick(line.timeMs) },
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = horizontalColumnAlignment,
                    ) {
                        if (lyricsVisibility.showOriginal) {
                            if (line.syllabus.isNotEmpty()) {
                                WordByWordLine(
                                    syllables = line.syllabus,
                                    positionState = positionState,
                                    isActive = isActive,
                                    baseColor = inactiveLyricColor,
                                    activeColor = activeLyricColor,
                                    horizontalAlignment = line.alignment,
                                    maxWidthFraction = maxWidthFraction,
                                    modifier = Modifier.Companion.fillMaxWidth(),
                                )
                            } else {
                                LyricLine(
                                    text = line.text,
                                    active = isActive,
                                    activeColor = activeLyricColor,
                                    inactiveColor = inactiveLyricColor,
                                    horizontalAlignment = line.alignment,
                                    maxWidthFraction = maxWidthFraction,
                                    modifier = Modifier.Companion.fillMaxWidth(),
                                )
                            }
                        }

                        // Transliteración (romanización): entre el original y la traducción.
                        // Si el <text> traía spans begin/end se muestra sincronizada
                        // palabra por palabra; si no, se mantiene el Text estático.
                        if (lyricsVisibility.showPronunciation) {
                            val transliteration = line.transliteration
                            val transliterationSyllabus = line.transliterationSyllabus
                            if (transliterationSyllabus.isNotEmpty()) {
                                // Mismo positionState que el original: el resaltado de
                                // ambas líneas (original y pronunciación) viaja junto.
                                // fontSizeScale 0.55f → letra secundaria: ≈16.5sp (sílaba
                                // principal) y ≈11sp (fondo) frente a los 30sp del original.
                                WordByWordLine(
                                    syllables = transliterationSyllabus,
                                    positionState = positionState,
                                    isActive = isActive,
                                    baseColor = inactiveLyricColor,
                                    activeColor = activeLyricColor,
                                    horizontalAlignment = line.alignment,
                                    maxWidthFraction = maxWidthFraction,
                                    fontSizeScale = 0.55f,
                                    modifier = Modifier.Companion.fillMaxWidth(),
                                )
                            } else if (!transliteration.isNullOrBlank()) {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(start = 24.dp, end = 24.dp, top = 4.dp),
                                    contentAlignment = translationContentAlignment,
                                ) {
                                    Text(
                                        text = transliteration,
                                        color =
                                            if (isActive) {
                                                activeLyricColor.copy(alpha = 0.55f)
                                            } else {
                                                inactiveLyricColor.copy(alpha = 0.55f)
                                            },
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Normal,
                                        lineHeight = 18.sp,
                                        textAlign = translationTextAlign,
                                        modifier = Modifier.fillMaxWidth(maxWidthFraction),
                                    )
                                }
                            }
                        }

                        val translation = line.translation
                        if (lyricsVisibility.showTranslation) {
                            if (!translation.isNullOrBlank()) {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(start = 24.dp, end = 24.dp, top = 4.dp),
                                    contentAlignment = translationContentAlignment,
                                ) {
                                    Text(
                                        text = translation,
                                        color =
                                            if (isActive) {
                                                activeLyricColor.copy(alpha = 0.72f)
                                            } else {
                                                inactiveLyricColor.copy(alpha = 0.7f)
                                            },
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = 22.sp,
                                        textAlign = translationTextAlign,
                                        modifier = Modifier.fillMaxWidth(maxWidthFraction),
                                    )
                                }
                            }
                        }
                    }
                }

                if (index < lines.size - 1) {
                    val currentLineEnd = line.timeMs + line.durationMs
                    val nextLineStart = lines[index + 1].timeMs
                    val gapDuration = nextLineStart - currentLineEnd
                    if (gapDuration > gapThreshold) {
                        val isGapActive by remember(currentLineEnd, nextLineStart) {
                            derivedStateOf {
                                positionState.longValue in currentLineEnd..<nextLineStart
                            }
                        }
                        if (isGapActive) {
                            Box(
                                modifier =
                                    Modifier.Companion
                                        .fillMaxSize()
                                        .padding(vertical = 20.dp),
                                contentAlignment = Alignment.Companion.Center,
                            ) {
                                LoadingDotsAnimation(
                                    isVisible = true,
                                    durationMs = gapDuration,
                                    elapsedMs = positionState.longValue - currentLineEnd,
                                    brightColor = activeLyricColor,
                                )
                            }
                        }
                    }
                }
            }

            if (metadata.isNotEmpty()) {
                item {
                    MetadataSection(
                        items = metadata,
                        textColor = activeLyricColor,
                    )
                }
            }
        }

        if (hasTranslation || hasPronunciation) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 4.dp, bottom = 4.dp),
            ) {
                IconButton(onClick = { translationMenuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Filled.Translate,
                        contentDescription = stringResource(R.string.lyrics_translation_and_pronunciation),
                        tint = activeLyricColor.copy(alpha = 0.85f),
                        modifier = Modifier.size(24.dp),
                    )
                }
                DropdownMenu(
                    expanded = translationMenuExpanded,
                    onDismissRequest = { translationMenuExpanded = false },
                    containerColor = Color(0xE61C1C1E),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    val menuText = Color.White
                    val translationActive = showTranslation && hasTranslation
                    val pronunciationActive = showPronunciation && hasPronunciation
                    val checkIcon: @Composable (Boolean) -> Unit = { checked ->
                        if (checked) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = menuText,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Spacer(Modifier.size(18.dp))
                        }
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.lyrics_show_translation),
                                color = if (hasTranslation) menuText else menuText.copy(alpha = 0.38f),
                            )
                        },
                        leadingIcon = { checkIcon(translationActive) },
                        enabled = hasTranslation,
                        onClick = {
                            showTranslation = !showTranslation
                            prefs.setShowLyricsTranslation(showTranslation)
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.lyrics_show_pronunciation),
                                color = if (hasPronunciation) menuText else menuText.copy(alpha = 0.38f),
                            )
                        },
                        leadingIcon = { checkIcon(pronunciationActive) },
                        enabled = hasPronunciation,
                        onClick = {
                            showPronunciation = !showPronunciation
                            prefs.setShowLyricsPronunciation(showPronunciation)
                        },
                    )
                    val canHideOriginal = translationActive || pronunciationActive
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.lyrics_hide_original),
                                color = if (canHideOriginal) menuText else menuText.copy(alpha = 0.38f),
                            )
                        },
                        leadingIcon = { checkIcon(hideOriginal && canHideOriginal) },
                        enabled = canHideOriginal,
                        onClick = {
                            hideOriginal = !hideOriginal
                            prefs.setLyricsOriginalHidden(hideOriginal)
                        },
                    )
                }
            }
        }
    }
}
