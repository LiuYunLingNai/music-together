package io.github.yueby.musictogether.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.allowHardware
import io.github.yueby.musictogether.model.Track

internal val coverNetworkHeaders: NetworkHeaders = NetworkHeaders.EMPTY

/** Load the upstream cover directly without leaking the app/server as a referrer. */
@Composable
internal fun rememberCoverImageRequest(url: String?, decodeSize: Int? = null): ImageRequest {
    val context = LocalContext.current
    return remember(context, url, decodeSize) {
        ImageRequest.Builder(context)
            .data(url)
            .httpHeaders(coverNetworkHeaders)
            .apply { decodeSize?.let(::size) }
            .build()
    }
}

/**
 * The player backdrop is intentionally decoded at a tiny software size. It is
 * blurred when rendered, so a full-resolution bitmap would only waste memory
 * and make palette extraction more expensive.
 */
@Composable
internal fun rememberBackdropImageRequest(url: String?): ImageRequest {
    val context = LocalContext.current
    return remember(context, url) {
        ImageRequest.Builder(context)
            .data(url)
            .httpHeaders(coverNetworkHeaders)
            .size(96)
            .allowHardware(false)
            .build()
    }
}

internal fun nextTrackCoverUrls(
    queue: List<Track>,
    currentTrackId: String?,
    limit: Int = 2,
): List<String> {
    if (queue.isEmpty() || currentTrackId == null || limit <= 0) return emptyList()
    val currentIndex = queue.indexOfFirst { it.id == currentTrackId }
    if (currentIndex < 0) return emptyList()
    return queue.drop(currentIndex + 1)
        .mapNotNull { it.cover.takeIf(String::isNotBlank) }
        .distinct()
        .take(limit)
}

@Composable
internal fun PrefetchNextCovers(queue: List<Track>, currentTrackId: String?) {
    val context = LocalContext.current
    val urls = remember(queue, currentTrackId) { nextTrackCoverUrls(queue, currentTrackId) }
    LaunchedEffect(context, urls) {
        val loader = SingletonImageLoader.get(context)
        urls.forEach { url ->
            loader.enqueue(
                ImageRequest.Builder(context)
                    .data(url)
                    .httpHeaders(coverNetworkHeaders)
                    .build(),
            )
            loader.enqueue(
                ImageRequest.Builder(context)
                    .data(url)
                    .httpHeaders(coverNetworkHeaders)
                    .size(96)
                    .allowHardware(false)
                    .build(),
            )
        }
    }
}
