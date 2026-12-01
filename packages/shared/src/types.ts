import type { TransitionMode } from './automix/transitionStrategy.js'

/** Standardised error codes used across all server → client ROOM_ERROR emissions */
export const ERROR_CODE = {
  INVALID_INPUT: 'INVALID_INPUT',
  INVALID_DATA: 'INVALID_DATA',
  INTERNAL: 'INTERNAL',
  ROOM_NOT_FOUND: 'ROOM_NOT_FOUND',
  WRONG_PASSWORD: 'WRONG_PASSWORD',
  JOIN_FAILED: 'JOIN_FAILED',
  NOT_IN_ROOM: 'NOT_IN_ROOM',
  NOT_OWNER: 'NOT_OWNER',
  NO_PERMISSION: 'NO_PERMISSION',
  SET_ROLE_FAILED: 'SET_ROLE_FAILED',
  QUEUE_FULL: 'QUEUE_FULL',
  STREAM_FAILED: 'STREAM_FAILED',
  RATE_LIMITED: 'RATE_LIMITED',
  NO_VOTE_NEEDED: 'NO_VOTE_NEEDED',
  VOTE_IN_PROGRESS: 'VOTE_IN_PROGRESS',
  ALREADY_VOTED: 'ALREADY_VOTED',
  /** 被服务器管理员移出房间（旧客户端按普通错误提示处理） */
  KICKED_BY_ADMIN: 'KICKED_BY_ADMIN',
  /** 被房主移出房间 */
  KICKED_FROM_ROOM: 'KICKED_FROM_ROOM',
  /** 已被房主封禁，无法再次加入 */
  BANNED_FROM_ROOM: 'BANNED_FROM_ROOM',
} as const

export type ErrorCode = (typeof ERROR_CODE)[keyof typeof ERROR_CODE]

export type MusicSource = 'netease' | 'tencent' | 'kugou' | 'kugou_concept' | 'bilibili'

/** Raw word-timing formats a lyric response may carry. */
export type LyricWordFormat = 'yrc' | 'qrc' | 'krc' | 'ttml' | 'enhanced-lrc'

/** Where the lyric payload came from; `lrc` means line-only fallback. */
export type LyricPayloadSource = 'platform' | 'amll' | 'lrc'

/** Official hot-song chart providers exposed in the room sidebar. */
export type HotSongsSource = Extract<MusicSource, 'netease' | 'tencent' | 'kugou'>

/** Logged-in providers that can supply automatic room roaming tracks. */
export type RoamingSource = Extract<MusicSource, 'netease' | 'tencent' | 'kugou' | 'kugou_concept'>

/** 网易云私人漫游的场景目录（`mode=SCENE_RCMD` 的 `submode`）。 */
export const NETEASE_ROAMING_SCENES = [
  { id: 'NIGHT_EMO', category: 'mood', label: '深夜情绪' },
  { id: 'CURE', category: 'mood', label: '治愈' },
  { id: 'CHEERFUL', category: 'mood', label: '轻快' },
  { id: 'LYRICAL', category: 'mood', label: '抒情' },
  { id: 'INSPIRATIONAL', category: 'mood', label: '励志' },
  { id: 'RELAX', category: 'mood', label: '放松' },
  { id: 'SWEET', category: 'mood', label: '甜蜜' },
  { id: 'EXERCISE', category: 'activity', label: '运动' },
  { id: 'FOCUS', category: 'activity', label: '专注' },
  { id: 'SLEEP_HELP', category: 'activity', label: '助眠' },
  { id: 'TAKE_SHOWER', category: 'activity', label: '洗澡' },
  { id: 'COMMUTE', category: 'activity', label: '通勤' },
  { id: 'COFFEE_SHOP', category: 'activity', label: '咖啡馆' },
  { id: 'GAMES', category: 'activity', label: '游戏' },
  { id: 'DANCE', category: 'activity', label: '舞蹈' },
  { id: 'RAINY', category: 'activity', label: '雨天' },
  { id: 'RHYTHM_BLUES', category: 'genre', label: 'R&B' },
  { id: 'RAP', category: 'genre', label: '说唱' },
  { id: 'K_POP', category: 'genre', label: 'K-Pop' },
  { id: 'ELECTRONIC', category: 'genre', label: '电子' },
  { id: 'ROCK', category: 'genre', label: '摇滚' },
  { id: 'FOLK', category: 'genre', label: '民谣' },
  { id: 'GUDIAN', category: 'genre', label: '古典' },
  { id: 'JAZZ', category: 'genre', label: '爵士' },
  { id: 'BLUE', category: 'genre', label: '蓝调' },
  { id: 'PUNK', category: 'genre', label: '放克' },
  { id: 'COUNTRY', category: 'genre', label: '乡村' },
  { id: 'LIGHT', category: 'genre', label: '轻音乐' },
  { id: 'GUOFENG', category: 'genre', label: '国风' },
  { id: 'MANYAO', category: 'genre', label: '慢摇' },
  { id: 'MUSICAL', category: 'genre', label: '音乐剧' },
  { id: 'ACG', category: 'genre', label: 'ACG' },
  { id: 'JINGDIAN', category: 'genre', label: '经典' },
  { id: 'ORIGINAL_MUSICIAL', category: 'genre', label: '原创独立' },
  { id: 'YINGSHI', category: 'genre', label: '影视原声' },
  { id: 'CHINESE', category: 'language', label: '华语' },
  { id: 'ENGLISH', category: 'language', label: '欧美' },
  { id: 'YUEYU', category: 'language', label: '粤语' },
  { id: 'JAPANESE', category: 'language', label: '日语' },
  { id: 'FRANCH', category: 'language', label: '法语' },
  { id: 'LATIN', category: 'language', label: '拉丁' },
  { id: 'GLOBAL', category: 'language', label: '全球' },
] as const

