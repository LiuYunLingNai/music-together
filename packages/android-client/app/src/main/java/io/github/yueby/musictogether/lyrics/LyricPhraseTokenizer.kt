package io.github.yueby.musictogether.lyrics

import io.github.yueby.musictogether.model.LyricLine
import java.text.BreakIterator
import java.util.Locale
import kotlin.math.roundToLong

data class LyricPhraseSlice(
    val text: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
)

/**
 * Shared native lyric tokenizer used by system live notifications, floating lyrics,
 * and phrase-level displays even when WebView renderers are inactive.
 */
object LyricPhraseTokenizer {
    fun tokenize(line: LyricLine): List<LyricPhraseSlice> {
        if (line.words.size > 1) {
            return line.words
                .filter { it.text.isNotEmpty() }
                .map { LyricPhraseSlice(it.text, it.startTimeMs, maxOf(it.startTimeMs, it.endTimeMs)) }
        }
        val text = line.text.trim()
        if (text.isEmpty()) return emptyList()

        val iterator = BreakIterator.getWordInstance(Locale.ROOT)
        iterator.setText(text)
        val segments = mutableListOf<String>()
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            val part = text.substring(start, end)
            if (part.isNotBlank()) segments += part
            start = end
            end = iterator.next()
        }
        if (segments.isEmpty()) {
            return listOf(LyricPhraseSlice(text, line.startTimeMs, maxOf(line.startTimeMs, line.endTimeMs)))
        }
        val totalChars = segments.sumOf { it.length }.coerceAtLeast(1)
        val durationMs = (line.endTimeMs - line.startTimeMs).coerceAtLeast(0L)
        var consumed = 0
        return segments.map { segment ->
            val segStart = line.startTimeMs + (durationMs.toDouble() * consumed / totalChars).roundToLong()
            consumed += segment.length
            val segEnd = line.startTimeMs + (durationMs.toDouble() * consumed / totalChars).roundToLong()
            LyricPhraseSlice(segment, segStart, maxOf(segStart, segEnd))
        }
    }

    fun activePhraseAt(line: LyricLine, positionMs: Long): String {
        val slices = tokenize(line)
        if (slices.isEmpty()) return line.text
        val hit = slices.lastOrNull { positionMs >= it.startTimeMs && positionMs < it.endTimeMs }
            ?: slices.lastOrNull { positionMs >= it.startTimeMs }
            ?: slices.first()
        return hit.text.trim().ifEmpty { line.text }
    }
}
