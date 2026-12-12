# 架构与数据流

## 整体架构

```mermaid
graph TB
  subgraph client [Client - React SPA]
    Pages[Pages]
    Hooks[Custom Hooks]
    Stores[Zustand Stores]
    SocketClient[Native WebSocket Client]
  end

  subgraph server [Server - Node.js]
    Express[Express REST API]
    SocketServer[ws + TypedServer Wrapper]
    Controllers[Controllers]
    Services[Services]
    Repos[In-Memory Repositories]
  end

  subgraph external [External]
    Meting["@meting/core 音乐源"]
  end

  Pages --> Hooks
  Hooks --> Stores
  Hooks --> SocketClient

  SocketClient <-->|"WebSocket 双向通信"| SocketServer
  Pages -->|"HTTP GET /api/music/*"| Express

  SocketServer --> Controllers
  Controllers --> Services
  Services --> Repos
  Express --> Meting
  Services --> Meting
```

## Socket 事件清单

### 授权生命周期与兼容边界

- 平台主动退出保持历史范围：删除当前房间凭据及用户的持久授权，保留其他房间已经贡献的凭据；管理员撤销则清除所有房间的副本，包括离线成员的贡献。
- 异步扫码、手动登录和会员刷新提交结果前检查运行时授权版本与原房间映射，防止退出、撤销或换房后的晚到响应重新保存凭据。版本仅存于内存，不改变数据库结构、`IDENTITY_SECRET` 默认值或既有密文解密方式。
- 扫码状态查询区分"平台明确返回过期"和"这次查询自己失败"（网络、超时、响应格式异常）。后者由 provider 返回 `transient: true`，服务端不下发 `auth:qr_status`，客户端下一轮继续轮询；状态码集合保持 800/801/802/803 不变，不影响原生客户端。
- 手动 Cookie 校验失败且该用户已有可用凭据时只回复失败，不写入。昵称"手动登录"、等级 0 的记录会按 userId 顶掉原有的有效凭据，而失败往往只是上游抖动或另一台设备重发的旧 Cookie。完全没有凭据时仍按原行为保存。
- 登录有效但会员子请求失败时，provider 在 `UserInfoData` 上带 `membershipUnknown: true`，调用方保留已记录的会员等级，并且不写入刷新冷却，下次进房会重新核对。平台明确返回非会员时照实更新。
- 后台删除账号会对全部音源调用 `revokeUserAuthorization` 并向受影响房间广播 `auth:status_update`。数据库里的 `platform_auth` 随外键级联删除，但房间内存池里的凭据不会，不撤销的话被删账号的会员 Cookie 会继续被用来播放和下载。
- 平台账号默认共享给所在房间，账号主可用 `auth:set_sharing` 关闭；关闭后凭据仍加密持久化，仅本人点歌、私人歌单与漫游可用，且主动离开房间时自动撤出房间池。断线/刷新不撤出，避免锁屏或切后台导致队列里的 VIP 歌曲中断。个人歌单入口始终使用请求者自己的凭据，不回退到房间共享账号。
- 房主可用 `room:kick` 移出成员，`ban: true` 时写入本房封禁名单并撤销重进票据；`room:unban` 解除。封禁名单只随 owner 版 `room:state` 下发，普通成员不可见。旧客户端不认识新事件时仍按普通权限错误处理。
- 音源取数：客户端按队列前 2 后 1 预取播放地址（TTL 20 分钟），服务端 URL 缓存同为 20 分钟；平台 `rate-limited` 时 play/prefetch 一起冷却（上限 10 分钟），5xx/不可达只让预取退避 30 秒，用户主动点歌不受影响。
- 音频字节：同一首歌在会话内只取一次，供拍点、画像与分轨共用；Cache Storage 持久缓存默认开启、上限 300 MB，写入前按声明时长识别试听片段（<50% 拒绝并删除旧副本，≥95% 允许覆盖），隐私模式或配额不足时全部降级为不缓存。
- 网易云听歌打卡：默认关闭，账号主在平台账号行显式开启。服务端按房间时间线累计播放秒数（暂停及跳过的时间不计），≥30 秒才会提交，并限制两次上报间隔 ≥5 秒、每账号每小时 ≤60 条；只写入“提供本次音源、当前在线且已开启”的网易云账号，失败不重试。
- 酷狗普通版复用与网易云相同的主动开关和 `reportListening` 偏好，默认关闭。只有本次数字 `album_audio_id` 对应的完整明文音源、供源账号仍在房间且账号主 Web 实际出声时，服务端才观察媒体进度；暂停、缓冲、静音、后台、变速、跳转和断线空档均不计，累计 ≥30 秒后才会在同账号下一首开始时交结算。公共端只调用经实例签名和 Cookie 公钥加密的远程适配器；普通版身份、签名与上游请求构造位于独立私有适配器。每次会话最多启动和结算一次，失败不重试；未配置远端、缺少完整字段、旧 Web 或无可靠播放信号时跳过。酷狗概念版不走普通版通道。
- 平台凭证续期：QQ 音乐与网易云每 24 小时用 `login_refresh` 轮换 cookie，成功后续期结果同步到所有房间池；调用前记录尝试时间，失败保留旧凭证，不会因重启反复打满上游。酷狗/B 站没有可靠公开续期协议，交给 `getUserInfo` 判定过期并提示重新登录。
- 音频后处理默认不参与链路：EQ、效果链、ReplayGain、automix 音色/回声/deck 测量都按需创建和接入；全部关闭时信号只经过元素音量与增益节点。分析缓存键包含曲目时长、房间音质与流格式，换源/降档不会命中旧结果。
- 实验性高精度模型（beat_this / htdemucs）共用一个 WebGPU worker，空闲 10 分钟卸载显存但保留 worker 客户端。卸载与新请求撞车时抛 `AnalysisModelUnloadedError`，模型层重载后重试一次，不会把“刚卸载”误报成“模型未加载”；WebGPU 探测只缓存成功结果，启动期临时失败由自动加载重试两次。权重由客户端按「加速镜像 → GitHub 官方」直连分块下载，校验 sha256 后写入浏览器 Cache Storage，服务端不保存权重；可用 `VITE_MODEL_BASE_URL` 换源，下载被接管时支持本地文件导入。
- 私人漫游：QQ 雷达按房间维护分页游标，酷狗标准版与概念版都使用“每日推荐 + 随机推荐歌单”补池；漫游曲目带可选 `roaming` 标记，切换平台/模式时清理未播放的旧批次；队列剩余 ≤2 首时后台补货，平台失败按 30 秒冷却。显式“漫游一首”会先把推荐插入当前曲目之后再播放，队列高亮与 NEXT 顺序都以同一条队列项为准。推荐面板的网易云每日歌曲、搜索的歌手结果、网易云喜欢操作复用同一套房间成员与本人凭据校验。
- WebSocket 仍使用 `/ws` 的原生 JSON 事件协议。`player:play` 保留空载荷续播及完整 Track 直播放，显式歌曲载荷增加运行时校验；定向发送通过 socket ID 查询连接，不将 socket ID 当作房间名。
- 网页房间设置以已有 `room:settings` 服务端广播确认保存结果，不新增 ACK 协议；失败、断线或超时不会提示保存成功。

