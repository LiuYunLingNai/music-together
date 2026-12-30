package io.github.yueby.musictogether.model

import androidx.compose.runtime.Immutable

const val DEFAULT_MUSIC_DOWNLOAD_DIRECTORY = "/storage/emulated/0/Download/music-together"

enum class ThemeMode(val preferenceValue: String) {
    System("system"),
    Light("light"),
    Dark("dark"),
    Amoled("amoled");

    companion object {
        fun fromPreferenceValue(value: String?): ThemeMode =
            entries.firstOrNull { it.preferenceValue == value } ?: System
    }
}

enum class BottomBarStyle(val preferenceValue: String) {
    Standard("standard"),
    Floating("floating"),
    Glass("glass");

    companion object {
        fun fromPreferenceValue(value: String?): BottomBarStyle =
            entries.firstOrNull { it.preferenceValue == value } ?: Floating
    }
}

enum class ShareCardBackgroundSource(val preferenceValue: String) {
    Gradient("gradient"),
    TrackCover("track_cover"),
    LocalImage("local_image"),
    Url("url");

    companion object {
        fun fromPreferenceValue(value: String?): ShareCardBackgroundSource =
            entries.firstOrNull { it.preferenceValue == value } ?: TrackCover
    }
}

@Immutable
data class ShareCardSettings(
    val backgroundSource: ShareCardBackgroundSource = ShareCardBackgroundSource.TrackCover,
    val localImagePath: String? = null,
    val backgroundUrl: String = "",
    val backgroundBlur: Int = 3,
    val backgroundDim: Float = 0.42f,
    val showCover: Boolean = true,
    val showQrCode: Boolean = true,
    val showLink: Boolean = true,
) {
    fun normalized(): ShareCardSettings = copy(
        backgroundBlur = backgroundBlur.coerceIn(0, 8),
        backgroundDim = backgroundDim.coerceIn(0f, 0.8f),
        backgroundUrl = backgroundUrl.trim().take(2048),
    )
}

fun usesFloatingBottomBar(bottomBarStyle: BottomBarStyle): Boolean =
    bottomBarStyle == BottomBarStyle.Floating || bottomBarStyle == BottomBarStyle.Glass

/** The blend the server asks for when it moves the room to the next song before the current one has ended. */
@Immutable
data class AutomixTransition(
    val fromTrackId: String,
    val overlapMs: Long,
    val trimDb: Double = 0.0,
    /** Speed the outgoing song is bent to during the overlap; 1 leaves it alone. */
    val stretch: Double = 1.0,
    val crossover: Double = 0.5,
    val together: Double = 0.0,
    val shapeBands: Boolean = false,
    val sweepOut: Boolean = false,
    val tiltMidDb: Double = 0.0,
    val tiltHighDb: Double = 0.0,
    /** Tempo of the outgoing song; only paces the on-screen hint. */
    val bpm: Double? = null,
)

enum class ReplayGainMode(val value: String) {
    Off("off"),
    Track("track"),
    Auto("auto"),
    ;

    companion object {
        fun fromValue(value: String?) = entries.firstOrNull { it.value == value } ?: Off
    }
}

@Immutable
data class PlayerDisplaySettings(
    val showTranslation: Boolean = true,
    val showRomanization: Boolean = true,
    val lyricFontScale: Float = 1f,
    val lyricFontWeight: Int = 600,
    val lyricAlignPosition: Float = 0.10f,
    val lyricSpringAnimation: Boolean = true,
    val lyricScaleEffect: Boolean = true,
    val lyricBlurEffect: Boolean = false,
    val backgroundMotion: Boolean = true,
    val backgroundMotionStrength: Float = 1f,
    val showRemainingTime: Boolean = false,
    val controlsSpectrum: Boolean = false,
    val immersiveCover: Boolean = true,
    val songHandoff: Boolean = true,
    val transitionCue: Boolean = true,
    val dynamicCover: Boolean = true,
    val backgroundFps: Int = 60,
    val lyricAutoAlign: Boolean = true,
    val lyricSubFontScale: Float = 1f,
    val lyricRomanFontScale: Float = 1f,
    val lyricWordFadeWidth: Float = 0.5f,
    val lyricHidePassedLines: Boolean = false,
    val lyricSwapTransRoman: Boolean = false,
    val liveLyricNotification: Boolean = false,
    val floatingLyricEnabled: Boolean = false,
    val floatingLyricStatusBarMode: Boolean = true,
    val floatingLyricLocked: Boolean = false,
)

