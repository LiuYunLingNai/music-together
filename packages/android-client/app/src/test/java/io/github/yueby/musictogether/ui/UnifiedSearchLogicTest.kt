package io.github.yueby.musictogether.ui

import io.github.yueby.musictogether.model.Track
import io.github.yueby.musictogether.model.UnifiedSearchGroup
import org.junit.Assert.assertEquals
import org.junit.Test

class UnifiedSearchLogicTest {
    @Test
    fun `distinguishes all failed from partial failure and true no match`() {
        val all = listOf("netease", "tencent", "kugou", "kugou_concept")
        assertEquals(UnifiedSearchEmptyKind.AllFailed, unifiedSearchEmptyKind(0, all))
        assertEquals(
            UnifiedSearchEmptyKind.PartialFailure,
            unifiedSearchEmptyKind(0, listOf("tencent", "kugou")),
        )
        assertEquals(UnifiedSearchEmptyKind.NoMatch, unifiedSearchEmptyKind(0, emptyList()))
        assertEquals(UnifiedSearchEmptyKind.None, unifiedSearchEmptyKind(2, all))
    }

    @Test
    fun `group keys stay stable across reordering and disambiguate versions sharing normalized key`() {
        val original = group(key = "晴天|周杰伦", id = "first", sourceId = "1001")
        val live = group(key = "晴天|周杰伦", id = "live", sourceId = "2002")
        val other = group(key = "七里香|周杰伦", id = "other", sourceId = "3003")

        val keys = unifiedSearchGroupKeys(listOf(other, original, live))
        assertEquals(listOf("七里香|周杰伦:netease:3003", "晴天|周杰伦:netease:1001", "晴天|周杰伦:netease:2002"), keys)
        assertEquals(keys.toSet().size, keys.size)
    }

    private fun group(key: String, id: String, sourceId: String) = UnifiedSearchGroup(
        key = key,
        title = key.substringBefore('|'),
        artist = listOf(key.substringAfter('|')),
        duration = 200.0,
        version = null,
        candidates = listOf(
            Track(
                id = id,
                title = key.substringBefore('|'),
                artist = listOf(key.substringAfter('|')),
                album = "",
                duration = 200.0,
                cover = "",
                source = "netease",
                sourceId = sourceId,
                urlId = sourceId,
            ),
        ),
    )
}