| 分类             | 客户端 → 服务端                                                                                                                                                                                                                                                        | 服务端 → 客户端                                                                                                                                                              |
| ---------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Room**         | `room:create`, `room:join`, `room:leave`, `room:list`, `room:settings`, `room:set_role`, `room:kick`（可选 `{ ban }`）, `room:unban`                                                                                                                                   | `room:created`, `room:state`, `room:user_joined`, `room:user_left`, `room:settings`, `room:error`, `room:list_update`, `room:role_changed`                                   |
| **Player**       | `player:play`, `player:pause`, `player:seek`, `player:next`（可选 `{ trackId }`）, `player:prev`, `player:sync`, `player:sync_request`, `player:set_mode`, `player:refresh_stream`（可选 `{ trackId, degrade }`）, `player:retry_track`（可选 `{ trackId, degrade }`） | `player:play`, `player:pause`, `player:resume`, `player:seek`, `player:sync_response`, `player:stream_refreshed`, `player:playback_failure`（结构化失败原因 + `nextAction`） |
| **实播计时**     | `player:listening_sample`（仅定向受邀的 Web 连接；可选真实窗口尺寸、系统和网络环境）                                                                                                                                                                                   | `player:listening_observe`（定向开始观察，`null` 表示停止；旧客户端忽略）                                                                                                    |
| **过渡独播核算** | `player:solo_progress`（仅收到独播会话邀请的供源者 Web；发送片段序号、单轨媒体位置与曲长，或结束通知）                                                                                                                                                                 | `player:local_listening_source`（可选 `soloSessionId`；`null` 清除），`player:solo_settled`（只向采信的账号主网页确认站内核实的曲目与毫秒数）                                |
| **Queue**        | `queue:add`, `queue:add_batch`, `queue:remove`, `queue:reorder`, `queue:clear`, `queue:remove_played`                                                                                                                                                                  | `queue:updated`                                                                                                                                                              |
| **Chat**         | `chat:message`                                                                                                                                                                                                                                                         | `chat:message`, `chat:history`                                                                                                                                               |
| **Vote**         | `vote:start`, `vote:cast`                                                                                                                                                                                                                                              | `vote:started`, `vote:result`                                                                                                                                                |
| **Auth**         | `auth:request_qr`, `auth:check_qr`, `auth:set_cookie`, `auth:logout`, `auth:get_status`, `auth:set_sharing`, `auth:set_reporting`                                                                                                                                      | `auth:qr_generated`, `auth:qr_status`, `auth:set_cookie_result`, `auth:status_update`, `auth:my_status`, `auth:sharing_result`, `auth:reporting_result`                      |
| **Playlist**     | `playlist:get_my`                                                                                                                                                                                                                                                      | `playlist:my_list`                                                                                                                                                           |
| **NTP**          | `ntp:ping`                                                                                                                                                                                                                                                             | `ntp:pong`                                                                                                                                                                   |
| **Server**       | —                                                                                                                                                                                                                                                                      | `server:audio_proxy_policy`                                                                                                                                                  |

**酷狗普通版的实播记录**

服务端只使用本次播放实际选中的文件。v6 使用完整的明文音源记录。回退到 v5 时，返回的文件标识必须与请求匹配，并且要有明确的明文格式、文件大小、实际码率和数字曲目 ID。服务端在房间内存中保留当次取流记录和授权版本，不随房间状态下发。页面重连只复用同一曲目和同一播放地址的记录，换源或刷新地址后改用新记录。缺少依据时跳过，不能按房间的期望音质重新取流来补齐。

普通切歌时，采样邀请可能早于新曲播放事件。Web 等曲目与地址都匹配后才绑定音频，结算上一首时继续读取原节点。开启过渡时，服务端收到连续进度后再发起请求，起始时间与起点位置取自首段有效播放的第一个样本。

账号开关下的「本页实听」是设备观察值。页面按媒体实例保留连续出声片段，同段用片段首尾的媒体进度与单调时钟取小值，因此网络采样抖动不会把连续播放逐秒截短。暂停、跳转、缓冲、后台、分轨接管及两轨重叠均断段；暂停前已确认的时间保留，恢复或跳转后另开片段。自然结束由原生 `ended` 在 Howler 清零和自动切歌之前提交终点证据；普通手动切歌仍在下一首执行前读取一次末位置，最多等待 2 秒。同步微调时按容差识别，最多计入实际经过的时间。同一账号的多份网页都可收到观察邀请，但只采信第一份真实出声证据，其余邀请立即撤销。页面短时重连会在 15 秒内存活原会话；新页面必须重新提供真实媒体样本后才继续计时，断线空档不计。撤权或离房会立即清除。

开启过渡时由服务端独立核算：A 独播 40 秒、两轨同响 4 秒、B 独播 40 秒，两首各记 40 秒。邀请绑定房间、账号主、当次取流的账号、数字曲目 ID 和授权版本。仅采信同一账号的一台出声设备；上一首在实际交接前仍可独播，暂停、跳转及重叠不跨段累加。页面重连时保留已核实的片段和同一远端启动会话，新页面恢复真实进度后再继续；15 秒内未恢复则丢弃。服务重启不会尝试重放旧写入握手，账号主重新进入后从当前进度建立新会话，重启前未结算片段不补报。

过渡与普通切歌最终复用同一远程适配器客户端。`player:solo_settled` 只表示站内独播计时已经核实；A 获得同账号下一首后，仍须由私有适配器返回明确的业务成功才会记为已提交。暂停后直接切歌使用暂停前最后一次有效样本，恢复后另开片段；快速跳过只推迟下一首的开始请求，不会把该账号的下一首永久标记为已尝试。队尾、单曲循环、跨平台或换账号没有可绑定的下一首时跳过。撤权会中止在途 HTTPS 请求，并在启动与结算前重新检查授权。适配器 HTTP 成功、`accepted` 回执和账号累计 `d_sec` 是三种不同证据；只有 `accepted=true` 表示上游写入获接受，仍不证明累计已到账。

| 数据                                  | 取值处及单位                                                                                                                                                                                                                                                                                              |
| ------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `instanceId`、`accountId`             | 本次部署的适配器实例与酷狗普通版账号。`instanceId` 用于请求认证和隔离幂等状态；账号取自同一次成功取流。`ownerId` 只用于公共端绑定房间内已认证 Web，不发送给适配器。                                                                                                                                          |
| `albumAudioId`、`fileHash`            | 本次取流的数字 `album_audio_id` 和实际选中的音质文件哈希。两者分别校验，不能相互代替。                                                                                                                                                                                                                    |
| `fileSizeBytes`、`bitrateKbps`        | 同一份完整音频返回的文件大小（字节）和码率（kbps）。接入范围是带完整文件身份的明文音源；128K 与 320K 均有真实到账样本，加密音源仍需单独验收。缺字段时不伪造低音质身份。                                                                                                                                  |
| `durationMs`、`positionMs`            | 账号主正在播放的媒体元素的全长和最终读数，均为毫秒。自然结束在原生 `ended` 中提交真实曲长；手动切歌由服务端在 `player:play` 前定向请求一次 `final` 样本，最多接收 2 秒；暂停后直接切歌使用暂停前最后一次有效样本。源地址须与当次取流一致。                                                                |
| `sessionId`、`segment`、`netPlayedMs` | `sessionId` 标识本次站内播放的远程幂等会话。Web 在暂停、缓冲、跳转等中断处换段；服务端按每个连续片段的首尾媒体进度与单调时钟取小值，再累加各片段，避免采样到达抖动造成逐秒少计。平台侧播放标识、安装标识和签名均由私有适配器生成，公共仓库不持有。 |
| `next`                                | 切换或自然结束后的下一首，要求是同一供源者、同一酷狗账号的另一首可确认的完整音频。停止或跨平台切歌没有可绑定的普通版 `next` 时跳过。                                                                                                                                                                      |

只有远端适配器完整配置且已取得本人同意，才会请求观察。前台、正常音量、接近 1 倍速且音频确实在前进的 Web 播放才计时；混音、缓存 blob、已断开的设备或缺少样本的旧客户端跳过。服务端在切歌时再核对授权；达到 30 秒才调用远端，按酷狗账号限流、去重，失败不补发。Cookie 只在启动请求发出，使用临时 AES-256-GCM 密钥加密，并用适配器公钥封装该密钥；公共仓库没有内置协议回退。到账验收比较同一普通版账号的 `d_sec` 前后读数。

## 关键数据模型

