package io.github.yueby.musictogether.ui

import io.github.yueby.musictogether.model.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class CoverImageRequestTest {
    private fun track(id: String, cover: String) = Track(
        id = id,
        title = id,
        artist = emptyList(),
        album = "",
        duration = 180.0,
        cover = cover,
        source = "netease",
        sourceId = id,
        urlId = id,
    )

    @Test
    fun nextTrackCoverUrls_returnsDistinctNonBlankUpcomingCoversUpToLimit() {
        val queue = listOf(
            track("1", "https://example.com/1.jpg"),
            track("2", ""),
            track("3", "https://example.com/3.jpg"),
            track("4", "https://example.com/3.jpg"),
            track("5", "https://example.com/5.jpg"),
            track("6", "https://example.com/6.jpg"),
        )
        assertEquals(
            listOf("https://example.com/3.jpg", "https://example.com/5.jpg"),
            nextTrackCoverUrls(queue, "1"),
        )
        assertEquals(emptyList<String>(), nextTrackCoverUrls(queue, "missing"))
        assertEquals(emptyList<String>(), nextTrackCoverUrls(queue, null))
        assertEquals(emptyList<String>(), nextTrackCoverUrls(queue, "6"))
    }
}