export type NeteaseRoamingSceneId = (typeof NETEASE_ROAMING_SCENES)[number]['id']

export const NETEASE_ROAMING_MODES = [
  'DEFAULT',
  'FAMILIAR',
  'EXPLORE',
  'PUZZLE_MODE_RCMD',
  'aidj',
  ...NETEASE_ROAMING_SCENES.map((scene) => `SCENE_RCMD:${scene.id}` as const),
] as const

/** 网易云私人漫游模式；其他平台目前固定使用 DEFAULT。 */
export type NeteaseRoamingMode = (typeof NETEASE_ROAMING_MODES)[number]

export function normalizeNeteaseRoamingMode(value: unknown): NeteaseRoamingMode {
  return NETEASE_ROAMING_MODES.includes(value as NeteaseRoamingMode) ? (value as NeteaseRoamingMode) : 'DEFAULT'
}

/** Server-wide Kugou transport policy. Bilibili always uses the server proxy. */
export interface AudioProxyPolicy {
  kugouForceProxy: boolean
}

/** Server administrator-managed automatic backup schedule. */
export interface BackupSettings {
  enabled: boolean
  cleanupEnabled: boolean
  intervalHours: number
  retentionDays: number
}

export type ColorPreset = 'gold' | 'ocean' | 'rose' | 'violet' | 'sunset' | 'mint' | 'mono'

export const HOME_STYLE_PRESETS = ['s1', 's2', 's3', 's4', 's5'] as const
export type HomeStylePreset = (typeof HOME_STYLE_PRESETS)[number]

export const HOME_MUSIC_MOTIFS = ['t1', 't2', 't3', 't4', 't5', 't6', 't7', 't8'] as const
export type HomeMusicMotif = (typeof HOME_MUSIC_MOTIFS)[number]

export const HOME_FRAME_PRESETS = ['f1', 'f2', 'f3', 'f4', 'f5', 'f6', 'f7', 'f8', 'f9', 'f10'] as const
export type HomeFramePreset = (typeof HOME_FRAME_PRESETS)[number]

export const HOME_WALLPAPER_FIT_MODES = ['smart', 'contain', 'cover'] as const
export type HomeWallpaperFitMode = (typeof HOME_WALLPAPER_FIT_MODES)[number]

export const HOME_TYPE_FX_MODES = ['gradient', 'duotone', 'pure'] as const
export type HomeTypeFxMode = (typeof HOME_TYPE_FX_MODES)[number]