```typescript
// 音乐曲目
interface Track {
  id: string
  title: string
  artist: string[]
  album: string
  duration: number
  cover: string
  source: 'netease' | 'tencent' | 'kugou'
  sourceId: string
  urlId: string
  lyricId?: string
  picId?: string
  streamUrl?: string
  requiresServerProxy?: boolean // 上游字节需要服务器解密等处理
  requestedBy?: string // 点歌人昵称
  vip?: boolean // 是否为 VIP / 付费歌曲（可能无法播放或仅试听）
}

// 播放模式
type PlayMode = 'sequential' | 'loop-all' | 'loop-one' | 'shuffle'

// 音频质量档位 (kbps)
type AudioQuality = 128 | 192 | 320 | 999 | 'highest' | ProviderSpecificQuality

interface AudioProxyPolicy {
  kugouForceProxy: boolean
}

// 客户端可见的房间状态
interface RoomState {
  id: string
  name: string
  creatorId: string
  hostId: string
  hasPassword: boolean
  password?: string | null // 仅 owner 专用状态携带；公开状态不含该字段
  audioQuality: AudioQuality
  users: User[]
  queue: Track[]
  currentTrack: Track | null
  playState: PlayState
  playMode: PlayMode
}

// 播放状态（含服务端时间戳用于同步校准）
interface PlayState {
  isPlaying: boolean
  currentTime: number
  serverTimestamp: number
  revision?: number // 单调递增的播放动作代次；可选以兼容旧原生客户端和旧持久化数据
}

// 预定执行播放状态（play/pause/seek/resume 广播时使用）
interface ScheduledPlayState extends PlayState {
  serverTimeToExecute: number // 客户端应在此服务器时间点执行动作
}

// 歌单元数据
interface Playlist {
  id: string
  name: string
  cover: string
  trackCount: number
  source: MusicSource
  creator?: string
  description?: string
}

// 用户（RBAC: owner > admin > member）
// hostId 是自动选举的播放主持(conductor)，不是可见角色
interface User {
  id: string
  nickname: string
  role: UserRole
  client?: ClientInfo
  clients?: ClientInfo[]
}
type UserRole = 'owner' | 'admin' | 'member'

// 聊天消息
interface ChatMessage {
  id: string
  userId: string
  nickname: string
  content: string
  timestamp: number
  type: 'user' | 'system'
}

// 房间实时轻互动表情（可选事件 room:reaction，不持久化，旧客户端安全忽略）
type RoomReactionType = 'heart' | 'note' | 'spark' | 'flame'
interface RoomReactionEvent {
  id: string
  userId: string
  nickname: string
  reaction: RoomReactionType
  timestamp: number
}

// 首页房间大厅列表项（轻量投影）
interface RoomListItem {
  id: string
  name: string
  hasPassword: boolean
  permanent: boolean
  userCount: number
  currentTrackTitle: string | null
  currentTrackArtist: string | null
  currentTrackCover?: string | null // 优先缩略图；可选以兼容旧客户端
}
```

`User.client` 是为旧客户端保留的最近连接端标签，`User.clients` 是同一账号当前所有 WebSocket 连接的可选粗粒度设备列表。永久房间成员还可带有 `RoomMember.lastClient`，用于显示离线成员上次使用的设备；该字段写入 SQLite，服务重启后可恢复，但不代表当前在线连接。服务端根据握手中的 User-Agent 和浏览器客户端提示推断浏览器、操作系统或原生客户端类型，只广播类似 `Chrome · Windows`、`Safari · iPhone`、`Android 客户端` 的标签，不广播原始 User-Agent 或版本号；相同标签会通过可选 `count` 聚合。旧版 Web、Android 和 Windows 客户端可安全忽略新增字段并继续读取 `client`。

## 播放同步机制

采用**事件驱动同步 + 周期性比例漂移校正**架构：NTP 时钟同步 + Scheduled Execution + 比例控制漂移校正（EMA 平滑 + proportional rate + hard seek）。

**三层防护**：

1. **NTP 时钟同步**：保证各客户端时钟与服务器对齐（时间衰减加权中位数）
2. **Scheduled Execution**：离散事件（play/pause/seek/resume）通过预定执行消除网络延迟差异（P90 RTT 自适应调度）
3. **周期性比例漂移校正**：所有正在播放的客户端按用户配置的基础间隔发起 `PLAYER_SYNC_REQUEST`；连续稳定后自动放慢请求，出现漂移或从后台恢复时重新加速

## Layer 1：NTP 时钟同步 + RTT 回报

客户端与服务器通过 `ntp:ping` / `ntp:pong` 事件交换时间戳，计算 `clockOffset`（客户端与服务端时钟差值），使 `getServerTime()` 返回与服务端对齐的时间。

- 初始阶段：快速采样（每 50ms）收集 20 个样本，使用 `switchedRef` 保证仅在首次校准完成时切换到稳定阶段
- 稳定阶段：每 5 秒一次 NTP 心跳
- NTP 仅在用户进入房间后启动（`ClockSyncRunner` 渲染在 `RoomPage` 中），大厅用户不运行时钟同步
- 使用**时间衰减加权中位数**计算 offset：每个样本按 `exp(-age / halfLife)` 衰减（halfLife=30s），兼具中位数的异常值鲁棒性和对网络环境突变的快速收敛能力
- **`performance.now()` 锚点**：`getServerTime()` 基于 `performance.now()`（单调递增）计算时间流逝，不受系统时钟突变影响（NTP 调整、手动改时间、休眠唤醒）。每次 `processPong` 刷新锚点：`anchorServerTime = Date.now() + medianOffset`、`anchorPerfNow = performance.now()`
- **RTT 回报**：每次 `ntp:ping` 附带 `lastRttMs`（客户端中位 RTT），服务端在 `NTP_PING` handler 中调用 `roomRepo.setSocketRTT()` 存储，用于自适应调度延迟计算
- 核心模块：`clockSync.ts`（采样引擎 + `getServerTime()` + `getMedianRTT()` + `computeWeightedMedian()`）、`useClockSync.ts`（React Hook，在 SocketProvider 中运行）

## Layer 2：Scheduled Execution（预定执行）

所有多客户端同步动作（play、pause、seek、resume）由服务端广播 `ScheduledPlayState`，包含 `serverTimeToExecute` 字段。客户端收到后通过 `setTimeout(execute, serverTimeToExecute - getServerTime())` 在同一时刻执行，消除网络延迟差异。

- 服务端根据房间 **P90 RTT** 动态计算调度延迟：`max(P90RTT * 1.5 + 100, 300ms)`，上限 3000ms。P90 避免单个慢连接拖累整个房间，房间人数 ≤3 时退化为取 max
- RTT 由客户端 NTP 测量后通过 `ntp:ping` 事件回报，服务端以指数移动平均（alpha=0.2）平滑存储在 `roomRepository` 的 per-socket RTT map
- 全部客户端（含操作发起者）统一收到广播并在预定时刻执行
- **serverTimestamp 对齐**：播放中的动作（play/resume/seek）将 `room.playState.serverTimestamp` 设为 `serverTimeToExecute` 而非 `Date.now()`，此后服务端可独立估算权威进度
- Scheduled action（seek/pause/resume）执行时自动重置 `rate(1)`，避免残留非正常速率；执行后同步更新 `roomStore.playState`（仅 `PlayState` 三字段，不含 `serverTimeToExecute`），确保 recovery effect 读到最新状态
- **NTP 未校准保护**：`scheduleDelay()` 和 `usePlayer` 的 PLAYER_PLAY 调度在 NTP 未校准完成前退化为 0（立即执行），避免本地时钟偏差导致离谱的调度延迟
- **Action ID 竞态保护**：每个 scheduled action 分配单调递增 ID，`setTimeout(fn, 0)` 回调执行前检查 ID 是否匹配，防止快速连续事件导致 stale 回调执行
- **播放代次保护**：服务端在 play/pause/resume/seek/stop 时递增 `revision`；Web 客户端拒绝低于房间当前代次的迟到事件，并按“曲目 ID + 代次”实现断线恢复幂等。字段保持可选，旧 Android/Windows 客户端可继续忽略。

## Layer 3：周期性比例漂移校正（EMA + Proportional Rate + Hard Seek）

所有客户端（包括 `hostId` 对应用户）都跟随服务端权威时间轴。服务端通过 `estimateCurrentTimeAt()` 根据最近一次服务端动作的 `currentTime + serverTimestamp` 计算预期位置，并在 `PLAYER_SYNC_RESPONSE` 中附带可选 `trackId`；Web 客户端会丢弃上一首歌曲迟到的响应，Android/Windows 旧版本可安全忽略新字段。

