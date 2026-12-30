package io.github.yueby.musictogether.ui.player

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import io.github.yueby.musictogether.lyrics.AmllEmphasisProfile
import io.github.yueby.musictogether.lyrics.AmllMeasuredChunk
import io.github.yueby.musictogether.lyrics.AmllWordChunk
import io.github.yueby.musictogether.lyrics.amllEmphasisProfile
import io.github.yueby.musictogether.lyrics.calculateAmllBalancedBreaks
import io.github.yueby.musictogether.lyrics.isAmllCjk
import io.github.yueby.musictogether.lyrics.shouldAmllEmphasize
import io.github.yueby.musictogether.lyrics.splitAmllGraphemes
import io.github.yueby.musictogether.model.LyricWord

internal data class AmllFlowLine(
    val itemIndices: MutableList<Int> = mutableListOf(),
    var width: Int = 0,
    var height: Int = 0,
    var firstBaseline: Int = 0,
    var belowBaseline: Int = 0,
)

private class AmllVisualLineGeometryReporter {
    var localBounds: List<Rect> = emptyList()
    var coordinates: LayoutCoordinates? = null
    var onChanged: ((List<Rect>) -> Unit)? = null

    fun publish() {
        val currentCoordinates = coordinates?.takeIf(LayoutCoordinates::isAttached) ?: return
        val rootBounds = localBounds.map { bounds ->
            val topLeft = currentCoordinates.localToRoot(bounds.topLeft)
            val bottomRight = currentCoordinates.localToRoot(bounds.bottomRight)
            Rect(
                left = minOf(topLeft.x, bottomRight.x),
                top = minOf(topLeft.y, bottomRight.y),
                right = maxOf(topLeft.x, bottomRight.x),
                bottom = maxOf(topLeft.y, bottomRight.y),
            )
        }
        onChanged?.invoke(rootBounds)
    }
}