export const HOME_STYLE_OPTIONS: ReadonlyArray<{ value: HomeStylePreset; label: string; description: string }> = [
  { value: 's1', label: 'S1 氛围融景', description: '随壁纸自动取色，柔光融景与自适应字体' },
  { value: 's2', label: 'S2 纯黑画廊', description: '纯黑无彩色展柜 + 极细白灰描边' },
  { value: 's3', label: 'S3 暖木暗房', description: '胡桃暗底 + 虚线软木边框 + 暖奶油字色' },
  { value: 's4', label: 'S4 极简指令台', description: '黑曜石暗底 + 靛蓝精密描边' },
  { value: 's5', label: 'S5 声学遥测', description: '锐利工业倒角 + 编号索引 + 信号绿状态色' },
]

export const HOME_MOTIF_OPTIONS: ReadonlyArray<{ value: HomeMusicMotif; label: string; description: string }> = [
  { value: 't1', label: 'T1 唱针黑胶', description: '金属唱臂落针/抬针 + 旋入换碟' },
  { value: 't2', label: 'T2 声波电台', description: '20 阶声波律动 + 下一个房间预告' },
  { value: 't3', label: 'T3 透明磁带', description: '双卷轴快卷换带 + 熏黑机身' },
  { value: 't4', label: 'T4 3D 封面流', description: '两侧渐隐边缘 + 持久 DOM 3D 滑行' },
  { value: 't5', label: 'T5 透明 CD 机', description: '镭射彩虹光盘折射 + 透明轴心' },
  { value: 't6', label: 'T6 同步歌词台', description: '3 行实时滚动歌词 + 房间状态播报' },
  { value: 't7', label: 'T7 VU 指针表', description: '复古双声道模拟发光电平指针摆动' },
  { value: 't8', label: 'T8 极简悬浮条', description: '最小体积透明胶囊，几乎不遮挡壁纸' },
]

export const HOME_FRAME_OPTIONS: ReadonlyArray<{ value: HomeFramePreset; label: string; description: string }> = [
  { value: 'f1', label: 'F1 悬浮电影框', description: '柔边溢光 + 竖屏智能完整展示' },
  { value: 'f2', label: 'F2 跨界浮台', description: '音乐台下沉露人物' },
  { value: 'f3', label: 'F3 舱室画窗', description: '左墨右原画，清晰分区' },
  { value: 'f4', label: 'F4 装裱卡纸', description: '同心 32/20px 画框卡纸' },
  { value: 'f5', label: 'F5 无界羽化', description: '0 硬边，与顶栏/暗墙彻底融为一体' },
  { value: 'f6', label: 'F6 上画下台', description: '上方无遮挡壁纸 + 下方悬浮操作台' },
  { value: 'f7', label: 'F7 暗房明信片', description: '左实墙护字、右装裱实景片' },
  { value: 'f8', label: 'F8 竖版立绘', description: '竖屏走右侧高框，超宽图自动切顶幅' },
  { value: 'f9', label: 'F9 全页侧立绘', description: '整屏高度人物立绘常驻右侧' },
  { value: 'f10', label: 'F10 自适应 Bento', description: '按 9:16 / 1:1 / 16:9 / 21:9 自动变形展柜' },
]

export const HOME_WALLPAPER_FIT_OPTIONS: ReadonlyArray<{ value: HomeWallpaperFitMode; label: string; description: string }> = [
  { value: 'smart', label: '全比例智能适配', description: '自动识别竖屏、方图、横屏与超宽屏并切换最佳构图' },
  { value: 'contain', label: '强制完整展示', description: '保留壁纸完整画面，不裁切人物主体' },
  { value: 'cover', label: '强制裁切铺满', description: '铺满画框区域，可配合 X/Y 焦点自由微调取景' },
]

export const HOME_TYPE_FX_OPTIONS: ReadonlyArray<{ value: HomeTypeFxMode; label: string; description: string }> = [
  { value: 'gradient', label: '壁纸渐变', description: '提取壁纸主辅双色生成柔和丝光渐变标题' },
  { value: 'duotone', label: '双色点缀', description: '瓷白主标题搭配壁纸主题色高亮关键词' },
  { value: 'pure', label: '纯净白字', description: '简洁高对比纯白排版，壁纸色彩仅用于边框与光晕' },
]