- **接收延迟补偿**：客户端使用 NTP 服务器时间把响应传输耗时补回预期位置，并限制最大补偿量
- **EMA 平滑**：`smoothed = alpha * rawDrift + (1 - alpha) * previous`，pause/resume/切歌/hard seek 后由首个样本重新播种
- `|smoothedDrift|` 超过 `max(500ms, RTT / 2 + 250ms)` 且连续两次确认 → hard seek，并恢复用户音量
- 播放中的 HTML5 Howl 通过底层媒体元素直接定位并同步 Howler 内部锚点，避免公共 `seek()` 的 pause → seek → play 周期在移动端重新引入延迟；暂停或媒体元素尚未就绪时安全回退到公共 API
- `|smoothedDrift|` 位于 5ms 与 hard-seek 阈值之间 → SoundTouch 进行最大 ±1% 的保音调 tempo 修正
- `|smoothedDrift|` < 5ms → tempo 恢复为 1；连续三个稳定样本后同步请求间隔放慢到基础间隔的 2.5 倍（上限 60 秒）
- 页面从后台恢复时立即请求两次近距离样本，并重新进入快速同步间隔
- 用户可在设置中配置基础同步包间隔；自适应逻辑不会删除或覆盖该设置

典型场景：手机息屏暂停后解锁、浏览器后台标签页节流、网络波动导致的累积偏移。

## 服务端权威状态维护

- 播放、暂停、恢复、跳转和切歌都先更新服务端 `playState`，客户端只执行带服务器时间戳的结果
- `syncService.estimateCurrentTimeAt()` 对未来调度时间取非负 elapsed，并把结果限制在当前曲目时长内
- 永久房间播放时每 5 秒持久化一次服务端估算快照，重启后不依赖某个客户端恢复进度
- 新用户加入和断线重连都从 `ROOM_STATE` 获取服务端快照；`usePlayer` 避免与实时 `PLAYER_PLAY` 重复加载
- 预定动作或音频加载迟到时，客户端按实际服务器时间补偿位置，不从歌曲开头重新播放
- `hostId` 仍用于兼容房间角色和主持标识，但不向服务端提供权威播放进度

## 播放模式

队列删除当前歌曲时，服务端会在删除前按原索引计算后继，避免删除后 `currentTrack` 在队列中失去索引而错误回到第一首；`sequential` 尾部停止，循环模式回绕，随机模式仅从剩余歌曲中选择。连续同方向切歌受防抖保护，立即反向切歌不被误拦截。

房主可开启“播放后移除歌曲”。该设置默认关闭；开启后，手动下一首、投票下一首或歌曲自然结束触发下一首时，服务端只在新歌曲成功解析并开始播放后移除上一首并广播 `QUEUE_UPDATED`。切歌失败、停止播放和 `loop-one` 重播同一首不会删除当前歌曲。漫游歌曲切换时先移除上一首再把新漫游歌曲加入队列，避免队列已满导致新歌无法展示。`RoomState` 与 `room:settings` 使用可选 `removePlayedTracks` 字段，旧版 Web、Android 和 Windows 客户端可安全忽略；永久房间会持久化该设置。

房主可在 设置→房间 选择**队列模式**（`queueMode`，`keep` 默认 / `consume`，只有房主可改；`RoomState` 与 `room:settings` 的可选字段，旧客户端缺省按 `keep`，永久房间持久化在房间状态 JSON 中，读取时无法识别的值回退 `keep`）。`consume`（播完即移除）下：

- 循环类播放模式失效，`effectivePlayMode` 把 `loop-all`/`loop-one` 视为 `sequential`（存下的模式不改写，切回 `keep` 仍有效），`shuffle` 不受影响。
- 移除发生在 `playerService.playNextTrackInRoom`（自动切歌、手动下一首、投票下一首同一入口，被切走的歌也会离开）：先以离开的那首为起点算出下一首（`getNextTrack(roomId, mode, fromTrackId)`），再移除它并广播 `queue:updated`，然后播放；没有下一首（含随机模式下只剩当前一首）就 `stopPlayback`。点队列里的歌直接播放、投票指定播放不会删除上一首。
- 队列里排在当前歌前面、没听过的歌，在走到队尾后回到最前面那首没听过的；重试失败曲目时以失败的那首为起点继续往后。
- 「上一首」：`getPreviousTrack` 不回绕；没有可回去的歌时 `playPrevTrackInRoom` 对 `consume` 房间 seek 到 0，`keep` 房间保持无操作。客户端 `PlayerControls` 在 `consume` 下隐藏上一首按钮（留同尺寸空位）并只循环切换顺序/随机；锁屏/媒体键触发时仍走服务端的从头重播。
- 切换队列模式后立即重排自动混音过渡点；本 fork 的切歌在服务端互斥内同步提交 `currentTrack`，不存在上游「过渡未提交时再次切歌」的中间态，离开的曲目始终取 `currentTrack`。
- 与「播放后移除歌曲」并存：后者只在成功切歌后删上一首、不改导航与循环；`consume` 下前者已先移除，后者为空操作。

酷狗概念版私人漫游先从房主账号获取每日推荐，再从随机推荐歌单中选择一个歌单和分页补充候选，房间最终仍只播放其中一首；每日推荐或推荐歌单暂时不可用时按可用结果回退。候选池上限为 50 首，避免固定每日推荐在连续漫游后过早耗尽。

房间支持 4 种播放模式（`PlayMode`），由 `room.playMode` 字段控制，默认 `loop-all`：

| 模式         | 说明                                   |
| ------------ | -------------------------------------- |
| `sequential` | 顺序播放，末尾停止                     |
| `loop-all`   | 列表循环，末尾回到第一首               |
| `loop-one`   | 单曲循环，重播当前曲目                 |
| `shuffle`    | 随机播放，从队列随机选一首（排除当前） |

- **Owner/Admin** 直接 emit `player:set_mode`，服务端更新 `room.playMode` 并广播 `ROOM_STATE`
- **Member** 通过 `vote:start { action: 'set-mode', payload: { mode } }` 投票切换
- **指定播放**：播放列表工具栏提供 Play 按钮，Owner/Admin 直接 emit `player:play`；Member 通过 `vote:start { action: 'play-track', payload: { trackId, trackTitle } }` 投票播放
- **投票移除**：播放列表工具栏的删除按钮对所有用户可见，Owner/Admin 直接 emit `queue:remove`；Member 通过 `vote:start { action: 'remove-track', payload: { trackId, trackTitle } }` 投票移除
- 服务端 `queueService.getNextTrack(roomId, playMode)` 根据模式返回下一首；`getPreviousTrack` 在 `loop-all` 模式下支持尾→首回绕
- 客户端 `PlayerControls` 提供循环切换按钮，带 `AnimatePresence` 图标过渡动画

## 私人漫游

房主可在房间设置中开启私人漫游，并选择网易云、QQ 音乐、酷狗或酷狗概念版。漫游请求始终使用永久房主 `creatorId` 自己保存的平台凭据，不会借用管理员或其他成员的账号；房主未登录所选平台时，服务端拒绝开启，房主退出当前漫游平台后服务端自动关闭漫游。

- 顺序播放到队尾，或列表循环即将从队尾回绕时，`playerService` 会调用 `roamingService.getBatch` 一次取回最多 5 首推荐并整批入队，再由正常队列导航播放第一首。这样连续跳歌不必逐首等待推荐接口，也更接近上游 Personal FM 的连续电台体验。队列中尚有后继点歌时仍优先播放点歌，单曲循环与随机播放保持原语义；推荐失败则回退原播放模式，确实没有下一首时才停止。
- 播放列表头部的“私人漫游”按钮可在房主开启漫游后立即播放一首推荐（`player:next` 携带 `forceRoaming: true`），不打断队列中的点歌顺序，只把当前播放切到推荐；房间空闲且队列为空时开启漫游会直接开始第一首推荐。
- 漫游歌曲标记为 `requestedBy: '私人漫游'`，成功开始播放后追加到房间播放列表并广播 `queue:updated`；服务端过滤当前歌曲、队列歌曲和房间最近漫游歌曲，避免重复推荐。
- 网易云支持 `DEFAULT`、`FAMILIAR`、`EXPLORE`、运动、专注、深夜和 `aidj` 模式，通过 `personal_fm_mode` 请求；场景值拆成 `mode=SCENE_RCMD` 与 `submode=EXERCISE|FOCUS|NIGHT_EMO`。上游没有可靠的模式发现接口，因此合法列表由 shared 维护，未知或旧持久化值回退到 `DEFAULT`。
- QQ 音乐、酷狗和酷狗概念版当前固定使用默认个性化推荐，不接受网易云模式参数；概念版使用概念版独立账号和推荐接口。
- `RoomState` 与 `room:settings` 增加可选 `roamingEnabled`、`roamingSource`、`roamingMode` 字段，旧版 Web、Android 和 Windows 客户端可安全忽略；永久房间会持久化这些设置。