fun PlayerDisplaySettings.normalized(): PlayerDisplaySettings = copy(
    lyricFontScale = lyricFontScale.coerceIn(0.8f, 1.3f),
    lyricFontWeight = lyricFontWeight.coerceIn(400, 800),
    lyricAlignPosition = lyricAlignPosition.coerceIn(0.05f, 0.45f),
    backgroundMotionStrength = backgroundMotionStrength.coerceIn(0.5f, 1.5f),
    lyricSubFontScale = lyricSubFontScale.coerceIn(0.7f, 1.3f),
    lyricRomanFontScale = lyricRomanFontScale.coerceIn(0.7f, 1.3f),
    lyricWordFadeWidth = lyricWordFadeWidth.coerceIn(0.05f, 1f),
    backgroundFps = if (backgroundFps in setOf(15, 30, 60)) backgroundFps else 60,
)

@Immutable
data class ClientInfo(
    val kind: String,
    val label: String,
    val count: Int? = null,
)

@Immutable
data class User(
    val id: String,
    val nickname: String,
    val role: String,
    val avatarUrl: String? = null,
    val isServerAdmin: Boolean = false,
    val client: ClientInfo? = null,
    val clients: List<ClientInfo> = emptyList(),
)

@Immutable
data class RoomMember(
    val id: String,
    val nickname: String,
    val role: String,
    val avatarUrl: String? = null,
    val isServerAdmin: Boolean = false,
    val client: ClientInfo? = null,
    val clients: List<ClientInfo> = emptyList(),
    val isOnline: Boolean,
    val joinedAt: Long,
    val lastSeenAt: Long? = null,
)

@Immutable
data class AccountProfile(
    val id: String,
    val nickname: String,
    val avatarUrl: String?,
    val hasPassword: Boolean,
    val role: String,
)

@Immutable
data class AdminUser(
    val id: String,
    val nickname: String,
    val avatarUrl: String?,
    val role: String,
    val hasPassword: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val lastSeenAt: Long,
)

@Immutable
data class AdminRoom(
    val id: String,
    val name: String,
    val creatorId: String,
    val userCount: Int,
    val hasPassword: Boolean,
    val hidden: Boolean = false,
    val permanent: Boolean = false,
    val currentTrackTitle: String?,
)

@Immutable
data class AudioProxyPolicy(
    val kugouForceProxy: Boolean = true,
)

@Immutable
data class Track(
    val id: String,
    val title: String,
    val artist: List<String>,
    val album: String,
    val duration: Double,
    val cover: String,
    val source: String,
    val sourceId: String,
    val urlId: String,
    val lyricId: String? = null,
    val picId: String? = null,
    val bilibiliCover: String? = null,
    val metadataSource: String? = null,
    val streamUrl: String? = null,
    val requiresServerProxy: Boolean = false,
    val streamFormat: String? = null,
    val vip: Boolean = false,
    val requestedBy: String? = null,
    val artistIds: List<String> = emptyList(),
    val audioQuality: String? = null,
    val audioBitrate: Int? = null,
    val qualityDowngraded: Boolean = false,
)

@Immutable
data class DownloadedTrack(
    val key: String,
    val track: Track,
    val sizeBytes: Long,
    val downloadedAt: Long,
    val playbackUri: String? = null,
)

@Immutable
data class OfflineDownloadState(
    val track: Track? = null,
    val progressPercent: Int? = null,
)

@Immutable
data class OfflineLibraryState(
    val tracks: List<DownloadedTrack> = emptyList(),
    val downloads: Map<String, OfflineDownloadState> = emptyMap(),
)

fun Track.offlineDownloadKey(): String = queueIdentity()

