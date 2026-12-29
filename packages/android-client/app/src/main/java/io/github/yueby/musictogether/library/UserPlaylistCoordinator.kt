package io.github.yueby.musictogether.library

import io.github.yueby.musictogether.logging.AppLogger
import io.github.yueby.musictogether.model.Track
import io.github.yueby.musictogether.model.UserPlaylist
import io.github.yueby.musictogether.model.UserPlaylistAccess
import io.github.yueby.musictogether.model.UserPlaylistDetailState
import io.github.yueby.musictogether.model.UserPlaylistsState
import io.github.yueby.musictogether.network.ApiException
import io.github.yueby.musictogether.network.MusicTogetherApi
import io.github.yueby.musictogether.network.ServerAddress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class UserPlaylistOwner(val server: ServerAddress, val key: String, val hasPassword: Boolean)

private data class MutationResult(val message: String? = null, val isError: Boolean = false, val success: Boolean = true)

internal class UserPlaylistCoordinator(
    private val api: MusicTogetherApi,
    private val scope: CoroutineScope,
    private val owner: () -> UserPlaylistOwner?,
    private val notify: (message: String, isError: Boolean) -> Unit,
) {
    private val _state = MutableStateFlow(UserPlaylistsState())
    val state: StateFlow<UserPlaylistsState> = _state.asStateFlow()

    private var listJob: Job? = null
    private var detailJob: Job? = null
    private var mutationJob: Job? = null

    fun ensureLoaded(force: Boolean = false) {
        val current = owner()
        if (current == null) {
            listJob?.cancel()
            detailJob?.cancel()
            _state.update {
                it.copy(loading = false, loaded = false, error = "请先连接服务器并登录账号")
            }
            return
        }
        syncOwner(current)
        if (!current.hasPassword) {
            listJob?.cancel()
            _state.update { it.copy(access = UserPlaylistAccess.RequiresPassword, loaded = true, loading = false, error = null) }
            return
        }
        val snapshot = _state.value
        if (snapshot.loading || (!force && snapshot.loaded && snapshot.error == null)) return
        _state.update { it.copy(loading = true, error = null) }
        listJob = scope.launch {
            runCatching { api.userPlaylists(current.server) }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    if (!sameOwner(current)) return@onFailure
                    AppLogger.warn("UserPlaylist", "list failed: ${error.message}")
                    _state.update {
                        it.copy(
                            loading = false,
                            loaded = true,
                            access = if (error.isAccountRequired()) UserPlaylistAccess.RequiresPassword else it.access,
                            error = if (error.isAccountRequired()) null else error.message ?: "歌单加载失败",
                        )
                    }
                }
                .onSuccess { playlists ->
                    if (!sameOwner(current)) return@onSuccess
                    _state.update {
                        it.copy(
                            access = UserPlaylistAccess.Available,
                            playlists = playlists,
                            loading = false,
                            loaded = true,
                            error = null,
                        )
                    }
                }
        }
    }

    fun create(
        name: String,
        initialTracks: List<Track> = emptyList(),
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        val current = requireOwner("新建歌单失败", onError) ?: return
        mutate(current, "新建歌单失败", onSuccess, onError) {
            val created = api.createUserPlaylist(current.server, name.trim())
            if (!sameOwner(current)) return@mutate MutationResult()
            _state.update { it.copy(playlists = listOf(created) + it.playlists.filterNot { p -> p.id == created.id }) }
            if (initialTracks.isEmpty()) {
                return@mutate MutationResult("已创建歌单「${created.name}」")
            }
            runCatching { api.addUserPlaylistTracks(current.server, created.id, initialTracks) }
                .fold(
                    onSuccess = { added ->
                        if (sameOwner(current)) refreshAfterChange(current, created.id)
                        MutationResult(
                            if (added > 0) "已创建歌单「${created.name}」并添加 $added 首" else "已创建歌单「${created.name}」",
                        )
                    },
                    onFailure = { error ->
                        if (error is CancellationException) throw error
                        AppLogger.warn("UserPlaylist", "add tracks after create failed: ${error.message}")
                        val detail = error.message ?: "添加歌曲失败"
                        if (sameOwner(current)) refreshAfterChange(current, created.id)
                        MutationResult(
                            message = "已创建歌单「${created.name}」，但添加歌曲失败：$detail",
                            isError = true,
                            success = false,
                        )
                    },
                )
        }
    }

    fun rename(id: String, name: String, onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) {
        val current = requireOwner("重命名失败", onError) ?: return
        mutate(current, "重命名失败", onSuccess, onError) {
            val renamed = api.renameUserPlaylist(current.server, id, name.trim())
            if (sameOwner(current)) {
                _state.update { state ->
                    state.copy(
                        playlists = state.playlists.map { if (it.id == id) renamed else it },
                        detail = state.detail?.let { detail ->
                            if (detail.id != id) detail else detail.copy(detail = detail.detail?.copy(playlist = renamed))
                        },
                    )
                }
            }
            MutationResult()
        }
    }

    fun delete(id: String, onDeleted: () -> Unit = {}, onError: (String) -> Unit = {}) {
        val current = requireOwner("删除歌单失败", onError) ?: return
        mutate(current, "删除歌单失败", onSuccess = onDeleted, onError = onError) {
            api.deleteUserPlaylist(current.server, id)
            val removed = _state.value.playlists.firstOrNull { it.id == id }
            if (sameOwner(current)) {
                _state.update { state ->
                    state.copy(
                        playlists = state.playlists.filterNot { it.id == id },
                        detail = state.detail?.takeIf { it.id != id },
                    )
                }
            }
            MutationResult("已删除歌单「${removed?.name ?: ""}」")
        }
    }

    fun addTracks(id: String, tracks: List<Track>, onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) {
        if (tracks.isEmpty()) return
        val current = requireOwner("添加到歌单失败", onError) ?: return
        mutate(current, "添加到歌单失败", onSuccess, onError) {
            val added = api.addUserPlaylistTracks(current.server, id, tracks)
            if (!sameOwner(current)) return@mutate MutationResult()
            val name = _state.value.playlists.firstOrNull { it.id == id }?.name.orEmpty()
            refreshAfterChange(current, id)
            MutationResult(if (added > 0) "已添加 $added 首到「$name」" else "歌曲已在「$name」中")
        }
    }

    fun removeTrack(id: String, track: Track, onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) {
        val current = requireOwner("移出歌单失败", onError) ?: return
        mutate(current, "移出歌单失败", onSuccess, onError) {
            api.removeUserPlaylistTrack(current.server, id, track.id)
            if (sameOwner(current)) {
                _state.update { state ->
                    state.copy(
                        detail = state.detail?.let { detail ->
                            if (detail.id != id) {
                                detail
                            } else {
                                detail.copy(
                                    detail = detail.detail?.let {
                                        it.copy(
                                            tracks = it.tracks.filterNot { item -> item.id == track.id },
                                            playlist = it.playlist.copy(trackCount = (it.playlist.trackCount - 1).coerceAtLeast(0)),
                                        )
                                    },
                                )
                            }
                        },
                        playlists = state.playlists.map {
                            if (it.id == id) it.copy(trackCount = (it.trackCount - 1).coerceAtLeast(0)) else it
                        },
                    )
                }
            }
            MutationResult()
        }
    }

    fun openDetail(id: String) {
        val current = owner()
        if (current == null) {
            detailJob?.cancel()
            _state.update { it.copy(detail = UserPlaylistDetailState(id = id, loading = false, error = "请先连接服务器并登录账号")) }
            return
        }
        syncOwner(current)
        if (!current.hasPassword) {
            detailJob?.cancel()
            _state.update {
                it.copy(
                    access = UserPlaylistAccess.RequiresPassword,
                    loaded = true,
                    loading = false,
                    detail = UserPlaylistDetailState(id = id, loading = false, error = "请先在账号设置中设置密码"),
                )
            }
            return
        }
        detailJob?.cancel()
        _state.update { state ->
            val existing = state.detail?.takeIf { it.id == id }
            state.copy(detail = existing?.copy(loading = true, error = null) ?: UserPlaylistDetailState(id = id, loading = true))
        }
        detailJob = scope.launch { loadDetail(current, id) }
    }

    fun closeDetail() {
        detailJob?.cancel()
        _state.update { it.copy(detail = null) }
    }

    fun reset() {
        listJob?.cancel()
        detailJob?.cancel()
        mutationJob?.cancel()
        _state.value = UserPlaylistsState()
    }

    private suspend fun loadDetail(current: UserPlaylistOwner, id: String) {
        if (sameOwner(current) && _state.value.detail?.id == id) {
            _state.update { it.copy(detail = it.detail?.copy(loading = true, error = null)) }
        }
        runCatching { api.userPlaylist(current.server, id) }
            .onFailure { error ->
                if (error is CancellationException) throw error
                if (!sameOwner(current)) return@onFailure
                _state.update { state ->
                    state.copy(
                        detail = state.detail?.takeIf { it.id == id }?.copy(loading = false, error = error.message ?: "歌单加载失败"),
                    )
                }
            }
            .onSuccess { detail ->
                if (!sameOwner(current)) return@onSuccess
                _state.update { state ->
                    state.copy(
                        detail = state.detail?.takeIf { it.id == id }?.copy(detail = detail, loading = false, error = null),
                        playlists = state.playlists.map { if (it.id == id) detail.playlist else it },
                    )
                }
            }
    }

    private suspend fun refreshAfterChange(current: UserPlaylistOwner, id: String) {
        runCatching { api.userPlaylists(current.server) }
            .onFailure { if (it is CancellationException) throw it }
            .onSuccess { playlists -> if (sameOwner(current)) _state.update { it.copy(playlists = playlists) } }
        if (sameOwner(current) && _state.value.detail?.id == id) loadDetail(current, id)
    }

    private fun mutate(
        current: UserPlaylistOwner,
        failure: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        block: suspend () -> MutationResult,
    ) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        mutationJob = scope.launch {
            var result: MutationResult? = null
            var errorMessage: String? = null
            try {
                result = block()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                errorMessage = error.message ?: failure
                if (sameOwner(current)) {
                    AppLogger.warn("UserPlaylist", "$failure: ${error.message}")
                    notify(errorMessage, true)
                }
            } finally {
                val stillOwner = sameOwner(current)
                if (stillOwner) _state.update { it.copy(busy = false) }
                if (stillOwner) {
                    val outcome = result
                    when {
                        outcome != null -> {
                            outcome.message?.let { notify(it, outcome.isError) }
                            if (outcome.success) onSuccess() else onError(outcome.message ?: failure)
                        }
                        errorMessage != null -> onError(errorMessage)
                    }
                }
            }
        }
    }

    private fun requireOwner(failure: String, onError: (String) -> Unit = {}): UserPlaylistOwner? {
        val current = owner()
        if (current == null) {
            val message = "未连接服务器或账号未登录，请稍后重试"
            notify(message, true)
            onError(message)
            return null
        }
        syncOwner(current)
        if (_state.value.busy) return null
        return current
    }

    private fun syncOwner(current: UserPlaylistOwner) {
        if (_state.value.ownerKey != current.key) {
            listJob?.cancel()
            detailJob?.cancel()
            mutationJob?.cancel()
            _state.value = UserPlaylistsState(ownerKey = current.key)
        }
    }

    private fun sameOwner(current: UserPlaylistOwner): Boolean =
        _state.value.ownerKey == current.key && owner()?.key == current.key

    private fun Throwable.isAccountRequired(): Boolean = this is ApiException && (statusCode == 401 || statusCode == 403)
}