## Folia 文字 PV

Folia 的「文字 PV」使用本体歌词样式窗口编辑参数，JIZURA iframe 只负责渲染。`kineticSettings` 将 `foliaSettings.tunings.kinetic` 的已归一化参数映射到引擎 project，宿主将当前歌词、主题、帧率和歌词时间发送给本地 `/jizura/render.html`。调参沿用窗口草稿机制，`resetPlan` 使旧排版快照失效；指定布局由渲染页展开为完整引擎布局白名单。新工程保留宿主 LRC 时间，不额外对齐另一套节拍网格。

配置范围存入 `foliaSettings.tunings.kinetic.scope`：`global` 使用全局参数并忽略逐曲工程；`song` 按 `source:urlId` 读取本设备 `kinetic_projects`（最多六十首），缺少工程时沿用全局值。旧 `useSongProject` 布尔值迁移为对应 scope，未设置时默认全局。`kineticScopedSettings` 为设置窗口提供当前范围的参数与绑定歌曲身份的保存/重置动作；逐曲调整只写歌曲工程，全局调整只写宿主设置。窗口已有草稿 gate 在松手时提交，保存闭包再次核对歌曲、源歌词及范围，避免切歌或切换范围后写入旧草稿。预览草稿使用仅内存的 `previewDraft` 跳过旧 plan，不持久化此标记。

改词与导入核对源歌词及时间标签，异步导入结束时再次核对歌曲身份，避免切歌后写入错误歌曲。保存/清除通过本地 `kinetic:project-saved` 通知渲染器和窗口重读，播放仓库切歌/歌词更新时只刷新窗口的 kinetic 设置；旧 plan 在歌词与比例一致时仍可还原。原版完整编辑页、编辑器 BroadcastChannel 和播放控制桥已移除；渲染器直接消费宿主歌词时钟，不创建独立音频实例或新增 WebSocket 事件。暂停、隐藏页面、低性能及减少动态效果仍通过舞台 `paused/staticMode` 和帧率上限控制。

## 音频质量

房间音质由 `room.audioQuality` 字段控制，默认 `320`（HQ）。除固定和平台特色档位外，`highest` 表示“尽量高”：

| 档位    | bitrate  | 说明                                 |
| ------- | -------- | ------------------------------------ |
| 标准    | 128 kbps | 流量节省                             |
| 较高    | 192 kbps | 平衡音质与流量                       |
| HQ      | 320 kbps | 高品质（默认）                       |
| 无损 SQ | 999 kbps | 无损音质，通常需要 VIP 账号          |
| 尽量高  | highest  | 根据歌曲平台及房间内最高会员等级选择 |

- **房主和房间管理员**可在房间设置中切换音质；其他房间设置仍仅限房主
- 登录平台会员账号不会改变房间音质；新房间仍保持默认 `320`，需要房主手动切换其他档位
- 音质切换仅对**下一首歌**生效，当前播放不中断
- 服务端将各平台会员统一为 `0/1/2`（普通/VIP/SVIP），并从房间凭据池选择该歌曲平台等级最高的账号
- `audioQualityPolicy.getEffectiveQuality()` 一次确定不超过账号权益和房间设置的目标档位，不通过连续请求猜测会员等级
- 网易云：普通账号最高 320、VIP 最高高清臻音、SVIP 最高超清母带；QQ 与酷狗使用各自对应的 VIP/SVIP 档位
- B站：普通账号最高 192K，普通/年度大会员最高 Hi-Res；服务端用带 Cookie 的单次 WBI `playurl` 请求合并普通和 FLAC DASH 音轨，并在同一响应内选择不超过目标的最高可用档位。B站杜比为 E-AC-3，桌面浏览器支持不完整，当前明确不参与选流
- B站沿用现有五档，不增加平台专属 UI 选项：

| 房间音质       | 无会员   | 普通大会员 | 年度大会员 |
| -------------- | -------- | ---------- | ---------- |
| 标准 128kbps   | B站 132K | B站 132K   | B站 132K   |
| 较高 192kbps   | B站 192K | B站 192K   | B站 192K   |
| 高品质 320kbps | B站 192K | B站 192K   | B站 192K   |
| 无损 SQ        | B站 192K | Hi-Res     | Hi-Res     |
| 尽量高         | B站 192K | Hi-Res     | Hi-Res     |

B站没有与房间 128K、320K 完全对应的普通 DASH 音轨，因此分别映射为最接近的 132K、192K。Hi-Res 还要求视频本身提供 FLAC 音轨，否则直接从同一次响应选 192K，不再次请求其他音质。

- 上游若返回歌曲实际可用的较低规格，服务端记录 `actualQuality` 和实际平均码率，不再逐档重新请求
- 当前曲目的 `PLAYER_PLAY` / `ROOM_STATE` 会带可选 `audioQuality`、`audioBitrate`、`qualityDowngraded`（旧客户端忽略）。客户端据此显示实际音质标签；网易云按上游 `level` 自适应映射到臻音、杜比、沉浸环绕声、超清母带等非传统档位，未知档位回退到实际码率而不是房间设置
- `musicProvider.streamUrlCache` 的 key 包含 bitrate，不同音质自动隔离缓存

## 音频代理策略

- B站音频始终通过服务器代理，播放所需 Cookie 只保留在服务端，不提供关闭入口。
- 全局 `AudioProxyPolicy` 只包含酷狗策略并持久化在 SQLite `server_settings` 表，旧数据库或无效配置默认酷狗强制代理。
- 只有服务器管理员可以通过 `GET/PATCH /api/admin/audio-proxy-policy` 读取或修改酷狗策略；PATCH 接受 `kugouForceProxy` 并返回完整策略。
- 新 WebSocket 连接会收到 `server:audio_proxy_policy`，管理员修改后服务端向 `lobby` 中的全部连接广播完整策略。
- `kugouForceProxy=false` 时，Web 端的酷狗标准版明文资源由兼容代理入口返回 `307` 到 CDN，音频字节不经过服务器；酷狗概念版和需要服务端处理的资源仍使用代理。Android 继续按自身能力先请求 CDN，失败时仅回退一次现有服务器代理。
- 重新启用酷狗强制代理时，Android 将正在直连的对应曲目保留位置切回代理；关闭强制代理不打断当前播放，从下一次加载开始生效。
- 酷狗策略同时覆盖 `kugou` 与 `kugou_concept`。服务端登记概念版 URL，并为已注册 QMC2 解密器的流设置 `Track.requiresServerProxy=true`；`.mflac`/`.mgg` 地址也按加密资源保守处理。Android 即使在关闭强制代理时也直接使用服务器代理解密，仅对明文资源尝试 CDN 直连。
- `/api/music/kugou-audio-proxy` 只转发服务端 `getStreamInfo` 解析并下发过的酷狗地址（内存登记，最多 5000 条、6 小时；命中播放地址缓存时也会重新登记），其余 `*.kugou.com` 地址返回 `403`。登记按地址而不是房间进行，因为 Android 和 Windows 旧客户端调用时不带 `roomId`。该入口按身份（无身份时按 IP）每分钟限 300 次，响应带 `X-Content-Type-Options: nosniff`，上游的非 `audio/*`、`video/*` 类型一律改为 `application/octet-stream`。

## 队列清空

- Owner/Admin 可通过播放列表抽屉的「清空」按钮（`ListX` 图标）一次性清空队列
- 采用二次确认防误操作：首次点击变为 destructive 提示，3 秒内再次点击才执行
- 服务端 `queue:clear` handler 复用 `remove` on `Queue` 权限，清空后停止播放并广播 `QUEUE_UPDATED` + `PLAYER_PAUSE` + `ROOM_STATE`
- `queue:remove_played` 复用 `remove` on `Queue` 权限，只删除当前曲之前的已播放项；当前曲与待播队列不动，成功后广播 `QUEUE_UPDATED`。播放列表头部在存在已播放项时提供该入口，不做自动清理。