export const DEFAULT_HOME_STUDIO_SETTINGS = {
  homeStyle: 's1' as HomeStylePreset,
  homeMotif: 't1' as HomeMusicMotif,
  homeFrame: 'f10' as HomeFramePreset,
  homeWallpaperFit: 'smart' as HomeWallpaperFitMode,
  homeTypeFx: 'gradient' as HomeTypeFxMode,
  homeFocalX: 50,
  homeFocalY: 22,
}

/** Administrator-managed background shared by the lobby and every room page. */
export interface GlobalBackgroundSettings {
  backgroundUrl: string | null
  glassOverlay: boolean
  colorPreset: ColorPreset
  backgroundBrightness: number
  autoTint: boolean
  coverAutoTint: boolean
  /** 首页视觉风格（可选以兼容旧客户端与旧持久化数据）。 */
  homeStyle?: HomeStylePreset
  /** 首页音乐台表达形式（可选以兼容旧客户端与旧持久化数据）。 */
  homeMotif?: HomeMusicMotif
  /** 首页壁纸画框构图（可选以兼容旧客户端与旧持久化数据）。 */
  homeFrame?: HomeFramePreset
  /** 首页多比例壁纸适配策略（可选以兼容旧客户端与旧持久化数据）。 */
  homeWallpaperFit?: HomeWallpaperFitMode
  /** 首页壁纸取色字体效果（可选以兼容旧客户端与旧持久化数据）。 */
  homeTypeFx?: HomeTypeFxMode
  /** 首页壁纸横向焦点（0-100，默认 50）。 */
  homeFocalX?: number
  /** 首页壁纸纵向焦点（0-100，默认 22）。 */
  homeFocalY?: number
}

export interface BackgroundLibraryItem {
  /** Safe opaque identifier (`lib:<file>` or `dir:<file>`) used for select/delete APIs. */
  id: string
  /** Display filename (sanitized basename). */
  name: string
  /** Public URL served under `/uploads/backgrounds/...`. */
  url: string
  /** `'library'` for imported items, `'folder'` for files placed directly in server backgrounds directory. */
  source: 'library' | 'folder'
  size: number
  updatedAt: number
}

export interface BackgroundLibraryResponse {
  items: BackgroundLibraryItem[]
  /** Safe relative hint for self-hosted admins (`backgrounds/`). Never exposes absolute host paths. */
  localDirHint: string
}

/** Music platforms that can supply lyrics and cover art for Bilibili videos. */
export type BilibiliMetadataSource = 'netease' | 'tencent' | 'kugou' | 'kugou_concept'

export type AutoFallbackStatus = 'trying' | 'success' | 'failed'

export type AutoFallbackReasonType = 'VIP_REQUIRED' | 'COPYRIGHT_RESTRICTED' | 'NO_RESOURCE' | 'TIMEOUT' | 'UNKNOWN'

export interface RoomAutoFallbackEvent {
  /** Correlates trying/success/failed toasts */
  attemptId: string
  status: AutoFallbackStatus
  fromSource: MusicSource
  toSource: MusicSource
  trackTitle: string
  reasonType?: AutoFallbackReasonType
  /** Safe, short detail suitable for UI (no URLs/cookies/stack traces). */
  reasonDetail?: string
}

export type UserRole = 'owner' | 'admin' | 'member'

export type PlayMode = 'sequential' | 'loop-all' | 'loop-one' | 'shuffle'

/**
 * 队列模式（房主在设置里切换）：
 * - keep：播完的歌留在队列里，按播放模式往下走——默认
 * - consume：一首歌听完（或被切走）就从队列移除，队列只往前走、不会循环，后点的歌排在后面
 */
export type QueueMode = 'keep' | 'consume'

/** 实际生效的播放模式：消耗队列里"列表循环"和"单曲循环"没有意义，按顺序播放；不改写已存的模式。 */
export function effectivePlayMode(queueMode: QueueMode | undefined, playMode: PlayMode): PlayMode {
  return queueMode === 'consume' && (playMode === 'loop-all' || playMode === 'loop-one') ? 'sequential' : playMode
}