@Immutable
data class BilibiliMetadataMatchState(
    val track: Track? = null,
    val pinned: Boolean = false,
    val queueTrackId: String? = null,
    val source: String = "netease",
    val keyword: String = "",
    val results: List<Track> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

@Immutable
data class BilibiliCollectionState(
    val track: Track? = null,
    val pinned: Boolean = false,
    val queueTrackId: String? = null,
    val title: String = "",
    val tracks: List<Track> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

@Immutable
data class PlayState(
    val isPlaying: Boolean = false,
    val currentTime: Double = 0.0,
    val serverTimestamp: Long = 0L,
    val serverTimeToExecute: Long? = null,
    val revision: Long? = null,
)

@Immutable
data class RoomState(
    val id: String,
    val name: String,
    val creatorId: String,
    val hostId: String,
    val temporaryAdminUserId: String? = null,
    val hasPassword: Boolean,
    val hidden: Boolean = false,
    val permanent: Boolean,
    val allowTemporaryAdminTrackRemoval: Boolean = false,
    val allowTemporaryAdminQueueClear: Boolean = false,
    val roamingEnabled: Boolean = false,
    val roamingSource: String = "netease",
    val roamingMode: String = "DEFAULT",
    val automixEnabled: Boolean = false,
    val transitionMode: String = "automix",
    val audioQuality: String,
    val users: List<User>,
    val members: List<RoomMember> = emptyList(),
    val bannedMembers: List<RoomBan>? = null,
    val hasMemberRoster: Boolean = false,
    val queue: List<Track>,
    val currentTrack: Track?,
    val playState: PlayState,
    val playMode: String,
)

@Immutable
data class RoomListItem(
    val id: String,
    val name: String,
    val hasPassword: Boolean,
    val permanent: Boolean,
    val userCount: Int,
    val currentTrackTitle: String?,
    val currentTrackArtist: String?,
)

@Immutable
data class ServerConnection(
    val url: String,
    val status: ConnectionStatus = ConnectionStatus.Disconnected,
    val rooms: List<RoomListItem> = emptyList(),
    val error: String? = null,
)

@Immutable
data class ChatMessage(
    val id: String,
    val userId: String,
    val nickname: String,
    val content: String,
    val timestamp: Long,
    val type: String,
)

@Immutable
data class VoteState(
    val id: String,
    val action: String,
    val initiatorId: String,
    val initiatorNickname: String,
    val votes: Map<String, Boolean>,
    val requiredVotes: Int,
    val totalUsers: Int,
    val expiresAt: Long,
    val payload: Map<String, String> = emptyMap(),
)

@Immutable
data class LyricRuby(
    val text: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
)

@Immutable
data class LyricWord(
    val text: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val romanText: String = "",
    val ruby: List<LyricRuby> = emptyList(),
)

@Immutable
data class LyricLine(
    val words: List<LyricWord>,
    val translatedLyric: String = "",
    val romanLyric: String = "",
    val startTimeMs: Long,
    val endTimeMs: Long,
    val isBackground: Boolean = false,
    val isDuet: Boolean = false,
) {
    val text: String get() = words.joinToString("") { it.text }
}

@Immutable
data class LyricsState(
    val trackId: String? = null,
    val lines: List<LyricLine> = emptyList(),
    val loading: Boolean = false,
    val source: String? = null,
    val error: String? = null,
)

@Immutable
data class PlatformAuthStatus(
    val platform: String,
    val loggedInCount: Int,
    val hasVip: Boolean,
    val maxVipType: Int,
    val maxVipLabel: String? = null,
    val maxVipLevel: Int? = null,
)

@Immutable
data class MyPlatformAuth(
    val platform: String,
    val loggedIn: Boolean,
    val nickname: String? = null,
    val vipType: Int = 0,
    val vipLabel: String? = null,
    val vipLevel: Int? = null,
    val shareWithRoom: Boolean? = null,
    val reportListening: Boolean? = null,
)

@Immutable
data class Playlist(
    val id: String,
    val name: String,
    val cover: String,
    val trackCount: Int,
    val source: String,
    val creator: String? = null,
    val description: String? = null,
    val isAlbum: Boolean = false,
)

@Immutable
data class PlatformRecommendation(
    val platform: String,
    val tracks: List<Track>,
    val playlists: List<Playlist> = emptyList(),
    val pagination: RecommendationPagination? = null,
    val unavailableReason: String? = null,
)

@Immutable
data class RecommendationTrackPagination(
    val hasMore: Boolean = false,
    val nextPage: Int = 1,
)

@Immutable
data class RecommendationPlaylistPagination(
    val hasMore: Boolean = false,
    val nextOffset: Int = 0,
)

@Immutable
data class RecommendationPagination(
    val tracks: RecommendationTrackPagination? = null,
    val playlists: RecommendationPlaylistPagination? = null,
)

@Immutable
data class DownloadQualityOption(
    val quality: String,
    val actualBitrate: Int? = null,
    val format: String? = null,
    val fileSize: Long? = null,
)

@Immutable
data class DownloadPermissionRequest(
    val trackId: String,
    val quality: String,
    val awaitingResult: Boolean = true,
    val denied: Boolean = false,
)

@Immutable
data class MusicDownloadState(
    val trackId: String? = null,
    val options: List<DownloadQualityOption> = emptyList(),
    val optionsLoading: Boolean = false,
    val optionsError: String? = null,
    val downloadingQuality: String? = null,
    val downloadError: String? = null,
    val lastFailedQuality: String? = null,
    val permissionRequest: DownloadPermissionRequest? = null,
    val permissionError: String? = null,
)

@Immutable
data class QrLoginState(
    val open: Boolean = false,
    val platform: String = "netease",
    val key: String? = null,
    val imageData: String? = null,
    val status: Int? = null,
    val message: String? = null,
    val loading: Boolean = false,
)

@Immutable
data class PlatformHubState(
    val pendingPreferences: Set<String> = emptySet(),
    val authStatus: List<PlatformAuthStatus> = emptyList(),
    val myAuth: List<MyPlatformAuth> = emptyList(),
    val statusLoaded: Boolean = false,
    val statusError: String? = null,
    /** The server only serves platform accounts inside a room (it predates identity-scoped accounts). */
    val roomRequired: Boolean = false,
    val qr: QrLoginState = QrLoginState(),
    val playlists: Map<String, List<Playlist>> = mapOf(
        "netease" to emptyList(),
        "tencent" to emptyList(),
        "kugou" to emptyList(),
        "kugou_concept" to emptyList(),
        "bilibili" to emptyList(),
    ),
    val playlistsLoading: Set<String> = emptySet(),
    val playlistsError: Map<String, String> = emptyMap(),
    val selectedPlaylist: Playlist? = null,
    val playlistTracks: List<Track> = emptyList(),
    val playlistOffset: Int = 0,
    val playlistTotal: Int = 0,
    val playlistHasMore: Boolean = false,
    val playlistLoading: Boolean = false,
    val playlistLoadingMore: Boolean = false,
    val playlistAddingAll: Boolean = false,
    val playlistError: String? = null,
    val playlistLoadMoreError: String? = null,
    val playlistAddAllError: String? = null,
    val claimingKugouConceptVip: Boolean = false,
)

internal fun PlatformHubState.playlistRequestFailed(platform: String, message: String): PlatformHubState =
    if (platform !in playlistsLoading) this else copy(
        playlistsLoading = playlistsLoading - platform,
        playlistsError = playlistsError + (platform to message),
    )

@Immutable
data class RoomShareState(
    val visible: Boolean = false,
    val loading: Boolean = false,
    val link: String = "",
    val imageUri: String? = null,
    val error: String? = null,
)

@Immutable
data class UiNotice(
    val id: Long = System.nanoTime(),
    val text: String,
    val isError: Boolean = false,
)

@Immutable
enum class ConnectionStatus {
    Disconnected,
    Connecting,
    Connected,
}

@Immutable
data class AppState(
    val serverUrl: String = "http://10.0.2.2:3001",
    val selectedServerUrl: String = serverUrl,
    val servers: List<ServerConnection> = emptyList(),
    val nickname: String = "",
    val connectionStatus: ConnectionStatus = ConnectionStatus.Disconnected,
    val rooms: List<RoomListItem> = emptyList(),
    val room: RoomState? = null,
    val playbackFailure: PlaybackFailureState? = null,
    val userId: String? = null,
    val accountProfile: AccountProfile? = null,
    val accountLoading: Boolean = false,
    val accountBusy: Boolean = false,
    val adminUsers: List<AdminUser> = emptyList(),
    val adminRooms: List<AdminRoom> = emptyList(),
    val audioProxyPolicy: AudioProxyPolicy = AudioProxyPolicy(),
    val adminLoading: Boolean = false,
    val adminWorkingId: String? = null,
    val messages: List<ChatMessage> = emptyList(),
    val chatUnreadCount: Int = 0,
    val searchResults: List<Track> = emptyList(),
    val unifiedSearchGroups: List<UnifiedSearchGroup> = emptyList(),
    val searchFailedSources: List<String> = emptyList(),
    val searchLoading: Boolean = false,
    val searchLoadingMore: Boolean = false,
    val searchHasSearched: Boolean = false,
    val searchHasMore: Boolean = false,
    val searchPage: Int = 0,
    val searchKeyword: String = "",
    val searchSource: String = "netease",
    val searchError: String? = null,
    val recommendations: List<PlatformRecommendation> = emptyList(),
    val recommendationsLoading: Boolean = false,
    val recommendationsLoadingMore: Boolean = false,
    val recommendationsLoaded: Boolean = false,
    val recommendationsError: String? = null,
    val musicDownload: MusicDownloadState = MusicDownloadState(),
    val musicDownloadDirectory: String = DEFAULT_MUSIC_DOWNLOAD_DIRECTORY,
    val bilibiliMetadataMatch: BilibiliMetadataMatchState = BilibiliMetadataMatchState(),
    val bilibiliCollection: BilibiliCollectionState = BilibiliCollectionState(),
    val lyricOffsets: Map<String, Int> = emptyMap(),
    val activeVote: VoteState? = null,
    val lyrics: LyricsState = LyricsState(),
    val platformHub: PlatformHubState = PlatformHubState(),
    val playbackTempoSyncEnabled: Boolean = false,
    val playbackHardSeekSyncEnabled: Boolean = false,
    val allowAudioMixing: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,
    val equalizerEnabled: Boolean = false,
    val equalizerPreset: Int = 0,
    val mediaCacheEnabled: Boolean = true,
    val mediaCacheLimitMb: Int = 512,
    val preloadNextTrack: Boolean = true,
    val mediaCacheUsageBytes: Long? = null,
    val mediaCacheClearing: Boolean = false,
    val mediaCacheClearError: String? = null,
    val replayGainMode: ReplayGainMode = ReplayGainMode.Off,
    val ttmlLyricsEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.System,
    val pureBlackBackground: Boolean = false,
    val dynamicColor: Boolean = false,
    val appBlurEnabled: Boolean = true,
    val pageGlassEnabled: Boolean = true,
    val bottomBarStyle: BottomBarStyle = BottomBarStyle.Floating,
    val glassBottomBar: Boolean = true,
    val shareCardSettings: ShareCardSettings = ShareCardSettings(),
    val playerDisplaySettings: PlayerDisplaySettings = PlayerDisplaySettings(),
    val syncPacketIntervalSeconds: Int = 3,
    val syncDriftSeconds: Double = 0.0,
    val pingMs: Long? = null,
    val updateSource: UpdateDownloadSource = UpdateDownloadSource.GitHub,
    val updateInfo: AppUpdateInfo? = null,
    val updateChecking: Boolean = false,
    val updateDownloading: Boolean = false,
    val updateDownloadProgress: Int? = null,
    val updateReadyToInstall: Boolean = false,
    val updateError: String? = null,
    val offlineLibrary: OfflineLibraryState = OfflineLibraryState(),
    val roomShare: RoomShareState = RoomShareState(),
    val roomEntry: RoomEntryState = RoomEntryState(),
    val roomSettingsSync: RoomSettingsSyncState = RoomSettingsSyncState(),
    val notice: UiNotice? = null,
    val error: String? = null,
)

@Immutable
data class AppUpdateInfo(
    val versionName: String,
    val releaseNotes: String,
    val apkUrl: String,
    val checksumUrl: String,
)

enum class UpdateDownloadSource {
    GitHub,
    Ghfast,
}