## 其他同步机制

1. **暂停快照**：服务端 `pauseTrack()` 在暂停前调用 `estimateCurrentTime()` 快照准确位置
2. **恢复播放**：暂停后点击播放，服务端检测同一首歌时发 `player:resume`（所有客户端预定时刻恢复）
3. **自动续播**：房主独自重新加入时，若有歌曲暂停/排队中，自动恢复播放
4. **加入房间补偿**：中途加入的客户端使用 `getServerTime()` 计算当前应处的播放位置，采用 fade-in 淡入策略（400ms 等待 + 200ms fade）减少加入延迟
5. **房间宽限期**：普通房间空置 60 秒 (`ROOM_GRACE_PERIOD_MS`) 后自动清理（重复调用 `scheduleDeletion` 不会创建重复 timer）；永久房间不会因空置被清理，最近 200 条聊天消息会持久化到 SQLite 并在服务重启后恢复
6. **角色与 Conductor 机制**：房间记录 `creatorId`（创建者 ID，永久不变）、`adminUserIds: Set<string>`（持久化 admin 集合）和 `temporaryAdminUserId`（临时管理员，仅在线态）。非空房间通过 `reconcileRoomRoles()` 保证至少有一个具备管理能力的在线用户：创建者在线时为 `owner`；持久 admin 在线时保持 `admin`；若 owner / 持久 admin 都不在线，则选择一个在线成员作为临时 `admin`，且不写入 `adminUserIds`。owner / 持久 admin 返回时会清除临时管理员并恢复其普通成员身份。`room.hostId` 是自动选举的播放主持（conductor），在用户加入/离开时基于已协调后的角色重选（优先级：owner > admin > member），无需宽限期。`setUserRole` 只能设置持久 `admin` / `member`（不能改 `owner`），同步维护 `adminUserIds`。返回的创建者/持久化 admin 免密码验证
7. **持久化用户身份**：客户端通过 `storage.getUserId()` 生成并持久化 `nanoid`，每次 `ROOM_CREATE` / `ROOM_JOIN` 携带 `userId`，使服务端可跨 socket 重连识别同一用户。服务端通过 `roomRepo.getSocketMapping(socket.id)` 获取 `{ roomId, userId }` 映射——`socket.id` 仅用于 Socket 映射查找，所有涉及用户身份的操作（host 判断、auth cookie 归属、权限检查等）统一使用 `mapping.userId`
8. **`currentUser` 自动推导**：`roomStore` 中 `currentUser` 始终从 `room.users` 自动推导（`deriveCurrentUser`），`setRoom` / `addUser` / `removeUser` / `updateRoom` 等 action 内部自动同步，不暴露 `setCurrentUser` 以避免脱节风险
9. **断线时钟重置**：`resetAllRoomState()` 除重置 Zustand stores 外，还调用 `resetClockSync()` 清空 NTP 采样，确保重连后使用全新的时钟校准数据
   - **断线保留播放**：`useConnectionGuard` 在断线时不再立即停止音频和重置房间，而是保留已加载的音频、房间与播放器状态，等待最长 120 秒（`OFFLINE_GRACE_MS`）。连接恢复后用重连令牌自动 `ROOM_JOIN`，服务端回放的 `PLAYER_PLAY` 若与本机已加载的是同一首歌，`usePlayer` 直接接回时间线（仍在播放则交给同步环微调，已停下才重新排期），不重新加载；超过宽限期仍未恢复才执行 `stopActiveAudio()` 与 `resetAllRoomState()`。
   - **断线期间不替房间决策**：音频停滞或加载失败时，客户端不再发起流地址刷新、换源或“跳到下一首”，改为等待重新加入后再按原流程处理。
   - **重连节奏与探活**：首次重连 0.5 秒起步，指数退避封顶 30 秒；浏览器 `online` 事件和页面回到前台会跳过退避立即重试；连接静默 12 秒后发送 `ntp:ping` 探测，8 秒内仍无任何入站消息则判定连接已死并重连。
   - **断网保护（可选，默认关闭）**：音频设置 `bufferCurrentTrack` 开启后，`useCurrentTrackBuffer` 在曲目稳定播放后把当前歌曲整首取回内存；断线且音频停滞超过 3 秒时，`usePlayer` 改用本地副本从当前位置继续播放。酷狗与 Bilibili 经服务端代理，断网时无法取流。
10. **Socket 断开竞态防护**：页面刷新时新旧 socket 的 join/disconnect 到达顺序不确定，`leaveRoom` 通过 `roomRepo.hasOtherSocketForUser()` 检测同一用户是否有更新的 socket 连接，避免旧 socket disconnect 误删活跃用户
11. **投票安全网**：`voteController` 接收 `VOTE_START` 时，若检测到用户已有直接操作权限（owner/admin），不再返回错误，而是直接执行该操作，防止客户端-服务端角色不同步时操作失效。部分 VoteAction 通过 `PERM_MAP` 映射到不同的 CASL action+subject（如 `'play-track'` → `('play', 'Player')`，`'remove-track'` → `('remove', 'Queue')`）
12. **切歌防抖**：500ms (`PLAYER_NEXT_DEBOUNCE_MS`) 内不重复触发同方向切歌，但允许立即反向操作。`playNextTrackInRoom` / `playPrevTrackInRoom` 将 debounce 检查和队列导航封装在 per-room mutex 内部，确保同 tick 的多个事件不会同时通过。投票执行、删除当前曲目等场景可使用 `{ skipDebounce: true }`。`player:next` 还接受可选的 `{ trackId }`：在 mutex 内核对它是否仍是当前曲目，不一致就丢弃这次请求——否则歌曲自然播完后，排队中的切歌会把刚开始的新歌一起跳掉。旧版 Web、Android 和 Windows 客户端不带这个字段，退回原有防抖行为
13. **恢复播放幂等**：`resumeTrack` 在房间已是播放态时直接返回 `false`，不改 `revision` 也不广播。重复恢复会把时间线退回上次暂停的位置，而客户端先静音再调用 `play()`，Howler 对已在播放的声音直接返回、不触发 `onplay`，音量就再也恢复不了。投票走这条路径时按动作失败处理
14. **自动切歌上限**：解析失败的曲目会被移出队列，因此每次重试都取新的后继曲目，最多尝试 5 次；仍然失败就调用 `stopPlayback`，避免房间停在"播放中"却没有任何客户端在出声。`loop-one` 下当前曲失败时按顺序模式取下一首，否则会一直取回同一首已被移除的歌
15. **队列 ID 唯一**：曲目 ID 由客户端提供，两个人同时添加同一首就会重复。`queueService` 的三个添加入口（单曲、批量、插到当前曲之后）在入队时检查队列和当前曲，重复的改用服务端新生成的 ID。队列导航按 ID `findIndex`、删除按 ID `filter`，重复 ID 会让顺序播放在两份之间来回跳、删除一次删掉两条、重排静默丢条目
16. **停止播放统一处理**：`playerService.stopPlayback()` 统一处理"队列为空/清空"场景——清除 currentTrack、emit PLAYER_PAUSE、广播 ROOM_STATE、刷新大厅列表，避免 controller 中重复逻辑。`stopPlaybackSafe()` 提供 mutex 保护版本，`QUEUE_CLEAR` 使用此版本防止与并发 `autoPlayIfEmpty` 竞态
17. **大厅重连刷新**：`useLobby` 监听 socket `connect` 事件，断线重连后自动重新拉取房间列表
   大厅房间列表继续省略完整队列与成员名册。`RoomListItem` 的可选播放字段供 T6 歌词台通过 `/api/music/lyric` 查询当前歌曲，并以服务端播放进度为基准定位歌词。首页同时可读取下一首标题和至多三位在线成员的公开摘要。