@Composable
internal fun AmllBalancedWordLayout(
    chunks: List<AmllWordChunk>,
    alignEnd: Boolean,
    verticalGapPx: Int,
    onVisualLineBoundsInRootChanged: ((List<Rect>) -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable (Int, AmllWordChunk) -> Unit,
) {
    val geometryReporter = remember { AmllVisualLineGeometryReporter() }
    geometryReporter.onChanged = onVisualLineBoundsInRootChanged
    SideEffect { geometryReporter.publish() }
    Layout(
        modifier = modifier.onGloballyPositioned { coordinates ->
            geometryReporter.coordinates = coordinates
            geometryReporter.publish()
        },
        content = {
            chunks.forEachIndexed { index, chunk ->
                content(index, chunk)
            }
        },
    ) { measurables, constraints ->
        val placeables = measurables.map { measurable ->
            measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        }
        val breaks = calculateAmllBalancedBreaks(
            children = chunks.mapIndexed { index, chunk ->
                AmllMeasuredChunk(
                    width = placeables[index].width.toDouble(),
                    text = chunk.text,
                    isSpace = chunk.text.isBlank(),
                )
            },
            containerWidth = constraints.maxWidth.toDouble(),
        ).toSet()
        val lines = mutableListOf(AmllFlowLine())

        fun append(index: Int) {
            val placeable = placeables[index]
            val line = lines.last()
            val firstBaseline = placeable[FirstBaseline].takeIf { it >= 0 }
                ?: placeable.height
            line.itemIndices += index
            line.width += placeable.width
            line.firstBaseline = maxOf(line.firstBaseline, firstBaseline)
            line.belowBaseline = maxOf(
                line.belowBaseline,
                placeable.height - firstBaseline,
            )
            line.height = line.firstBaseline + line.belowBaseline
        }

        chunks.indices.forEach { index ->
            if (index in breaks) {
                lines += AmllFlowLine()
            }
            // Collapse whitespace at wrapped line starts like browser `<br>` rendering.
            if (lines.size > 1 && lines.last().itemIndices.isEmpty() && chunks[index].text.isBlank()) {
                return@forEach
            }
            append(index)
        }
        // Trim trailing spaces on lines before a break so right-aligned duet lines stay flush.
        if (lines.size > 1) {
            for (lineIndex in 0 until lines.lastIndex) {
                val line = lines[lineIndex]
                while (line.itemIndices.isNotEmpty() && chunks[line.itemIndices.last()].text.isBlank()) {
                    val removed = line.itemIndices.removeAt(line.itemIndices.lastIndex)
                    line.width = (line.width - placeables[removed].width).coerceAtLeast(0)
                }
            }
        }

        val contentHeight = lines.sumOf { it.height } +
            verticalGapPx * (lines.size - 1).coerceAtLeast(0)
        var lineTop = 0
        geometryReporter.localBounds = lines.map { line ->
            val lineLeft = if (alignEnd) constraints.maxWidth - line.width else 0
            Rect(
                left = lineLeft.toFloat(),
                top = lineTop.toFloat(),
                right = (lineLeft + line.width).toFloat(),
                bottom = (lineTop + line.height).toFloat(),
            ).also { lineTop += line.height + verticalGapPx }
        }
        layout(
            width = constraints.maxWidth,
            height = contentHeight.coerceIn(constraints.minHeight, constraints.maxHeight),
        ) {
            var y = 0
            lines.forEach { line ->
                var x = if (alignEnd) constraints.maxWidth - line.width else 0
                line.itemIndices.forEach { index ->
                    val placeable = placeables[index]
                    val firstBaseline = placeable[FirstBaseline].takeIf { it >= 0 }
                        ?: placeable.height
                    placeable.placeRelative(
                        x = x,
                        y = y + amllBaselinePlacementOffset(
                            lineBaselinePx = line.firstBaseline,
                            itemBaselinePx = firstBaseline,
                        ),
                    )
                    x += placeable.width
                }
                y += line.height + verticalGapPx
            }
        }
    }
}

@Composable
internal fun AmllKaraokeChunk(
    chunk: AmllWordChunk,
    lastLineWord: String,
    positionMs: () -> Float,
    effectReleaseProgress: () -> Float,
    reserveRomanSpace: Boolean,
    reserveRubySpace: Boolean,
    fontSize: Float,
    fontWeight: FontWeight,
    darkAlpha: () -> Float,
    brightAlpha: () -> Float,
    gradientEnabled: Boolean,
    isBackground: Boolean,
    maskWordIndexOffset: Int,
    continuousMaskProgress: (Int) -> Float?,
    onMaskWordSizeChanged: (Int, AmllMaskWordMeasurement) -> Unit,
) {
    val mergedWord = remember(chunk.words) {
        LyricWord(
            text = chunk.text,
            startTimeMs = chunk.startTimeMs,
            endTimeMs = chunk.endTimeMs,
        )
    }
    val emphasize = chunk.words.any(::shouldAmllEmphasize) ||
        (!isAmllCjk(chunk.text) && shouldAmllEmphasize(mergedWord))
    val profile = remember(chunk, lastLineWord) {
        amllEmphasisProfile(chunk, lastLineWord)
    }
    val graphemesByWord = remember(chunk.words) {
        chunk.words.map { splitAmllGraphemes(it.text.trim()) }
    }
    val rubyGlyphCount = chunk.words.sumOf { word ->
        word.ruby.sumOf { ruby -> splitAmllGraphemes(ruby.text).size }
    }
    val glyphCount = (
        if (rubyGlyphCount > 0) {
            rubyGlyphCount
        } else {
            graphemesByWord.sumOf(List<String>::size)
        }
        ).coerceAtLeast(1)
    val glyphOffsets = remember(graphemesByWord) {
        var offset = 0
        graphemesByWord.map { glyphs ->
            offset.also { offset += glyphs.size }
        }
    }

    Row {
        chunk.words.forEachIndexed { index, word ->
            AmllKaraokeWord(
                word = word,
                graphemes = graphemesByWord[index],
                positionMs = positionMs,
                effectReleaseProgress = effectReleaseProgress,
                reserveRomanSpace = reserveRomanSpace,
                reserveRubySpace = reserveRubySpace,
                fontSize = fontSize,
                fontWeight = fontWeight,
                darkAlpha = darkAlpha,
                brightAlpha = brightAlpha,
                gradientEnabled = gradientEnabled,
                emphasize = emphasize,
                isBackground = isBackground,
                chunkStartTimeMs = chunk.startTimeMs,
                profile = profile,
                glyphIndexOffset = glyphOffsets[index],
                glyphCount = glyphCount,
                continuousHighlightProgress = { continuousMaskProgress(maskWordIndexOffset + index) },
                onMainTextSizeChanged = { size, horizontalHeadroomPx ->
                    onMaskWordSizeChanged(
                        maskWordIndexOffset + index,
                        AmllMaskWordMeasurement(size, horizontalHeadroomPx),
                    )
                },
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
}
