package io.github.yueby.musictogether.lyrics

import io.github.yueby.musictogether.model.LyricLine
import io.github.yueby.musictogether.model.LyricWord
import kotlin.math.abs

/** Result of checking whether a donor lyric list aligns with a primary lyric track. */
data class LyricOverlayMatch(
    val accepted: Boolean,
    val coverage: Double,
    val medianOffsetMs: Long,
    val medianResidualMs: Long,
    val matchedPairs: Map<Int, Int>,
)

/**
 * Validates and overlays missing word-by-word timing, translations, and romanizations
 * from a donor lyric source onto a primary lyric list without replacing primary text
 * or line-level timestamps.
 */
object LyricOverlayMerger {
    private const val MinCoverage = 0.65
    private const val MaxAbsOffsetMs = 2_500L
    private const val MaxMedianResidualMs = 1_200L
    private const val MaxLineDeltaMs = 1_800L

    private val stripRegex = Regex("""[\s\p{P}\p{S}]+""")

    fun normalizeLine(text: String): String =
        text.lowercase().replace(stripRegex, "")

    fun evaluateMatch(
        primary: List<LyricLine>,
        donor: List<LyricLine>,
    ): LyricOverlayMatch {
        if (primary.isEmpty() || donor.isEmpty()) {
            return LyricOverlayMatch(false, 0.0, 0L, Long.MAX_VALUE, emptyMap())
        }
        val donorByText = HashMap<String, MutableList<Int>>()
        donor.forEachIndexed { index, line ->
            val key = normalizeLine(line.text)
            if (key.isNotEmpty()) donorByText.getOrPut(key) { mutableListOf() }.add(index)
        }

        val usedDonor = mutableSetOf<Int>()
        val matched = linkedMapOf<Int, Int>()
        val deltas = mutableListOf<Long>()
        var totalPrimaryWeight = 0
        var matchedWeight = 0

        primary.forEachIndexed { pIdx, pLine ->
            val key = normalizeLine(pLine.text)
            if (key.isEmpty()) return@forEachIndexed
            totalPrimaryWeight += key.length
            val candidates = donorByText[key]?.filter { it !in usedDonor }.orEmpty()
            val bestDonorIdx = candidates.minByOrNull { abs(donor[it].startTimeMs - pLine.startTimeMs) }
                ?: return@forEachIndexed
            usedDonor += bestDonorIdx
            matched[pIdx] = bestDonorIdx
            deltas += donor[bestDonorIdx].startTimeMs - pLine.startTimeMs
            matchedWeight += key.length
        }

        if (totalPrimaryWeight == 0 || matched.isEmpty()) {
            return LyricOverlayMatch(false, 0.0, 0L, Long.MAX_VALUE, emptyMap())
        }
        val coverage = matchedWeight.toDouble() / totalPrimaryWeight
        val sortedDeltas = deltas.sorted()
        val medianOffset = sortedDeltas[sortedDeltas.size / 2]
        val residuals = deltas.map { abs(it - medianOffset) }.sorted()
        val medianResidual = residuals[residuals.size / 2]

        val accepted = coverage >= MinCoverage &&
            abs(medianOffset) <= MaxAbsOffsetMs &&
            medianResidual <= MaxMedianResidualMs

        return LyricOverlayMatch(accepted, coverage, medianOffset, medianResidual, matched)
    }

    fun overlay(
        primary: List<LyricLine>,
        donor: List<LyricLine>,
    ): List<LyricLine> {
        val match = evaluateMatch(primary, donor)
        if (!match.accepted) return primary

        val offset = match.medianOffsetMs
        return primary.mapIndexed { pIdx, pLine ->
            val dIdx = match.matchedPairs[pIdx] ?: return@mapIndexed pLine
            val dLine = donor[dIdx]
            val lineDelta = abs((dLine.startTimeMs - offset) - pLine.startTimeMs)
            if (lineDelta > MaxLineDeltaMs) return@mapIndexed pLine

            val mergedWords = if (
                pLine.words.size <= 1 &&
                dLine.words.size > 1 &&
                dLine.text == pLine.text
            ) {
                dLine.words.map { w ->
                    val s = (w.startTimeMs - offset).coerceIn(pLine.startTimeMs, pLine.endTimeMs)
                    val e = (w.endTimeMs - offset).coerceIn(s, pLine.endTimeMs)
                    LyricWord(
                        text = w.text,
                        startTimeMs = s,
                        endTimeMs = e,
                        romanText = w.romanText,
                        ruby = w.ruby,
                    )
                }
            } else pLine.words

            val mergedTranslation = pLine.translatedLyric.ifBlank { dLine.translatedLyric }
            val mergedRoman = pLine.romanLyric.ifBlank { dLine.romanLyric }

            if (mergedWords === pLine.words &&
                mergedTranslation == pLine.translatedLyric &&
                mergedRoman == pLine.romanLyric
            ) {
                pLine
            } else {
                pLine.copy(
                    words = mergedWords,
                    translatedLyric = mergedTranslation,
                    romanLyric = mergedRoman,
                )
            }
        }
    }
}
