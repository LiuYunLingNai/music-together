export const EVENTS = {
  // Server policy
  SERVER_AUDIO_PROXY_POLICY: 'server:audio_proxy_policy',
  SERVER_GLOBAL_BACKGROUND: 'server:global_background',

  // Room lifecycle
  ROOM_CREATE: 'room:create',
  ROOM_CREATED: 'room:created',
  ROOM_JOIN: 'room:join',
  ROOM_LEAVE: 'room:leave',
  ROOM_STATE: 'room:state',
  ROOM_REJOIN_TOKEN: 'room:rejoin_token',
  ROOM_USER_JOINED: 'room:user_joined',
  ROOM_USER_LEFT: 'room:user_left',
  ROOM_SETTINGS: 'room:settings',
  ROOM_ERROR: 'room:error',
  ROOM_AUTO_FALLBACK: 'room:auto_fallback',

  // Room discovery
  ROOM_LIST: 'room:list',
  ROOM_LIST_UPDATE: 'room:list_update',

  // Player controls
  PLAYER_PLAY: 'player:play',
  PLAYER_PAUSE: 'player:pause',
  PLAYER_RESUME: 'player:resume',
  PLAYER_SEEK: 'player:seek',
  PLAYER_NEXT: 'player:next',
  PLAYER_PREV: 'player:prev',
  PLAYER_SYNC: 'player:sync',
  PLAYER_SYNC_REQUEST: 'player:sync_request',
  PLAYER_SYNC_RESPONSE: 'player:sync_response',
  PLAYER_LISTENING_OBSERVE: 'player:listening_observe',
  PLAYER_LOCAL_LISTENING_SOURCE: 'player:local_listening_source',
  PLAYER_SOLO_PROGRESS: 'player:solo_progress',
  PLAYER_SOLO_SETTLED: 'player:solo_settled',
  PLAYER_LISTENING_SAMPLE: 'player:listening_sample',
  PLAYER_SET_MODE: 'player:set_mode',
  PLAYER_AUTOMIX_PLAN: 'player:automix_plan',
  PLAYER_TRACK_METADATA_UPDATED: 'player:track_metadata_updated',
  PLAYER_REFRESH_STREAM: 'player:refresh_stream',
  PLAYER_STREAM_REFRESHED: 'player:stream_refreshed',
  PLAYER_SOURCE_SWITCH: 'player:source_switch',
  PLAYER_SOURCE_SWITCHED: 'player:source_switched',
  PLAYER_REQUEST_SOURCE_FALLBACK: 'player:request_source_fallback',
  PLAYER_PLAYBACK_FAILURE: 'player:playback_failure',
  PLAYER_RETRY_TRACK: 'player:retry_track',
  /** 客户端离线分析完成后上报曲目画像（过渡用）。 */
  PLAYER_TRACK_PROFILE: 'player:track_profile',
  PLAYER_TRACK_LINES: 'player:track_lines',

  // Queue management
  QUEUE_ADD: 'queue:add',
  QUEUE_REMOVE: 'queue:remove',
  QUEUE_REORDER: 'queue:reorder',
  QUEUE_UPDATE_METADATA: 'queue:update_metadata',
  QUEUE_CLEAR: 'queue:clear',
  QUEUE_REMOVE_PLAYED: 'queue:remove_played',
  QUEUE_UPDATED: 'queue:updated',

  // Chat & live reactions
  CHAT_MESSAGE: 'chat:message',
  CHAT_HISTORY: 'chat:history',
  /** 房间实时漂浮共鸣表情（轻量可选广播，不持久化，旧客户端忽略）。 */
  ROOM_REACTION: 'room:reaction',

  // Role management
  ROOM_SET_ROLE: 'room:set_role',
  /** 房主移出成员（可选本房封禁）。 */
  ROOM_KICK: 'room:kick',
  /** 房主解除本房封禁。 */
  ROOM_UNBAN: 'room:unban',
  ROOM_ROLE_CHANGED: 'room:role_changed',

  // Voting
  VOTE_START: 'vote:start',
  VOTE_STARTED: 'vote:started',
  VOTE_CAST: 'vote:cast',
  VOTE_RESULT: 'vote:result',

  // NTP clock synchronisation
  NTP_PING: 'ntp:ping',
  NTP_PONG: 'ntp:pong',

  // Platform authentication
  AUTH_REQUEST_QR: 'auth:request_qr',
  AUTH_QR_GENERATED: 'auth:qr_generated',
  AUTH_CHECK_QR: 'auth:check_qr',
  AUTH_QR_STATUS: 'auth:qr_status',
  AUTH_SET_COOKIE: 'auth:set_cookie',
  AUTH_SET_COOKIE_RESULT: 'auth:set_cookie_result',
  AUTH_LOGOUT: 'auth:logout',
  AUTH_STATUS_UPDATE: 'auth:status_update',
  AUTH_MY_STATUS: 'auth:my_status',
  AUTH_GET_STATUS: 'auth:get_status',
  /** 账号主切换“共享给房间”；旧客户端忽略。 */
  AUTH_SET_SHARING: 'auth:set_sharing',
  AUTH_SHARING_RESULT: 'auth:sharing_result',
  /** 账号主切换“听歌打卡”；旧客户端忽略。 */
  AUTH_SET_REPORTING: 'auth:set_reporting',
  AUTH_REPORTING_RESULT: 'auth:reporting_result',
  AUTH_CLAIM_KUGOU_CONCEPT_VIP: 'auth:claim_kugou_concept_vip',
  AUTH_CLAIM_KUGOU_CONCEPT_VIP_RESULT: 'auth:claim_kugou_concept_vip_result',
  /** 使用已保存的账号直接登录（免扫码）。 */
  AUTH_QUICK_LOGIN: 'auth:quick_login',
  AUTH_QUICK_LOGIN_RESULT: 'auth:quick_login_result',
  /** 探测服务端所在机器上已登录的 QQ 客户端账号（本机一键登录）。 */
  AUTH_LOCAL_QQ_PROBE: 'auth:local_qq_probe',
  AUTH_LOCAL_QQ_ACCOUNTS: 'auth:local_qq_accounts',
  /** 使用本机 QQ 客户端完成一键登录。 */
  AUTH_LOCAL_QQ_LOGIN: 'auth:local_qq_login',
  AUTH_LOCAL_QQ_LOGIN_RESULT: 'auth:local_qq_login_result',

  // Playlist
  PLAYLIST_GET_MY: 'playlist:get_my',
  PLAYLIST_MY_LIST: 'playlist:my_list',

  // Queue batch
  QUEUE_ADD_BATCH: 'queue:add_batch',

  // Queue insert
  QUEUE_INSERT_AFTER_CURRENT: 'queue:insert_after_current',
} as const

export type EventName = (typeof EVENTS)[keyof typeof EVENTS]