/** 音频质量档位 (kbps)：标准 / 较高 / HQ / 无损 */
export type AudioQuality =
  | 128
  | 192
  | 320
  | 999
  | 'highest'
  | 'netease_dolby'
  | 'netease_hires'
  | 'netease_jyeffect'
  | 'netease_master'
  | 'netease_spatial'
  | 'tencent_flac'
  | 'tencent_master'
  | 'kugou_hires'
  | 'kugou_master'
  | 'bilibili_64'
  | 'bilibili_132'
  | 'bilibili_192'
  | 'bilibili_hires'

export type BilibiliStreamFormat = 'm4a' | 'flac'

export interface Track {
  id: string
  title: string
  artist: string[]
  /** 与 `artist` 下标对齐的平台歌手 ID（目前仅网易云提供），用于直接打开歌手主页；旧客户端忽略。 */
  artistIds?: string[]
  album: string
  duration: number
  cover: string
  /** Stable small artwork URL for search, queue and playlist rows. */
  thumbnailCover?: string
  /** Original Bilibili video cover, retained when third-party metadata is selected. */
  bilibiliCover?: string
  source: MusicSource
  sourceId: string
  urlId: string
  lyricId?: string
  picId?: string
  /**
   * Bilibili is the playback source; this records the user-selected music
   * platform used to match its lyrics and cover art.
   */
  metadataSource?: BilibiliMetadataSource
  streamUrl?: string
  /** The upstream bytes require server-side processing, such as QMC2 decryption. */
  requiresServerProxy?: boolean
  /** Codec family selected for Bilibili DASH playback. */
  streamFormat?: BilibiliStreamFormat
  /** 服务端解析后的实际播放音质；仅当前播放曲目由服务端注入，旧客户端忽略。 */
  audioQuality?: AudioQuality
  /** 上游返回的实际码率（kbps）；未知时不填。 */
  audioBitrate?: number | null
  /** 实际音质低于房间请求档位（被平台/VIP 限制降级）。 */
  qualityDowngraded?: boolean
  /** 是否为 VIP / 付费歌曲（可能无法播放或仅试听） */
  vip?: boolean
  /** 点歌人昵称（服务端在加入队列时注入） */
  requestedBy?: string
  /** 服务端漫游补货的曲目；旧客户端忽略。 */
  roaming?: boolean
  /**
   * 平台自己给出的另一种歌名/歌手写法（译名、原名、去掉版本后缀的名字）。
   * 只用于跨源歌词搜索：按显示歌名搜不到逐字歌词时换这个名字再搜一次。旧客户端忽略。
   */
  lyricAliases?: { title?: string; artist?: string }
}

/** One provider-backed format that the current room can download. */
export interface DownloadQualityOption {
  quality: AudioQuality
  actualBitrate: number | null
  format?: string
  fileSize?: number
}

export interface DownloadOptionsResponse {
  trackId: string
  options: DownloadQualityOption[]
}

export type RecommendationUnavailableReason = 'empty' | 'upstream_unavailable'

export interface RecommendationPagination {
  tracks?: {
    hasMore: boolean
    nextPage: number
  }
  playlists?: {
    hasMore: boolean
    nextOffset: number
  }
}

/** A logged-in platform's native recommendation feed. */
export interface PlatformRecommendation {
  platform: MusicSource
  tracks: Track[]
  playlists?: Playlist[]
  pagination?: RecommendationPagination
  unavailableReason?: RecommendationUnavailableReason
}