18. **投票执行**：决定产生后先按 vote ID 原子领取并移出活动表，再 `await` 执行动作，避免多个决定票或旧超时回调重复执行/取消新投票。成员加入、离开或主持人变化时会重算多数门槛、清理离线票并更新否决权；动作完成后才广播 `VOTE_RESULT`。发起投票时记录当时的 `currentTrack.id`，`next` 与 `prev` 执行前核对：投票期间歌曲自然切换过就按动作失败丢弃，避免跳掉的是另一首歌
19. **密码安全隔离**：`toPublicRoomState()` 默认不含密码明文；`toPublicRoomStateForOwner()` 仅在发送给 owner 的 socket 时使用（创建房间、加入房间、设置变更、conductor/角色变更）。非 owner 成员仅能看到 `hasPassword` 布尔标记，无法获取密码明文。设置广播通过 `socket.emit`（owner） + `socket.to(roomId).emit`（其他成员）分别发送。owner 在线且 conductor/角色变更时，通过 `roomRepo.getSocketIdForUser()` 反查 owner 的 socketId 定向发送含密码版本；没有 owner 在线（仅临时管理员）时广播不含密码版本
20. **访客与成员名册**：`userRepo.isGuest(id)`（`存在 && !passwordHash && !isServerAdmin`）判定访客。`joinRoom` / `leaveRoom` 通过 `shouldPersistMember(room, user)` 决定是否写入持久名册 `room.members`——房主（`creatorId`）、持久 admin（`adminUserIds`）、已在名册者、以及非访客账号始终写入；普通访客**只进 `room.users`（在线态、鉴权、投票、conductor 选举均正常），不进 `room.members`**，离线即从在线列表消失、不留痕。鉴权与角色协调只读 `room.users`，故访客移出名册不影响权限；`reconcileRoomRoles` 对不在名册的成员为 no-op。客户端 `MembersSection` 由"在 `room.users` 但不在 `room.members`"推导在线访客并加访客徽标，不新增协议字段

## REST API

| 路径                                 | 方法   | 用途                                                                                                                                                                                                                                                                           |
| ------------------------------------ | ------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `/api/music/search`                  | GET    | 搜索曲目（`source` + `keyword` + `page`）                                                                                                                                                                                                                                      |
| `/api/music/search-all`              | GET    | 跨源统一搜索：并行查询网易云/QQ/酷狗/概念版（单源 4 秒超时、失败隔离），按规范化标题+艺人聚合同曲的不同版本；无个人 cookie 时进程内缓存 60 秒                                                                                                                                  |
| `/api/music/url`                     | GET    | 解析流媒体 URL（`source` + `urlId`）；带 `roomId` 时使用房间内最高会员凭证；可选 `forceRefresh=true` 绕过地址缓存，用于本机故障恢复。仅返回解析结果，不修改房间曲目或时间线，不广播重载事件；省略或传 `false` 保持缓存行为                                                     |
| `/api/music/lyric`                   | GET    | 获取平台歌词；返回 LRC/翻译/音译，以及 `wordLyric + wordFormat + source` 结构化逐字合同（yrc/qrc/krc/ttml/enhanced-lrc）                                                                                                                                                       |
| `/api/music/lyric-supplement`        | GET    | 当前来源缺少可靠逐词或时间轴需要修复时，并行搜索其他平台；按标题/歌手/专辑/时长加权评分返回 YRC/KRC/LRC 候选，由客户端统一评分择优；显示歌名搜不到时用平台给的 `originalTitle` / `alternateArtist`（原名、译名、音译）再搜一次，伴奏类版本不换名；结果按曲目缓存并合并并发请求 |
| `/api/music/ttml`                    | GET    | 代理 AMLL TTML DB；仅允许配置的 HTTPS 主机，最多跟随 3 次重定向且每一跳重新校验白名单，限制 2 MiB/6 秒；进程内 24 小时缓存、并发合并与 ETag                                                                                                                                    |
| `/api/music/amll-ttml`               | GET    | 按 `ncmMusicId`/`qqMusicId` 精确查询 AMLL 官方 TTML API；固定上游域名、5 秒超时、2 MiB 上限、24 小时缓存与 ETag                                                                                                                                                                |
| `/api/music/cover`                   | GET    | 获取封面图                                                                                                                                                                                                                                                                     |
| `/api/music/cover-proxy`             | GET    | 代理受信音乐 CDN 封面；兼容升级白名单主机的旧 HTTP 地址，逐跳校验 HTTPS 重定向、图片类型和 10 MiB 上限                                                                                                                                                                         |
| `/api/music/dynamic-cover`           | GET    | 换歌 350ms 后旁路查询视频封面；酷狗优先，网易云回退只在带 `roomId` 且请求者是该房成员时使用房间共享的最高档登录态，未登录直接返回空；结果按「曲目 + 登录态指纹」缓存 10 分钟，301/401/403 按空结果静默缓存                                                                     |
| `/api/music/playlist`                | GET    | 获取歌单曲目列表（`source` + `id` + `limit` + `offset`），分页返回 `{ tracks, total, offset, hasMore }`                                                                                                                                                                        |
| `/api/music/hot`                     | GET    | 获取房间内可见的官方热歌榜；校验 HTTP 身份和房间成员身份，支持 `source=netease                                                                                                                                                                                                 | tencent | kugou`及`limit`/`offset` 分页，服务端分别缓存网易云热歌榜、QQ 热歌榜和酷狗热歌榜，`refresh=true` 可强制刷新 |
| `/api/music/artist`                  | GET    | 网易云歌手主页（`source` + `id`）：资料、热门歌曲首页与专辑首页；其他平台 400，上游失败 503（脱敏错误码），共享 TTL 缓存并合并并发请求                                                                                                                                         |
| `/api/music/artist/songs`            | GET    | 歌手热门歌曲分页（`offset` + `limit`）                                                                                                                                                                                                                                         |
| `/api/music/artist/albums`           | GET    | 歌手专辑分页（`offset` + `limit`）                                                                                                                                                                                                                                             |
| `/api/music/discover/home`           | GET    | 账号主页公共发现区块（网易云雷达歌单、热门歌手、新碟）；区块独立失败并在 `failed` 中列出；个性化推荐仍走 `/api/music/recommendations`                                                                                                                                          |
| `/api/admin/background/library`      | GET    | 服务器管理员读取本地壁纸库（扫描服务端 `backgrounds/` 与 `backgrounds/library/` 目录内的安全图片，过滤软链与越界路径）                                         |
| `/api/admin/background/library`      | POST   | 服务器管理员批量导入本地文件夹图片到壁纸库（单张 ≤ 6MB，经 sharp 转码为 2560×1440 以内 WebP）                                                                    |
| `/api/admin/background/library/select` | POST | 服务器管理员从壁纸库一键切换当前全局背景并广播 `SERVER_GLOBAL_BACKGROUND`                                                                                        |
| `/api/admin/background/library/:id`  | DELETE | 服务器管理员从壁纸库移除指定壁纸；若为当前激活背景则同步清空并广播                                                                                               |
| `/api/rooms/:roomId/check`           | GET    | 房间预检（存在性 + 是否需要密码），用于分享链接直接访问时的前置校验                                                                                                                                                                                                            |
| `/api/rooms/:roomId/share/qr`        | GET    | 校验并生成当前浏览器访问域名下的 `/join?ROMMid=...` 房间分享二维码                                                                                                                                                                                                             |
| `/api/playlists`                     | GET    | 列出当前账号的本地歌单（元信息 + 派生封面 + 曲目数）；仅对已设置密码的账号开放，访客返回 403                                                                                                                                                                                   |
| `/api/playlists`                     | POST   | 新建本地歌单（`{ name }`），封顶 `USER_PLAYLIST_MAX`                                                                                                                                                                                                                           |
| `/api/playlists/:id`                 | GET    | 获取歌单详情（含按顺序排列的 `tracks`）                                                                                                                                                                                                                                        |
| `/api/playlists/:id`                 | PATCH  | 重命名歌单（`{ name }`）                                                                                                                                                                                                                                                       |
| `/api/playlists/:id`                 | DELETE | 删除歌单及其曲目                                                                                                                                                                                                                                                               |
| `/api/playlists/:id/tracks`          | POST   | 向歌单追加曲目（`{ tracks }`，单曲/整队通用）；按 `Track.id` 去重、封顶 `USER_PLAYLIST_TRACKS_MAX`、写入前剥离 `streamUrl` 等短时效字段                                                                                                                                        |
| `/api/playlists/:id/tracks/:trackId` | DELETE | 从歌单移除单曲                                                                                                                                                                                                                                                                 |
| `/api/admin/audio-proxy-policy`      | GET    | 服务器管理员读取酷狗全局强制代理策略                                                                                                                                                                                                                                           |
| `/api/admin/audio-proxy-policy`      | PATCH  | 服务器管理员部分更新代理策略并广播完整结果                                                                                                                                                                                                                                     |
| `/api/health`                        | GET    | 健康检查                                                                                                                                                                                                                                                                       |

