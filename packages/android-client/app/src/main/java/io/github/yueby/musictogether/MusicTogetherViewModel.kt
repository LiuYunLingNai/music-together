package io.github.yueby.musictogether

import kotlinx.coroutines.flow.update
import io.github.yueby.musictogether.catalog.HotSongsState
import io.github.yueby.musictogether.catalog.HotSongsCoordinator
import io.github.yueby.musictogether.model.UserPlaylistsState
import io.github.yueby.musictogether.library.UserPlaylistOwner
import io.github.yueby.musictogether.library.UserPlaylistCoordinator
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.yueby.musictogether.account.AccountCoordinator
import io.github.yueby.musictogether.account.PlatformPreferenceCoordinator
import io.github.yueby.musictogether.logging.AppLogger
import io.github.yueby.musictogether.lyrics.LyricsParser
import io.github.yueby.musictogether.lyrics.enrichLyricLines
import io.github.yueby.musictogether.lyrics.lyricOffsetKey
import io.github.yueby.musictogether.lyrics.needsLyricSupplement
import io.github.yueby.musictogether.lyrics.preferLyricCandidate
import io.github.yueby.musictogether.catalog.CatalogCoordinator
import io.github.yueby.musictogether.model.CatalogState
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.AutomixTransition
import io.github.yueby.musictogether.model.ReplayGainMode
import io.github.yueby.musictogether.player.MediaCacheCoordinator
import io.github.yueby.musictogether.player.MediaCacheSettings
import io.github.yueby.musictogether.model.AudioProxyPolicy
import io.github.yueby.musictogether.model.BilibiliMetadataMatchState
import io.github.yueby.musictogether.model.BilibiliCollectionState
import io.github.yueby.musictogether.model.BottomBarStyle
import io.github.yueby.musictogether.model.ConnectionStatus
import io.github.yueby.musictogether.model.OfflineDownloadState
import io.github.yueby.musictogether.model.OfflineLibraryState
import io.github.yueby.musictogether.model.LyricsState
import io.github.yueby.musictogether.model.MusicDownloadState
import io.github.yueby.musictogether.model.nextChatUnreadCount
import io.github.yueby.musictogether.model.normalized
import io.github.yueby.musictogether.model.PlatformHubState
import io.github.yueby.musictogether.model.PlayerDisplaySettings
import io.github.yueby.musictogether.model.Playlist
import io.github.yueby.musictogether.model.QrLoginState
import io.github.yueby.musictogether.model.PlayState
import io.github.yueby.musictogether.model.PlaybackFailureEvent
import io.github.yueby.musictogether.model.PlaybackFailure
import io.github.yueby.musictogether.model.PlaybackFailureState
import io.github.yueby.musictogether.model.RoomMember
import io.github.yueby.musictogether.model.canModerateRoom
import io.github.yueby.musictogether.model.canKickRoomMember
import io.github.yueby.musictogether.model.visibleRoomMembers
import io.github.yueby.musictogether.model.RoomShareState
import io.github.yueby.musictogether.model.RoomEntryKind
import io.github.yueby.musictogether.model.RoomEntryState
import io.github.yueby.musictogether.model.RoomEntrySurface
import io.github.yueby.musictogether.model.RoomSettingFields
import io.github.yueby.musictogether.model.RoomSettingsSyncState
import io.github.yueby.musictogether.model.begin
import io.github.yueby.musictogether.model.fail
import io.github.yueby.musictogether.model.failed
import io.github.yueby.musictogether.model.isCurrentAttempt
import io.github.yueby.musictogether.model.playlistRequestFailed
import io.github.yueby.musictogether.model.reconcile
import io.github.yueby.musictogether.model.roomEntryAttempt
import io.github.yueby.musictogether.model.shouldJoinOnConnect
import io.github.yueby.musictogether.model.ShareCardSettings
import io.github.yueby.musictogether.model.ServerConnection
import io.github.yueby.musictogether.model.Track
import io.github.yueby.musictogether.model.ThemeMode
import io.github.yueby.musictogether.model.UiNotice
import io.github.yueby.musictogether.model.UpdateDownloadSource
import io.github.yueby.musictogether.model.queueIdentity
import io.github.yueby.musictogether.model.offlineDownloadKey
import io.github.yueby.musictogether.network.AppUpdateService
import io.github.yueby.musictogether.network.ApiException
import io.github.yueby.musictogether.network.DownloadSpeedTracker
import io.github.yueby.musictogether.network.DiscoveryConnectionCoordinator
import io.github.yueby.musictogether.network.Events
import io.github.yueby.musictogether.network.MusicDownloadService
import io.github.yueby.musictogether.network.MusicDownloadStorage
import io.github.yueby.musictogether.network.MusicTogetherApi
import io.github.yueby.musictogether.network.MusicTogetherSocket
import io.github.yueby.musictogether.network.PersistentCookieJar
import io.github.yueby.musictogether.network.PlaybackTarget
import io.github.yueby.musictogether.network.ReconnectBackoff
import io.github.yueby.musictogether.network.RoomJoinTargetParser
import io.github.yueby.musictogether.network.RoomShareLink
import io.github.yueby.musictogether.network.ServerAddress
import io.github.yueby.musictogether.network.ServerCatalog
import io.github.yueby.musictogether.network.SocketEvents
import io.github.yueby.musictogether.network.normalizeSearchKeyword
import io.github.yueby.musictogether.network.stringOrNull
import io.github.yueby.musictogether.network.audioQuality
import io.github.yueby.musictogether.network.mergeTencentRecommendationPages
import io.github.yueby.musictogether.network.musicMimeType
import io.github.yueby.musictogether.network.resolveMusicDownloadDirectory
import io.github.yueby.musictogether.network.shouldRemoveStoredPlatformCredential
import io.github.yueby.musictogether.network.suggestedMusicFileName
import io.github.yueby.musictogether.network.toAutomixTransition
import io.github.yueby.musictogether.network.toChatMessage
import io.github.yueby.musictogether.network.toPlayState
import io.github.yueby.musictogether.network.toPlaybackFailureEvent
import io.github.yueby.musictogether.network.toPlaylist
import io.github.yueby.musictogether.network.toPlatformAuthStatus
import io.github.yueby.musictogether.network.toMyPlatformAuth
import io.github.yueby.musictogether.network.toRoomList
import io.github.yueby.musictogether.network.toRoomState
import io.github.yueby.musictogether.network.toTrack
import io.github.yueby.musictogether.network.toUser
import io.github.yueby.musictogether.network.toVoteState
import io.github.yueby.musictogether.network.toJson
import io.github.yueby.musictogether.notifications.ChatNotificationManager
import io.github.yueby.musictogether.notifications.LyricSurfaceCoordinator
import io.github.yueby.musictogether.offline.OfflineLibrary
import io.github.yueby.musictogether.notifications.MusicDownloadNotificationManager
import io.github.yueby.musictogether.player.ClockSync
import io.github.yueby.musictogether.player.NativePlayer
import io.github.yueby.musictogether.player.PlaybackCommandBridge
import io.github.yueby.musictogether.player.PlaybackRecoveryCoordinator
import io.github.yueby.musictogether.player.PlaybackRecoveryContext
import io.github.yueby.musictogether.player.PlaybackRecoveryKey
import io.github.yueby.musictogether.player.isStalePlaybackAction
import io.github.yueby.musictogether.player.canApplyPlaybackSync
import io.github.yueby.musictogether.player.PlayerUiState
import io.github.yueby.musictogether.player.PlaybackRequestAction
import io.github.yueby.musictogether.player.playbackRequestAction
import io.github.yueby.musictogether.queue.QueueActionTracker
import io.github.yueby.musictogether.queue.loadCompletePlaylist
import io.github.yueby.musictogether.queue.planPlaylistQueueBatches
import io.github.yueby.musictogether.settings.AppPreferences
import io.github.yueby.musictogether.share.ShareCardContent
import io.github.yueby.musictogether.share.ShareCardService
import io.github.yueby.musictogether.share.shareFileName
import io.github.yueby.musictogether.updates.AppUpdateCoordinator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class MusicTogetherViewModel(application: Application) : AndroidViewModel(application), SocketEvents {
    private data class PendingRoomCreation(val name: String, val password: String)
    private data class PlaylistContext(val source: String, val id: String, val roomId: String?)

    private companion object {
        const val QR_EXPIRED = 800
        const val QR_WAITING_SCAN = 801
        const val QR_SUCCESS = 803
        const val MAX_QUEUE_SIZE = 1000
        const val MAX_QUEUE_BATCH_SIZE = 200
        val BILIBILI_METADATA_SOURCES = setOf("netease", "tencent", "kugou", "kugou_concept")
        const val DEFAULT_SERVER_URL = "https://sharemusic.kuro.ltd"
        const val MAX_SERVERS = 10
        const val DEFAULT_SYNC_PACKET_INTERVAL_SECONDS = 3
        const val MIN_SYNC_PACKET_INTERVAL_SECONDS = 1
        const val MAX_SYNC_PACKET_INTERVAL_SECONDS = 60
        const val ROOM_ENTRY_TIMEOUT_MS = 15_000L
        const val ROOM_SETTING_CONFIRM_TIMEOUT_MS = 8_000L
        const val MAX_SHARE_BACKGROUND_BYTES = 24L * 1024L * 1024L
        const val GITHUB_RELEASES_API = "https://api.github.com/repos/LiuYunLingNai/music-together/releases"
        val NETEASE_ROAMING_MODES = setOf(
            "DEFAULT",
            "FAMILIAR",
            "EXPLORE",
            "SCENE_RCMD:EXERCISE",
            "SCENE_RCMD:FOCUS",
            "SCENE_RCMD:NIGHT_EMO",
            "aidj",
        )
    }

    private val appPreferences = AppPreferences(application)
    private val _searchHistory = MutableStateFlow(appPreferences.searchHistory())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()
    private val playbackSyncSettings = appPreferences.loadPlaybackSyncSettings()
    private val initialServerUrls = appPreferences.initialServerUrls(DEFAULT_SERVER_URL)
    private val okHttp = OkHttpClient.Builder()
        .cookieJar(PersistentCookieJar(application))
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()
    private val api = MusicTogetherApi(okHttp)
    private val offlineLibrary = OfflineLibrary(application, okHttp)
    private val initialMusicDownloadDirectory = appPreferences.musicDownloadDirectory()
    private val initialOfflineTracks = offlineLibrary.tracks()
    private val musicDownloads = MusicDownloadService(okHttp)
    private val shareCards = ShareCardService(okHttp)
    private val musicDownloadStorage = MusicDownloadStorage(application)
    private val socket = MusicTogetherSocket(okHttp, this)
    private val chatNotifications = ChatNotificationManager(application)
    private val musicDownloadNotifications = MusicDownloadNotificationManager(application)
    private val clock = ClockSync()
    private val _state = MutableStateFlow(
        AppState(
            serverUrl = initialServerUrls.first(),
            selectedServerUrl = initialServerUrls.first(),
            servers = initialServerUrls.map { ServerConnection(it) },
            nickname = appPreferences.nickname(),
            lyricOffsets = appPreferences.loadLyricOffsets(),
            playbackTempoSyncEnabled = playbackSyncSettings.tempoEnabled,
            playbackHardSeekSyncEnabled = playbackSyncSettings.hardSeekEnabled,
            allowAudioMixing = appPreferences.allowAudioMixing(),
            hapticFeedbackEnabled = appPreferences.hapticFeedbackEnabled(),
            equalizerEnabled = appPreferences.equalizerEnabled(),
            equalizerPreset = appPreferences.equalizerPreset(),
            ttmlLyricsEnabled = appPreferences.ttmlLyricsEnabled(),
            mediaCacheEnabled = appPreferences.mediaCacheEnabled(),
            mediaCacheLimitMb = appPreferences.mediaCacheLimitMb(),
            preloadNextTrack = appPreferences.preloadNextTrack(),
            replayGainMode = appPreferences.replayGainMode(),
            themeMode = appPreferences.themeMode(),
            pureBlackBackground = appPreferences.pureBlackBackground(),
            dynamicColor = appPreferences.dynamicColor(),
            appBlurEnabled = appPreferences.appBlurEnabled(),
            pageGlassEnabled = appPreferences.pageGlassEnabled(),
            bottomBarStyle = appPreferences.bottomBarStyle(),
            glassBottomBar = appPreferences.glassBottomBar(),
            shareCardSettings = appPreferences.shareCardSettings(),
            playerDisplaySettings = appPreferences.playerDisplaySettings(),
            syncPacketIntervalSeconds = appPreferences.syncPacketInterval(
                defaultValue = DEFAULT_SYNC_PACKET_INTERVAL_SECONDS,
                range = MIN_SYNC_PACKET_INTERVAL_SECONDS..MAX_SYNC_PACKET_INTERVAL_SECONDS,
            ),
            updateSource = appPreferences.updateSource(),
            offlineLibrary = OfflineLibraryState(tracks = initialOfflineTracks),
            musicDownloadDirectory = initialMusicDownloadDirectory,
        ),
    )
    val state: StateFlow<AppState> = _state.asStateFlow()
    private val platformPreferences = PlatformPreferenceCoordinator(
        scope = viewModelScope,
        state = { _state.value },
        updateState = { transform -> _state.value = transform(_state.value) },
        emit = socket::emit,
        notice = { setNotice(it, isError = true) },
    )
    private val appUpdates = AppUpdateCoordinator(
        application = application,
        service = AppUpdateService(okHttp),
        scope = viewModelScope,
        state = { _state.value },
        updateState = { transform -> _state.value = transform(_state.value) },
        showNotice = ::showNotice,
    )
    private val playbackRecovery = PlaybackRecoveryCoordinator(
        scope = viewModelScope,
        context = ::playbackRecoveryContext,
        emit = socket::emit,
        onFailure = ::showLocalPlaybackFailure,
        resolveLocal = ::resolveLocalPlayback,
        reloadLocal = ::reloadLocalPlayback,
    )
    private val nativePlayer: NativePlayer = NativePlayer(
        application,
        viewModelScope,
        clock,
        _state.value.playbackTempoSyncEnabled,
        _state.value.playbackHardSeekSyncEnabled,
        ::onTrackEnded,
        ::onNativePlaybackFailure,
        ::onNativePlaybackReady,
        onLocalInterruption = ::onLocalPlaybackInterruption,
    )
    private val mediaCache = MediaCacheCoordinator(
        context = application,
        scope = viewModelScope,
        settings = {
            val state = _state.value
            MediaCacheSettings(state.mediaCacheEnabled, state.preloadNextTrack, state.replayGainMode)
        },
        quality = { _state.value.room?.audioQuality ?: "320" },
        nextTrack = ::predictNextTrack,
        resolve = ::resolveTrackForCache,
        automixRoom = ::automixAnalysisRoom,
        reportProfile = { trackId, profile ->
            socket.emit(Events.PLAYER_TRACK_PROFILE, JSONObject().put("trackId", trackId).put("profile", profile))
        },
    )
    private val accounts = AccountCoordinator(
        application = application,
        api = api,
        preferences = appPreferences,
        scope = viewModelScope,
        state = { _state.value },
        updateState = { transform -> _state.value = transform(_state.value) },
        activeServer = { activeServer },
        desiredRoomId = { desiredRoomId },
        clearIdentityBoundState = ::clearIdentityBoundClientState,
        reconnect = ::reconnectSocket,
        prepareLogout = {
            desiredRoomId = null
            desiredRoomPassword = null
            nativePlayer.stop()
        },
        applyAudioProxyPolicy = ::applyAudioProxyPolicy,
        showNotice = ::showNotice,
        setError = ::setError,
    )
    val playerState: StateFlow<PlayerUiState> = nativePlayer.state
    private val lyricSurfaces = LyricSurfaceCoordinator(application, _state, playerState, viewModelScope)
    private val catalog = CatalogCoordinator(api, viewModelScope) { activeServer }
    val catalogState: StateFlow<CatalogState> = catalog.state
    private val userPlaylists = UserPlaylistCoordinator(
        api = api,
        scope = viewModelScope,
        owner = {
            val server = activeServer
            val userId = _state.value.userId
            if (server == null || userId == null) {
                null
            } else {
                val hasPassword = _state.value.accountProfile?.hasPassword == true
                UserPlaylistOwner(server, "${server.displayUrl}|$userId|$hasPassword", hasPassword)
            }
        },
        notify = { message, isError -> setNotice(message, isError) },
    )
    val userPlaylistState: StateFlow<UserPlaylistsState> = userPlaylists.state
    private val hotSongs = HotSongsCoordinator(api, viewModelScope) {
        val server = activeServer
        val roomId = _state.value.room?.id
        if (server == null || roomId == null) null else server to roomId
    }
    val hotSongsState: StateFlow<HotSongsState> = hotSongs.state
    private val _likeState = MutableStateFlow<TrackLikeState?>(null)
    val likeState: StateFlow<TrackLikeState?> = _likeState.asStateFlow()
    private var likeJob: Job? = null
    private val _dynamicCover = MutableStateFlow<DynamicCoverState?>(null)
    val dynamicCover: StateFlow<DynamicCoverState?> = _dynamicCover.asStateFlow()
    private var dynamicCoverJob: Job? = null
    private val _sleepTimer = MutableStateFlow(SleepTimerState())
    val sleepTimer: StateFlow<SleepTimerState> = _sleepTimer.asStateFlow()
    private var sleepTimerJob: Job? = null

    private var activeServer: ServerAddress? = null
    private val offlineDownloadJobs = mutableMapOf<String, Job>()
    private var shareCardJob: Job? = null
    private val discovery = DiscoveryConnectionCoordinator(
        okHttp = okHttp,
        api = api,
        scope = viewModelScope,
        activeServer = { activeServer },
        servers = { _state.value.servers },
        updateServer = ::updateServerConnection,
    )
    private var socketServerUrl: String? = null
    private var desiredRoomId: String? = null
    private var desiredRoomPassword: String? = null
    private var pendingRoomCreation: PendingRoomCreation? = null
    private var shouldReconnect = false
    private var reconnectJob: Job? = null
    private val reconnectBackoff = ReconnectBackoff()
    private var clockJob: Job? = null
    private var bilibiliMetadataSearchJob: Job? = null
    private var bilibiliCollectionJob: Job? = null
    private var syncJob: Job? = null
    private var localResumeJob: Job? = null
    private var localResumeRequestedAt = 0L
    private var localRecoverySerial = 0L
    private var lyricJob: Job? = null
    private val lyricCache = linkedMapOf<String, Pair<Long, LyricsState>>()
    private var searchJob: Job? = null
    private var recommendationsJob: Job? = null
    private var downloadOptionsJob: Job? = null
    private var musicDownloadJob: Job? = null
    private var musicDownloadGeneration = 0L
    private var qrPollJob: Job? = null
    private var qrCloseJob: Job? = null
    private var playlistJob: Job? = null
    private var playlistAddAllJob: Job? = null
    private var playlistContext: PlaylistContext? = null
    private var restoredAuthRoomId: String? = null
    private var appInForeground = false
    private var chatVisible = false
    private var lastRtt: Long? = null
    private var waitingForJoinRoomState = false
    private var waitingForCreateRoom = false
    private var roomEntryAttemptId = 0L
    private var roomEntryTimeoutJob: Job? = null
    private var roomEntryNotifyGlobally = false
    private val roomSettingTimeoutJobs = mutableMapOf<String, Job>()
    private var recoveredTrackId: String? = null
    private var pendingPlaybackFailure: PlaybackFailureEvent? = null
    private val queueActions = QueueActionTracker()
    private val autoRestoringPlatforms = mutableSetOf<String>()
    private val loadedPlaylistPlatforms = mutableSetOf<String>()
    private var platformStatusProbeJob: Job? = null
    private val platformPlaylistJobs = mutableMapOf<String, Job>()
    private val supportedPlatforms = listOf("netease", "tencent", "kugou", "kugou_concept", "bilibili")

    init {
        PlaybackCommandBridge.setAudioFocusEnabled(!_state.value.allowAudioMixing)
        PlaybackCommandBridge.setEqualizer(_state.value.equalizerEnabled, _state.value.equalizerPreset)
        PlaybackCommandBridge.listener = object : PlaybackCommandBridge.Listener {
            override fun onTogglePlayback() = this@MusicTogetherViewModel.togglePlayback()
            override fun onNext() = this@MusicTogetherViewModel.next()
            override fun onPrevious() = this@MusicTogetherViewModel.previous()
            override fun onPlaybackRequested(playing: Boolean) = requestPlayback(playing)
            override fun onSeek(trackId: String, seconds: Double) = seekTrack(seconds, trackId)
        }
        viewModelScope.launch {
            val tracks = withContext(Dispatchers.IO) {
                offlineLibrary.importPublicDownloads(initialMusicDownloadDirectory)
            }
            updateOfflineLibrary { it.copy(tracks = tracks) }
        }
        checkForAppUpdate(silent = true)
        if (_state.value.serverUrl.isNotBlank()) connect()
    }

    fun updateServerUrl(value: String) {
        _state.value = _state.value.copy(serverUrl = value)
    }

    fun updateNickname(value: String) {
        val safe = value.take(40)
        appPreferences.setNickname(safe)
        _state.value = _state.value.copy(nickname = safe)
    }

    fun refreshAccount(showError: Boolean = true) = accounts.refresh(showError)

    fun saveNickname() = accounts.saveNickname()

    fun uploadAvatar(uri: Uri) = accounts.uploadAvatar(uri)

    fun setInitialPassword(password: String) = accounts.setInitialPassword(password)

    fun updateAccountId(accountId: String, currentPassword: String?) =
        accounts.updateAccountId(accountId, currentPassword)

    fun loginIdentity(accountId: String, password: String) = accounts.login(accountId, password)

    fun logoutIdentity() = accounts.logout()

    fun loadAdminData() = accounts.loadAdminData()

    fun deleteAdminUser(userId: String) = accounts.deleteAdminUser(userId)

    fun resetAdminPassword(userId: String, password: String) =
        accounts.resetAdminPassword(userId, password)

    fun dissolveAdminRoom(roomId: String) = accounts.dissolveAdminRoom(roomId)

    fun updateKugouForceProxy(enabled: Boolean) = accounts.updateKugouForceProxy(enabled)

    fun updateRoomAudioQuality(quality: String): Boolean {
        val value: Any = quality.toIntOrNull() ?: quality
        return sendRoomSetting(
            RoomSettingFields.AUDIO_QUALITY,
            quality,
            JSONObject().put("audioQuality", value),
        )
    }

    fun updateRoomHidden(hidden: Boolean): Boolean =
        sendRoomSetting(RoomSettingFields.HIDDEN, hidden.toString(), JSONObject().put("hidden", hidden))

    fun updateRoomPermanent(permanent: Boolean): Boolean =
        sendRoomSetting(RoomSettingFields.PERMANENT, permanent.toString(), JSONObject().put("permanent", permanent))

    fun updateTemporaryAdminTrackRemoval(enabled: Boolean): Boolean = sendRoomSetting(
        RoomSettingFields.TEMP_ADMIN_TRACK_REMOVAL,
        enabled.toString(),
        JSONObject().put("allowTemporaryAdminTrackRemoval", enabled),
    )

    fun updateTemporaryAdminQueueClear(enabled: Boolean): Boolean = sendRoomSetting(
        RoomSettingFields.TEMP_ADMIN_QUEUE_CLEAR,
        enabled.toString(),
        JSONObject().put("allowTemporaryAdminQueueClear", enabled),
    )

    fun updateRoamingEnabled(enabled: Boolean): Boolean =
        sendRoomSetting(RoomSettingFields.ROAMING_ENABLED, enabled.toString(), JSONObject().put("roamingEnabled", enabled))

    fun updateRoamingSource(source: String): Boolean {
        if (source !in setOf("netease", "tencent", "kugou", "kugou_concept")) return false
        return sendRoomSetting(
            RoomSettingFields.ROAMING_SOURCE,
            source,
            JSONObject()
                .put("roamingSource", source)
                .put("roamingMode", if (source == "netease") _state.value.room?.roamingMode ?: "DEFAULT" else "DEFAULT"),
        )
    }

    fun updateRoamingMode(mode: String): Boolean {
        if (mode !in NETEASE_ROAMING_MODES) return false
        return sendRoomSetting(RoomSettingFields.ROAMING_MODE, mode, JSONObject().put("roamingMode", mode))
    }

    private fun sendRoomSetting(field: String, expectedValue: String, payload: JSONObject): Boolean {
        val current = _state.value
        val room = current.room ?: return false
        val permissions = io.github.yueby.musictogether.ui.resolveRoomSettingsPermissions(
            room,
            current.userId,
            current.accountProfile?.role,
        )
        if (field in current.roomSettingsSync.pending) return false
        if (!io.github.yueby.musictogether.ui.canUpdateRoomSetting(field, permissions)) {
            setRoomSettingError(field, "当前账号没有修改此设置的权限")
            return false
        }
        if (current.connectionStatus != ConnectionStatus.Connected || !socket.emit(Events.ROOM_SETTINGS, payload)) {
            setRoomSettingError(field, "设置未发送，请检查连接后重试")
            return false
        }
        _state.value = current.copy(roomSettingsSync = current.roomSettingsSync.begin(field, expectedValue))
        scheduleRoomSettingTimeout(room.id, field, expectedValue)
        return true
    }

    private fun setRoomSettingError(field: String, message: String) {
        val sync = _state.value.roomSettingsSync
        _state.value = _state.value.copy(roomSettingsSync = sync.copy(errors = sync.errors + (field to message)))
    }

    private fun scheduleRoomSettingTimeout(roomId: String, field: String, expectedValue: String) {
        roomSettingTimeoutJobs.remove(field)?.cancel()
        roomSettingTimeoutJobs[field] = viewModelScope.launch {
            delay(ROOM_SETTING_CONFIRM_TIMEOUT_MS)
            val current = _state.value
            if (current.room?.id != roomId || current.roomSettingsSync.pending[field] != expectedValue) return@launch
            _state.value = current.copy(
                roomSettingsSync = current.roomSettingsSync.fail(setOf(field), "等待服务器确认超时，请重试"),
            )
            roomSettingTimeoutJobs.remove(field)
        }
    }

    private fun reconcileRoomSettingsWithRoom() {
        val current = _state.value
        val room = current.room ?: run {
            clearPendingRoomSettings()
            return
        }
        val before = current.roomSettingsSync
        if (before.pending.isEmpty()) return
        var sync = before.reconcile(room)
        val permissions = io.github.yueby.musictogether.ui.resolveRoomSettingsPermissions(
            room,
            current.userId,
            current.accountProfile?.role,
        )
        val denied = sync.pending.keys.filterNot {
            io.github.yueby.musictogether.ui.canUpdateRoomSetting(it, permissions)
        }.toSet()
        if (denied.isNotEmpty()) sync = sync.fail(denied, "当前账号没有修改此设置的权限")
        (before.pending.keys - sync.pending.keys).forEach { roomSettingTimeoutJobs.remove(it)?.cancel() }
        if (sync != current.roomSettingsSync) {
            _state.value = current.copy(roomSettingsSync = sync)
        }
    }

    private fun failPendingRoomSettings(message: String): Boolean {
        val sync = _state.value.roomSettingsSync
        if (sync.pending.isEmpty()) return false
        roomSettingTimeoutJobs.values.forEach { it.cancel() }
        roomSettingTimeoutJobs.clear()
        _state.value = _state.value.copy(roomSettingsSync = sync.fail(sync.pending.keys, message))
        return true
    }

    private fun clearPendingRoomSettings() {
        roomSettingTimeoutJobs.values.forEach { it.cancel() }
        roomSettingTimeoutJobs.clear()
        if (_state.value.roomSettingsSync != RoomSettingsSyncState()) {
            _state.value = _state.value.copy(roomSettingsSync = RoomSettingsSyncState())
        }
    }

    fun updateRoomMemberRole(userId: String, role: String) {
        if (role != "admin" && role != "member") return
        socket.emit(
            Events.ROOM_SET_ROLE,
            JSONObject()
                .put("userId", userId)
                .put("role", role),
        )
    }

    fun kickRoomMember(userId: String, ban: Boolean) {
        val current = _state.value
        val room = current.room ?: return
        val target = visibleRoomMembers(room).firstOrNull { it.id == userId } ?: return
        if (!canKickRoomMember(room, current.userId, target, current.accountProfile?.role == "admin")) return
        if (!socket.emit(Events.ROOM_KICK, JSONObject().put("userId", userId).put("ban", ban))) {
            setNotice("移出请求未发送，请检查连接", isError = true)
        }
    }

    fun unbanRoomMember(userId: String) {
        val current = _state.value
        val room = current.room ?: return
        if (!canModerateRoom(room, current.userId, current.accountProfile?.role == "admin")) return
        if (room.bannedMembers?.none { it.id == userId } != false) return
        if (!socket.emit(Events.ROOM_UNBAN, JSONObject().put("userId", userId))) {
            setNotice("解封请求未发送，请检查连接", isError = true)
        }
    }

    fun updatePlaybackTempoSync(enabled: Boolean) {
        appPreferences.setPlaybackTempoSync(enabled)
        _state.value = _state.value.copy(playbackTempoSyncEnabled = enabled)
        nativePlayer.setTempoSyncEnabled(enabled)
    }

    fun updatePlaybackHardSeekSync(enabled: Boolean) {
        appPreferences.setPlaybackHardSeekSync(enabled)
        _state.value = _state.value.copy(playbackHardSeekSyncEnabled = enabled)
        nativePlayer.setHardSeekSyncEnabled(enabled)
    }

    fun updateAllowAudioMixing(enabled: Boolean) {
        appPreferences.setAllowAudioMixing(enabled)
        _state.value = _state.value.copy(allowAudioMixing = enabled)
        PlaybackCommandBridge.setAudioFocusEnabled(!enabled)
    }

    fun updateEqualizer(enabled: Boolean, preset: Int) {
        appPreferences.setEqualizer(enabled, preset)
        PlaybackCommandBridge.setEqualizer(enabled, preset)
        _state.value = _state.value.copy(equalizerEnabled = enabled, equalizerPreset = preset)
    }

    fun updateMediaCache(enabled: Boolean = _state.value.mediaCacheEnabled, limitMb: Int = _state.value.mediaCacheLimitMb, preload: Boolean = _state.value.preloadNextTrack) {
        appPreferences.setMediaCache(enabled, limitMb, preload)
        _state.value = _state.value.copy(mediaCacheEnabled = enabled, mediaCacheLimitMb = limitMb, preloadNextTrack = preload)
        mediaCache.onSettingsChanged()
    }

    fun updateReplayGainMode(mode: ReplayGainMode) {
        appPreferences.setReplayGainMode(mode)
        _state.value = _state.value.copy(replayGainMode = mode)
        mediaCache.onSettingsChanged()
    }

    fun refreshMediaCacheUsage() {
        viewModelScope.launch {
            val usage = withContext(Dispatchers.IO) { mediaCache.usageBytes() }
            _state.value = _state.value.copy(mediaCacheUsageBytes = usage)
        }
    }

    fun clearMediaCache() {
        if (_state.value.mediaCacheClearing) return
        _state.value = _state.value.copy(mediaCacheClearing = true, mediaCacheClearError = null)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { mediaCache.clear() }.getOrNull() }
            val usage = result?.usageBytes ?: withContext(Dispatchers.IO) { mediaCache.usageBytes() }
            _state.value = _state.value.copy(
                mediaCacheClearing = false,
                mediaCacheUsageBytes = usage,
                mediaCacheClearError = when {
                    result == null -> "缓存清理失败，请重试"
                    result.failedEntries > 0 -> "有 ${result.failedEntries} 项缓存正在使用或未能清理，可稍后重试"
                    else -> null
                },
            )
        }
    }

    /**
     * The room's id while it mixes by beat grid and this is the device that analyses for it: the online user
     * with the lowest id, as the web client elects, so one device decodes each song for everyone.
     */
    private fun automixAnalysisRoom(): String? {
        val state = _state.value
        val room = state.room ?: return null
        if (!room.automixEnabled || room.transitionMode != "automix") return null
        val selfId = state.userId ?: return null
        return room.id.takeIf { room.users.size <= 1 || room.users.all { it.id >= selfId } }
    }

    private fun predictNextTrack(): Track? {
        val room = _state.value.room ?: return null
        if (room.playMode == "shuffle" || room.playMode == "loop-one") return null
        val index = room.queue.indexOfFirst { it.id == room.currentTrack?.id }
        return room.queue.getOrNull(index + 1) ?: if (room.playMode == "loop-all") room.queue.firstOrNull() else null
    }

    private suspend fun resolveTrackForCache(track: Track): PlaybackTarget? {
        val server = activeServer ?: return null
        val room = _state.value.room
        val resolved = if (track.streamUrl.isNullOrBlank()) {
            val url = api.streamUrl(server, track, room?.audioQuality ?: "320", room?.id) ?: return null
            track.copy(streamUrl = url)
        } else {
            track
        }
        return api.playbackTarget(server, resolved, room?.id, _state.value.audioProxyPolicy)
    }

    fun updateTtmlLyricsEnabled(enabled: Boolean) {
        appPreferences.setTtmlLyricsEnabled(enabled)
        _state.value = _state.value.copy(ttmlLyricsEnabled = enabled)
    }

    /** Web sleep timer: on expiry only this device stops; the room keeps playing for everyone else. */
    fun armSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _sleepTimer.value = _sleepTimer.value.copy(minutes = 0, deadlineMs = null)
            return
        }
        releaseSleepHold()
        _sleepTimer.value = SleepTimerState(minutes, System.currentTimeMillis() + minutes * 60_000L, held = false)
        sleepTimerJob = viewModelScope.launch {
            delay(minutes * 60_000L)
            nativePlayer.holdLocal()
            _sleepTimer.value = SleepTimerState(minutes = 0, deadlineMs = null, held = true)
        }
    }

    fun releaseSleepHold() {
        if (!_sleepTimer.value.held) return
        _sleepTimer.value = _sleepTimer.value.copy(held = false)
        resumeLocalPlayback()
    }

    private fun onLocalPlaybackInterruption() {
        localResumeJob?.cancel()
        localResumeJob = null
        playbackRecovery.cancelPending()
        _state.value = _state.value.copy(playbackFailure = _state.value.playbackFailure?.copy(busy = false))
    }

    private fun resumeLocalPlayback() {
        if (nativePlayer.state.value.resumingLocally) return
        if (nativePlayer.state.value.localPlayback) {
            _sleepTimer.value = _sleepTimer.value.copy(held = false)
            nativePlayer.resumeLocalFile()
            return
        }
        val identity = playbackRecoveryContext()?.key ?: run {
            setNotice("暂时无法取得房间时间线，请连接后恢复本机播放", isError = true)
            return
        }
        _sleepTimer.value = _sleepTimer.value.copy(held = false)
        nativePlayer.beginLocalResume()
        localResumeRequestedAt = if (clock.calibrated) clock.serverTime() else 0L
        localResumeJob?.cancel()
        localResumeJob = viewModelScope.launch {
            repeat(16) {
                if (playbackRecoveryContext()?.key != identity || !nativePlayer.state.value.resumingLocally) return@launch
                if (!clock.calibrated) sendClockPing()
                socket.emit(Events.PLAYER_SYNC_REQUEST)
                delay(500)
            }
            nativePlayer.cancelLocalResume()
            setNotice("本机恢复未完成，请稍后重试；房间播放不受影响", isError = true)
        }
    }

    fun updateHapticFeedbackEnabled(enabled: Boolean) {
        appPreferences.setHapticFeedbackEnabled(enabled)
        _state.value = _state.value.copy(hapticFeedbackEnabled = enabled)
    }

    fun updateThemeMode(mode: ThemeMode) {
        if (mode == _state.value.themeMode) return
        appPreferences.setThemeMode(mode)
        _state.value = _state.value.copy(themeMode = mode)
    }

    fun updatePureBlackBackground(enabled: Boolean) {
        appPreferences.setPureBlackBackground(enabled)
        _state.value = _state.value.copy(pureBlackBackground = enabled)
    }

    fun updateDynamicColor(enabled: Boolean) {
        appPreferences.setDynamicColor(enabled)
        _state.value = _state.value.copy(dynamicColor = enabled)
    }

    fun updateAppBlur(enabled: Boolean) {
        appPreferences.setAppBlurEnabled(enabled)
        _state.value = _state.value.copy(appBlurEnabled = enabled)
    }

    fun updatePageGlass(enabled: Boolean) {
        appPreferences.setPageGlassEnabled(enabled)
        _state.value = _state.value.copy(pageGlassEnabled = enabled)
    }

    fun updateBottomBarStyle(style: BottomBarStyle) {
        appPreferences.setBottomBarStyle(style)
        _state.value = _state.value.copy(bottomBarStyle = style)
    }

    fun updateGlassBottomBar(enabled: Boolean) {
        appPreferences.setGlassBottomBar(enabled)
        _state.value = _state.value.copy(glassBottomBar = enabled)
    }

    fun updateShareCardSettings(transform: (ShareCardSettings) -> ShareCardSettings) {
        val updated = transform(_state.value.shareCardSettings).normalized()
        appPreferences.setShareCardSettings(updated)
        _state.value = _state.value.copy(shareCardSettings = updated)
    }

    fun setShareCardLocalImage(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val target = java.io.File(getApplication<Application>().filesDir, "share-card/background.png")
            runCatching {
                target.parentFile?.mkdirs()
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use(input::copyTo)
                } ?: error("无法读取图片")
                if (target.length() > MAX_SHARE_BACKGROUND_BYTES) {
                    target.delete()
                    error("图片文件过大")
                }
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    updateShareCardSettings { it.copy(
                        backgroundSource = io.github.yueby.musictogether.model.ShareCardBackgroundSource.LocalImage,
                        localImagePath = target.absolutePath,
                    ) }
                    showNotice("分享卡片背景图片已更新")
                }
            }.onFailure { error ->
                AppLogger.error("Share", "save local share background failed", error)
                withContext(kotlinx.coroutines.Dispatchers.Main) { setError("分享卡片背景图片读取失败") }
            }
        }
    }

    fun updatePlayerDisplaySettings(transform: (PlayerDisplaySettings) -> PlayerDisplaySettings) {
        val updated = transform(_state.value.playerDisplaySettings).normalized()
        appPreferences.setPlayerDisplaySettings(updated)
        _state.value = _state.value.copy(playerDisplaySettings = updated)
    }

    fun updateSyncPacketInterval(seconds: Int) {
        val value = seconds.coerceIn(MIN_SYNC_PACKET_INTERVAL_SECONDS, MAX_SYNC_PACKET_INTERVAL_SECONDS)
        if (value == _state.value.syncPacketIntervalSeconds) return
        appPreferences.setSyncPacketInterval(value)
        _state.value = _state.value.copy(syncPacketIntervalSeconds = value)
        if (_state.value.connectionStatus == ConnectionStatus.Connected) {
            stopPeriodicJobs()
            startPeriodicJobs()
        }
    }

    fun copyRoomLink() {
        val link = roomLink() ?: return
        copyTextToClipboard(link)
        showNotice("房间链接已复制")
    }

    fun copyRoomAppLink() {
        val link = roomAppLink() ?: return
        copyTextToClipboard(link)
        showNotice("App 房间链接已复制")
    }

    fun openRoomShare() {
        val link = roomAppLink() ?: return
        val room = _state.value.room ?: return
        shareCardJob?.cancel()
        _state.value = _state.value.copy(
            roomShare = RoomShareState(visible = true, loading = true, link = link),
        )
        val content = ShareCardContent.from(room, link).copy(shareSettings = _state.value.shareCardSettings)
        shareCardJob = viewModelScope.launch {
            try {
                val bitmap = shareCards.render(content)
                val uri = try {
                    shareCards.writeToCache(
                        context = getApplication(),
                        bitmap = bitmap,
                        fileName = shareFileName(room.id, System.currentTimeMillis()),
                    )
                } finally {
                    bitmap.recycle()
                }
                _state.value = _state.value.copy(
                    roomShare = _state.value.roomShare.copy(loading = false, imageUri = uri.toString()),
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                AppLogger.error("Share", "render share card failed", error)
                _state.value = _state.value.copy(
                    roomShare = _state.value.roomShare.copy(loading = false, error = "分享图片生成失败"),
                )
            }
        }
    }

    fun dismissRoomShare() {
        shareCardJob?.cancel()
        shareCardJob = null
        _state.value = _state.value.copy(roomShare = RoomShareState())
    }

    private fun roomLink(): String? {
        val room = _state.value.room ?: return null
        val server = activeServer ?: run {
            setError("请先连接服务端")
            return null
        }
        return "${server.displayUrl}/room/${room.id}"
    }

    private fun roomAppLink(): String? {
        val room = _state.value.room ?: return null
        val server = activeServer ?: run {
            setError("请先连接服务端")
            return null
        }
        return RoomShareLink.buildWeb(server, room.id)
    }

    fun handleExternalRoomLink(input: String) {
        joinRoomInput(input, notifyGlobally = true)
    }

    private fun copyTextToClipboard(text: String) {
        val clipboard = getApplication<Application>()
            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Music Together 房间链接", text))
    }

    fun connect() {
        val parsed = ServerAddress.parse(_state.value.serverUrl)
        if (parsed == null) {
            setError("请输入有效的服务端 URL")
            return
        }
        pendingRoomCreation = null
        connectToServer(parsed, keepDesiredRoom = false)
    }

    fun selectServer(serverUrl: String) {
        val server = ServerAddress.parse(serverUrl) ?: return setError("服务端地址无效")
        pendingRoomCreation = null
        if (activeServer?.displayUrl == server.displayUrl && _state.value.connectionStatus == ConnectionStatus.Connected) {
            _state.value = _state.value.copy(serverUrl = server.displayUrl, selectedServerUrl = server.displayUrl)
            return
        }
        connectToServer(server, keepDesiredRoom = false)
    }

    fun removeServer(serverUrl: String) {
        val normalized = ServerAddress.parse(serverUrl)?.displayUrl ?: return
        val remaining = _state.value.servers.filterNot { it.url == normalized }
        if (remaining.isEmpty()) return setError("至少保留一个服务器")
        discovery.remove(normalized)
        appPreferences.persistServers(remaining.map(ServerConnection::url))
        _state.value = _state.value.copy(servers = remaining)
        if (activeServer?.displayUrl == normalized) selectServer(remaining.first().url)
    }

    private fun beginRoomEntry(
        kind: RoomEntryKind,
        surface: RoomEntrySurface,
        serverUrl: String?,
        roomId: String? = null,
        notifyGlobally: Boolean = false,
    ) {
        roomEntryTimeoutJob?.cancel()
        roomEntryNotifyGlobally = notifyGlobally
        roomEntryAttemptId += 1
        val attemptId = roomEntryAttemptId
        _state.value = _state.value.copy(
            roomEntry = roomEntryAttempt(kind, surface, serverUrl, roomId, attemptId),
        )
        roomEntryTimeoutJob = viewModelScope.launch {
            delay(ROOM_ENTRY_TIMEOUT_MS)
            if (!_state.value.roomEntry.isCurrentAttempt(kind, attemptId)) return@launch
            abortRoomEntry(kind, "请求超时，请检查网络后重试", "TIMEOUT")
        }
    }

    private fun failLocalRoomEntry(
        kind: RoomEntryKind,
        surface: RoomEntrySurface,
        serverUrl: String?,
        roomId: String?,
        message: String,
        notifyGlobally: Boolean = false,
    ) {
        roomEntryTimeoutJob?.cancel()
        roomEntryTimeoutJob = null
        roomEntryNotifyGlobally = notifyGlobally
        roomEntryAttemptId += 1
        _state.value = _state.value.copy(
            roomEntry = roomEntryAttempt(kind, surface, serverUrl, roomId, roomEntryAttemptId).failed(message),
        )
        if (notifyGlobally) setError(message)
    }

    private fun abortRoomEntry(kind: RoomEntryKind, message: String, code: String? = null): Boolean {
        val entry = _state.value.roomEntry
        if (!entry.busy || entry.kind != kind) return false
        roomEntryTimeoutJob?.cancel()
        roomEntryTimeoutJob = null
        when (kind) {
            RoomEntryKind.Create -> {
                waitingForCreateRoom = false
                pendingRoomCreation = null
            }
            RoomEntryKind.Join -> {
                waitingForJoinRoomState = false
                if (desiredRoomId == entry.roomId && _state.value.room?.id != entry.roomId) {
                    desiredRoomId = null
                    desiredRoomPassword = null
                }
            }
        }
        finishRoomEntryError(message, code)
        return true
    }

    private fun finishRoomEntryError(message: String, code: String? = null) {
        val entry = _state.value.roomEntry
        if (entry.kind == null) {
            if (roomEntryNotifyGlobally) setError(message)
            return
        }
        _state.value = _state.value.copy(roomEntry = entry.failed(message, code))
        if (roomEntryNotifyGlobally) setError(message)
    }

    private fun completeRoomEntry() {
        roomEntryTimeoutJob?.cancel()
        roomEntryTimeoutJob = null
        roomEntryNotifyGlobally = false
        if (_state.value.roomEntry != RoomEntryState()) {
            _state.value = _state.value.copy(roomEntry = RoomEntryState())
        }
    }

    fun clearRoomEntryError(surface: RoomEntrySurface? = null) {
        val entry = _state.value.roomEntry
        if (entry.busy || entry.error == null) return
        if (surface != null && entry.surface != surface) return
        _state.value = _state.value.copy(roomEntry = RoomEntryState())
    }

    fun joinRoomOnServer(
        serverUrl: String,
        roomId: String,
        password: String = "",
        surface: RoomEntrySurface = RoomEntrySurface.Lobby,
        notifyGlobally: Boolean = false,
    ) {
        if (_state.value.roomEntry.busy) return
        val server = ServerAddress.parse(serverUrl)
        if (server == null) {
            failLocalRoomEntry(RoomEntryKind.Join, surface, serverUrl, roomId, "服务端地址无效", notifyGlobally)
            return
        }
        if (!requireNickname(notifyGlobally)) {
            failLocalRoomEntry(RoomEntryKind.Join, surface, server.displayUrl, roomId, "请先填写昵称", notifyGlobally)
            return
        }
        AppLogger.info(
            "Room",
            "selected room=$roomId targetServer=${server.displayUrl} activeServer=${activeServer?.displayUrl}",
        )
        beginRoomEntry(RoomEntryKind.Join, surface, server.displayUrl, roomId, notifyGlobally)
        desiredRoomId = roomId
        desiredRoomPassword = password
        pendingRoomCreation = null
        waitingForCreateRoom = false
        if (activeServer?.displayUrl == server.displayUrl && _state.value.connectionStatus == ConnectionStatus.Connected) {
            val attempt = roomEntryAttemptId
            accounts.withPersistedNickname {
                if (_state.value.roomEntry.isCurrentAttempt(RoomEntryKind.Join, attempt)) emitJoin(roomId, password)
            }
        } else {
            connectToServer(server, keepDesiredRoom = true)
        }
    }

    private fun connectToServer(
        parsed: ServerAddress,
        keepDesiredRoom: Boolean,
        resetReconnectAttempts: Boolean = true,
    ) {
        if (_state.value.servers.none { it.url == parsed.displayUrl } && _state.value.servers.size >= MAX_SERVERS) {
            val message = "最多同时连接 $MAX_SERVERS 台服务器"
            val entry = _state.value.roomEntry
            val handled = entry.busy && when (entry.kind) {
                RoomEntryKind.Create -> abortRoomEntry(RoomEntryKind.Create, message, "CONNECT_FAILED")
                RoomEntryKind.Join -> abortRoomEntry(RoomEntryKind.Join, message, "CONNECT_FAILED")
                null -> false
            }
            if (!handled) setError(message)
            return
        }
        if (resetReconnectAttempts) reconnectBackoff.reset()
        AppLogger.info("Connection", "connect server=${parsed.displayUrl}")
        shouldReconnect = true
        clearPlaybackRecovery()
        platformPreferences.cancel()
        reconnectJob?.cancel()
        reconnectJob = null
        socketServerUrl = null
        socket.disconnect()
        val serverChanged = activeServer?.displayUrl != null && activeServer?.displayUrl != parsed.displayUrl
        activeServer = parsed
        if (serverChanged && !keepDesiredRoom) {
            desiredRoomId = null
            desiredRoomPassword = null
        }
        if (serverChanged) {
            nativePlayer.stop()
            resetPlatformRoomState()
            clearPendingRoomSettings()
        }
        val serverUrls = ServerCatalog.normalize(_state.value.servers.map(ServerConnection::url) + parsed.displayUrl)
        appPreferences.persistServers(serverUrls)
        discovery.remove(parsed.displayUrl)
        appPreferences.selectServer(parsed.displayUrl)
        val existingServers = _state.value.servers
        val selectedRooms = existingServers.firstOrNull { it.url == parsed.displayUrl }?.rooms.orEmpty()
        _state.value = _state.value.copy(
            serverUrl = parsed.displayUrl,
            selectedServerUrl = parsed.displayUrl,
            servers = serverUrls.map { url ->
                existingServers.firstOrNull { it.url == url }
                    ?.let { existing ->
                        existing.copy(
                            status = if (url == parsed.displayUrl) ConnectionStatus.Connecting else existing.status,
                            error = null,
                        )
                    }
                    ?: ServerConnection(url, if (url == parsed.displayUrl) ConnectionStatus.Connecting else ConnectionStatus.Disconnected)
            },
            connectionStatus = ConnectionStatus.Connecting,
            rooms = selectedRooms,
            room = if (serverChanged) null else _state.value.room,
            accountProfile = if (serverChanged) null else _state.value.accountProfile,
            accountLoading = true,
            adminUsers = if (serverChanged) emptyList() else _state.value.adminUsers,
            adminRooms = if (serverChanged) emptyList() else _state.value.adminRooms,
            audioProxyPolicy = if (serverChanged) AudioProxyPolicy() else _state.value.audioProxyPolicy,
            error = null,
        )
        discovery.sync()
        viewModelScope.launch {
            runCatching { api.bootstrapIdentity(parsed) }
                .onSuccess { userId ->
                    if (activeServer?.displayUrl == parsed.displayUrl) {
                        _state.value = _state.value.copy(userId = userId, accountLoading = true)
                        runCatching { api.currentProfile(parsed) }
                            .onSuccess { profile ->
                                if (activeServer?.displayUrl == parsed.displayUrl) accounts.applyProfile(profile)
                            }
                            .onFailure {
                                if (activeServer?.displayUrl == parsed.displayUrl) {
                                    AppLogger.warn("Account", "profile bootstrap failed: ${it.message}")
                                    _state.value = _state.value.copy(accountLoading = false)
                                }
                            }
                        connectPrimarySocket(parsed)
                    }
                }
                .onFailure { error ->
                    if (activeServer?.displayUrl == parsed.displayUrl) {
                        AppLogger.error("Connection", "identity bootstrap failed server=${parsed.displayUrl}", error)
                        _state.value = _state.value.copy(
                            connectionStatus = ConnectionStatus.Disconnected,
                            accountLoading = false,
                        )
                        updateServerConnection(parsed.displayUrl) { connection ->
                            connection.copy(status = ConnectionStatus.Disconnected, error = error.message ?: "连接失败")
                        }
                        val message = error.message ?: "无法连接服务端"
                        val entry = _state.value.roomEntry
                        val handled = entry.busy && when (entry.kind) {
                            RoomEntryKind.Create -> abortRoomEntry(RoomEntryKind.Create, message, "CONNECT_FAILED")
                            RoomEntryKind.Join -> abortRoomEntry(RoomEntryKind.Join, message, "CONNECT_FAILED")
                            null -> false
                        }
                        if (!handled) setError(message)
                        scheduleReconnect()
                    }
                }
        }
    }

    fun disconnect() {
        shouldReconnect = false
        reconnectJob?.cancel()
        reconnectJob = null
        reconnectBackoff.reset()
        stopPeriodicJobs()
        resetPlatformRoomState()
        completeRoomEntry()
        clearPendingRoomSettings()
        socket.disconnect()
        socketServerUrl = null
        discovery.disconnectAll()
        _state.value = _state.value.copy(
            connectionStatus = ConnectionStatus.Disconnected,
            servers = _state.value.servers.map { it.copy(status = ConnectionStatus.Disconnected) },
        )
    }

    fun refreshRooms() {
        socket.emit(Events.ROOM_LIST)
        discovery.refreshRooms()
    }

    fun createRoomOnServer(serverUrl: String, roomName: String, password: String) {
        if (_state.value.roomEntry.busy) return
        val server = ServerAddress.parse(serverUrl)
        if (server == null) {
            failLocalRoomEntry(RoomEntryKind.Create, RoomEntrySurface.Form, serverUrl, null, "服务端地址无效")
            return
        }
        if (!requireNickname()) {
            failLocalRoomEntry(RoomEntryKind.Create, RoomEntrySurface.Form, server.displayUrl, null, "请先填写昵称")
            return
        }
        val creation = PendingRoomCreation(roomName.trim().take(30), password.take(32))
        AppLogger.info(
            "Room",
            "create selected targetServer=${server.displayUrl} activeServer=${activeServer?.displayUrl}",
        )
        beginRoomEntry(RoomEntryKind.Create, RoomEntrySurface.Form, server.displayUrl)
        desiredRoomId = null
        desiredRoomPassword = null
        waitingForCreateRoom = false
        if (activeServer?.displayUrl == server.displayUrl && _state.value.connectionStatus == ConnectionStatus.Connected) {
            pendingRoomCreation = null
            emitCreateRoom(creation)
        } else {
            pendingRoomCreation = creation
            connectToServer(server, keepDesiredRoom = false)
        }
    }

    fun createRoom(roomName: String, password: String) {
        createRoomOnServer(_state.value.selectedServerUrl, roomName, password)
    }

    fun joinRoom(
        roomId: String,
        password: String = "",
        surface: RoomEntrySurface = RoomEntrySurface.Form,
        notifyGlobally: Boolean = false,
    ) {
        joinRoomOnServer(_state.value.selectedServerUrl, roomId, password, surface, notifyGlobally)
    }

    fun joinRoomInput(input: String, password: String = "", notifyGlobally: Boolean = false) {
        if (_state.value.roomEntry.busy) return
        val surface = if (notifyGlobally) RoomEntrySurface.Link else RoomEntrySurface.Form
        val target = RoomJoinTargetParser.parse(input)
        if (target == null) {
            failLocalRoomEntry(RoomEntryKind.Join, surface, null, null, "请输入有效的房间号或邀请链接", notifyGlobally)
            return
        }
        val server = target.serverAddress
        if (server == null) {
            joinRoom(target.roomId, password, surface, notifyGlobally)
        } else {
            joinRoomOnServer(server.displayUrl, target.roomId, password, surface, notifyGlobally)
        }
    }

    fun leaveRoom() {
        socket.emit(Events.ROOM_LEAVE)
        clearRoomSession()
    }

    private fun clearRoomSession() {
        desiredRoomId = null
        desiredRoomPassword = null
        waitingForCreateRoom = false
        pendingRoomCreation = null
        clearPendingRoomSettings()
        nativePlayer.stop()
        recoveredTrackId = null
        queueActions.clear()
        chatVisible = false
        chatNotifications.clear()
        dismissBilibiliMetadata()
        resetPlatformRoomState()
        lyricJob?.cancel()
        searchJob?.cancel()
        shareCardJob?.cancel()
        bilibiliCollectionJob?.cancel()
        waitingForJoinRoomState = false
        _state.value = _state.value.copy(
            room = null,
            lyrics = LyricsState(),
            roomShare = RoomShareState(),
            roomSettingsSync = RoomSettingsSyncState(),
            bilibiliCollection = BilibiliCollectionState(),
            messages = emptyList(),
            chatUnreadCount = 0,
            activeVote = null,
        )
    }

    fun search(keyword: String, source: String) {
        if (keyword.isBlank()) return
        val query = normalizeSearchKeyword(keyword, source)
        recordSearchHistory(query)
        searchJob?.cancel()
        _state.value = _state.value.copy(
            searchLoading = true,
            searchLoadingMore = false,
            searchHasSearched = true,
            searchHasMore = false,
            searchPage = 0,
            searchKeyword = query,
            searchSource = source,
            searchError = null,
            searchResults = emptyList(),
            unifiedSearchGroups = emptyList(),
            searchFailedSources = emptyList(),
        )
        requestSearchPage(query, source, page = 1, append = false)
    }

    fun clearSearch(source: String) {
        searchJob?.cancel()
        _state.value = _state.value.copy(
            searchLoading = false,
            searchLoadingMore = false,
            searchHasSearched = false,
            searchHasMore = false,
            searchPage = 0,
            searchKeyword = "",
            searchSource = source,
            searchError = null,
            searchResults = emptyList(),
            unifiedSearchGroups = emptyList(),
            searchFailedSources = emptyList(),
        )
    }

    private fun recordSearchHistory(query: String) {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return
        val next = (listOf(cleaned) + _searchHistory.value.filterNot { it.equals(cleaned, ignoreCase = true) }).take(12)
        _searchHistory.value = next
        appPreferences.saveSearchHistory(next)
    }

    fun removeSearchHistory(query: String) {
        val next = _searchHistory.value.filterNot { it.equals(query, ignoreCase = true) }
        _searchHistory.value = next
        appPreferences.saveSearchHistory(next)
    }

    fun clearSearchHistory() {
        _searchHistory.value = emptyList()
        appPreferences.saveSearchHistory(emptyList())
    }

    fun retrySearchPage() {
        val current = _state.value
        if (current.searchLoading || current.searchLoadingMore || current.searchKeyword.isBlank()) return
        if (!current.searchHasMore || current.searchError == null) return
        requestSearchPage(
            current.searchKeyword,
            current.searchSource,
            page = current.searchPage + 1,
            append = current.searchResults.isNotEmpty(),
        )
    }

    fun loadMoreSearch() {
        val current = _state.value
        if (
            current.searchLoading || current.searchLoadingMore || !current.searchHasMore ||
            current.searchError != null || current.searchKeyword.isBlank()
        ) return
        requestSearchPage(
            current.searchKeyword,
            current.searchSource,
            page = current.searchPage + 1,
            append = true,
        )
    }

    fun loadRecommendations() = requestRecommendations(append = false)

    fun loadMoreRecommendations() {
        val pagination = _state.value.recommendations
            .firstOrNull { it.platform == "tencent" }
            ?.pagination
            ?: return
        if (pagination.tracks?.hasMore != true && pagination.playlists?.hasMore != true) return
        requestRecommendations(append = true)
    }

    private fun requestRecommendations(append: Boolean) {
        val room = _state.value.room ?: return
        val server = activeServer ?: return
        val roomId = room.id
        val pagination = _state.value.recommendations
            .firstOrNull { it.platform == "tencent" }
            ?.pagination
        if (append && (pagination?.tracks?.hasMore != true && pagination?.playlists?.hasMore != true)) return
        recommendationsJob?.cancel()
        _state.value = _state.value.copy(
            recommendationsLoading = !append,
            recommendationsLoadingMore = append,
            recommendationsError = null,
        )
        AppLogger.info("Recommendations", "load room=$roomId append=$append")
        recommendationsJob = viewModelScope.launch {
            runCatching {
                api.recommendations(
                    server = server,
                    roomId = roomId,
                    radarPage = if (append) pagination?.tracks?.nextPage ?: 1 else 1,
                    playlistOffset = if (append) pagination?.playlists?.nextOffset ?: 0 else 0,
                )
            }
                .onFailure { if (it is CancellationException) throw it }
                .onSuccess { recommendations ->
                    if (_state.value.room?.id != roomId) return@onSuccess
                    _state.value = _state.value.copy(
                        recommendations = if (append) {
                            mergeTencentRecommendationPages(_state.value.recommendations, recommendations)
                        } else {
                            recommendations
                        },
                        recommendationsLoading = false,
                        recommendationsLoadingMore = false,
                        recommendationsLoaded = true,
                        recommendationsError = null,
                    )
                    AppLogger.info("Recommendations", "loaded room=$roomId platforms=${recommendations.size}")
                }
                .onFailure {
                    if (_state.value.room?.id != roomId) return@onFailure
                    AppLogger.error("Recommendations", "load failed room=$roomId", it)
                    _state.value = _state.value.copy(
                        recommendations = if (append) _state.value.recommendations else emptyList(),
                        recommendationsLoading = false,
                        recommendationsLoadingMore = false,
                        recommendationsLoaded = true,
                        recommendationsError = it.message ?: "推荐加载失败",
                    )
                }
        }
    }

    fun addTrack(track: Track) {
        if (rejectDuplicateQueueTrack(track)) return
        if (track.source == "bilibili") beginBilibiliCollectionMatch(track, pinned = false)
        else emitSearchQueueAction(track, pinned = false)
    }

    fun insertAfterCurrent(track: Track) {
        if (rejectDuplicateQueueTrack(track)) return
        if (track.source == "bilibili") beginBilibiliCollectionMatch(track, pinned = true)
        else emitSearchQueueAction(track, pinned = true)
    }

    fun reselectBilibiliMetadata(track: Track) {
        if (track.source != "bilibili") return
        beginBilibiliMetadataMatch(track, pinned = false, queueTrackId = track.id)
    }

    fun searchBilibiliMetadata(keyword: String, source: String) {
        val match = _state.value.bilibiliMetadataMatch
        if (match.track == null || source !in BILIBILI_METADATA_SOURCES || keyword.isBlank()) return
        requestBilibiliMetadataSearch(match.copy(source = source, keyword = keyword.trim().take(100)))
    }

    fun selectBilibiliCollection(track: Track) {
        val match = _state.value.bilibiliCollection
        val original = match.track ?: return
        bilibiliCollectionJob?.cancel()
        _state.value = _state.value.copy(bilibiliCollection = BilibiliCollectionState())
        beginBilibiliMetadataMatch(
            track = track.copy(
                // Keep the queue action context while using the selected page's
                // CID-bearing urlId and metadata from that page.
                bilibiliCover = track.bilibiliCover ?: original.bilibiliCover,
            ),
            pinned = match.pinned,
            queueTrackId = match.queueTrackId,
        )
    }

    fun skipBilibiliCollection() {
        val match = _state.value.bilibiliCollection
        val track = match.track ?: return
        bilibiliCollectionJob?.cancel()
        _state.value = _state.value.copy(bilibiliCollection = BilibiliCollectionState())
        beginBilibiliMetadataMatch(track, match.pinned, match.queueTrackId)
    }

    fun dismissBilibiliCollection() {
        bilibiliCollectionJob?.cancel()
        _state.value = _state.value.copy(bilibiliCollection = BilibiliCollectionState())
    }

    fun selectBilibiliMetadata(metadataTrack: Track) {
        val match = _state.value.bilibiliMetadataMatch
        val track = match.track ?: return
        val resolvedTrack = track.copy(
            metadataSource = match.source,
            lyricId = metadataTrack.lyricId,
            picId = metadataTrack.picId,
            cover = metadataTrack.cover.ifBlank { track.cover },
        )
        _state.value = _state.value.copy(bilibiliMetadataMatch = BilibiliMetadataMatchState())
        if (match.queueTrackId != null) {
            emitBilibiliMetadataUpdate(
                trackId = match.queueTrackId,
                metadataSource = match.source,
                lyricId = resolvedTrack.lyricId,
                picId = resolvedTrack.picId,
                cover = resolvedTrack.cover,
            )
        } else {
            emitSearchQueueAction(resolvedTrack, match.pinned)
        }
    }

    fun skipBilibiliMetadata() {
        val match = _state.value.bilibiliMetadataMatch
        val track = match.track ?: return
        _state.value = _state.value.copy(bilibiliMetadataMatch = BilibiliMetadataMatchState())
        if (match.queueTrackId != null) emitBilibiliMetadataUpdate(trackId = match.queueTrackId, clearMetadata = true)
        else emitSearchQueueAction(track, match.pinned)
    }

    fun dismissBilibiliMetadata() {
        bilibiliMetadataSearchJob?.cancel()
        _state.value = _state.value.copy(bilibiliMetadataMatch = BilibiliMetadataMatchState())
    }

    fun requestPlatformStatus() {
        if (platformStatusProbeJob?.isActive == true) return
        val hub = _state.value.platformHub
        val sent = socket.emit(Events.AUTH_GET_STATUS)
        _state.value = _state.value.copy(
            platformHub = hub.copy(roomRequired = false, statusError = if (sent) null else "账号状态请求未发送，请检查连接"),
        )
        if (!sent) return
        val outside = _state.value.room == null
        platformStatusProbeJob = viewModelScope.launch {
            delay(if (outside) 3_000L else 10_000L)
            val current = _state.value.platformHub
            val legacy = outside && _state.value.room == null && !current.statusLoaded
            _state.value = _state.value.copy(
                platformHub = current.copy(
                    roomRequired = legacy,
                    statusError = if (legacy) null else "获取平台账号状态超时，请重试",
                ),
            )
        }
    }

    private fun cancelPlatformRequests() {
        platformStatusProbeJob?.cancel()
        platformPlaylistJobs.values.forEach { it.cancel() }
        platformPlaylistJobs.clear()
        qrPollJob?.cancel()
        qrCloseJob?.cancel()
    }

    private fun expireQr(message: String) {
        val hub = _state.value.platformHub
        _state.value = _state.value.copy(
            platformHub = hub.copy(qr = hub.qr.copy(loading = false, status = QR_EXPIRED, message = message)),
        )
    }

    fun requestQrLogin(platform: String) {
        if (platform !in supportedPlatforms) return
        qrPollJob?.cancel()
        qrCloseJob?.cancel()
        _state.value = _state.value.copy(
            platformHub = _state.value.platformHub.copy(
                qr = QrLoginState(open = true, platform = platform, loading = true),
            ),
        )
        val sent = socket.emit(Events.AUTH_REQUEST_QR, JSONObject().put("platform", platform))
        AppLogger.info("Auth", "request QR platform=$platform sent=$sent")
        if (!sent) return expireQr("二维码请求未发送，请检查连接")
        qrPollJob = viewModelScope.launch {
            delay(12_000)
            if (_state.value.platformHub.qr.loading) expireQr("获取二维码超时，请重新获取")
        }
    }

    fun closeQrLogin() {
        qrPollJob?.cancel()
        qrCloseJob?.cancel()
        _state.value = _state.value.copy(
            platformHub = _state.value.platformHub.copy(qr = QrLoginState()),
        )
    }

    fun loginWithPlatformCookie(platform: String, cookie: String) {
        val safeCookie = cookie.trim()
        if (platform !in supportedPlatforms || safeCookie.isBlank()) return
        val sent = socket.emit(
            Events.AUTH_SET_COOKIE,
            JSONObject().put("platform", platform).put("cookie", safeCookie),
        )
        AppLogger.info("Auth", "manual cookie login platform=$platform sent=$sent")
        if (!sent) setNotice("登录请求未发送，请检查连接", isError = true)
    }

    fun logoutPlatform(platform: String) {
        if (platform !in supportedPlatforms) return
        if (!socket.emit(Events.AUTH_LOGOUT, JSONObject().put("platform", platform))) {
            return setNotice("退出请求未发送，请检查连接", isError = true)
        }
        platformPlaylistJobs.remove(platform)?.cancel()
        platformPreferences.cancel(platform)
        appPreferences.removePlatformCookie(activeServer?.displayUrl.orEmpty(), platform)
        loadedPlaylistPlatforms.remove(platform)
        val hub = _state.value.platformHub
        _state.value = _state.value.copy(
            platformHub = hub.copy(
                myAuth = hub.myAuth.filterNot { it.platform == platform },
                playlists = hub.playlists + (platform to emptyList()),
                playlistsLoading = hub.playlistsLoading - platform,
                playlistsError = hub.playlistsError - platform,
            ),
            notice = UiNotice(text = "已清除本机登录信息，已发送退出请求"),
        )
        AppLogger.info("Auth", "logout platform=$platform")
    }

    fun setPlatformSharing(platform: String, enabled: Boolean) = platformPreferences.set(platform, false, enabled)

    fun setListeningReport(enabled: Boolean) = platformPreferences.set("netease", true, enabled)

    fun claimKugouConceptVip() {
        val hub = _state.value.platformHub
        if (hub.claimingKugouConceptVip) return
        _state.value = _state.value.copy(
            platformHub = hub.copy(claimingKugouConceptVip = true),
        )
        if (!socket.emit(Events.AUTH_CLAIM_KUGOU_CONCEPT_VIP)) {
            _state.value = _state.value.copy(
                platformHub = _state.value.platformHub.copy(claimingKugouConceptVip = false),
            )
            setNotice("权益领取请求未发送，请检查连接", isError = true)
        }
    }

    fun fetchMyPlaylists(platform: String) {
        if (platform !in supportedPlatforms) return
        val hub = _state.value.platformHub
        if (platform in hub.playlistsLoading) return
        _state.value = _state.value.copy(
            platformHub = hub.copy(
                playlistsLoading = hub.playlistsLoading + platform,
                playlistsError = hub.playlistsError - platform,
            ),
        )
        val sent = socket.emit(Events.PLAYLIST_GET_MY, JSONObject().put("platform", platform))
        AppLogger.info("Playlist", "get my platform=$platform sent=$sent")
        if (!sent) return failPlatformPlaylist(platform, "歌单请求未发送，请检查连接")
        platformPlaylistJobs.remove(platform)?.cancel()
        platformPlaylistJobs[platform] = viewModelScope.launch {
            delay(12_000)
            failPlatformPlaylist(platform, "获取歌单超时，请重试")
        }
    }

    private fun failPlatformPlaylist(platform: String, message: String) {
        platformPlaylistJobs.remove(platform)
        val hub = _state.value.platformHub
        _state.value = _state.value.copy(platformHub = hub.playlistRequestFailed(platform, message))
    }

    fun openArtist(source: String, id: String) = catalog.openArtist(source, id)

    fun closeArtist() = catalog.closeArtist()

    fun loadMoreArtistSongs() = catalog.loadMoreArtistSongs()

    fun loadMoreArtistAlbums() = catalog.loadMoreArtistAlbums()

    fun loadDiscover(force: Boolean = false) = catalog.loadDiscover(force)

    fun loadUserPlaylists(force: Boolean = false) = userPlaylists.ensureLoaded(force)

    fun createUserPlaylist(
        name: String,
        initialTracks: List<Track> = emptyList(),
        onCreated: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) = userPlaylists.create(name, initialTracks, onCreated, onError)

    fun renameUserPlaylist(id: String, name: String, onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) =
        userPlaylists.rename(id, name, onSuccess, onError)

    fun deleteUserPlaylist(id: String, onDeleted: () -> Unit = {}, onError: (String) -> Unit = {}) =
        userPlaylists.delete(id, onDeleted, onError)

    fun addToUserPlaylist(id: String, tracks: List<Track>, onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) =
        userPlaylists.addTracks(id, tracks, onSuccess, onError)

    fun removeFromUserPlaylist(id: String, track: Track, onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) =
        userPlaylists.removeTrack(id, track, onSuccess, onError)

    fun openUserPlaylist(id: String) = userPlaylists.openDetail(id)

    fun closeUserPlaylist() = userPlaylists.closeDetail()

    fun addTracksToQueue(tracks: List<Track>, label: String) {
        if (_state.value.room == null) return
        submitTracksToQueue(tracks, label)
    }

    fun loadHotSongs(source: String? = null, refresh: Boolean = false) =
        if (source == null) hotSongs.load(refresh = refresh) else hotSongs.load(source, refresh)

    fun loadMoreHotSongs() = hotSongs.loadMore()

    /** Side lookup for the platform video cover; never blocks playback and stays null on any failure. */
    fun refreshDynamicCover(track: Track?, enabled: Boolean) {
        val room = _state.value.room
        val server = activeServer
        val key = track?.takeIf { enabled }?.let(::dynamicCoverKey)
        if (track == null || key == null || room == null || server == null) {
            dynamicCoverJob?.cancel()
            _dynamicCover.value = null
            return
        }
        if (_dynamicCover.value?.key == key) return
        dynamicCoverJob?.cancel()
        _dynamicCover.value = DynamicCoverState(key, null)
        dynamicCoverJob = viewModelScope.launch {
            delay(350)
            val url = runCatching { api.dynamicCover(server, track, room.id) }.getOrNull()
            _dynamicCover.update { state -> if (state?.key == key) state.copy(url = url) else state }
        }
    }

    fun refreshLike(track: Track?) {
        val room = _state.value.room
        val server = activeServer
        if (track == null || track.source != "netease" || room == null || server == null) {
            likeJob?.cancel()
            _likeState.value = null
            return
        }
        val key = trackLikeKey(track)
        if (_likeState.value?.key == key) return
        likeJob?.cancel()
        _likeState.value = TrackLikeState(key, liked = false, busy = true)
        likeJob = viewModelScope.launch {
            runCatching { api.isLiked(server, track, room.id) }
                .onFailure {
                    if (it is CancellationException) throw it
                    _likeState.update { state -> if (state?.key == key) null else state }
                }
                .onSuccess { liked ->
                    _likeState.update { state -> if (state?.key == key) state.copy(liked = liked, busy = false) else state }
                }
        }
    }

    fun toggleLike(track: Track) {
        val room = _state.value.room ?: return
        val server = activeServer ?: return
        val key = trackLikeKey(track)
        val current = _likeState.value?.takeIf { it.key == key && !it.busy } ?: return
        val target = !current.liked
        _likeState.value = current.copy(liked = target, busy = true)
        likeJob = viewModelScope.launch {
            runCatching { api.setLiked(server, track, room.id, target) }
                .onFailure {
                    if (it is CancellationException) throw it
                    _likeState.update { state -> if (state?.key == key) state.copy(liked = !target, busy = false) else state }
                    setNotice(it.message ?: "操作失败", isError = true)
                }
                .onSuccess { liked ->
                    _likeState.update { state -> if (state?.key == key) state.copy(liked = liked, busy = false) else state }
                }
        }
    }

    private fun trackLikeKey(track: Track): String = "${track.source}:${track.sourceId.ifBlank { track.id }}"

    fun likeTrack(track: Track) {
        val room = _state.value.room ?: return setNotice("加入房间后才能收藏到网易云", isError = true)
        val server = activeServer ?: return
        if (track.source != "netease") return
        viewModelScope.launch {
            runCatching { api.setLiked(server, track, room.id, liked = true) }
                .onFailure {
                    if (it is CancellationException) throw it
                    setNotice(it.message ?: "收藏失败", isError = true)
                }
                .onSuccess { liked ->
                    val key = trackLikeKey(track)
                    _likeState.update { state -> if (state?.key == key) state.copy(liked = liked) else state }
                    setNotice(if (liked) "已收藏到网易云「我喜欢的音乐」" else "收藏失败", isError = !liked)
                }
        }
    }

    fun openPlaylist(playlist: Playlist) {
        val roomId = _state.value.room?.id
        val server = activeServer ?: return
        playlistJob?.cancel()
        playlistAddAllJob?.cancel()
        playlistContext = PlaylistContext(playlist.source, playlist.id, roomId)
        _state.value = _state.value.copy(
            platformHub = _state.value.platformHub.copy(
                selectedPlaylist = playlist,
                playlistTracks = emptyList(),
                playlistOffset = 0,
                playlistTotal = 0,
                playlistHasMore = false,
                playlistLoading = true,
                playlistLoadingMore = false,
                playlistAddingAll = false,
                playlistError = null,
                playlistLoadMoreError = null,
                playlistAddAllError = null,
            ),
        )
        requestPlaylistPage(server, playlist, roomId, offset = 0, append = false)
    }

    fun closePlaylist() {
        playlistJob?.cancel()
        playlistAddAllJob?.cancel()
        playlistContext = null
        _state.value = _state.value.copy(
            platformHub = _state.value.platformHub.copy(
                selectedPlaylist = null,
                playlistTracks = emptyList(),
                playlistOffset = 0,
                playlistTotal = 0,
                playlistHasMore = false,
                playlistLoading = false,
                playlistLoadingMore = false,
                playlistAddingAll = false,
                playlistError = null,
                playlistLoadMoreError = null,
                playlistAddAllError = null,
            ),
        )
    }

    fun retryPlaylistPage() {
        val hub = _state.value.platformHub
        val playlist = hub.selectedPlaylist ?: return
        val context = playlistContext ?: return
        val server = activeServer ?: return
        if (hub.playlistLoading || hub.playlistLoadingMore || hub.playlistAddingAll) return
        if (hub.playlistTracks.isEmpty()) {
            requestPlaylistPage(server, playlist, context.roomId, 0, append = false)
        } else if (hub.playlistLoadMoreError != null && hub.playlistHasMore) {
            requestPlaylistPage(server, playlist, context.roomId, hub.playlistOffset, append = true)
        }
    }

    fun retryPlaylistLoadAll(playlist: Playlist) {
        if (_state.value.platformHub.playlistAddAllError != null) addPlaylistTracksToQueue(playlist)
    }

    fun loadMorePlaylistTracks() {
        val hub = _state.value.platformHub
        val playlist = hub.selectedPlaylist ?: return
        val context = playlistContext ?: return
        val server = activeServer ?: return
        if (hub.playlistLoading || hub.playlistLoadingMore || hub.playlistAddingAll || !hub.playlistHasMore ||
            hub.playlistLoadMoreError != null
        ) return
        requestPlaylistPage(server, playlist, context.roomId, hub.playlistOffset, append = true)
    }

    fun addPlaylistTracksToQueue(playlist: Playlist) {
        val room = _state.value.room ?: return
        val server = activeServer ?: return
        val expected = PlaylistContext(playlist.source, playlist.id, room.id)
        if (playlistContext != expected || _state.value.platformHub.playlistAddingAll) return
        playlistJob?.cancel()
        playlistAddAllJob?.cancel()
        _state.value = _state.value.copy(
            platformHub = _state.value.platformHub.copy(
                playlistLoading = false,
                playlistLoadingMore = false,
                playlistAddingAll = true,
                playlistAddAllError = null,
            ),
        )
        playlistAddAllJob = viewModelScope.launch {
            var knownTotal: Int? = playlist.trackCount.takeIf { it > 0 }
            runCatching {
                loadCompletePlaylist(
                    loadPage = { offset ->
                        api.playlist(
                            server = server,
                            source = playlist.source,
                            id = playlist.id,
                            roomId = room.id,
                            offset = offset,
                            total = knownTotal,
                            album = playlist.isAlbum,
                        )
                    },
                    onPageLoaded = { tracks, total, hasMore, offset ->
                        if (playlistContext != expected) return@loadCompletePlaylist
                        knownTotal = total.takeIf { it > 0 }
                        _state.value = _state.value.copy(
                            platformHub = _state.value.platformHub.copy(
                                playlistTracks = tracks,
                                playlistOffset = offset,
                                playlistTotal = total,
                                playlistHasMore = hasMore,
                                playlistLoading = false,
                                playlistLoadingMore = false,
                                playlistLoadMoreError = null,
                            ),
                        )
                    },
                )
            }
                .onFailure { if (it is CancellationException) throw it }
                .onSuccess { allTracks ->
                    if (playlistContext != expected || _state.value.room?.id != room.id) return@onSuccess
                    _state.value = _state.value.copy(
                        platformHub = _state.value.platformHub.copy(playlistAddingAll = false),
                    )
                    submitTracksToQueue(allTracks, playlist.name)
                }
                .onFailure { error ->
                    if (playlistContext != expected) return@onFailure
                    AppLogger.error("Playlist", "load all failed source=${playlist.source}", error)
                    _state.value = _state.value.copy(
                        platformHub = _state.value.platformHub.copy(
                            playlistAddingAll = false,
                            playlistAddAllError = error.message ?: "完整歌单加载失败",
                        ),
                    )
                    setNotice(error.message ?: "完整歌单加载失败，请重试", isError = true)
                }
        }
    }

    private fun submitTracksToQueue(allTracks: List<Track>, label: String) {
        val currentRoom = _state.value.room ?: return
        val queueKeys = currentRoom.queue.mapTo(hashSetOf()) { it.queueIdentity() }
        val pendingKeys = queueActions.reservedKeys(queueKeys)
        val plan = planPlaylistQueueBatches(
            tracks = allTracks,
            queueKeys = queueKeys,
            pendingKeys = pendingKeys,
            queueSize = currentRoom.queue.size,
            maxQueueSize = MAX_QUEUE_SIZE,
            maxBatchSize = MAX_QUEUE_BATCH_SIZE,
        )
        if (plan.batches.isEmpty()) {
            val queueFull = currentRoom.queue.size + pendingKeys.size >= MAX_QUEUE_SIZE
            setNotice(if (queueFull) "播放队列已满" else "歌单中的歌曲已全部在队列或待确认列表中")
            return
        }

        var sentCount = 0
        var allSent = true
        for (batch in plan.batches) {
            val sent = socket.emit(
                Events.QUEUE_ADD_BATCH,
                JSONObject()
                    .put("tracks", JSONArray(batch.map { it.toJson() }))
                    .put("playlistName", label),
            )
            if (!sent) {
                allSent = false
                break
            }
            queueActions.reserveAll(batch.map { it.queueIdentity() })
            sentCount += batch.size
        }
        AppLogger.info(
            "Queue",
            "batch all=${allTracks.size} sent=$sentCount label=$label success=$allSent",
        )
        val capacitySuffix = if (plan.skippedForCapacity > 0) {
            "，队列容量不足，另有 ${plan.skippedForCapacity} 首未提交"
        } else {
            ""
        }
        setNotice(
            if (allSent) {
                "已提交 $sentCount 首歌曲到播放队列$capacitySuffix"
            } else {
                "已提交 $sentCount 首，后续批次发送失败，请检查连接"
            },
            isError = !allSent,
        )
    }

    fun playTrack(track: Track) {
        if (canControl()) {
            socket.emit(Events.PLAYER_PLAY, JSONObject().put("track", track.toJson()))
        } else {
            startVote(
                "play-track",
                JSONObject().put("trackId", track.id).put("trackTitle", track.title),
            )
        }
    }

    fun downloadTrack(track: Track) {
        val key = track.offlineDownloadKey()
        if (offlineDownloadJobs[key]?.isActive == true) return
        if (offlineLibrary.playbackUrlFor(track) != null) {
            setNotice("《${track.title}》已下载")
            return
        }
        if (activeServer == null && track.streamUrl.isNullOrBlank()) {
            return setError("请先连接服务器后下载歌曲")
        }
        updateOfflineLibrary { library ->
            library.copy(downloads = library.downloads + (key to OfflineDownloadState(track = track)))
        }
        offlineDownloadJobs[key] = viewModelScope.launch {
            runCatching {
                val resolvedTrack = resolveTrackForDownload(track)
                val target = playbackTarget(resolvedTrack) ?: throw IOException("服务端未返回可下载音频")
                fun updateProgress(progress: Int?) {
                    updateOfflineLibrary { library ->
                        val current = library.downloads[key] ?: return@updateOfflineLibrary library
                        library.copy(downloads = library.downloads + (key to current.copy(progressPercent = progress)))
                    }
                }
                try {
                    offlineLibrary.download(track, target.primaryUrl, ::updateProgress)
                } catch (primaryError: Throwable) {
                    val fallbackUrl = target.fallbackUrl ?: throw primaryError
                    AppLogger.warn("Offline", "primary download failed; retrying fallback track=${track.id}")
                    offlineLibrary.download(track, fallbackUrl, ::updateProgress)
                }
            }.onSuccess {
                updateOfflineLibrary { library ->
                    library.copy(
                        tracks = offlineLibrary.tracks(),
                        downloads = library.downloads - key,
                    )
                }
                setNotice("《${track.title}》已下载")
            }.onFailure { error ->
                if (error is CancellationException) throw error
                updateOfflineLibrary { library -> library.copy(downloads = library.downloads - key) }
                setNotice("《${track.title}》下载失败：${error.message ?: "未知错误"}", isError = true)
            }
            offlineDownloadJobs.remove(key)
        }
    }

    fun removeDownloadedTrack(track: Track) {
        val key = track.offlineDownloadKey()
        offlineDownloadJobs.remove(key)?.cancel()
        val removed = offlineLibrary.remove(track)
        if (!removed) return
        if (nativePlayer.state.value.localPlayback && nativePlayer.state.value.track?.offlineDownloadKey() == key) {
            nativePlayer.stop()
        }
        updateOfflineLibrary { it.copy(tracks = offlineLibrary.tracks(), downloads = it.downloads - key) }
        setNotice("已删除《${track.title}》")
    }

    fun playDownloadedTrack(track: Track) {
        if (_state.value.room != null) {
            setNotice("请先离开房间后播放本地音乐", isError = true)
            return
        }
        val playbackUrl = offlineLibrary.playbackUrlFor(track)
            ?: return setNotice("本地音频不存在，请重新下载", isError = true)
        nativePlayer.load(
            track = track,
            playState = PlayState(isPlaying = true),
            playbackUrl = playbackUrl,
            localPlayback = true,
        )
    }

    fun removeTrack(track: Track) {
        if (canRemoveQueueTrack()) {
            socket.emit(Events.QUEUE_REMOVE, JSONObject().put("trackId", track.id))
        } else {
            startVote(
                "remove-track",
                JSONObject().put("trackId", track.id).put("trackTitle", track.title),
            )
        }
    }

    fun clearQueue() {
        if (!canClearQueue()) return
        val sent = socket.emit(Events.QUEUE_CLEAR)
        if (sent) {
            queueActions.clear()
        }
        setNotice(
            if (sent) "播放列表已清空" else "清空播放列表失败，请检查连接",
            isError = !sent,
        )
    }

    fun moveTrack(track: Track, offset: Int) {
        if (!canControl() || offset == 0) return
        val queue = _state.value.room?.queue.orEmpty()
        val from = queue.indexOfFirst { it.id == track.id }
        val to = from + offset
        if (from < 0 || to !in queue.indices) return
        val reordered = queue.toMutableList()
        val moved = reordered.removeAt(from)
        reordered.add(to, moved)
        emitQueueOrder(reordered, "已发送排序请求")
    }

    fun reorderQueue(roomId: String, original: List<Track>, queue: List<Track>) {
        val room = _state.value.room ?: return
        if (queue == original) return
        if (!canControl() || room.id != roomId || room.queue != original) {
            return setNotice("队列或操作权限已变化，请重试", isError = true)
        }
        emitQueueOrder(queue, "已发送排序请求")
    }

    fun pinTrack(track: Track) {
        if (!canControl()) return
        val room = _state.value.room ?: return
        if (track.id == room.currentTrack?.id) return
        val reordered = room.queue.toMutableList()
        val from = reordered.indexOfFirst { it.id == track.id }
        if (from < 0) return
        val moved = reordered.removeAt(from)
        val currentIndex = reordered.indexOfFirst { it.id == room.currentTrack?.id }
        reordered.add(if (currentIndex >= 0) currentIndex + 1 else 0, moved)
        emitQueueOrder(reordered, "已发送置顶请求")
    }

    fun togglePlayback() {
        if (nativePlayer.state.value.resumingLocally) return
        if (_sleepTimer.value.held || nativePlayer.state.value.interruption != null) {
            resumeLocalPlayback()
            return
        }
        if (nativePlayer.state.value.localPlayback) {
            nativePlayer.toggleLocalPlayback()
            return
        }
        _state.value.playbackFailure?.takeIf { it.event.trackId == _state.value.room?.currentTrack?.id }?.let {
            _state.value = _state.value.copy(playbackFailure = it.copy(visible = true))
            return
        }
        val action = if (_state.value.room?.playState?.isPlaying == true) "pause" else "resume"
        if (canControl()) {
            socket.emit(if (action == "pause") Events.PLAYER_PAUSE else Events.PLAYER_PLAY)
        } else {
            startVote(action)
        }
    }

    fun requestPlayback(playing: Boolean) {
        when (playbackRequestAction(playing, nativePlayer.state.value,
            _state.value.room?.playState?.isPlaying, _sleepTimer.value.held)) {
            PlaybackRequestAction.Ignore -> Unit
            PlaybackRequestAction.ResumeLocal -> resumeLocalPlayback()
            PlaybackRequestAction.ToggleLocal -> nativePlayer.toggleLocalPlayback()
            PlaybackRequestAction.ControlRoom -> togglePlayback()
        }
    }

    fun next() {
        if (!nativePlayer.state.value.localPlayback) controlOrVote(Events.PLAYER_NEXT, "next")
    }

    fun dismissPlaybackFailure() {
        _state.value = _state.value.copy(playbackFailure = _state.value.playbackFailure?.copy(visible = false))
    }

    fun retryPlaybackFailure(degrade: Boolean = false) {
        val issue = _state.value.playbackFailure ?: return
        val room = _state.value.room ?: return
        if (issue.busy || issue.event.trackId != room.currentTrack?.id) return
        val sent = playbackRecovery.retry(degrade, roomStopped = !issue.localOnly && !room.playState.isPlaying)
        if (sent) {
            _state.value = _state.value.copy(playbackFailure = issue.copy(busy = true, message = "正在重新解析音频…"))
        }
    }

    fun switchFailedPlaybackSource() {
        val issue = _state.value.playbackFailure ?: return
        if (issue.busy || issue.event.trackId != _state.value.room?.currentTrack?.id || !canControl()) return
        if (playbackRecovery.requestFallback()) {
            _state.value = _state.value.copy(playbackFailure = issue.copy(busy = true, message = "正在寻找替代音源…"))
        }
    }

    fun skipPlaybackFailure() {
        val issue = _state.value.playbackFailure ?: return
        if (issue.event.trackId != _state.value.room?.currentTrack?.id) return
        clearPlaybackRecovery()
        dismissPlaybackFailure()
        next()
    }

    fun previous() {
        if (!nativePlayer.state.value.localPlayback) controlOrVote(Events.PLAYER_PREV, "prev")
    }

    fun seek(seconds: Double) {
        val trackId = nativePlayer.state.value.track?.id ?: return
        seekTrack(seconds, trackId)
    }

    fun seekTrack(seconds: Double, expectedTrackId: String) {
        if (!seconds.isFinite() || nativePlayer.state.value.track?.id != expectedTrackId) return
        if (nativePlayer.state.value.localPlayback) {
            nativePlayer.seekLocal(seconds)
            return
        }
        if (_state.value.room?.currentTrack?.id != expectedTrackId) return
        if (canControl()) socket.emit(Events.PLAYER_SEEK, JSONObject()
            .put("currentTime", seconds.coerceAtLeast(0.0)).put("trackId", expectedTrackId))
    }

    fun setLyricOffset(track: Track?, offsetMs: Int) {
        val key = lyricOffsetKey(track) ?: return
        val value = offsetMs.coerceIn(-10_000, 10_000)
        val lyricOffsets = _state.value.lyricOffsets.toMutableMap()
        if (value == 0) lyricOffsets.remove(key) else lyricOffsets[key] = value
        appPreferences.persistLyricOffsets(lyricOffsets)
        _state.value = _state.value.copy(lyricOffsets = lyricOffsets)
    }

    fun setPlayMode(mode: String) {
        val description = playModeDescription(mode)
        if (canControl()) {
            socket.emit(Events.PLAYER_SET_MODE, JSONObject().put("mode", mode))
        } else {
            startVote("set-mode", JSONObject().put("mode", mode), description)
        }
    }

    fun sendChat(content: String): Boolean {
        val safe = content.trim().take(500)
        return safe.isNotEmpty() && socket.emit(Events.CHAT_MESSAGE, JSONObject().put("content", safe))
    }

    fun setAppForeground(foreground: Boolean) {
        val resumed = foreground && !appInForeground
        appInForeground = foreground
        if (foreground && chatVisible) chatNotifications.clear()
        if (resumed && _state.value.connectionStatus == ConnectionStatus.Connected) {
            viewModelScope.launch {
                repeat(5) { index ->
                    sendClockPing()
                    if (index < 4) delay(50)
                }
            }
            if (nativePlayer.state.value.playing) {
                socket.emit(Events.PLAYER_SYNC_REQUEST)
                viewModelScope.launch {
                    delay(250)
                    if (nativePlayer.state.value.playing) socket.emit(Events.PLAYER_SYNC_REQUEST)
                }
            }
        }
    }

    fun setChatVisible(visible: Boolean) {
        chatVisible = visible
        if (visible) {
            chatNotifications.clear()
            _state.value = _state.value.copy(chatUnreadCount = 0)
        }
    }

    fun castVote(approve: Boolean) = socket.emit(Events.VOTE_CAST, JSONObject().put("approve", approve))

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    fun clearNotice() {
        _state.value = _state.value.copy(notice = null)
    }

    fun loadMusicDownloadOptions() {
        val room = _state.value.room ?: return
        val track = room.currentTrack ?: return
        val server = activeServer ?: return
        if (downloadOptionsJob?.isActive == true && _state.value.musicDownload.trackId == track.id) return
        downloadOptionsJob?.cancel()
        val sameTrack = _state.value.musicDownload.trackId == track.id
        _state.value = _state.value.copy(
            musicDownload = MusicDownloadState(
                trackId = track.id,
                options = if (sameTrack) _state.value.musicDownload.options else emptyList(),
                optionsLoading = true,
            ),
        )
        downloadOptionsJob = viewModelScope.launch {
            runCatching { musicDownloads.options(server, room.id, track.id) }
                .onFailure { if (it is CancellationException) throw it }
                .onSuccess { response ->
                    if (_state.value.room?.currentTrack?.id != track.id || response.trackId != track.id) return@onSuccess
                    _state.value = _state.value.copy(
                        musicDownload = _state.value.musicDownload.copy(
                            options = response.options,
                            optionsLoading = false,
                            optionsError = null,
                        ),
                    )
                }
                .onFailure { error ->
                    if (_state.value.room?.currentTrack?.id != track.id) return@onFailure
                    _state.value = _state.value.copy(
                        musicDownload = _state.value.musicDownload.copy(
                            optionsLoading = false,
                            optionsError = musicDownloadErrorMessage(error),
                        ),
                    )
                }
        }
    }

    fun updateMusicDownloadDirectory(value: String) {
        val directory = resolveMusicDownloadDirectory(value)
        if (directory == null) {
            setNotice("下载目录必须位于 /storage/emulated/0/Download", isError = true)
            return
        }
        appPreferences.setMusicDownloadDirectory(directory.absolutePath)
        _state.value = _state.value.copy(musicDownloadDirectory = directory.absolutePath)
        setNotice("下载目录已更新")
    }

    fun requestMusicDownloadPermission(quality: String): Boolean {
        val next = io.github.yueby.musictogether.ui.beginMusicDownloadPermission(
            current = _state.value.musicDownload,
            currentTrackId = _state.value.room?.currentTrack?.id,
            quality = quality,
        ) ?: return false
        _state.value = _state.value.copy(musicDownload = next)
        return true
    }

    fun onMusicDownloadPermissionResult(granted: Boolean) {
        val resolved = io.github.yueby.musictogether.ui.resolveMusicDownloadPermission(
            current = _state.value.musicDownload,
            currentTrackId = _state.value.room?.currentTrack?.id,
            granted = granted,
        )
        _state.value = _state.value.copy(musicDownload = resolved.state)
        resolved.startQuality?.let(::downloadCurrentTrack)
    }

    fun reportDownloadStoragePermissionDenied() = onMusicDownloadPermissionResult(false)

    fun downloadCurrentTrack(quality: String) {
        val room = _state.value.room ?: return
        val track = room.currentTrack ?: return
        val server = activeServer ?: return
        val option = _state.value.musicDownload.options.firstOrNull { it.quality == quality }
        if (option == null || _state.value.musicDownload.trackId != track.id) {
            _state.value = _state.value.copy(
                musicDownload = _state.value.musicDownload.copy(
                    lastFailedQuality = quality,
                    downloadError = "下载音质信息不可用，请刷新音质后重试",
                ),
            )
            return
        }
        musicDownloadJob?.cancel()
        val generation = ++musicDownloadGeneration
        _state.value = _state.value.copy(
            musicDownload = _state.value.musicDownload.copy(
                downloadingQuality = quality,
                downloadError = null,
                permissionError = null,
                lastFailedQuality = null,
            ),
        )
        musicDownloadJob = viewModelScope.launch {
            var destination: io.github.yueby.musictogether.network.PendingMusicDownload? = null
            try {
                val speedTracker = DownloadSpeedTracker()
                val fallbackName = suggestedMusicFileName(track, option.format)
                val pending = withContext(Dispatchers.IO) {
                    musicDownloadStorage.create(
                        directoryPath = _state.value.musicDownloadDirectory,
                        fileName = fallbackName,
                        mimeType = musicMimeType(option.format),
                    )
                }
                destination = pending
                val result = musicDownloads.download(
                    server = server,
                    roomId = room.id,
                    trackId = track.id,
                    quality = quality,
                    fallbackFileName = fallbackName,
                    output = pending.output,
                    onProgress = { downloadedBytes, totalBytes ->
                        musicDownloadNotifications.showProgress(
                            track.title,
                            downloadedBytes,
                            totalBytes,
                            speedTracker.record(downloadedBytes),
                        )
                    },
                )
                val averageBytesPerSecond = speedTracker.average(result.downloadedBytes)
                withContext(Dispatchers.IO) { pending.complete() }
                withContext(Dispatchers.IO) {
                    offlineLibrary.registerExternal(track, pending.playbackUri, result.downloadedBytes)
                }
                updateOfflineLibrary { it.copy(tracks = offlineLibrary.tracks()) }
                if (generation == musicDownloadGeneration) {
                    _state.value = _state.value.copy(
                        musicDownload = _state.value.musicDownload.copy(
                            downloadingQuality = null,
                            downloadError = null,
                        ),
                    )
                    setNotice("已保存到 ${pending.displayPath}")
                }
                musicDownloadNotifications.showCompleted(
                    track.title,
                    pending.displayPath,
                    averageBytesPerSecond,
                )
                AppLogger.info("Download", "completed track=${track.id} quality=$quality")
            } catch (error: CancellationException) {
                withContext(NonCancellable + Dispatchers.IO) { runCatching { destination?.abort() } }
                if (generation == musicDownloadGeneration) {
                    _state.value = _state.value.copy(
                        musicDownload = _state.value.musicDownload.copy(downloadingQuality = null),
                    )
                }
                musicDownloadNotifications.showCancelled(track.title)
                throw error
            } catch (error: Throwable) {
                withContext(Dispatchers.IO) { runCatching { destination?.abort() } }
                if (generation != musicDownloadGeneration) return@launch
                val message = musicDownloadErrorMessage(error)
                val sameTrack = _state.value.room?.currentTrack?.id == track.id &&
                    _state.value.musicDownload.trackId == track.id
                if (sameTrack) {
                    _state.value = _state.value.copy(
                        musicDownload = _state.value.musicDownload.copy(
                            downloadingQuality = null,
                            lastFailedQuality = quality,
                            downloadError = message,
                        ),
                    )
                }
                musicDownloadNotifications.showFailed(track.title, message)
                AppLogger.error("Download", "failed track=${track.id} quality=$quality", error)
            }
        }
    }

    fun cancelMusicDownload() {
        musicDownloadGeneration++
        musicDownloadJob?.cancel()
        musicDownloadJob = null
        _state.value = _state.value.copy(
            musicDownload = _state.value.musicDownload.copy(
                downloadingQuality = null,
                downloadError = null,
            ),
        )
        setNotice("下载已取消")
    }

    fun dismissMusicDownload() {
        downloadOptionsJob?.cancel()
        downloadOptionsJob = null
        _state.value = _state.value.copy(
            musicDownload = _state.value.musicDownload.copy(
                optionsLoading = false,
                permissionRequest = null,
            ),
        )
    }

    fun selectUpdateDownloadSource(source: UpdateDownloadSource) {
        appPreferences.setUpdateSource(source)
        _state.value = _state.value.copy(updateSource = source)
    }

    fun checkForAppUpdate(silent: Boolean = false) =
        appUpdates.check(silent = silent, releasesApi = GITHUB_RELEASES_API)

    fun downloadAppUpdate() = appUpdates.download()

    fun cancelAppUpdateDownload() = appUpdates.cancelDownload()

    fun installDownloadedUpdate() = appUpdates.install()

    fun clearLogs() {
        val cleared = AppLogger.clear()
        _state.value = _state.value.copy(
            notice = UiNotice(
                text = if (cleared) "客户端日志已清空" else "清空日志失败",
                isError = !cleared,
            ),
        )
        if (cleared) AppLogger.info("App", "log cleared by user")
    }

    fun currentRole(): String? {
        val state = _state.value
        return state.room?.users?.firstOrNull { it.id == state.userId }?.role
    }

    fun canControl(): Boolean {
        val state = _state.value
        val currentUser = state.room?.users?.firstOrNull { it.id == state.userId }
        return currentUser?.role in setOf("owner", "admin") ||
            currentUser?.isServerAdmin == true ||
            state.accountProfile?.role == "admin"
    }

    fun canRemoveQueueTrack(): Boolean {
        val room = _state.value.room ?: return false
        if (!canControl()) return false
        return !isTemporaryAdmin(room) || room.allowTemporaryAdminTrackRemoval
    }

    fun canClearQueue(): Boolean {
        val room = _state.value.room ?: return false
        if (!canControl()) return false
        return !isTemporaryAdmin(room) || room.allowTemporaryAdminQueueClear
    }

    private fun isTemporaryAdmin(room: io.github.yueby.musictogether.model.RoomState): Boolean {
        val currentUser = room.users.firstOrNull { it.id == _state.value.userId } ?: return false
        return room.temporaryAdminUserId == currentUser.id &&
            currentUser.role == "admin" &&
            !currentUser.isServerAdmin &&
            _state.value.accountProfile?.role != "admin"
    }

    private fun updateServerConnection(url: String, transform: (ServerConnection) -> ServerConnection) {
        val current = _state.value
        _state.value = current.copy(
            servers = current.servers.map { if (it.url == url) transform(it) else it },
        )
    }

    override fun onConnected() {
        val connectedServerUrl = socketServerUrl
        viewModelScope.launch {
            if (connectedServerUrl == null || connectedServerUrl != activeServer?.displayUrl) {
                AppLogger.warn(
                    "WebSocket",
                    "ignore mismatched connection socketServer=$connectedServerUrl activeServer=${activeServer?.displayUrl}",
                )
                socket.disconnect()
                socketServerUrl = null
                return@launch
            }
            AppLogger.info("WebSocket", "connected server=${activeServer?.displayUrl}")
            reconnectJob?.cancel()
            reconnectJob = null
            reconnectBackoff.reset()
            _state.value = _state.value.copy(
                connectionStatus = ConnectionStatus.Connected,
                pingMs = null,
                syncDriftSeconds = 0.0,
                error = null,
            )
            activeServer?.displayUrl?.let { url ->
                updateServerConnection(url) { it.copy(status = ConnectionStatus.Connected, error = null) }
            }
            clock.reset()
            lastRtt = null
            startPeriodicJobs()
            socket.emit(Events.ROOM_LIST)
            val entry = _state.value.roomEntry
            val creation = pendingRoomCreation
            pendingRoomCreation = null
            if (creation != null && entry.busy && entry.kind == RoomEntryKind.Create && entry.serverUrl == connectedServerUrl) {
                emitCreateRoom(creation)
            } else {
                desiredRoomId?.let { roomId ->
                    if (entry.shouldJoinOnConnect(connectedServerUrl, roomId, _state.value.room?.id)) {
                        emitJoin(roomId, desiredRoomPassword.orEmpty())
                    }
                }
            }
        }
    }

    override fun onDisconnected(reason: String?) {
        val disconnectedServerUrl = socketServerUrl
        viewModelScope.launch {
            if (disconnectedServerUrl != activeServer?.displayUrl) return@launch
            AppLogger.warn("WebSocket", "disconnected reason=${reason.orEmpty()}")
            clearPlaybackRecovery()
            stopPeriodicJobs()
            clock.reset()
            lastRtt = null
            recoveredTrackId = null
            queueActions.clear()
            resetPlatformRoomState()
            _state.value = _state.value.copy(
                connectionStatus = ConnectionStatus.Disconnected,
                pingMs = null,
                syncDriftSeconds = 0.0,
                audioProxyPolicy = AudioProxyPolicy(),
            )
            activeServer?.displayUrl?.let { url ->
                updateServerConnection(url) { it.copy(status = ConnectionStatus.Disconnected, error = reason) }
            }
            val entry = _state.value.roomEntry
            if (entry.busy) {
                when (entry.kind) {
                    RoomEntryKind.Create -> abortRoomEntry(RoomEntryKind.Create, "连接已断开，创建未完成，请重试", "DISCONNECTED")
                    RoomEntryKind.Join -> abortRoomEntry(RoomEntryKind.Join, "连接已断开，加入未完成，请重试", "DISCONNECTED")
                    null -> Unit
                }
            }
            failPendingRoomSettings("连接已断开，设置未确认，请重试")
            if (shouldReconnect) scheduleReconnect()
        }
    }

    override fun onEvent(event: String, data: Any?) {
        val eventServerUrl = socketServerUrl
        viewModelScope.launch {
            if (eventServerUrl == activeServer?.displayUrl) {
                handleEvent(event, data)
            } else {
                AppLogger.warn(
                    "WebSocket",
                    "ignore event=$event socketServer=$eventServerUrl activeServer=${activeServer?.displayUrl}",
                )
            }
        }
    }

    private fun handleEvent(event: String, data: Any?) {
        if (event != Events.NTP_PONG && event != Events.PLAYER_SYNC_RESPONSE) {
            AppLogger.debug("WebSocket", "received event=$event")
        }
        when (event) {
            "connect_error" -> setError((data as? JSONObject)?.optString("message") ?: "连接认证失败")
            Events.SERVER_AUDIO_PROXY_POLICY -> {
                val value = data as? JSONObject ?: return
                applyAudioProxyPolicy(
                    AudioProxyPolicy(
                        kugouForceProxy = value.optBoolean("kugouForceProxy", true),
                    ),
                )
            }
            Events.ROOM_CREATED -> {
                val value = data as? JSONObject ?: return
                waitingForCreateRoom = false
                if (_state.value.roomEntry.kind == RoomEntryKind.Create) completeRoomEntry()
                if (!waitingForJoinRoomState) desiredRoomId = value.optString("roomId")
                value.stringOrNull("userId")?.let { userId ->
                    _state.value = _state.value.copy(userId = userId)
                }
                refreshAccount(showError = false)
            }
            Events.ROOM_STATE -> {
                val parsedRoom = (data as? JSONObject)?.toRoomState()?.let(::resolveRoomAvatarUrls) ?: return
                val previousRoom = _state.value.room
                val room = if (parsedRoom.bannedMembers == null && previousRoom?.id == parsedRoom.id &&
                    canModerateRoom(parsedRoom, _state.value.userId, _state.value.accountProfile?.role == "admin")
                ) parsedRoom.copy(bannedMembers = previousRoom.bannedMembers) else parsedRoom
                handleCurrentTrackChanged(room.currentTrack?.id)
                val isJoinSnapshot = waitingForJoinRoomState && desiredRoomId == room.id
                if (isJoinSnapshot) waitingForJoinRoomState = false
                if ((isJoinSnapshot || !_state.value.roomEntry.busy) && _state.value.roomEntry.kind == RoomEntryKind.Join &&
                    _state.value.roomEntry.roomId == room.id
                ) {
                    completeRoomEntry()
                }
                if (!waitingForJoinRoomState) desiredRoomId = room.id
                if (_state.value.room?.id != room.id || _state.value.room?.currentTrack?.id != room.currentTrack?.id) {
                    clearPlaybackRecovery()
                }
                _state.value = _state.value.copy(
                    room = room,
                    playbackFailure = pendingPlaybackFailure?.takeIf { it.trackId == room.currentTrack?.id }
                        ?.let { PlaybackFailureState(it) }
                        ?: _state.value.playbackFailure?.takeIf { it.event.trackId == room.currentTrack?.id },
                    chatUnreadCount = if (isJoinSnapshot) 0 else _state.value.chatUnreadCount,
                )
                if (previousRoom?.id != room.id) clearPendingRoomSettings() else reconcileRoomSettingsWithRoom()
                pendingPlaybackFailure = null
                if (_state.value.accountProfile == null) refreshAccount(showError = false)
                restorePlatformAccounts(room.id)
                if (room.currentTrack == null) {
                    recoveredTrackId = null
                    lyricJob?.cancel()
                    _state.value = _state.value.copy(lyrics = LyricsState())
                    nativePlayer.stop()
                } else {
                    if (room.currentTrack.streamUrl == null) nativePlayer.showUnavailableTrack(room.currentTrack)
                    val needsRecovery = room.currentTrack.streamUrl != null &&
                        nativePlayer.state.value.track?.id != room.currentTrack.id
                    if (needsRecovery) {
                        recoveredTrackId = if (isJoinSnapshot) room.currentTrack.id else null
                        AppLogger.info("Sync", "recover immediately from room state track=${room.currentTrack.id}")
                        loadTrack(room.currentTrack, room.playState)
                    }
                    if (_state.value.lyrics.trackId != room.currentTrack.id) loadLyrics(room.currentTrack)
                }
            }
            Events.ROOM_REJOIN_TOKEN -> {
                val value = data as? JSONObject ?: return
                val roomId = value.optString("roomId")
                val token = value.optString("token")
                val expiresAt = value.optLong("expiresAt")
                appPreferences.saveRoomRejoin(
                    serverUrl = activeServer?.displayUrl.orEmpty(),
                    roomId = roomId,
                    token = token,
                    expiresAt = expiresAt,
                )
            }
            Events.ROOM_LIST_UPDATE -> {
                val rooms = (data as? JSONArray)?.toRoomList().orEmpty()
                _state.value = _state.value.copy(rooms = rooms)
                activeServer?.displayUrl?.let { url ->
                    updateServerConnection(url) { it.copy(rooms = rooms, error = null) }
                }
            }
            Events.ROOM_SETTINGS -> {
                val value = data as? JSONObject ?: return
                updateRoom {
                    it.copy(
                        name = value.optString("name", it.name),
                        temporaryAdminUserId = if (value.has("temporaryAdminUserId")) {
                            value.stringOrNull("temporaryAdminUserId")
                        } else {
                            it.temporaryAdminUserId
                        },
                        hasPassword = value.optBoolean("hasPassword", it.hasPassword),
                        hidden = value.optBoolean("hidden", it.hidden),
                        permanent = value.optBoolean("permanent", it.permanent),
                        allowTemporaryAdminTrackRemoval = value.optBoolean(
                            "allowTemporaryAdminTrackRemoval",
                            it.allowTemporaryAdminTrackRemoval,
                        ),
                        allowTemporaryAdminQueueClear = value.optBoolean(
                            "allowTemporaryAdminQueueClear",
                            it.allowTemporaryAdminQueueClear,
                        ),
                        roamingEnabled = value.optBoolean("roamingEnabled", it.roamingEnabled),
                        roamingSource = value.optString("roamingSource", it.roamingSource),
                        roamingMode = value.optString("roamingMode", it.roamingMode),
                        audioQuality = value.audioQuality("audioQuality", it.audioQuality),
                        automixEnabled = value.optBoolean("automixEnabled", it.automixEnabled),
                        transitionMode = value.optString("transitionMode", it.transitionMode),
                    )
                }
                reconcileRoomSettingsWithRoom()
            }
            Events.ROOM_USER_JOINED -> {
                val user = (data as? JSONObject)?.toUser()?.let(::resolveUserAvatarUrl) ?: return
                val now = System.currentTimeMillis()
                updateRoom { room ->
                    val members = room.members
                    val updatedMembers = if (members.any { it.id == user.id }) {
                        members.map { member ->
                            if (member.id == user.id) {
                                member.copy(
                                    nickname = user.nickname,
                                    role = user.role,
                                    avatarUrl = user.avatarUrl,
                                    isServerAdmin = user.isServerAdmin,
                                    client = user.client ?: member.client,
                                    clients = user.clients.ifEmpty { member.clients },
                                    isOnline = true,
                                    lastSeenAt = now,
                                )
                            } else {
                                member
                            }
                        }
                    } else if (room.hasMemberRoster) {
                        members
                    } else {
                        members + RoomMember(
                            id = user.id,
                            nickname = user.nickname,
                            role = user.role,
                            avatarUrl = user.avatarUrl,
                            isServerAdmin = user.isServerAdmin,
                            client = user.client,
                            clients = user.clients,
                            isOnline = true,
                            joinedAt = now,
                            lastSeenAt = now,
                        )
                    }
                    room.copy(
                        users = room.users.filterNot { it.id == user.id } + user,
                        members = updatedMembers,
                    )
                }
            }
            Events.ROOM_USER_LEFT -> {
                val userId = (data as? JSONObject)?.stringOrNull("id") ?: return
                val now = System.currentTimeMillis()
                updateRoom { room ->
                    room.copy(
                        users = room.users.filterNot { it.id == userId },
                        members = room.members.map { member ->
                            if (member.id == userId) member.copy(isOnline = false, lastSeenAt = now) else member
                        },
                    )
                }
            }
            Events.ROOM_ROLE_CHANGED -> {
                val value = data as? JSONObject ?: return
                val userId = value.stringOrNull("userId") ?: return
                val role = value.stringOrNull("role") ?: return
                updateRoom { room ->
                    room.copy(
                        users = room.users.map { user -> if (user.id == userId) user.copy(role = role) else user },
                        members = room.members.map { member ->
                            if (member.id == userId) member.copy(role = role) else member
                        },
                    )
                }
                reconcileRoomSettingsWithRoom()
            }
            Events.ROOM_ERROR -> {
                val message = (data as? JSONObject)?.optString("message") ?: "房间操作失败"
                val code = (data as? JSONObject)?.optString("code")
                val wasJoining = waitingForJoinRoomState && code in setOf(
                    "WRONG_PASSWORD", "ROOM_NOT_FOUND", "BANNED_FROM_ROOM", "JOIN_FAILED",
                )
                if (wasJoining) waitingForJoinRoomState = false
                if (code == "KICKED_FROM_ROOM" || code == "BANNED_FROM_ROOM") {
                    val affectedRoom = if (wasJoining) desiredRoomId else _state.value.room?.id
                    affectedRoom?.let { appPreferences.clearRoomRejoin(activeServer?.displayUrl.orEmpty(), it) }
                    if (code == "KICKED_FROM_ROOM" || affectedRoom == _state.value.room?.id) {
                        clearRoomSession()
                    } else {
                        desiredRoomId = _state.value.room?.id
                        desiredRoomPassword = null
                    }
                    if (wasJoining) finishRoomEntryError(message, code) else setError(message)
                    return
                }
                if (wasJoining) {
                    val failedRoomId = desiredRoomId
                    AppLogger.warn(
                        "Room",
                        "join failed room=${failedRoomId.orEmpty()} server=${socketServerUrl.orEmpty()} message=$message",
                    )
                    if (failedRoomId != null && message.contains("不存在")) {
                        _state.value = _state.value.copy(rooms = _state.value.rooms.filterNot { it.id == failedRoomId })
                        socketServerUrl?.let { url ->
                            updateServerConnection(url) { connection ->
                                connection.copy(rooms = connection.rooms.filterNot { it.id == failedRoomId })
                            }
                        }
                        socket.emit(Events.ROOM_LIST)
                    }
                    desiredRoomId = null
                    desiredRoomPassword = null
                    finishRoomEntryError(message, code)
                    return
                }
                if (code in setOf("RATE_LIMITED", "INVALID_INPUT", "INTERNAL")) {
                    val outside = _state.value.room == null
                    if (waitingForCreateRoom && abortRoomEntry(RoomEntryKind.Create, message, code) && outside) return
                    if (outside && waitingForJoinRoomState && abortRoomEntry(RoomEntryKind.Join, message, code)) return
                }
                if (queueActions.hasPending()) {
                    queueActions.clear()
                    setError("点歌失败：$message")
                } else if (code != "NO_PERMISSION" || !failPendingRoomSettings(message)) {
                    setError(message)
                }
            }
            Events.QUEUE_UPDATED -> {
                val queueJson = (data as? JSONObject)?.optJSONArray("queue") ?: JSONArray()
                val queue = List(queueJson.length()) { index -> queueJson.getJSONObject(index).toTrack() }
                updateRoom { it.copy(queue = queue) }
                val queueKeys = queue.mapTo(hashSetOf()) { it.queueIdentity() }
                val action = queueActions.completePublished(queueKeys)
                if (action != null) {
                    _state.value = _state.value.copy(
                        notice = UiNotice(
                            text = if (action.pinned) "已置顶点歌：《${action.title}》" else "点歌成功：《${action.title}》",
                        ),
                    )
                }
            }
            Events.PLAYER_PLAY -> {
                val value = data as? JSONObject ?: return
                val track = value.optJSONObject("track")?.toTrack() ?: return
                val playState = value.optJSONObject("playState")?.toPlayState() ?: PlayState()
                val currentRoom = _state.value.room ?: return
                if (isStalePlaybackAction(playState, currentRoom.playState)) return
                pendingPlaybackFailure = null
                clearPlaybackRecovery()
                handleCurrentTrackChanged(track.id)
                _state.value = _state.value.copy(playbackFailure = null)
                updateRoom { it.copy(currentTrack = track, playState = playState) }
                _state.value = _state.value.copy(syncDriftSeconds = 0.0)
                if (_state.value.lyrics.trackId != track.id) loadLyrics(track)
                if (recoveredTrackId == track.id && nativePlayer.state.value.track?.id == track.id) {
                    AppLogger.info("Sync", "skip duplicate join PLAYER_PLAY track=${track.id}")
                    recoveredTrackId = null
                } else {
                    // Bending the outgoing tempo is local; with others listening every device has to keep one speed.
                    val solo = (_state.value.room?.users?.sumOf { it.clients.size.coerceAtLeast(1) } ?: 0) <= 1
                    val transition = value.optJSONObject("automix")?.toAutomixTransition()
                    loadTrack(track, playState, if (solo) transition else transition?.copy(stretch = 1.0))
                }
            }
            Events.PLAYER_TRACK_METADATA_UPDATED -> {
                val track = (data as? JSONObject)?.optJSONObject("track")?.toTrack() ?: return
                updateRoom { it.copy(currentTrack = track) }
                nativePlayer.updateTrackMetadata(track)
                loadLyrics(track)
            }
            Events.PLAYER_STREAM_REFRESHED -> {
                val track = (data as? JSONObject)?.optJSONObject("track")?.toTrack() ?: return
                val room = _state.value.room ?: return
                if (room.currentTrack?.id != track.id || track.streamUrl.isNullOrBlank()) return
                if (room.currentTrack.source != track.source || room.currentTrack.urlId != track.urlId) return
                updateRoom { current ->
                    current.copy(
                        currentTrack = track,
                        queue = current.queue.map { item -> if (item.id == track.id) track else item },
                    )
                }
                nativePlayer.updateTrackMetadata(track)
            }
            Events.PLAYER_SOURCE_SWITCHED -> {
                val value = data as? JSONObject ?: return
                val track = value.optJSONObject("track")?.toTrack() ?: return
                val room = _state.value.room ?: return
                if (room.currentTrack?.id != track.id || track.streamUrl.isNullOrBlank()) return
                _state.value = _state.value.copy(playbackFailure = null)
                val currentTime = value.optDouble("currentTime", room.playState.currentTime)
                val isPlaying = value.optBoolean("isPlaying", room.playState.isPlaying)
                val playState = PlayState(
                    isPlaying = isPlaying,
                    currentTime = currentTime,
                    serverTimestamp = clock.serverTime(),
                    serverTimeToExecute = clock.serverTime(),
                    revision = room.playState.revision,
                )
                updateRoom { current ->
                    current.copy(
                        currentTrack = track,
                        queue = current.queue.map { item -> if (item.id == track.id) track else item },
                        playState = playState,
                    )
                }
                playbackRecoveryContext()?.let(playbackRecovery::onSourceSwitched)
                loadTrack(track, playState)
                loadLyrics(track)
                setNotice("已切换到可用音源")
            }
            Events.PLAYER_PLAYBACK_FAILURE -> {
                val failure = (data as? JSONObject)?.toPlaybackFailureEvent() ?: return
                handlePlaybackFailure(failure)
            }
            Events.PLAYER_PAUSE -> handleScheduledState(data) {
                playbackRecovery.cancelPending()
                _state.value = _state.value.copy(playbackFailure = _state.value.playbackFailure?.copy(busy = false))
                nativePlayer.pause(it)
            }
            Events.PLAYER_RESUME -> handleScheduledState(data) { nativePlayer.resume(it) }
            Events.PLAYER_SEEK -> handleScheduledState(data) { nativePlayer.seek(it) }
            Events.PLAYER_SYNC_RESPONSE -> {
                val value = data as? JSONObject ?: return
                if (!clock.calibrated) return
                val serverTimestamp = value.optLong("serverTimestamp")
                val room = _state.value.room ?: return
                if (!canApplyPlaybackSync(
                    value.has("trackId"), value.stringOrNull("trackId"), room.currentTrack?.id,
                    nativePlayer.state.value.track?.id, serverTimestamp, room.playState,
                )) return
                val snapshotPosition = value.optDouble("currentTime").takeIf { it.isFinite() && it >= 0 } ?: return
                if (nativePlayer.state.value.resumingLocally && serverTimestamp >= localResumeRequestedAt) {
                    nativePlayer.resumeFromRoomSnapshot(room.currentTrack?.id ?: return, PlayState(
                        isPlaying = value.optBoolean("isPlaying"),
                        currentTime = snapshotPosition,
                        serverTimestamp = serverTimestamp,
                        revision = room.playState.revision,
                    ))
                    return
                }
                val networkDelay = ((clock.serverTime() - serverTimestamp) / 1000.0).coerceIn(0.0, 5.0)
                val expected = snapshotPosition + if (value.optBoolean("isPlaying")) networkDelay else 0.0
                nativePlayer.correctDrift(expected, value.optBoolean("isPlaying"), clock.medianRtt)?.let { drift ->
                    _state.value = _state.value.copy(syncDriftSeconds = drift)
                }
            }
            Events.CHAT_HISTORY -> {
                val array = data as? JSONArray ?: JSONArray()
                _state.value = _state.value.copy(
                    messages = List(array.length()) { array.getJSONObject(it).toChatMessage() },
                    chatUnreadCount = 0,
                )
            }
            Events.CHAT_MESSAGE -> {
                val message = (data as? JSONObject)?.toChatMessage() ?: return
                val current = _state.value
                _state.value = current.copy(
                    messages = (current.messages + message).takeLast(200),
                    chatUnreadCount = nextChatUnreadCount(
                        currentCount = current.chatUnreadCount,
                        message = message,
                        currentUserId = current.userId,
                        chatVisible = chatVisible,
                    ),
                )
                if (
                    message.type == "user" &&
                    message.userId != _state.value.userId &&
                    (!appInForeground || !chatVisible)
                ) {
                    chatNotifications.show(_state.value.room?.name ?: "Music Together", message)
                }
            }
            Events.VOTE_STARTED -> {
                val vote = (data as? JSONObject)?.toVoteState() ?: return
                AppLogger.info("Vote", "started id=${vote.id} action=${vote.action} initiator=${vote.initiatorId}")
                _state.value = _state.value.copy(activeVote = vote)
            }
            Events.VOTE_RESULT -> {
                val value = data as? JSONObject
                val vote = _state.value.activeVote
                val action = value?.optString("action")?.takeIf { it.isNotBlank() } ?: vote?.action.orEmpty()
                val passed = value?.optBoolean("passed") == true
                val reason = value?.optString("reason").orEmpty()
                val resultText = if (passed) {
                    "投票通过：${voteActionLabel(action)}"
                } else {
                    "投票未通过：${voteActionLabel(action)}（${voteReasonLabel(reason)}）"
                }
                AppLogger.info("Vote", "result action=$action passed=$passed reason=$reason")
                _state.value = _state.value.copy(
                    activeVote = null,
                    notice = UiNotice(text = resultText, isError = !passed),
                )
            }
            Events.AUTH_QR_GENERATED -> {
                val value = data as? JSONObject ?: return
                val key = value.optString("key")
                val image = value.optString("qrimg")
                if (key.isBlank() || image.isBlank()) return
                val current = _state.value.platformHub.qr
                if (!current.open || !current.loading) return
                _state.value = _state.value.copy(
                    platformHub = _state.value.platformHub.copy(
                        qr = current.copy(
                            key = key,
                            imageData = image,
                            status = QR_WAITING_SCAN,
                            message = "等待扫码",
                            loading = false,
                        ),
                    ),
                )
                startQrPolling(current.platform, key)
                AppLogger.info("Auth", "QR generated platform=${current.platform}")
            }
            Events.AUTH_QR_STATUS -> {
                val value = data as? JSONObject ?: return
                val status = value.optInt("status")
                val current = _state.value.platformHub.qr
                val responseKey = value.stringOrNull("key")
                if (current.loading && status != QR_EXPIRED) return
                if (!current.open || (responseKey != null && responseKey != current.key)) return
                if (current.status == QR_EXPIRED || current.status == QR_SUCCESS) return
                _state.value = _state.value.copy(
                    platformHub = _state.value.platformHub.copy(
                        qr = current.copy(
                            status = status,
                            message = value.optString("message"),
                            loading = false,
                        ),
                    ),
                )
                AppLogger.info("Auth", "QR status platform=${current.platform} status=$status")
                if (status == QR_EXPIRED || status == QR_SUCCESS) qrPollJob?.cancel()
                if (status == QR_SUCCESS) {
                    qrCloseJob?.cancel()
                    qrCloseJob = viewModelScope.launch {
                        delay(1_000)
                        closeQrLogin()
                    }
                }
            }
            Events.AUTH_CLAIM_KUGOU_CONCEPT_VIP_RESULT -> {
                val value = data as? JSONObject ?: return
                val success = value.optBoolean("success")
                _state.value = _state.value.copy(
                    platformHub = _state.value.platformHub.copy(claimingKugouConceptVip = false),
                    notice = UiNotice(
                        text = value.optString("message", if (success) "权益领取成功" else "权益领取失败"),
                        isError = !success,
                    ),
                )
            }
            Events.AUTH_SET_COOKIE_RESULT -> {
                val value = data as? JSONObject ?: return
                val platform = value.stringOrNull("platform")
                val success = value.optBoolean("success")
                val reason = value.stringOrNull("reason")
                val automatic = platform != null && autoRestoringPlatforms.remove(platform)
                if (!success && platform == null) autoRestoringPlatforms.clear()
                if (success && platform != null) {
                    value.stringOrNull("cookie")?.let {
                        appPreferences.storePlatformCookie(
                            serverUrl = activeServer?.displayUrl.orEmpty(),
                            platform = platform,
                            cookie = it,
                        )
                    }
                    loadedPlaylistPlatforms.remove(platform)
                    platformPlaylistJobs.remove(platform)?.cancel()
                    val hub = _state.value.platformHub
                    _state.value = _state.value.copy(platformHub = hub.copy(
                        playlists = hub.playlists - platform,
                        playlistsLoading = hub.playlistsLoading - platform,
                        playlistsError = hub.playlistsError - platform,
                    ))
                    requestPlatformStatus()
                }
                if (shouldRemoveStoredPlatformCredential(success, platform, reason)) {
                    appPreferences.removePlatformCookie(activeServer?.displayUrl.orEmpty(), requireNotNull(platform))
                    loadedPlaylistPlatforms.remove(platform)
                    val hub = _state.value.platformHub
                    _state.value = _state.value.copy(
                        platformHub = hub.copy(
                            myAuth = hub.myAuth.filterNot { it.platform == platform },
                            playlists = hub.playlists + (platform to emptyList()),
                        ),
                    )
                }
                val message = if (shouldRemoveStoredPlatformCredential(success, platform, reason)) {
                    "QQ 音乐登录已失效，请重新扫码登录"
                } else {
                    value.optString("message", if (success) "登录成功" else "登录失败")
                }
                AppLogger.info(
                    "Auth",
                    "cookie result platform=${platform.orEmpty()} success=$success automatic=$automatic reason=${reason.orEmpty()}",
                )
                if (!automatic || !success) setNotice(message, isError = !success)
            }
            Events.AUTH_SHARING_RESULT -> (data as? JSONObject)?.let { platformPreferences.onResult(false, it) }
            Events.AUTH_REPORTING_RESULT -> (data as? JSONObject)?.let { platformPreferences.onResult(true, it) }
            Events.AUTH_STATUS_UPDATE -> {
                val array = data as? JSONArray ?: JSONArray()
                val statuses = List(array.length()) { array.getJSONObject(it).toPlatformAuthStatus() }
                _state.value = _state.value.copy(
                    platformHub = _state.value.platformHub.copy(authStatus = statuses),
                )
            }
            Events.AUTH_MY_STATUS -> {
                val array = data as? JSONArray ?: return
                val myAuth = List(array.length()) { array.getJSONObject(it).toMyPlatformAuth() }
                platformStatusProbeJob?.cancel()
                val active = myAuth.filter { it.loggedIn }.mapTo(mutableSetOf()) { it.platform }
                val hub = _state.value.platformHub
                val invalidated = hub.myAuth.filter { old ->
                    old.loggedIn && (old.platform !in active || myAuth.none { it.platform == old.platform && it.nickname == old.nickname })
                }.map { it.platform }
                invalidated.forEach { platform ->
                    loadedPlaylistPlatforms.remove(platform)
                    platformPlaylistJobs.remove(platform)?.cancel()
                }
                _state.value = _state.value.copy(
                    platformHub = hub.copy(
                        myAuth = myAuth, statusLoaded = true, roomRequired = false, statusError = null,
                        playlists = hub.playlists - invalidated,
                        playlistsLoading = hub.playlistsLoading - invalidated.toSet(),
                        playlistsError = hub.playlistsError - invalidated,
                    ),
                )
                myAuth.filter { it.loggedIn }.forEach { auth ->
                    if (
                        auth.platform !in loadedPlaylistPlatforms &&
                        auth.platform !in _state.value.platformHub.playlistsLoading
                    ) fetchMyPlaylists(auth.platform)
                }
            }
            Events.PLAYLIST_MY_LIST -> {
                val value = data as? JSONObject ?: return
                val platform = value.optString("platform")
                if (platform !in supportedPlatforms) return
                if (platform !in _state.value.platformHub.playlistsLoading) return
                platformPlaylistJobs.remove(platform)?.cancel()
                val array = value.optJSONArray("playlists") ?: return failPlatformPlaylist(platform, "未收到有效歌单，请重试")
                val playlists = List(array.length()) { array.getJSONObject(it).toPlaylist() }
                loadedPlaylistPlatforms += platform
                val hub = _state.value.platformHub
                _state.value = _state.value.copy(
                    platformHub = hub.copy(
                        playlists = hub.playlists + (platform to playlists),
                        playlistsLoading = hub.playlistsLoading - platform,
                    ),
                )
                AppLogger.info("Playlist", "my list platform=$platform count=${playlists.size}")
            }
            Events.NTP_PONG -> {
                val value = data as? JSONObject ?: return
                val rtt = clock.processPong(value.optLong("clientPingId"), value.optLong("serverTime")) ?: return
                lastRtt = rtt
                _state.value = _state.value.copy(pingMs = clock.medianRtt)
                if (clock.calibrated) AppLogger.debug("Sync", "NTP calibrated rttMs=${lastRtt ?: -1}")
            }
        }
    }

    private fun emitJoin(roomId: String, password: String) {
        clearPlaybackRecovery()
        platformPreferences.cancel()
        pendingPlaybackFailure = null
        val rejoin = appPreferences.roomRejoin(activeServer?.displayUrl.orEmpty(), roomId)
        val token = rejoin.token
        val expires = rejoin.expiresAt
        if (_state.value.room?.id != roomId) {
            _state.value = _state.value.copy(
                messages = emptyList(),
                chatUnreadCount = 0,
                activeVote = null,
            )
        }
        waitingForJoinRoomState = true
        AppLogger.info(
            "Room",
            "join request room=$roomId socketServer=$socketServerUrl activeServer=${activeServer?.displayUrl}",
        )
        val sent = socket.emit(Events.ROOM_JOIN, JSONObject().apply {
            put("roomId", roomId)
            put("nickname", _state.value.nickname.trim())
            if (password.isNotBlank()) put("password", password)
            if (!token.isNullOrBlank() && expires > System.currentTimeMillis()) put("rejoinToken", token)
        })
        if (!sent) {
            waitingForJoinRoomState = false
            if (!abortRoomEntry(RoomEntryKind.Join, "服务器连接尚未就绪，请检查连接后重试", "DISCONNECTED")) {
                setError("服务器连接尚未就绪")
            }
        }
    }

    private fun restorePlatformAccounts(roomId: String) {
        if (restoredAuthRoomId == roomId) return
        cancelPlatformRequests()
        restoredAuthRoomId = roomId
        autoRestoringPlatforms.clear()
        loadedPlaylistPlatforms.clear()
        _state.value = _state.value.copy(
            platformHub = PlatformHubState(statusLoaded = false),
        )
        supportedPlatforms.forEach { platform ->
            val cookie = appPreferences.platformCookie(
                serverUrl = activeServer?.displayUrl.orEmpty(),
                platform = platform,
            ) ?: return@forEach
            autoRestoringPlatforms += platform
            socket.emit(
                Events.AUTH_SET_COOKIE,
                JSONObject().put("platform", platform).put("cookie", cookie),
            )
        }
        requestPlatformStatus()
        AppLogger.info("Auth", "restore room=$roomId accounts=${autoRestoringPlatforms.size}")
    }

    private fun startQrPolling(platform: String, key: String) {
        qrPollJob?.cancel()
        qrPollJob = viewModelScope.launch {
            repeat(90) {
                val qr = _state.value.platformHub.qr
                if (!qr.open || qr.platform != platform || qr.key != key) return@launch
                if (qr.status == QR_EXPIRED || qr.status == QR_SUCCESS) return@launch
                val sent = socket.emit(
                    Events.AUTH_CHECK_QR,
                    JSONObject().put("key", key).put("platform", platform),
                )
                if (!sent) return@launch expireQr("连接已断开，请重新获取")
                delay(2_000)
            }
            expireQr("扫码等待超时，请重新获取")
        }
    }

    private fun requestPlaylistPage(
        server: ServerAddress,
        playlist: Playlist,
        roomId: String?,
        offset: Int,
        append: Boolean,
    ) {
        val expected = PlaylistContext(playlist.source, playlist.id, roomId)
        _state.value = _state.value.copy(
            platformHub = _state.value.platformHub.copy(
                playlistLoading = !append,
                playlistLoadingMore = append,
                playlistError = if (append) _state.value.platformHub.playlistError else null,
                playlistLoadMoreError = null,
            ),
        )
        AppLogger.info("Playlist", "load source=${playlist.source} id=${playlist.id} offset=$offset")
        playlistJob = viewModelScope.launch {
            runCatching {
                api.playlist(
                    server = server,
                    source = playlist.source,
                    id = playlist.id,
                    roomId = roomId,
                    offset = offset,
                    total = playlist.trackCount.takeIf { it > 0 },
                    album = playlist.isAlbum,
                ).also { page ->
                    if (page.hasMore && page.tracks.isEmpty()) throw IOException("歌单分页返回空页")
                }
            }
                .onFailure { if (it is CancellationException) throw it }
                .onSuccess { page ->
                    if (playlistContext != expected) return@onSuccess
                    val old = if (append) _state.value.platformHub.playlistTracks else emptyList()
                    val merged = (old + page.tracks).distinctBy { it.queueIdentity() }
                    _state.value = _state.value.copy(
                        platformHub = _state.value.platformHub.copy(
                            playlistTracks = merged,
                            playlistOffset = offset + page.tracks.size,
                            playlistTotal = page.total,
                            playlistHasMore = page.hasMore,
                            playlistLoading = false,
                            playlistLoadingMore = false,
                            playlistError = null,
                            playlistLoadMoreError = null,
                        ),
                    )
                    AppLogger.info(
                        "Playlist",
                        "loaded source=${playlist.source} page=${page.tracks.size} total=${page.total} hasMore=${page.hasMore}",
                    )
                }
                .onFailure {
                    if (playlistContext != expected) return@onFailure
                    AppLogger.error("Playlist", "load failed source=${playlist.source} offset=$offset", it)
                    val message = it.message ?: "歌单加载失败"
                    _state.value = _state.value.copy(
                        platformHub = _state.value.platformHub.copy(
                            playlistLoading = false,
                            playlistLoadingMore = false,
                            playlistError = if (append) _state.value.platformHub.playlistError else message,
                            playlistLoadMoreError = if (append) message else null,
                        ),
                    )
                }
        }
    }

    private fun resetPlatformRoomState() {
        platformPreferences.cancel()
        pendingPlaybackFailure = null
        searchJob?.cancel()
        clearPlaybackRecovery()
        cancelPlatformRequests()
        playlistJob?.cancel()
        playlistAddAllJob?.cancel()
        recommendationsJob?.cancel()
        downloadOptionsJob?.cancel()
        musicDownloadJob?.cancel()
        catalog.reset()
        hotSongs.reset()
        likeJob?.cancel()
        _likeState.value = null
        playlistContext = null
        restoredAuthRoomId = null
        autoRestoringPlatforms.clear()
        loadedPlaylistPlatforms.clear()
        _state.value = _state.value.copy(
            platformHub = PlatformHubState(),
            searchResults = emptyList(),
            unifiedSearchGroups = emptyList(),
            searchFailedSources = emptyList(),
            searchLoading = false,
            searchLoadingMore = false,
            searchHasMore = false,
            searchHasSearched = false,
            searchError = null,
            playbackFailure = null,
            recommendations = emptyList(),
            recommendationsLoading = false,
            recommendationsLoadingMore = false,
            recommendationsLoaded = false,
            recommendationsError = null,
            musicDownload = MusicDownloadState(),
        )
    }

    private fun handleCurrentTrackChanged(trackId: String?) {
        val downloadTrackId = _state.value.musicDownload.trackId ?: return
        if (downloadTrackId == trackId) return
        musicDownloadGeneration++
        downloadOptionsJob?.cancel()
        musicDownloadJob?.cancel()
        downloadOptionsJob = null
        musicDownloadJob = null
        _state.value = _state.value.copy(musicDownload = MusicDownloadState())
    }

    private fun musicDownloadErrorMessage(error: Throwable): String = when {
        error is ApiException && error.statusCode == 404 && !error.message.orEmpty().contains("切换") ->
            "当前服务端不支持音乐下载"
        error is ApiException && error.statusCode == 409 -> "当前歌曲已切换，请重新打开下载"
        else -> error.message ?: "音乐下载失败，请重试"
    }

    private fun setNotice(message: String, isError: Boolean = false) {
        _state.value = _state.value.copy(notice = UiNotice(text = message, isError = isError))
    }

    private fun playbackRecoveryContext(): PlaybackRecoveryContext? {
        val current = _state.value
        val room = current.room ?: return null
        val track = room.currentTrack ?: return null
        val server = activeServer ?: return null
        if (current.connectionStatus != ConnectionStatus.Connected || desiredRoomId != room.id) return null
        return PlaybackRecoveryContext(
            key = PlaybackRecoveryKey(server.displayUrl, room.id, track.id, track.source, track.urlId),
            track = track,
            canControl = canControl(),
        )
    }

    private fun onNativePlaybackFailure(trackId: String, degrade: Boolean): Boolean {
        if (_state.value.room?.playState?.isPlaying != true) return false
        return playbackRecovery.onMediaFailure(trackId, degrade)
    }

    private fun onNativePlaybackReady(trackId: String) {
        playbackRecovery.onReady(trackId)
        val issue = _state.value.playbackFailure
        if (issue?.event?.trackId == trackId && (issue.busy || issue.localOnly)) {
            _state.value = _state.value.copy(playbackFailure = null)
        }
    }

    private fun showLocalPlaybackFailure(message: String) {
        val track = _state.value.room?.currentTrack ?: return
        val previous = _state.value.playbackFailure
        val issue = if (previous?.event?.trackId == track.id) {
            previous.copy(busy = false, visible = true, message = message)
        } else {
            PlaybackFailureState(
                event = PlaybackFailureEvent(
                    track.id, track, PlaybackFailure(track.source, "unknown", retryable = true), "stop",
                ),
                localOnly = true,
                message = message,
            )
        }
        _state.value = _state.value.copy(playbackFailure = issue)
        nativePlayer.setPlaybackError(track.id, message)
    }

    private fun handlePlaybackFailure(failure: PlaybackFailureEvent) {
        val room = _state.value.room ?: return
        // A failed direct-play/next track is published before its ROOM_STATE snapshot.
        if (room.currentTrack?.id != failure.trackId) {
            pendingPlaybackFailure = failure
            return
        }
        clearPlaybackRecovery()
        _state.value = _state.value.copy(playbackFailure = PlaybackFailureState(failure))
    }

    private fun clearPlaybackRecovery() {
        playbackRecovery.reset()
        localResumeJob?.cancel()
        localResumeJob = null
        nativePlayer.cancelLocalResume()
    }

    private suspend fun resolveLocalPlayback(context: PlaybackRecoveryContext, degrade: Boolean): Track? {
        val server = activeServer?.takeIf { it.displayUrl == context.key.server } ?: return null
        if (playbackRecoveryContext()?.key != context.key) return null
        val quality = if (degrade) "128" else _state.value.room?.audioQuality ?: "320"
        val url = api.streamUrl(server, context.track, quality, context.key.roomId, forceRefresh = true) ?: return null
        if (playbackRecoveryContext()?.key != context.key) return null
        return context.track.copy(streamUrl = url, audioQuality = quality)
    }

    private fun reloadLocalPlayback(track: Track): Boolean {
        val room = _state.value.room ?: return false
        val current = room.currentTrack ?: return false
        if (current.id != track.id || current.source != track.source || current.urlId != track.urlId) return false
        val target = playbackTarget(track) ?: return false
        nativePlayer.load(track, room.playState, target.primaryUrl, target.fallbackUrl,
            cacheKey = "${mediaCache.keyFor(track)}:local-retry:${++localRecoverySerial}")
        mediaCache.onLocalTrack()
        return true
    }

    private fun playModeDescription(mode: String): String = when (mode) {
        "sequential" -> "顺序播放，播完队列后停止"
        "loop-all" -> "列表循环，播完队列后从头开始"
        "loop-one" -> "单曲循环，重复播放当前歌曲"
        "shuffle" -> "随机播放，随机选择下一首歌曲"
        else -> "未知播放模式"
    }

    private fun platformLabel(platform: String): String = when (platform) {
        "netease" -> "网易云音乐"
        "tencent" -> "QQ 音乐"
        "kugou" -> "酷狗音乐"
        "kugou_concept" -> "酷狗概念版"
        "bilibili" -> "哔哩哔哩"
        else -> platform
    }

    private fun requestSearchPage(keyword: String, source: String, page: Int, append: Boolean) {
        val server = activeServer ?: run {
            _state.value = _state.value.copy(
                searchLoading = false,
                searchLoadingMore = false,
                searchError = "尚未连接服务端",
            )
            return
        }
        _state.value = _state.value.copy(
            searchLoading = !append,
            searchLoadingMore = append,
            searchError = null,
        )
        AppLogger.info("Search", "start source=$source page=$page keywordLength=${keyword.length}")
        val roomId = _state.value.room?.id
        fun currentSearch() = activeServer?.displayUrl == server.displayUrl && _state.value.room?.id == roomId &&
            _state.value.searchKeyword == keyword && _state.value.searchSource == source
        searchJob = viewModelScope.launch {
            runCatching { api.search(server, keyword, source, roomId, page) }
                .onFailure { if (it is CancellationException) throw it }
                .onSuccess { result ->
                    if (!currentSearch()) return@onSuccess
                    val oldTracks = if (append) _state.value.searchResults else emptyList()
                    val merged = (oldTracks + result.tracks).distinctBy { it.queueIdentity() }
                    AppLogger.info(
                        "Search",
                        "complete source=$source page=${result.page} pageResults=${result.tracks.size} total=${merged.size} hasMore=${result.hasMore}",
                    )
                    _state.value = _state.value.copy(
                        searchResults = merged,
                        unifiedSearchGroups = result.groups,
                        searchFailedSources = result.failedSources,
                        searchLoading = false,
                        searchLoadingMore = false,
                        searchHasMore = result.hasMore,
                        searchPage = result.page,
                        searchError = null,
                    )
                }
                .onFailure {
                    if (!currentSearch()) return@onFailure
                    val message = if (source == "all" && it is ApiException && it.statusCode in setOf(404, 405)) {
                        "当前服务端不支持跨音源搜索，请选择单个平台搜索"
                    } else it.message ?: "搜索失败"
                    AppLogger.error("Search", "failed source=$source page=$page", it)
                    _state.value = _state.value.copy(
                        searchLoading = false,
                        searchLoadingMore = false,
                        searchHasMore = if (append) _state.value.searchHasMore else false,
                        searchError = message,
                        searchResults = if (append) _state.value.searchResults else emptyList(),
                    )
                }
        }
    }

    private fun beginBilibiliCollectionMatch(track: Track, pinned: Boolean, queueTrackId: String? = null) {
        val server = activeServer
        if (server == null || track.urlId.isBlank()) {
            beginBilibiliMetadataMatch(track, pinned, queueTrackId)
            return
        }
        bilibiliCollectionJob?.cancel()
        val pending = BilibiliCollectionState(
            track = track,
            pinned = pinned,
            queueTrackId = queueTrackId,
            loading = true,
        )
        _state.value = _state.value.copy(bilibiliCollection = pending)
        bilibiliCollectionJob = viewModelScope.launch {
            runCatching { api.bilibiliCollection(server, track.urlId) }
                .onFailure { if (it is CancellationException) throw it }
                .onSuccess { result ->
                    val current = _state.value.bilibiliCollection
                    if (current.track?.id != track.id || current.pinned != pinned) return@onSuccess
                    if (result.tracks.size <= 1) {
                        _state.value = _state.value.copy(bilibiliCollection = BilibiliCollectionState())
                        beginBilibiliMetadataMatch(track, pinned, queueTrackId)
                    } else {
                        _state.value = _state.value.copy(
                            bilibiliCollection = pending.copy(
                                title = result.title.ifBlank { "B 站合集" },
                                tracks = result.tracks,
                                loading = false,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    val current = _state.value.bilibiliCollection
                    if (current.track?.id != track.id || current.pinned != pinned) return@onFailure
                    // Older servers do not expose the collection endpoint. Keep
                    // the existing single-video flow as a compatible fallback.
                    _state.value = _state.value.copy(bilibiliCollection = BilibiliCollectionState())
                    AppLogger.warn("Bilibili", "collection lookup failed; treating as single video: ${error.message}")
                    beginBilibiliMetadataMatch(track, pinned, queueTrackId)
                }
        }
    }

    private fun beginBilibiliMetadataMatch(track: Track, pinned: Boolean, queueTrackId: String? = null) {
        requestBilibiliMetadataSearch(
            BilibiliMetadataMatchState(
                track = track,
                pinned = pinned,
                queueTrackId = queueTrackId,
                source = "netease",
                keyword = track.title,
                loading = true,
            ),
        )
    }

    private fun requestBilibiliMetadataSearch(match: BilibiliMetadataMatchState) {
        val server = activeServer ?: return setError("尚未连接服务器")
        bilibiliMetadataSearchJob?.cancel()
        val pending = match.copy(loading = true, error = null)
        _state.value = _state.value.copy(bilibiliMetadataMatch = pending)
        bilibiliMetadataSearchJob = viewModelScope.launch {
            runCatching { api.search(server, pending.keyword, pending.source, _state.value.room?.id, page = 1) }
                .onFailure { if (it is CancellationException) throw it }
                .onSuccess { result ->
                    val current = _state.value.bilibiliMetadataMatch
                    if (
                        current.track?.id != pending.track?.id ||
                        current.source != pending.source ||
                        current.keyword != pending.keyword
                    ) return@onSuccess
                    _state.value = _state.value.copy(
                        bilibiliMetadataMatch = pending.copy(results = result.tracks, loading = false),
                    )
                }
                .onFailure { error ->
                    val current = _state.value.bilibiliMetadataMatch
                    if (
                        current.track?.id != pending.track?.id ||
                        current.source != pending.source ||
                        current.keyword != pending.keyword
                    ) return@onFailure
                    _state.value = _state.value.copy(
                        bilibiliMetadataMatch = pending.copy(loading = false, error = error.message ?: "搜索失败"),
                    )
                }
        }
    }

    private fun emitBilibiliMetadataUpdate(
        trackId: String,
        metadataSource: String? = null,
        lyricId: String? = null,
        picId: String? = null,
        cover: String? = null,
        clearMetadata: Boolean = false,
    ) {
        val payload = JSONObject().put("trackId", trackId)
        if (clearMetadata) {
            payload.put("clearMetadata", true)
        } else {
            payload.put("metadataSource", metadataSource)
            lyricId?.let { payload.put("lyricId", it) }
            picId?.let { payload.put("picId", it) }
            payload.put("cover", cover.orEmpty())
        }
        val sent = socket.emit(Events.QUEUE_UPDATE_METADATA, payload)
        if (!sent) setError("歌词和封面更新失败，请检查连接")
    }

    private fun handleScheduledState(data: Any?, action: (PlayState) -> Unit) {
        val playState = (data as? JSONObject)?.optJSONObject("playState")?.toPlayState() ?: return
        val room = _state.value.room ?: return
        if (isStalePlaybackAction(playState, room.playState)) return
        updateRoom { it.copy(playState = playState) }
        if (!playState.isPlaying) _state.value = _state.value.copy(syncDriftSeconds = 0.0)
        action(playState)
    }

    private fun playbackTarget(
        track: Track,
        policy: AudioProxyPolicy = _state.value.audioProxyPolicy,
    ): PlaybackTarget? = activeServer?.let {
        api.playbackTarget(it, track, _state.value.room?.id, policy)
    } ?: track.streamUrl?.let(::PlaybackTarget)

    private fun loadTrack(track: Track, playState: PlayState, transition: AutomixTransition? = null) {
        offlineLibrary.playbackUrlFor(track)?.let { playbackUrl ->
            AppLogger.info("Player", "load local track=${track.id} source=${track.source}")
            nativePlayer.load(track, playState, playbackUrl)
            mediaCache.onLocalTrack()
            return
        }
        val target = playbackTarget(track)
        AppLogger.info(
            "Player",
            "transport track=${track.id} mode=${if (target?.usesServerProxy == true) "proxy" else "direct"} " +
                "requiresServerProxy=${track.requiresServerProxy}",
        )
        nativePlayer.load(track, playState, target?.primaryUrl, target?.fallbackUrl, cacheKey = mediaCache.keyFor(track), transition = transition)
        mediaCache.onTrackLoaded(track)
    }

    private suspend fun resolveTrackForDownload(track: Track): Track {
        if (!track.streamUrl.isNullOrBlank()) return track
        _state.value.room?.currentTrack
            ?.takeIf { it.offlineDownloadKey() == track.offlineDownloadKey() }
            ?.takeIf { !it.streamUrl.isNullOrBlank() }
            ?.let { return it }
        val server = activeServer ?: throw IOException("尚未连接服务器")
        val bitrate = _state.value.room?.audioQuality ?: "320"
        val streamUrl = api.streamUrl(server, track, bitrate, _state.value.room?.id)
            ?: throw IOException("该音源需要先在房间播放后才能下载")
        return track.copy(streamUrl = streamUrl)
    }

    private fun updateOfflineLibrary(transform: (OfflineLibraryState) -> OfflineLibraryState) {
        _state.value = _state.value.copy(offlineLibrary = transform(_state.value.offlineLibrary))
    }

    private fun applyAudioProxyPolicy(policy: AudioProxyPolicy) {
        val previous = _state.value.audioProxyPolicy
        _state.value = _state.value.copy(audioProxyPolicy = policy)
        val track = _state.value.room?.currentTrack ?: return
        val becameForced =
            (track.source == "kugou" || track.source == "kugou_concept") &&
                !previous.kugouForceProxy &&
                policy.kugouForceProxy
        if (becameForced) {
            playbackTarget(track, policy)?.let { target ->
                nativePlayer.switchPlaybackUrl(track.id, target.primaryUrl)
            }
        }
    }

    private fun updateRoom(transform: (io.github.yueby.musictogether.model.RoomState) -> io.github.yueby.musictogether.model.RoomState) {
        val room = _state.value.room ?: return
        _state.value = _state.value.copy(room = transform(room))
        // Automix switched on, or this device became the one that analyses: start on the playing song now.
        val analysisRoom = automixAnalysisRoom()
        if (analysisRoom != lastAnalysisRoom) {
            lastAnalysisRoom = analysisRoom
            if (analysisRoom != null) mediaCache.onSettingsChanged()
        }
    }

    private var lastAnalysisRoom: String? = null

    private fun resolveRoomAvatarUrls(room: io.github.yueby.musictogether.model.RoomState) = room.copy(
        users = room.users.map(::resolveUserAvatarUrl),
        members = room.members.map { member ->
            member.copy(avatarUrl = resolveAvatarUrl(member.avatarUrl))
        },
    )

    private fun resolveUserAvatarUrl(user: io.github.yueby.musictogether.model.User) = user.copy(
        avatarUrl = resolveAvatarUrl(user.avatarUrl),
    )

    private fun resolveAvatarUrl(avatarUrl: String?): String? =
        activeServer?.let { api.resolveResource(it, avatarUrl) } ?: avatarUrl

    private fun controlOrVote(event: String, voteAction: String) {
        if (canControl()) {
            val data = if (event == Events.PLAYER_NEXT) {
                _state.value.room?.currentTrack?.id?.let { JSONObject().put("trackId", it) }
            } else null
            socket.emit(event, data)
        } else startVote(voteAction)
    }

    private fun emitQueueOrder(queue: List<Track>, successMessage: String) {
        val sent = socket.emit(
            Events.QUEUE_REORDER,
            JSONObject().put("trackIds", JSONArray(queue.map { it.id })),
        )
        AppLogger.info("Queue", "reorder sent=$sent size=${queue.size}")
        _state.value = _state.value.copy(
            notice = UiNotice(
                text = if (sent) successMessage else "队列排序发送失败，请检查连接",
                isError = !sent,
            ),
        )
    }

    private fun emitSearchQueueAction(track: Track, pinned: Boolean) {
        if (rejectDuplicateQueueTrack(track)) return
        val event = if (pinned) Events.QUEUE_INSERT_AFTER_CURRENT else Events.QUEUE_ADD
        val sent = socket.emit(event, JSONObject().put("track", track.toJson()))
        AppLogger.info("Queue", "search action=${if (pinned) "pin" else "add"} track=${track.id} sent=$sent")
        if (sent) {
            val key = track.queueIdentity()
            queueActions.reserve(key, track.title, pinned)
        } else {
            _state.value = _state.value.copy(
                notice = UiNotice(text = "点歌失败：消息未发送，请检查连接", isError = true),
            )
        }
    }

    private fun rejectDuplicateQueueTrack(track: Track): Boolean {
        val key = track.queueIdentity()
        val duplicate = queueActions.contains(key) ||
            _state.value.room?.queue.orEmpty().any { it.queueIdentity() == key }
        if (duplicate) setNotice("《${track.title}》已在播放列表中")
        return duplicate
    }

    private fun startVote(
        action: String,
        payload: JSONObject? = null,
        successDescription: String = voteActionLabel(action),
    ) {
        val sent = socket.emit(Events.VOTE_START, JSONObject().apply {
            put("action", action)
            payload?.let { put("payload", it) }
        })
        AppLogger.info("Vote", "start action=$action sent=$sent")
        _state.value = _state.value.copy(
            notice = UiNotice(
                text = if (sent) "已发起投票：$successDescription" else "投票发送失败，请检查连接",
                isError = !sent,
            ),
        )
    }

    private fun loadLyrics(track: Track) {
        lyricJob?.cancel()
        val server = activeServer ?: return
        val key = listOf(server.displayUrl, track.metadataSource ?: track.source, track.lyricId, track.sourceId).joinToString("|")
        lyricCache.remove(key)?.let { cached ->
            if (System.currentTimeMillis() - cached.first < 30 * 60_000L) {
                lyricCache[key] = cached
                _state.value = _state.value.copy(lyrics = cached.second.copy(trackId = track.id))
                return
            }
        }
        _state.value = _state.value.copy(lyrics = LyricsState(trackId = track.id, loading = true))
        lyricJob = viewModelScope.launch {
            var bestLines = emptyList<io.github.yueby.musictogether.model.LyricLine>()
            var bestSource = ""
            var platformRaw: JSONObject? = null
            var platformLines = emptyList<io.github.yueby.musictogether.model.LyricLine>()
            var ttmlLines = emptyList<io.github.yueby.musictogether.model.LyricLine>()
            fun commit(lines: List<io.github.yueby.musictogether.model.LyricLine>, source: String) {
                if (!isActive || activeServer?.displayUrl != server.displayUrl || _state.value.room?.currentTrack?.id != track.id || lines.isEmpty()) return
                bestLines = lines
                bestSource = source
                val lyrics = LyricsState(trackId = track.id, lines = lines, source = source, loading = false)
                _state.value = _state.value.copy(lyrics = lyrics)
                lyricCache.remove(key)
                lyricCache[key] = System.currentTimeMillis() to lyrics
                while (lyricCache.size > 30) lyricCache.remove(lyricCache.keys.first())
            }
            fun publish(lines: List<io.github.yueby.musictogether.model.LyricLine>, source: String) {
                val reference = platformRaw?.optString("lyric").orEmpty()
                if (preferLyricCandidate(bestLines, lines, reference, source == "ttml")) commit(lines, source)
            }
            coroutineScope {
                val ttml = launch {
                    try {
                        val xml = if (_state.value.ttmlLyricsEnabled) api.ttml(server, track) else null
                        val lines = withContext(Dispatchers.Default) { xml?.let(LyricsParser::parseTtml).orEmpty() }
                        ttmlLines = lines
                        publish(lines, "ttml")
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                    }
                }
                val platform = launch {
                    try {
                        val raw = api.lyrics(server, track)
                        if (raw != null) {
                            platformRaw = raw
                            val parsed = withContext(Dispatchers.Default) { LyricsParser.parseServerResponse(raw) }
                            platformLines = parsed.first
                            publish(parsed.first, parsed.second)
                        }
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                    }
                }
                ttml.join()
                platform.join()
            }
            val supplementCandidates = mutableListOf<JSONObject>()
            val supplementLinesList = mutableListOf<List<io.github.yueby.musictogether.model.LyricLine>>()
            if (track.lyricId?.isNotBlank() == true && track.artist.isNotEmpty() && track.duration > 0 && needsLyricSupplement(bestLines, platformRaw?.optString("lyric").orEmpty())) {
                try {
                    val supplement = api.lyricSupplement(server, track)
                    val array = supplement?.optJSONArray("candidates")
                    if (array != null) {
                        repeat(array.length()) { index -> array.optJSONObject(index)?.let(supplementCandidates::add) }
                    } else if (supplement?.optString("source")?.isNotBlank() == true) {
                        supplementCandidates += supplement
                    }
                    supplementCandidates.forEach { raw ->
                        val parsed = withContext(Dispatchers.Default) { LyricsParser.parseServerResponse(raw) }
                        supplementLinesList += parsed.first
                        publish(parsed.first, "supplement:${raw.optString("source")}:${parsed.second}")
                    }
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                }
            }
            if (bestLines.isNotEmpty()) {
                val auxiliarySources = listOfNotNull(platformRaw) + supplementCandidates
                val enriched = withContext(Dispatchers.Default) {
                    var merged = enrichLyricLines(bestLines, auxiliarySources, ttmlLines)
                    if (merged.any { it.words.size <= 1 }) {
                        val donors = buildList {
                            if (ttmlLines.isNotEmpty() && ttmlLines !== bestLines) add(ttmlLines)
                            if (platformLines.isNotEmpty() && platformLines !== bestLines) add(platformLines)
                            supplementLinesList.forEach { if (it.isNotEmpty() && it !== bestLines) add(it) }
                        }
                        for (donor in donors) {
                            if (merged.none { it.words.size <= 1 }) break
                            if (donor.any { it.words.size > 1 }) {
                                merged = io.github.yueby.musictogether.lyrics.LyricOverlayMerger.overlay(merged, donor)
                            }
                        }
                    }
                    merged
                }
                commit(enriched, bestSource)
            }
            if (isActive && bestLines.isEmpty() && activeServer?.displayUrl == server.displayUrl && _state.value.room?.currentTrack?.id == track.id) {
                _state.value = _state.value.copy(lyrics = LyricsState(trackId = track.id, error = "暂无可用歌词，请稍后重试"))
            }
            val room = _state.value.room
            if (room == null || room.currentTrack?.id != track.id || room.playMode in listOf("shuffle", "loop-one")) return@launch
            val index = room.queue.indexOfFirst { it.id == track.id }
            val next = room.queue.getOrNull(index + 1)
                ?: if (room.playMode == "loop-all") room.queue.firstOrNull() else null
            if (next == null || next.id == track.id) return@launch
            val nextKey = listOf(server.displayUrl, next.metadataSource ?: next.source, next.lyricId, next.sourceId).joinToString("|")
            if (lyricCache[nextKey]?.let { System.currentTimeMillis() - it.first < 30 * 60_000L } == true) return@launch
            try {
                coroutineScope {
                    val ttml = async {
                        val xml = if (_state.value.ttmlLyricsEnabled) api.ttml(server, next) else null
                        withContext(Dispatchers.Default) { xml?.let(LyricsParser::parseTtml).orEmpty() }
                    }
                    val platform = async {
                        val raw = api.lyrics(server, next)
                        raw to withContext(Dispatchers.Default) { raw?.let(LyricsParser::parseServerResponse) }
                    }
                    val ttmlResult = ttml.await()
                    val (nativeRaw, native) = platform.await()
                    val reference = nativeRaw?.optString("lyric").orEmpty()
                    var selectedLines = native?.first.orEmpty()
                    var selectedSource = native?.second.orEmpty()
                    if (preferLyricCandidate(selectedLines, ttmlResult, reference, nextIsTtml = true)) {
                        selectedLines = ttmlResult
                        selectedSource = "ttml"
                    }
                    val supplements = mutableListOf<JSONObject>()
                    if (next.lyricId?.isNotBlank() == true && next.artist.isNotEmpty() && next.duration > 0 && needsLyricSupplement(selectedLines, reference)) {
                        val supplement = api.lyricSupplement(server, next)
                        val candidates = supplement?.optJSONArray("candidates")
                        if (candidates != null) repeat(candidates.length()) { index -> candidates.optJSONObject(index)?.let(supplements::add) }
                        else if (supplement?.optString("source")?.isNotBlank() == true) supplements += supplement
                        supplements.forEach { raw ->
                            val parsed = withContext(Dispatchers.Default) { LyricsParser.parseServerResponse(raw) }
                            if (preferLyricCandidate(selectedLines, parsed.first, reference)) {
                                selectedLines = parsed.first
                                selectedSource = "supplement:${raw.optString("source")}:${parsed.second}"
                            }
                        }
                    }
                    if (selectedLines.isNotEmpty()) {
                        val auxiliarySources = listOfNotNull(nativeRaw) + supplements
                        val enriched = withContext(Dispatchers.Default) { enrichLyricLines(selectedLines, auxiliarySources, ttmlResult) }
                        val selected = LyricsState(
                            trackId = next.id,
                            lines = enriched,
                            source = selectedSource,
                        )
                        lyricCache.remove(nextKey)
                        lyricCache[nextKey] = System.currentTimeMillis() to selected
                        while (lyricCache.size > 30) lyricCache.remove(lyricCache.keys.first())
                    }
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                // Prefetch failure must not replace the current song's lyrics.
            }
        }
    }

    private fun reconnectSocket(server: ServerAddress) {
        if (activeServer?.displayUrl != server.displayUrl) {
            AppLogger.warn(
                "WebSocket",
                "ignore stale reconnect requested=${server.displayUrl} active=${activeServer?.displayUrl}",
            )
            return
        }
        clearPlaybackRecovery()
        platformPreferences.cancel()
        socket.disconnect()
        socketServerUrl = null
        _state.value = _state.value.copy(connectionStatus = ConnectionStatus.Connecting)
        updateServerConnection(server.displayUrl) { it.copy(status = ConnectionStatus.Connecting, error = null) }
        connectPrimarySocket(server)
    }

    private fun emitCreateRoom(creation: PendingRoomCreation) {
        clearPlaybackRecovery()
        platformPreferences.cancel()
        pendingPlaybackFailure = null
        val attempt = roomEntryAttemptId
        accounts.withPersistedNickname {
            if (!_state.value.roomEntry.isCurrentAttempt(RoomEntryKind.Create, attempt)) return@withPersistedNickname
            AppLogger.info(
                "Room",
                "create request socketServer=$socketServerUrl activeServer=${activeServer?.displayUrl}",
            )
            waitingForCreateRoom = true
            val sent = socket.emit(Events.ROOM_CREATE, JSONObject().apply {
                put("nickname", _state.value.nickname.trim())
                if (creation.name.isNotBlank()) put("roomName", creation.name)
                if (creation.password.isNotBlank()) put("password", creation.password)
            })
            if (!sent) {
                waitingForCreateRoom = false
                if (!abortRoomEntry(RoomEntryKind.Create, "服务器连接尚未就绪，请检查连接后重试", "DISCONNECTED")) {
                    setError("服务器连接尚未就绪")
                }
            }
        }
    }

    private fun connectPrimarySocket(server: ServerAddress) {
        socketServerUrl = server.displayUrl
        socket.connect(server)
    }

    private fun clearIdentityBoundClientState(server: ServerAddress) {
        appPreferences.clearIdentityBoundState(server.displayUrl)
        resetPlatformRoomState()
    }

    private fun showNotice(message: String) {
        _state.value = _state.value.copy(notice = UiNotice(text = message))
    }

    private fun requireNickname(notifyGlobally: Boolean = false): Boolean {
        if (_state.value.nickname.trim().isNotEmpty()) return true
        if (notifyGlobally) setError("请先填写昵称")
        return false
    }

    private fun setError(message: String) {
        _state.value = _state.value.copy(error = message)
    }

    private fun scheduleReconnect() {
        if (!shouldReconnect || reconnectJob?.isActive == true) return
        val attempt = reconnectBackoff.nextAttempt()
        if (attempt == null) {
            shouldReconnect = false
            val message = "连接失败，已停止自动重试，请手动重试"
            AppLogger.warn(
                "Connection",
                "automatic reconnect exhausted attempts=${reconnectBackoff.maxAttempts}",
            )
            activeServer?.displayUrl?.let { url ->
                updateServerConnection(url) {
                    it.copy(status = ConnectionStatus.Disconnected, error = message)
                }
            }
            val entry = _state.value.roomEntry
            val handled = entry.busy && when (entry.kind) {
                RoomEntryKind.Create -> abortRoomEntry(RoomEntryKind.Create, message, "CONNECT_FAILED")
                RoomEntryKind.Join -> abortRoomEntry(RoomEntryKind.Join, message, "CONNECT_FAILED")
                null -> false
            }
            if (!handled) setError(message)
            return
        }
        AppLogger.info(
            "Connection",
            "schedule reconnect attempt=${attempt.number}/${reconnectBackoff.maxAttempts} " +
                "delayMs=${attempt.delayMs}",
        )
        reconnectJob = viewModelScope.launch {
            delay(attempt.delayMs)
            if (!shouldReconnect) return@launch
            val server = activeServer ?: return@launch
            reconnectJob = null
            connectToServer(
                parsed = server,
                keepDesiredRoom = true,
                resetReconnectAttempts = false,
            )
        }
    }

    private fun startPeriodicJobs() {
        stopPeriodicJobs()
        clockJob = viewModelScope.launch {
            while (isActive) {
                sendClockPing()
                delay(
                    if (clock.calibrated) {
                        _state.value.syncPacketIntervalSeconds * 1_000L
                    } else {
                        50L
                    },
                )
            }
        }
        syncJob = viewModelScope.launch {
            while (isActive) {
                delay(_state.value.syncPacketIntervalSeconds * 1_000L)
                if (_state.value.room != null && nativePlayer.state.value.playing) {
                    socket.emit(Events.PLAYER_SYNC_REQUEST)
                }
            }
        }
    }

    private fun sendClockPing() {
        val id = clock.recordPing()
        socket.emit(Events.NTP_PING, JSONObject().apply {
            put("clientPingId", id)
            clock.medianRtt.takeIf { it > 0 }?.let { put("lastRttMs", it) }
        })
    }

    private fun stopPeriodicJobs() {
        clockJob?.cancel()
        syncJob?.cancel()
        clockJob = null
        syncJob = null
    }

    private fun onTrackEnded() {
        val room = _state.value.room
        val trackId = nativePlayer.state.value.track?.id ?: return
        if (room != null && room.hostId == _state.value.userId && room.currentTrack?.id == trackId) {
            socket.emit(Events.PLAYER_NEXT, JSONObject().put("trackId", trackId))
        }
    }

    override fun onCleared() {
        shouldReconnect = false
        platformPreferences.cancel()
        clearPlaybackRecovery()
        lyricJob?.cancel()
        searchJob?.cancel()
        recommendationsJob?.cancel()
        playlistJob?.cancel()
        playlistAddAllJob?.cancel()
        downloadOptionsJob?.cancel()
        musicDownloadJob?.cancel()
        bilibiliMetadataSearchJob?.cancel()
        bilibiliCollectionJob?.cancel()
        shareCardJob?.cancel()
        offlineDownloadJobs.values.forEach(Job::cancel)
        PlaybackCommandBridge.listener = null
        socket.disconnect()
        socketServerUrl = null
        discovery.disconnectAll()
        lyricSurfaces.release()
        nativePlayer.release()
        okHttp.dispatcher.executorService.shutdown()
        super.onCleared()
    }

    private fun voteActionLabel(action: String): String = when (action) {
        "pause" -> "暂停"
        "resume" -> "继续播放"
        "next" -> "下一首"
        "prev" -> "上一首"
        "set-mode" -> "切换播放模式"
        "play-track" -> "播放歌曲"
        "remove-track" -> "移除歌曲"
        else -> action.ifBlank { "操作" }
    }

    private fun voteReasonLabel(reason: String): String = when (reason) {
        "host_veto" -> "房主否决"
        "timeout" -> "投票超时"
        "rejected" -> "反对票过半"
        else -> "未达到通过条件"
    }
}

data class SleepTimerState(val minutes: Int = 0, val deadlineMs: Long? = null, val held: Boolean = false)

data class DynamicCoverState(val key: String, val url: String?)

fun dynamicCoverKey(track: Track): String? =
    if (track.source == "bilibili" || track.urlId.isBlank()) null else "${track.source}:${track.urlId}"

data class TrackLikeState(val key: String, val liked: Boolean, val busy: Boolean)