/** 客户端可见的房间状态 */
export interface RoomState {
  id: string
  name: string
  creatorId: string
  hostId: string
  /** The currently elected temporary admin, if there is one. */
  temporaryAdminUserId: string | null
  hasPassword: boolean
  /** Hide the room from the public lobby while keeping direct joins available. */
  hidden: boolean
  /** Permanent rooms survive empty-room cleanup and server restarts. */
  permanent: boolean
  /** Whether a temporary admin may remove individual tracks. */
  allowTemporaryAdminTrackRemoval: boolean
  /** Whether a temporary admin may clear the entire queue. */
  allowTemporaryAdminQueueClear: boolean
  /** Remove the previously played queue item after a successful next-track transition. */
  removePlayedTracks?: boolean
  /** 队列模式；旧服务端缺省按 `keep`。 */
  queueMode?: QueueMode
  /** Automatically continue with personalized recommendations when no user-queued successor exists. */
  roamingEnabled?: boolean
  /** 自动混音：服务端提前推进并在重叠窗口内交接，所有成员使用同一过渡时长。 */
  automixEnabled?: boolean
  /** 过渡策略：`automix` 按节拍与段落规划，`crossfade` 固定等功率淡化。 */
  transitionMode?: TransitionMode
  /** `crossfade` 模式的固定淡化时长（秒）。 */
  crossfadeMaxSec?: number
  /** `automix` 的表演模式：在鼓组换手前做 build-up。 */
  automixPerformance?: boolean
  /** Provider used for personalized room roaming. */
  roamingSource?: RoamingSource
  /** 网易云私人漫游模式；QQ/酷狗及酷狗概念版使用 DEFAULT。 */
  roamingMode?: NeteaseRoamingMode
  /** 密码明文（仅 owner 可见；普通成员和临时管理员只收到 hasPassword） */
  password?: string | null
  audioQuality: AudioQuality
  users: User[]
  /** Full room roster, including members who are currently offline. */
  members: RoomMember[]
  /** 本房间封禁名单；仅房主收到的状态里包含。 */
  bannedMembers?: RoomBan[]
  queue: Track[]
  currentTrack: Track | null
  playState: PlayState
  playMode: PlayMode
}

export interface PlayState {
  isPlaying: boolean
  currentTime: number
  serverTimestamp: number
  /**
   * Monotonic playback action generation. Optional for backward compatibility
   * with native clients and persisted rooms created before this field existed.
   */
  revision?: number
}

/**
 * Scheduled action payload — server tells clients to execute an action
 * at a specific future server-time, so all clients act in unison.
 */
export interface ScheduledPlayState extends PlayState {
  /** Server-clock timestamp at which clients should execute this action */
  serverTimeToExecute: number
}

export interface User {
  id: string
  nickname: string
  role: UserRole
  /** Account-level server administrator status, independent of the room role. */
  isServerAdmin: boolean
  avatarUrl?: string | null
  /** Latest coarse client label, retained for older clients. */
  client?: ClientInfo
  /** Coarse client labels for every active connection of this account. */
  clients?: ClientInfo[]
}

export interface ClientInfo {
  kind: 'web' | 'android' | 'windows' | 'desktop'
  /** Human-readable label without raw user-agent data or version numbers. */
  label: string
  /** Number of active connections sharing this label. */
  count?: number
}

/** A room roster entry. Unlike User, this stays available while offline. */
export interface RoomMember extends User {
  isOnline: boolean
  joinedAt: number
  lastSeenAt: number | null
  /** Last identified client, retained for offline members across server restarts. */
  lastClient?: ClientInfo
}

/** 房主封禁记录；仅房主可见。 */
export interface RoomBan {
  id: string
  nickname: string
  bannedAt: number
}

export interface ChatMessage {
  id: string
  userId: string
  nickname: string
  content: string
  timestamp: number
  type: 'user' | 'system'
}

/** 房间实时轻互动表情类型；可选事件，旧客户端安全忽略。 */
export const ROOM_REACTION_TYPES = ['heart', 'note', 'spark', 'flame'] as const
export type RoomReactionType = (typeof ROOM_REACTION_TYPES)[number]

export interface RoomReactionEvent {
  id: string
  userId: string
  nickname: string
  reaction: RoomReactionType
  timestamp: number
}

export type VoteAction = 'pause' | 'resume' | 'next' | 'prev' | 'set-mode' | 'play-track' | 'remove-track'

export interface VoteState {
  id: string
  action: VoteAction
  initiatorId: string
  initiatorNickname: string
  votes: Record<string, boolean>
  requiredVotes: number
  totalUsers: number
  expiresAt: number
  /** Optional payload for parameterized actions (e.g. target play mode) */
  payload?: Record<string, unknown>
}

/** 大厅房间卡与顶部热播台展示用的轻量在线成员摘要。 */
export interface RoomMemberPreview {
  nickname: string
  avatarUrl?: string | null
}