---

### 2026-09 播放与资源优化

- QQ 音乐歌词接口返回 3DES + deflate 加密的 QRC XML；服务端解密后以 `wordLyric + wordFormat=qrc` 返回，客户端用 AMLL 的 `parseQrc` 还原逐字、对唱与背景声结构。解密或格式校验失败时保留 Meting 的 LRC。
- AMLL TTML 按平台 ID 未命中时，服务端用歌名 + 首位歌手搜索候选，按标题/歌手/专辑评分（≥75）后取最高分候选的 TTML；搜索页缓存 10 分钟，未命中同样缓存 10 分钟，避免重复打 AMLL。
- Folia 视觉读取 `songPart` / `isChorus` / `chorusEffect`；适配层保留 TTML 的 songPart，并用上游同款“重复最多歌词行即副歌”规则补齐其他格式。这里只提供上游既有视觉分支所需的数据，不新增视觉设计。
- 行级 LRC 在进入 Folia 前按上游规则估算逐词时间和行尾阅读时长；开头制作名单按 smart 策略在引子放不下时整块隐藏，经典播放器与 Folia 共用这份展示前过滤。
- Web 在基础歌词缺少可靠逐字、外语歌词缺少翻译或韩日语歌词缺少音译时，提前启动一次跨源匹配；逐字时间、对唱和背景声继续使用质量最高的 AMLL 主时间轴，翻译与音译分别优先采用和主轴分行、顺序及时间匹配度最高的来源，再由其他来源补齐空缺。慢 TTML 未结束时仍可展示通过既有质量评估的补源结果。
- 逐字质量同时检查全曲动画、文本、有效时间和重复段落覆盖；带对唱或背景声的候选必须先达到完整度与时间有效性门槛，避免残缺结构仅凭标记数量覆盖完整主轴。
- 当完整逐字源替换残缺 TTML 时，仅将通过原文、顺序和时间共同验证的对唱/背景声标记迁移到新主轴；逐字内容与时间保持来源原值，无法匹配的结构不迁移。
- 永久房间保持现有 SQLite JSON 格式；使用事务和已落盘快照跳过重复写入，成员只写变化项，单独的播放变化通过 JSON 字段更新持久化。
- 房间密码解密或记录加载失败时，保留原始记录且不将该房间载入可访问列表；修复记录或恢复原密钥后重启可重新加载。
- WebSocket 待发送数据限制为 4 MiB，超过上限会终止慢连接，由客户端重连获取新快照；不改变原生 /ws 信封协议。

### 2026-09 账户本地歌单与访客名册

- 账号 ID 更改在原事务内迁移 `user_playlists.user_id`，再删除旧用户；歌单 ID 与曲目不变，不修改密钥、加密格式或旧表结构。浏览器歌单缓存绑定当前有密码账号，身份变化清空缓存并递增请求代次，旧歌单与资料响应不得写回新账号；选择器另用版本区分每次打开，旧操作不能关闭新选择器。
- `ROOM_USER_JOINED` 增加可选 `isPersistentMember`，服务端按实际名册发送，Web 据此避免把在线访客写进名册；缺字段时保留旧服务端行为，原生客户端可忽略该字段。在线访客设置密码后同步入册并广播已有 `ROOM_STATE`，仅 owner 收到含密码版本。管理员显式移出离线成员时删除对应 SQLite 名册行；其它历史成员继续保留。
- 歌单派生封面只查询首曲；曲目并发删除基于最新详情更新。加入房间先按当前队列容量裁剪，提示为正在添加，最终结果沿用服务端权威队列/消息；不增加 ACK 或更改 JSON 信封。

- 新增账户级本地歌单：SQLite `user_playlists`（`id` / `user_id` / `name` / `cover` / 时间戳，`user_id` 外键级联删除）与 `user_playlist_tracks`（`(playlist_id, track_id)` 主键去重、`track_json` 存完整跨音源曲目、`position` 排序），两表均为 `CREATE TABLE IF NOT EXISTS` 幂等建表。歌单封面未显式设置时读取时派生自首曲 `thumbnailCover ?? cover`，不落库。
- 歌单能力仅对已设置密码的账号开放（`/api/playlists*` 经 `requireAccount` 守卫，访客 401/403）；写入前经 `trackSchema` 校验并剥离 `streamUrl` / `requiresServerProxy` / `streamFormat` 等短时效字段，容量受 `USER_PLAYLIST_MAX` / `USER_PLAYLIST_TRACKS_MAX` / `USER_PLAYLIST_NAME_MAX` 限制。歌单 CRUD 走 REST，"加入房间"复用现有 `QUEUE_ADD_BATCH`（`{ tracks, playlistName }`），不新增 WS 事件，旧原生客户端不受影响。
- 访客（无密码且非服务器管理员）不写入持久成员名册 `room.members`，仅存在于在线 `room.users`；房主与持久 admin 即使是访客也始终保留在名册，详见上文交互要点第 17 条。

## 入房保护与重连凭证

- `ROOM_CREATE`/`ROOM_JOIN` 共用按身份计的限流（10 次/10 秒，携带重连凭证的入房不计入，弱网反复重连不会被误限）；同一身份在同一房间 1 分钟内输错密码 5 次后锁定，期间不再校验任何密码，输对一次清零（重连凭证、已在房间、创建者、管理员不受影响），提示文案为 `PASSWORD_LOCKED_MESSAGE`。
- `room:rejoin_token` 事件带可选 `ttlMs`，客户端用 `rejoinTicketExpiry` 从收到时刻起算有效期，缺失时退回 `expiresAt`。
- 入队的曲目会丢弃客户端携带的 `streamUrl`，封面只接受 https（已知音乐 CDN 的 http 自动升级）。
- 搜索没能得到回答（请求失败、超时、被限流、答复不可读）抛 `SearchError`，路由返回 503，客户端提示失败；只有成功且无命中才是空列表。统一搜索按来源标记 `failedSources`，兜底换源与歌词补全遇到失败按无候选处理。
- `RoomPage` 卸载且不是主动离开时发送 `ROOM_LEAVE`；延后一个宏任务以排除 StrictMode 模拟重挂载，断线时跳过（由连接守卫保留状态并在宽限期后重置）。
- 搜索关键词形如 ID 或平台分享链接（网易云、QQ、酷狗）时，路由先按 ID 精确查找，查到即返回，否则退回按词搜索；短数字与普通词仍按关键词处理。
- QQ 单曲关键词搜索与统一搜索的 QQ 来源共用 `DoSearchForQQMusicDesktop`，由服务端直接分页查询。没有可用的本人 QQ 凭据时匿名查询；有凭据时只向 QQ 发送搜索所需的账号与音乐会话字段，结果索引按凭据隔离。
- QQ 曲目时长从上游 `interval` 读取，整数和十进制整数字符串都按秒解析。搜索结果没有有效时长时，按同一 QQ 歌曲 MID 复用已知时长；仍未知时沿用 `Track.duration = 0`，不逐首请求详情或播放地址。
- 客户端时钟偏移断线时不清零：重连沿用 3 分钟内的校准并在后台刷新，新样本只信任低 RTT 的（NTP 最小 RTT 优先），避免弱网刚恢复时的不对称延迟把偏移拉偏、造成进度回退。重连后的纠偏采样错开 1 秒以上，硬跳转会打印 `[sync] hard seek` 诊断信息。
- 客户端只在进房、重连、换房后补发已保存的平台 Cookie；`ROOM_STATE` 的后续广播（换歌、设置、成员变动）不再触发补发。`HomePage` 只在本页发起创建/加入后才响应 `ROOM_STATE` 跳转。
