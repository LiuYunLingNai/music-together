package io.github.yueby.musictogether.lyrics

import io.github.yueby.musictogether.model.LyricLine
import io.github.yueby.musictogether.model.LyricRuby
import io.github.yueby.musictogether.model.LyricWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AmllLyricsEngineTest {
    @Test
    fun seekOverridesFastLinesAndOutroOnlyForTheJump() {
        val seek = amllLineSpringParameters(300, 200, stabilize = false, isSeeking = true)
        assertEquals(90f, seek.stiffness, 0f)
        assertEquals(15f, seek.damping, 0f)
        assertEquals(seek, amllLineSpringParameters(300, 200, false, pastLastLine = true, isSeeking = true))
        assertEquals(140f, amllLineSpringParameters(300, 200, false, pastLastLine = true).stiffness, 0f)
    }

    @Test
    fun keepsOriginalLineTimingWhenAmllAdvanceIsDisabled() {
        val groups = prepareAmllLyricGroups(
            input = listOf(
                line(listOf(word("first", 1_000, 2_000)), 1_000, 2_000),
                line(listOf(word("second", 2_000, 3_000)), 2_000, 3_000),
            ),
            tryAdvanceStartTime = false,
        )

        assertEquals(listOf(1_000L, 2_000L), groups.map { it.startTimeMs })
    }

    @Test
    fun optimizesAndGroupsFollowingBackgroundLineLikeAmll() {
        val main = line(
            words = listOf(word("主", 2_000, 3_000)),
            start = 1_800,
            end = 3_000,
        )
        val background = line(
            words = listOf(word("和", 1_700, 3_200)),
            start = 1_700,
            end = 3_200,
            background = true,
        )

        val group = prepareAmllLyricGroups(listOf(main, background)).single()

        assertNotNull(group.background)
        assertEquals(1_100L, group.startTimeMs)
        assertEquals(3_200L, group.endTimeMs)
        assertEquals(group.startTimeMs, group.background?.startTimeMs)
        assertEquals(group.endTimeMs, group.background?.endTimeMs)
    }

    @Test
    fun derivesInterludeOnlyWithinAnEligibleGap() {
        val groups = prepareAmllLyricGroups(
            listOf(
                line(listOf(word("前", 1_000, 2_000)), 1_000, 2_000),
                line(listOf(word("后", 7_000, 8_000)), 7_000, 8_000, duet = true),
            ),
        )

        val interlude = findAmllInterlude(
            groups = groups,
            currentTimeMs = 3_000,
            currentGroupIndex = 0,
        )

        assertNotNull(interlude)
        assertEquals(2_000L, interlude?.startTimeMs)
        assertEquals(6_150L, interlude?.endTimeMs)
        assertTrue(interlude?.isNextDuet == true)
        assertEquals(
            null,
            findAmllInterlude(groups, currentTimeMs = 6_500, currentGroupIndex = 0),
        )
    }

    @Test
    fun chunksCjkByGraphemeAndKeepsLatinFragmentsTogether() {
        val chunks = chunkAmllWords(
            line(
                words = listOf(
                    word("你好", 1_000, 2_000),
                    word(" ", 2_000, 2_000),
                    word("good", 2_000, 2_400),
                    word("bye", 2_400, 3_000),
                ),
                start = 1_000,
                end = 3_000,
            ),
        )

        assertEquals(listOf("你", "好", " ", "goodbye"), chunks.map { it.text })
        assertEquals(2, chunks.last().words.size)
    }

    @Test
    fun emphasizesLongWordsButNotShortSingleLatinGlyphs() {
        assertTrue(shouldAmllEmphasize(word("长", 0, 1_100)))
        assertTrue(shouldAmllEmphasize(word("hold", 0, 1_100)))
        assertFalse(shouldAmllEmphasize(word("a", 0, 1_100)))
        assertFalse(shouldAmllEmphasize(word("short", 0, 900)))
    }

    @Test
    fun usesAmllDynamicProgrammingForBalancedBreaks() {
        val breaks = calculateAmllBalancedBreaks(
            children = listOf(
                AmllMeasuredChunk(40.0, "A", false),
                AmllMeasuredChunk(10.0, " ", true),
                AmllMeasuredChunk(40.0, "B", false),
                AmllMeasuredChunk(10.0, " ", true),
                AmllMeasuredChunk(40.0, "C", false),
            ),
            containerWidth = 90.0,
        )

        assertEquals(listOf(2), breaks)
    }

    @Test
    fun endOfLyricsUsesMediumSpringUnlessStabilizing() {
        val end = amllLineSpringParameters(9_000L, 8_000L, stabilize = false, pastLastLine = true)
        assertEquals(140f, end.stiffness, 0.001f)
        assertEquals(22f, end.damping, 0.001f)
        assertEquals(
            amllLineSpringParameters(9_000L, 8_000L, stabilize = true),
            amllLineSpringParameters(9_000L, 8_000L, stabilize = true, pastLastLine = true),
        )
    }

    @Test
    fun usesAmllAdaptiveLineSpringProfiles() {
        val rapid = amllLineSpringParameters(
            currentStartTimeMs = 1_100,
            previousStartTimeMs = 1_000,
            stabilize = false,
        )
        val relaxed = amllLineSpringParameters(
            currentStartTimeMs = 1_800,
            previousStartTimeMs = 1_000,
            stabilize = false,
        )
        val seeking = amllLineSpringParameters(
            currentStartTimeMs = 1_800,
            previousStartTimeMs = 1_000,
            stabilize = true,
        )

        assertEquals(220f, rapid.stiffness, 0.001f)
        assertEquals(170f, relaxed.stiffness, 0.001f)
        assertEquals(244.444f, rapid.composeStiffness, 0.001f)
        assertEquals(1f, rapid.dampingRatio, 0.001f)
        assertEquals(90f, seeking.stiffness, 0.001f)
        assertEquals(100f, seeking.composeStiffness, 0.001f)
        assertEquals(15f, seeking.damping, 0.001f)
    }

    @Test
    fun keepsLatinWhitespaceAsAnIndependentLayoutChunk() {
        val chunks = chunkAmllWords(
            line(
                words = listOf(
                    word("something ", 1_000, 1_600),
                    word("left ", 1_600, 2_000),
                    word("to lose", 2_000, 2_800),
                ),
                start = 1_000,
                end = 2_800,
            ),
        )

        assertEquals(
            listOf("something", " ", "left", " ", "to", " ", "lose"),
            chunks.map(AmllWordChunk::text),
        )
    }

    @Test
    fun matchesAmllHalfHeightMaskTravel() {
        val middle = amllMaskBoundaries(
            progress = 0.5f,
            width = 100f,
            height = 100f,
        )

        assertEquals(0.25f, middle.brightEndFraction, 0.0001f)
        assertEquals(0.75f, middle.fadeEndFraction, 0.0001f)
        assertEquals(
            0.5f,
            amllMaskAlphaAt(0.5f, 0.5f, width = 100f, height = 100f),
            0.0001f,
        )
        assertEquals(0f, amllMaskAlphaAt(0f, 0f, 100f, 100f), 0.0001f)
        assertEquals(1f, amllMaskAlphaAt(1f, 1f, 100f, 100f), 0.0001f)
    }

    @Test
    fun emphasisEasingPeaksAtAmllMidpoint() {
        assertEquals(0f, amllEmphasisEasing(0f), 0.0001f)
        assertEquals(1f, amllEmphasisEasing(0.5f), 0.0001f)
        assertEquals(0f, amllEmphasisEasing(1f), 0.0001f)
    }

    @Test
    fun releasesEveryEmphasisTransformWhenLineBecomesInactive() {
        assertEquals(0.8f, amllReleasedEffectProgress(0.8f, 1f), 0.0001f)
        assertEquals(0.4f, amllReleasedEffectProgress(0.8f, 0.5f), 0.0001f)
        assertEquals(0f, amllReleasedEffectProgress(0.8f, 0f), 0.0001f)
    }

    @Test
    fun rubyTimingDrivesTheParentWordMask() {
        val word = LyricWord(
            text = "空",
            startTimeMs = 1_000,
            endTimeMs = 3_000,
            ruby = listOf(
                LyricRuby("そ", 1_000, 1_500),
                LyricRuby("ら", 2_000, 3_000),
            ),
        )

        assertEquals(0.25f, amllWordProgress(word, 1_250f), 0.0001f)
        assertEquals(0.5f, amllWordProgress(word, 1_750f), 0.0001f)
        assertEquals(0.75f, amllWordProgress(word, 2_500f), 0.0001f)
    }

    @Test
    fun continuousMaskCarriesTheFadeAcrossWordsAndTimestampGaps() {
        val words = listOf(
            word("one", 1_000, 2_000),
            word("two", 2_500, 3_500),
        )
        val widths = listOf(100f, 100f)
        val heights = listOf(40f, 40f)

        val atFirstEnd = amllContinuousWordMaskProgresses(
            words,
            widths,
            heights,
            positionMs = 2_000f,
        )
        val duringGap = amllContinuousWordMaskProgresses(
            words,
            widths,
            heights,
            positionMs = 2_250f,
        )
        val atSecondStart = amllContinuousWordMaskProgresses(
            words,
            widths,
            heights,
            positionMs = 2_500f,
        )

        assertEquals(11f / 12f, atFirstEnd[0], 0.0001f)
        assertEquals(1f / 12f, atFirstEnd[1], 0.0001f)
        assertEquals(atFirstEnd[0], duringGap[0], 0.0001f)
        assertEquals(atFirstEnd[1], duringGap[1], 0.0001f)
        assertEquals(duringGap[0], atSecondStart[0], 0.0001f)
        assertEquals(duringGap[1], atSecondStart[1], 0.0001f)

        val atLineEnd = amllContinuousWordMaskProgresses(
            words,
            widths,
            heights,
            positionMs = 3_500f,
        )
        assertEquals(1f, atLineEnd[0], 0.0001f)
        assertEquals(1f, atLineEnd[1], 0.0001f)
    }

    @Test
    fun continuousMaskRetainsRubyWeightedTiming() {
        val rubyWord = LyricWord(
            text = "空",
            startTimeMs = 1_000,
            endTimeMs = 3_000,
            ruby = listOf(
                LyricRuby("そ", 1_000, 1_500),
                LyricRuby("ら", 2_000, 3_000),
            ),
        )

        val progresses = amllContinuousWordMaskProgresses(
            words = listOf(rubyWord, word("next", 3_000, 4_000)),
            widthsPx = listOf(100f, 100f),
            heightsPx = listOf(40f, 40f),
            positionMs = 1_750f,
        )

        assertEquals(0.375f, progresses[0], 0.0001f)
        assertEquals(0f, progresses[1], 0.0001f)
    }

    @Test
    fun continuousMaskAccountsForEmphasisDrawingHeadroom() {
        val progresses = amllContinuousWordMaskProgresses(
            words = listOf(
                word("long", 1_000, 2_000),
                word("next", 2_500, 3_500),
            ),
            widthsPx = listOf(100f, 100f),
            heightsPx = listOf(40f, 40f),
            positionMs = 2_000f,
            horizontalPaddingsPx = listOf(40f, 0f),
        )

        assertEquals(0.75f, progresses[0], 0.0001f)
        assertEquals(1f / 12f, progresses[1], 0.0001f)
    }

    @Test
    fun buildsStableInterludeSlotsIndependentlyFromPlaybackTime() {
        val groups = listOf(
            AmllLyricGroup(line(listOf(word("first", 1_000, 2_000)), 1_000, 2_000)),
            AmllLyricGroup(line(listOf(word("second", 7_000, 8_000)), 7_000, 8_000)),
            AmllLyricGroup(
                line(
                    words = listOf(word("third", 14_000, 15_000)),
                    start = 14_000,
                    end = 15_000,
                    duet = true,
                ),
            ),
        )

        val interludes = buildAmllInterludes(groups)

        assertEquals(2, interludes.size)
        assertEquals(0, interludes[0].anchorGroupIndex)
        assertEquals(2_000L, interludes[0].startTimeMs)
        assertEquals(6_750L, interludes[0].endTimeMs)
        assertEquals(1, interludes[1].anchorGroupIndex)
        assertEquals(true, interludes[1].isNextDuet)
        assertEquals(interludes[0], findActiveAmllInterlude(interludes, 3_000))
        assertEquals(null, findActiveAmllInterlude(interludes, 6_730))
    }

    @Test
    fun rubyWordRemainsOneTimedLayoutChunk() {
        val rubyWord = LyricWord(
            text = "空",
            startTimeMs = 1_000,
            endTimeMs = 2_000,
            ruby = listOf(LyricRuby("そら", 1_000, 2_000)),
        )

        val chunks = chunkAmllWords(
            line(
                words = listOf(rubyWord),
                start = 1_000,
                end = 2_000,
            ),
        )

        assertEquals(1, chunks.size)
        assertEquals(listOf(rubyWord), chunks.single().words)
    }

    @Test
    fun breaksAfterTrailingSpaceFollowingPunctuationInsteadOfStartingNextLineWithSpace() {
        val english = listOf(
            AmllMeasuredChunk(35.0, "Hello,", false),
            AmllMeasuredChunk(8.0, " ", true),
            AmllMeasuredChunk(35.0, "world,", false),
            AmllMeasuredChunk(8.0, " ", true),
            AmllMeasuredChunk(40.0, "again", false),
        )
        assertEquals(listOf(2), calculateAmllBalancedBreaks(english, containerWidth = 90.0))

        val cjkWithSpace = listOf(
            AmllMeasuredChunk(20.0, "你", false),
            AmllMeasuredChunk(20.0, "好", false),
            AmllMeasuredChunk(16.0, "，", false),
            AmllMeasuredChunk(8.0, " ", true),
            AmllMeasuredChunk(20.0, "世", false),
            AmllMeasuredChunk(20.0, "界", false),
        )
        assertEquals(listOf(4), calculateAmllBalancedBreaks(cjkWithSpace, containerWidth = 72.0))
    }

    @Test
    fun splitsSurroundingWhitespaceOutOfRubyWords() {
        val rubyWord = LyricWord(
            text = " 空 ",
            startTimeMs = 1_000,
            endTimeMs = 2_000,
            ruby = listOf(LyricRuby("そら", 1_000, 2_000)),
        )
        val chunks = chunkAmllWords(line(listOf(rubyWord), start = 1_000, end = 2_000))
        assertEquals(listOf(" ", "空", " "), chunks.map { it.text })
    }

    @Test
    fun introInterludeStartsWithoutEnterHold() {
        val intro = AmllInterlude(anchorGroupIndex = -1, startTimeMs = 0L, endTimeMs = 6_000L, isNextDuet = false)
        val visual = io.github.yueby.musictogether.ui.player.amllInterludeVisualState(intro, positionMs = 120f)
        assertTrue(visual.scale > 0f)
        assertTrue(visual.dotAlphas.any { it > 0f })
    }

    @Test
    fun isAmllCjkExcludesKoreanSyllablesAndIndicScripts() {
        assertTrue(isAmllCjk("你好"))
        assertTrue(isAmllCjk("そら"))
        assertTrue(isAmllCjk("カタカナ"))
        org.junit.Assert.assertFalse(isAmllCjk("안녕"))
        org.junit.Assert.assertFalse(isAmllCjk("नमस्ते"))
    }

    private fun word(
        text: String,
        start: Long,
        end: Long,
    ) = LyricWord(text, start, end)

    private fun line(
        words: List<LyricWord>,
        start: Long,
        end: Long,
        background: Boolean = false,
        duet: Boolean = false,
    ) = LyricLine(
        words = words,
        startTimeMs = start,
        endTimeMs = end,
        isBackground = background,
        isDuet = duet,
    )
}