/** 房间列表项 -- 用于首页房间大厅展示（轻量，不含完整 queue/users） */
export interface RoomListItem {
  id: string
  name: string
  hasPassword: boolean
  permanent: boolean
  userCount: number
  currentTrackTitle: string | null
  currentTrackArtist: string | null
  /** 当前播放曲目的轻量封面地址（优先缩略图）；可选以兼容旧客户端。 */
  currentTrackCover?: string | null
  /** 当前播放曲目的歌词查询音源（可选，供大厅 T6 实时歌词展示）。 */
  currentTrackSource?: MusicSource | null
  /** 当前播放曲目的歌词 ID（可选，供大厅 T6 实时歌词展示）。 */
  currentTrackLyricId?: string | null
  /** 当前播放曲目的时长（秒，可选）。 */
  currentTrackDuration?: number | null
  /** 服务端当前估算播放进度（秒，可选）。 */
  currentPlayTime?: number | null
  /** 当前房间是否处于播放态（可选）。 */
  isPlaying?: boolean
  /** 队列下一首曲目标题（可选，供首页主推房间卡展示）。 */
  nextTrackTitle?: string | null
  /** 在线成员头像摘要（最多 3 人，可选，供首页头像堆叠展示）。 */
  memberPreviews?: RoomMemberPreview[]
}

/** 平台认证状态（前端展示用，不含 cookie 明文） */
export interface PlatformAuthStatus {
  platform: MusicSource
  /** 该平台已登录的用户数 */
  loggedInCount: number
  /** 是否有 VIP 用户 */
  hasVip: boolean
  /** 最高会员等级 (0=无, 1=VIP, 2=SVIP) */
  maxVipType: number
  /** 平台提供的最高会员展示名称，例如 VIP·伍。 */
  maxVipLabel?: string
  /** 平台提供的细分等级。 */
  maxVipLevel?: number
}

/**
 * 已保存账号的展示摘要。
 *
 * 只包含昵称、头像、会员等展示字段 —— **绝不能包含 cookie 或任何凭据**。
 * 用于在登录弹窗里提供「继续使用该账号」的入口。
 */
export interface SavedAccountSummary {
  platform: MusicSource
  nickname: string
  avatarUrl?: string
  vipType?: number
  vipLabel?: string
  vipLevel?: number
}

/**
 * 服务端所在机器上已登录的 QQ 客户端账号。
 *
 * 仅当访问者与服务端同机时才会下发 —— 远端访问拿到的永远是服务端机器的账号，
 * 对访问者没有意义，同时也会泄露服务端机器的账号信息。
 */
export interface LocalQqAccount {
  uin: string
  nickname: string
  avatarUrl: string
}

/** 当前用户自己在某平台的认证信息 */
export interface MyPlatformAuth {
  platform: MusicSource
  loggedIn: boolean
  nickname?: string
  avatarUrl?: string
  vipType?: number
  vipLabel?: string
  vipLevel?: number
  /** 是否把该账号权益共享给所在房间；关闭后仅本人可用。旧客户端忽略该字段。 */
  shareWithRoom?: boolean
  /** 账号主的听歌上报偏好；默认关闭。 */
  reportListening?: boolean
  /** 普通版酷狗需要服务端实际支持写入；未下发时不可用。 */
  listeningReportAvailable?: boolean
}

/** 歌单元数据（用于歌单列表展示） */
export interface Playlist {
  id: string
  name: string
  cover: string
  /** Stable small artwork URL for list rendering. */
  thumbnailCover?: string
  trackCount: number
  source: MusicSource
  creator?: string
  description?: string
}

/** 歌手元数据（歌手主页头部、推荐歌手） */
export interface Artist {
  id: string
  name: string
  cover: string
  thumbnailCover?: string
  source: MusicSource
  albumCount?: number
  songCount?: number
  /** 简介，仅歌手主页提供 */
  description?: string
}

export interface ArtistPage<T> {
  items: T[]
  hasMore: boolean
  total?: number
}

/** `/api/music/artist` 的响应：资料、热门歌曲首页与专辑首页 */
export interface ArtistHome {
  artist: Artist
  songs: ArtistPage<Track>
  albums: ArtistPage<Playlist>
}

export type DiscoverHomeBlock = 'radar' | 'artists' | 'albums'

/** `/api/music/discover/home` 的响应：雷达歌单、热门歌手、新碟；`failed` 列出加载失败的区块 */
export interface DiscoverHome {
  radar: Playlist[]
  artists: Artist[]
  albums: Playlist[]
  failed: DiscoverHomeBlock[]
}

/**
 * 跨源统一搜索结果：同一首歌在各平台的不同版本。
 * `candidates` 按来源优先级排列，客户端可让用户挑一个可用的版本加进队列。
 */
export interface UnifiedSearchGroup {
  key: string
  title: string
  artist: string[]
  duration: number
  /** 版本标签（live/remix/…），用于在结果里提示同名不同版本。 */
  version?: import('./trackMatch.js').TrackVersionTag
  candidates: Track[]
}

/** 在线音源解析失败的结构化原因，客户端据此决定提示与可执行动作。 */
export type PlaybackFailureReason =
  | 'sign-in-needed'
  | 'subscription-required'
  | 'purchase-required'
  | 'region-restricted'
  | 'taken-down'
  | 'no-audio'
  | 'not-playable'
  | 'unsupported-quality'
  | 'upstream-unreachable'
  | 'rate-limited'
  | 'unknown'

export interface PlaybackFailure {
  source: MusicSource
  reason: PlaybackFailureReason
  /** 稍后重试可能成功。 */
  retryable: boolean
  /** 登录、购买或换源等用户动作可以解决。 */
  actionable: boolean
  /** 平台自己的状态码/原话，已脱敏，不含 cookie/token。 */
  providerCode?: string
  providerMessage?: string
  httpStatus?: number
  retryAfterMs?: number
}

/** 服务端在某首歌无法播放时广播给房间的事件。 */
export interface PlaybackFailureEvent {
  trackId: string
  track: Track
  failure: PlaybackFailure
  /** 房间接下来会做什么；`stop` 等用户处理，`skip` 会在倒计时后自动跳过。 */
  nextAction: 'stop' | 'skip'
  autoActionInMs?: number
}

/** 平台连接自检的一行；报告里绝不包含凭据。 */
export interface PlatformDiagnostic {
  platform: MusicSource
  loggedIn: boolean
  reachable: boolean
  latencyMs: number | null
  vipType?: number
  vipLabel?: string
  code?: string
  message?: string
  advice: string
}

export interface PlatformDiagnosticsReport {
  generatedAt: number
  platforms: PlatformDiagnostic[]
  /** 可原样复制给他人排查的纯文本，不含 cookie/token。 */
  report: string
}

/**
 * 账户本地歌单元数据。与平台 {@link Playlist} 不同：本地歌单跨音源、归属账号、
 * 由服务端持久化，因此没有 `source` 字段，封面按首曲派生（可为空）。
 */
export interface UserPlaylist {
  id: string
  name: string
  /** 派生自首曲缩略图/封面，可能为空。 */
  cover: string | null
  trackCount: number
  createdAt: number
  updatedAt: number
}

/** 账户本地歌单详情（含完整曲目）。 */
export interface UserPlaylistDetail extends UserPlaylist {
  tracks: Track[]
}

/** 调性估计（上游 `TrackProfile` 的 `introKey` / `outroKey`）。 */
export interface AutomixKeyEstimate {
  /** 0 = C, 1 = C#, … 11 = B。 */
  key: number
  major: boolean
  /** 0–1；低于 0.25 时上游按“没有答案”处理。 */
  confidence: number
}

/**
 * 过渡用的曲目画像。上游 `automix/trackProfile.ts` 的线上子集：
 * 客户端在离线分析时算好，随 `player:track_profile` 上报给服务端，
 * 由服务端统一决定过渡点，保证房间内所有成员一致。
 */
export interface AutomixTrackProfile {
  version: number
  partial: boolean
  gridless?: boolean
  duration: number
  leadIn: number
  vocalStart: number | null
  sectionStart: number | null
  sections: number[]
  leadOut: number | null
  bodyOut: number | null
  startsHot: boolean
  endsHot: boolean | null
  introSlope: number
  outroSlope: number | null
  loudness: number
  programLoudness?: number | null
  peak?: number | null
  programFromHead?: boolean
  headDb: number
  tailDb: number | null
  introTone: number[]
  outroTone: number[] | null
  bpm: number | null
  outroBpm: number | null
  beatOffset: number
  downbeatOffset: number | null
  headDownbeatOffset: number | null
  beatsPerBar: number
  key: number
  major: boolean
  keyConfidence: number
  introKey: AutomixKeyEstimate
  outroKey: AutomixKeyEstimate | null
}
