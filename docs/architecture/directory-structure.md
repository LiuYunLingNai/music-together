# 目录结构

## 根目录

```
music-together/
├── packages/
│   ├── client/          # React 前端
│   ├── admin/           # React 管理后台（仅调用现有 REST 接口）
│   ├── server/          # Node.js 后端
│   └── shared/          # 共享类型与常量
├── docs/                # 项目文档（含本文件 PROJECT_ARCHITECTURE.md）
├── package.json         # 根 package（工作区编排）
├── pnpm-workspace.yaml  # pnpm 工作区定义
├── pnpm-lock.yaml
├── .node-version        # CI 与本地统一使用 Node.js 22
├── Dockerfile           # 三阶段生产镜像
├── README.md
└── .gitignore
```

## packages/client/src/ — 前端源码

`packages/client/public/jizura/` 提供文字 PV 的本地 iframe 渲染页、独立引擎脚本与 MIT 许可，随前端静态文件发布；原版完整编辑页及专属桥接代码已移除。宿主设置面板、参数归一化与工程映射（`kineticSettings`）、渲染桥和逐曲存储位于 `Player/folia/upstream/components/visualizer/kinetic/`。

```
src/
├── main.tsx                    # 入口：ReactDOM.createRoot
├── App.tsx                     # 根组件：Router + Provider + ErrorBoundary + Suspense 懒加载
├── index.css                   # 全局样式：Tailwind + 配色变量 + 自定义动画
│
├── pages/                      # 页面级组件
│   ├── HomePage.tsx            #   大厅：创建/加入房间、房间列表
│   ├── RoomPage.tsx            #   房间：播放器 + 聊天（桌面侧栏/移动端 Drawer） + 覆盖层弹窗
│   └── NotFoundPage.tsx        #   404 页面
│
├── components/                 # UI 组件
│   ├── Chat/
│   │   ├── ChatMessage.tsx     #     单条消息（用户/系统）
│   │   └── ChatPanel.tsx       #     聊天面板（消息列表 + 输入框）
│   ├── Lobby/
│   │   ├── CreateRoomDialog.tsx #    创建房间弹窗
│   │   ├── NicknameDialog.tsx  #     设置昵称弹窗
│   │   ├── PasswordDialog.tsx  #     输入房间密码弹窗
│   │   ├── RoomCard.tsx        #     房间列表卡片
│   │   ├── UserPopover.tsx     #     用户信息气泡
│   │   ├── HeroSection.tsx     #     首页顶部迎宾、融景画框（F1~F10）与创建/输号直达区
│   │   ├── HomeMusicDeck.tsx   #     首页多风格音乐台（T1~T8 表达 + 3D 封面流 + 丝滑切房）
│   │   ├── LiveTurntableShowcase.tsx # 首页实体唱片叠层翻页展示架
│   │   └── RoomListSection.tsx #     活跃房间列表区域
│   ├── TrackListItem.tsx        #   共享曲目行渲染（序号+封面+标题VIP+歌手可点击+时长+isAdded 添加按钮+可选加入歌单按钮 onAddToPlaylist，memo 优化）
│   ├── VirtualTrackList.tsx     #   共享虚拟滚动曲目列表（@tanstack/react-virtual + 无限加载 + skeleton + 空态，forwardRef 暴露 scrollToTop；透传 onAddToPlaylist）
│   ├── Overlays/
│   │   ├── QueueDrawer.tsx     #     播放队列抽屉（vaul Drawer，移动端底部/桌面端右侧；登录账号可逐曲/整队"加入我的歌单"）
│   │   ├── AddToPlaylistDialog.tsx #  加入本地歌单选择器（accountPlaylistStore 驱动，内联新建 + 选择目标歌单，RoomPage 挂载一次）
│   │   ├── AccountDialog.tsx   #     「音乐账号」弹窗（房间头部入口），承载 PlatformHub
│   │   ├── ArtistDialog.tsx    #     全局歌手页（artistPageStore 打开；ArtistDetail 热门歌曲/专辑），所有歌手名经 ArtistNames 链接
│   │   ├── SearchDialog.tsx    #     音乐搜索弹窗（VirtualTrackList 虚拟滚动 + 自动无限加载 + AbortController 竞态防护）
│   │   ├── SettingsDialog.tsx  #     设置弹窗（壳，Tab 导航：房间/成员/播放/播放器/歌词/我的歌单/账号，平台账号已拆到 AccountDialog，移动端 nav scrollbar-hide）
│   │   └── Settings/
│   │       ├── SettingRow.tsx              # 设置行共享组件
│   │       ├── RoomSettingsSection.tsx     # 房间设置（名称、密码）
│   │       ├── MembersSection.tsx          # 成员列表（角色管理；名册成员 + 在线访客合并展示，访客加徽标且角色下拉隐藏）
│   │       ├── MyPlaylistsSection.tsx       # 我的歌单（本地账户歌单：增删改 + 详情 + 添加到房间/队列；访客显示设置密码引导）
│   │       ├── PlatformAuthSection.tsx     # 平台账号认证（VIP Cookie，旧版，已被 PlatformHub 替代）
│   │       ├── PlatformHub.tsx            # 平台中心（登录 + 歌单浏览 + 导入 + 推荐与发现，挂在 AccountDialog）
│   │       ├── AccountDiscover.tsx        # 账号主页推荐（复用 /recommendations）与网易云雷达/热门歌手/新碟区块
│   │       ├── LoginSection.tsx           # 精简版平台登录区域（PlatformHub 子组件）
│   │       ├── PlaylistSection.tsx        # 歌单列表 + 手动输入（PlatformHub 子组件）
│   │       ├── PlaylistDetail.tsx         # 歌单详情（header + VirtualTrackList + queueKeys/addedIds 去重 + 动态全部添加过滤重复）
│   │       ├── ProfileSettingsSection.tsx  # 个人设置（昵称）
│   │       ├── SettingsSection.tsx         # 设置分组外壳（标题 + 分隔线）
│   │       ├── PlayerSettingsSection.tsx   # 播放器设置（经典 / 3D 视觉 / Folia 三族）
│   │       ├── AmllLyricSettingsGroup.tsx  # AMLL 歌词控制（两族各持一份；敏感词遮罩与 WebGL 共用）
│   │       ├── ManualCookieDialog.tsx      # 手动输入 Cookie 弹窗
│   │       └── QrLoginDialog.tsx           # 通用 QR 扫码登录弹窗（网易云 + 酷狗 + QQ 音乐）
│   ├── Player/
│   │   ├── constants.ts        #     歌曲信息栏与竖屏歌词页共用的共享元素形变
│   │   ├── AudioPlayer.tsx     #     播放器外壳：按舞台族路由（经典/Mineradio/Folia）+ 模式菜单 + 播放回调透传
│   │   ├── classic/
│   │   │   └── ClassicPlayerStage.tsx   # 经典播放器布局（桌面左右分栏；移动双模式封面/歌词切换）
│   │   ├── stages/
│   │   │   └── registry.ts     #     舞台族路由（纯数据）：resolveStageFamily(id) → mineradio / folia / null
│   │   ├── mineradio/
│   │   │   ├── MineradioPlayerStage.tsx # 全屏 3D 舞台：封面采样粒子 + WebGL 歌词
│   │   │   ├── VisualModeMenu.tsx       # 经典/Mineradio 菜单；Folia 由独立按钮进入
│   │   │   ├── MineradioLyricStage.tsx  # AMLL 回退用的 DOM 歌词层
│   │   │   ├── MineradioControlBar.tsx  # Mineradio 底部悬浮玻璃控制台（Transport 行为与 Folia 共用）
│   │   │   ├── lyrics/         #     WebGL 歌词：数据模型 / 栅格化 / 着色器 / 网格
│   │   │   ├── particles/      #     粒子场、星河、统一轨道相机、3D 队列架 + 分叉着色器（离线拍点分析已移至 services/beatFx）
│   │   │   └── shared/         #     VisualMode / RenderPolicy / AudioAnalyser / 封面纹理
│   │   ├── folia/              #     Folia 播放器：DOM/CSS 歌词、独立背景与胶囊控制栏
│   │   │   ├── FoliaPlayerStage.tsx     # 宿主：歌词/时钟/主题适配 + 懒加载模式/背景 + 控制栏
│   │   │   ├── FoliaSettingsPopover.tsx # 入口：打开歌词样式工作窗口
│   │   │   ├── FoliaStyleWindow.tsx     # 上游 VisPlayground 的宿主壳层（映射设置到窗口 props）
│   │   │   ├── stage/foliaAssetStore.ts # 群唱表情/头像与莫奈人像、背景图（舞台与窗口共用）
│   │   │   ├── stage/useRandomFoliaMode.ts # 每首随机歌词样式（换歌时从池里换一种）
│   │   │   ├── FoliaControlBar.tsx      # 自动隐藏/展开/离底距离 + 共用 Transport 行为
│   │   │   ├── backgrounds/            # 六类上游背景的按需加载宿主 + 快捷背景
│   │   │   ├── upstream/               # major 与 sonnet 二十个模式、六类背景、运行时、设置套件与歌词样式窗口
│   │   │   ├── registry.ts              # 模式注册表（纯数据，不 import 组件）
│   │   │   ├── renderers.ts             # 模式 → React.lazy 映射（仅宿主引用）
│   │   │   ├── types.ts                 # Folia 的 Line/Word/Theme/各模式 tuning
│   │   │   ├── definition.ts            # FoliaSharedProps 契约
│   │   │   ├── lib/                     # 纯函数：字体栈 / 渲染提示 / 断句 / 分段 / pretext 垫片
│   │   │   ├── stage/                   # 歌词适配、时钟、音频桥、模式参数、外壳与字幕
│   │   │   └── modes/                   # still / luminous / partita / tilt / cappella（含头像与表情 PNG）
│   │   ├── LyricDisplay.tsx    #     AMLL 歌词渲染、逐词效果、歌词校准和可配置底栏
│   │   ├── NowPlaying.tsx      #     当前曲目展示（支持 compact 小封面横排模式 + layoutId 共享动画）
│   │   ├── SongInfoBar.tsx     #     歌曲信息栏（标题/艺术家 + 音量/聊天按钮，竖屏模式自适应缩放）
│   │   └── PlayerControls.tsx  #     进度条+播放控制+播放模式切换
│   ├── Room/
│   │   └── RoomHeader.tsx      #     房间头部（房间名/人数/连接状态；移动端 DropdownMenu 收纳设置/离开等操作）
│   ├── Vote/
│   │   └── VoteBanner.tsx      #     投票横幅（进行中的投票显示 + 投票按钮）
│   ├── InteractionGate.tsx     #   浏览器交互解锁（点击后才能播放音频）
│   └── ui/                     #   shadcn/ui 基础组件
│       ├── avatar.tsx
│       ├── badge.tsx
│       ├── button.tsx
│       ├── card.tsx
│       ├── dialog.tsx
│       ├── drawer.tsx
│       ├── dropdown-menu.tsx
│       ├── input.tsx
│       ├── label.tsx
│       ├── popover.tsx
│       ├── resize-handle.tsx
│       ├── scroll-area.tsx
│       ├── select.tsx
│       ├── separator.tsx
│       ├── marquee-text.tsx
│       ├── responsive-dialog.tsx
│       ├── sheet.tsx
│       ├── skeleton.tsx
│       ├── slider.tsx
│       ├── switch.tsx
│       ├── tabs.tsx
│       └── tooltip.tsx
│
├── hooks/                      # 自定义 Hooks
│   ├── useSocketEvent.ts       #   通用 Socket 事件订阅工具 Hook（自动 on/off，ref 稳定）
│   ├── usePlayer.ts            #   播放器主 hook（组合 useHowl + useLyric + usePlayerSync）
│   ├── useHowl.ts              #   Howler.js 音频实例管理
│   ├── useKugouListeningObservation.ts # 读取正在出声的前台媒体元素，并在自然结束归零前提交终点证据
│   ├── useLocalListeningProgress.ts # 供源者本机独播观察、受邀采样与站内回执
│   ├── useLyric.ts             #   歌词预取、并行加载、缓存与多平台逐词候选置信度择优
│   ├── usePlayerSync.ts        #   播放同步（Scheduled Execution + 服务端权威时间轴 + 自适应漂移校正）
│   ├── useClockSync.ts         #   NTP 时钟同步 hook（校准客户端时钟与服务器对齐）
│   ├── useRoom.ts              #   房间组合 hook（编排 5 个子 hook，对外 API 不变）
│   ├── room/                   #   useRoom 子 hook（按职责拆分）
│   │   ├── useRoomState.ts     #     ROOM_STATE / JOIN / LEFT / SETTINGS / ROLE_CHANGED / ERROR + 挂载时补发 cookie（覆盖 HomePage 提前消费 ROOM_STATE 的场景）
│   │   ├── useChatSync.ts      #     CHAT_HISTORY / CHAT_MESSAGE
│   │   ├── useQueueSync.ts     #     QUEUE_UPDATED
│   │   ├── useAuthSync.ts      #     AUTH_SET_COOKIE_RESULT + localStorage 持久化（验证失败只做 toast 反馈，永不删除 cookie；删除权仅在 useAuth.logout）
│   │   └── useConnectionGuard.ts #   disconnect → resetAllRoomState
│   ├── useAuth.ts              #   平台认证 UI & Socket 事件
│   ├── useVote.ts              #   投票（使用 useSocketEvent）
│   ├── useChat.ts              #   聊天消息收发
│   ├── useLobby.ts             #   大厅房间列表与操作（使用 useSocketEvent）
│   ├── useQueue.ts             #   播放队列操作（含 addBatchTracks 批量添加）
│   ├── usePlaylist.ts          #   歌单管理（用户歌单列表、分页曲目获取 + 无限加载、URL 解析、批量导入）
│   ├── useAddToPlaylist.ts      #   打开"加入我的歌单"选择器（登录守卫：访客 toast 引导，返回 canUse）
│   ├── useIsMobile.ts          #   布局维度：orientation 检测（portrait=竖屏布局，landscape=横屏布局）
│   ├── useHasHover.ts          #   交互维度：hover 能力检测（(hover: hover) 媒体查询，触控设备=false）
│   ├── useContainerPortrait.ts #   容器宽高比检测（ResizeObserver，用于播放器横竖屏切换）
│   ├── useCoverWidth.ts        #   封面容器最小尺寸测量（约束信息栏/控件宽度与封面对齐）
│   └── useBeatFxTrack.ts       #   智能动感模式：把当前歌曲的拍点表装进实时时钟（视觉层共用）
│
├── services/                   # 客户端服务（非 UI）：智能动感拍点时钟与离线拍点分析
│   └── beatFx/                #   智能动感：拍点时钟 / 重音换算 / 拍点来源桥接 / 离线拍点分析（原 mineradio 目录）
│
├── stores/                     # Zustand 状态仓库
│   ├── playerStore.ts          #   播放状态（currentTrack, isPlaying, volume 等）
│   ├── roomStore.ts            #   房间状态（room, currentUser, users）
│   ├── chatStore.ts            #   聊天（messages, unreadCount, isChatOpen）
│   ├── lobbyStore.ts           #   大厅（rooms 列表, isLoading）
│   ├── settingsStore.ts        #   设置（歌词参数、背景参数，持久化到 localStorage）
│   └── accountPlaylistStore.ts #   本地账户歌单缓存 + "加入歌单"选择器目标曲目（跨设置页与各入口共享，断线仅关闭选择器保留缓存）
│
├── providers/                  # React Context Provider
│   ├── SocketProvider.tsx      #   原生 WebSocket 连接管理，提供 socket + isConnected + 断线/重连 Toast
│   └── AbilityProvider.tsx     #   CASL 权限上下文（基于 currentUser.role）
│
└── lib/                        # 工具库
    ├── config.ts               #   配置常量（SERVER_URL）
    ├── constants.ts            #   命名常量（定时器、阈值、布局尺寸）
    ├── clockSync.ts            #   NTP 时钟同步引擎（采样、offset 计算、getServerTime）
    ├── howlPosition.ts         #   HTML5 Howl 低延迟定位与安全回退
    ├── playbackSource.ts       #   播放/分析 URL 的唯一构造出口（代理规则、曲目稳定键）
    ├── listeningEnvironment.ts #   实播事件所需的浏览器尺寸、系统与网络环境
    ├── localListeningProgress.ts #   连续独播片段计时、受邀采样与当前网页读数
    ├── audioBytes.ts           #   会话内音频字节复用（并发合并 + 小容量 LRU + 缓存落盘复核）
    ├── mediaCache.ts           #   Cache Storage 媒体缓存（容量上限、LRU、写守卫、清空）
    ├── wholeSongCheck.ts       #   试听片段判定（50%/95% 两档）
    ├── prefetchService.ts      #   队列附近（前 2 后 1）播放地址预取与 20 分钟 TTL
    ├── playbackDiagnostics.ts  #   本机取数/缓存命中计数（诊断面板用）
    ├── lyricPlayerBridge.ts    #   音频逐帧时钟到 AMLL 的桥接（含歌词偏移）
    ├── lyricTimeline.ts        #   歌词时间轴规范化、异常行修复与逐词质量评分
    ├── audioPlaybackLifecycle.ts #  断线时停止当前活动音频
    ├── playbackSync.ts         #   漂移阈值、计划位置和自适应同步纯函数
    ├── resetStores.ts          #   全局 store 重置工具
    ├── socket.ts               #   原生 WebSocket 类型化客户端实例（指数退避重连、online/前台立即重试、静默探活）
    ├── playbackContinuity.ts   #   断线保留播放：宽限期与重连后“接回时间线”标记
    ├── offlineTrackBuffer.ts   #   断网保护：当前歌曲整曲字节（仅一首）
    ├── storage.ts              #   localStorage 封装（带类型校验）
    ├── platform.ts             #   平台常量（PLATFORM_LABELS / PLATFORM_SHORT_LABELS / PLATFORM_COLORS / VIP_LABELS / 状态查找函数）
    ├── format.ts               #   格式化工具（时间、文本等）
    ├── audioUnlock.ts          #   浏览器音频自动播放解锁
    ├── playlistApi.ts          #   本地账户歌单 REST 客户端（credentials:'include' 封装 /api/playlists*）
    └── utils.ts                #   cn() + trackKey() 等通用工具
```

## packages/server/src/ — 后端源码

```
src/
├── index.ts                    # 入口：Express + HTTP + 原生 WebSocket 服务启动与优雅关闭
├── wss.ts                      # ws 类型化事件、房间广播和中间件兼容封装
├── config.ts                   # 环境变量配置（PORT, CLIENT_URL, CORS）
│
├── controllers/                # 控制器：注册 Socket 事件处理器（薄编排层，不含业务逻辑）
│   ├── index.ts                #   统一注册入口
│   ├── roomController.ts       #   房间生命周期（创建/加入/离开/发现/设置/角色）
│   ├── playerController.ts     #   播放控制（play/pause/seek/next/prev/sync/set_mode）+ NTP ping/pong
│   ├── queueController.ts      #   队列管理（add/remove/reorder/clear）
│   ├── chatController.ts       #   聊天消息（含限流反馈）
│   ├── voteController.ts       #   投票系统（发起/投票/超时/执行，支持 set-mode / play-track / remove-track 投票）
│   ├── authController.ts       #   平台认证（QR 登录/Cookie 管理/状态查询/共享开关；支持网易云/酷狗/QQ 音乐三平台；策略模式——通过 AUTH_PROVIDERS 映射表统一处理；fast path: 内存池命中跳过 API；slow path: getUserInfo + 任意失败重试 1 次）
│   └── playlistController.ts   #   歌单管理（获取用户歌单列表 via Socket，使用 getUserCookie 取请求者自己的 cookie，歌单私有）
│
├── services/                   # 服务层：业务逻辑
│   ├── roomService.ts          #   房间 CRUD + 角色管理 + 加入校验（validateJoinRequest）+ 房主移出/本房封禁 + 管理员移出成员（kickUserFromRoom）与投票重协调（reconcileAndBroadcastVote）
│   ├── roomLifecycleService.ts #   房间生命周期定时器（空置删除）+ 防抖广播
│   ├── playerService.ts        #   播放状态管理 + 流 URL 解析 + 切歌防抖 + 加入播放同步
│   ├── listeningReportService.ts # 网易云打卡与普通版酷狗供源者绑定；两种计时方式独立
│   ├── kugouListeningSession.ts # 账号开关、首份有效网页证据、净实播计时、重连恢复与一次结算
│   ├── soloListeningService.ts  # 同一供源账号的过渡独播核算，并向远程写入器提交可结算片段
│   ├── remoteListeningWriter.ts # provider-neutral HTTPS 客户端、实例签名、Cookie 混合加密与回执映射
│   ├── queueService.ts         #   队列操作（含删除当前曲目前的后继选择）
│   ├── queueNavigation.ts      #   无仓储副作用的队列导航算法
│   ├── chatService.ts          #   聊天消息处理 + HTML 转义（含系统消息）
│   ├── syncService.ts          #   播放位置估算工具（estimateCurrentTime）
│   ├── artistService.ts        #   网易云歌手主页（artists/artist_songs/artist_album，10 秒超时、共享 TTL 缓存、CatalogError 脱敏）
│   ├── discoverService.ts      #   账号主页公共发现区块（雷达歌单、热门歌手、新碟，区块独立失败）
│   ├── catalogUtils.ts         #   目录类服务共用：CatalogError、网易云实体映射、sharedCache、withDeadline
│   ├── catalogSearch.ts        #   专辑/歌单/歌手搜索（从 musicProvider 拆出，musicProvider 保留同名委托方法）
│   ├── tencentSongSearch.ts    #   QQ 单曲关键词搜索：直连 QQ、按页取数并映射为 Track
│   ├── lyricFetch.ts           #   各平台歌词拉取（网易云 YRC、酷狗 KRC、QQ QRC 与译文），缓存仍由 musicProvider 负责
│   ├── trackMapping.ts         #   各平台原始歌曲数据 → Track 映射（rawToTrack、kugouSongToTrack）
│   ├── musicProvider.ts        #   音乐数据聚合（3 层引用式 LRU 缓存 + 外部 API 超时保护 + 歌单分页获取；Netease 歌单使用 ncmApi.playlist_track_all 分块请求突破 1000 首限制，Kugou 用户歌单使用原生 API (get_other_list_file_nofilt) + Meting fallback，Tencent 使用 Meting 原始模式保留 VIP/时长字段）
│   ├── coverArtwork.ts         #   高分辨率封面规范化与列表缩略图派生
│   ├── kugouLyricService.ts    #   基于原生 fetch/zlib 的 KRC 获取、解密与逐字解析
│   ├── kugouTrackFields.ts     #   酷狗歌曲字段解析（标准版小写 + 概念版 PascalCase 双命名兼容：FileName/PayType/Singers/OriSongName；搜索、漫游、歌单三条路径共用同一套解析，避免概念版歌名落到占位名）
│   ├── lyricSupplementService.ts # 严格匹配其他音乐平台并聚合 YRC/KRC/LRC 候选，含缓存、并发合并和超时降级
│   ├── authService.ts          #   Cookie 池管理（房间级作用域；房间外按连接身份读写持久化凭据；默认共享，账号主可关闭；getUserCookie 供本人私有操作；听歌打卡偏好）
│   ├── tencentCredentialRefreshService.ts # 平台凭证自动续期（QQ login_refresh + 网易云 login_refresh；24h 间隔、失败保留旧凭证）
│   ├── authProvider.ts         #   统一认证接口（AuthProvider 接口定义 + GetUserInfoResult/UserInfoData 共享类型 + AUTH_PROVIDERS 策略映射表）
│   ├── neteaseAuthService.ts   #   网易云 API 认证（QR / Cookie 验证 / 用户信息 / 用户歌单列表；getUserInfo 返回 { ok, data? } | { ok: false, reason: 'expired' | 'error' } 区分过期与临时故障）
│   ├── kugouAuthService.ts    #   酷狗 API 认证（QR 扫码登录 + VIP 检查 + 用户昵称(RSA) + 用户歌单列表 + 歌单歌曲获取；kugouRequest 含 HTTP 状态检查与 JSON 安全解析；自包含签名实现，状态码归一化为 800-803 与网易云统一）
│   ├── tencentAuthService.ts  #   QQ 音乐认证（5 步 OAuth QR 扫码登录：ptqrshow/ptqrlogin/check_sig/authorize/QQLogin 换取 musickey；zzc 签名防风控；getUserInfo 获取昵称 + VIP 状态；getUserPlaylists 获取自建 + 收藏歌单；getPlaylistTracks 分页获取歌单歌曲）
│   ├── voteService.ts          #   投票状态、成员重算与原子领取
│   ├── voteActionService.ts    #   已通过投票的播放器/队列动作执行
│   ├── backgroundLibraryService.ts # 全局背景图本地壁纸库服务（扫描数据目录 backgrounds/ 与 library/、批量 WebP 转码导入、路径边界校验、删除）
│   └── adminSetupService.ts    #   首次初始化：判断是否需要创建首个管理员（无 admin 角色且未配置 SERVER_ADMIN_IDS）与事务化创建
│
├── repositories/               # 数据仓库：内存状态与 SQLite 持久化
│   ├── types.ts                #   接口定义（RoomRepository, ChatRepository）
│   ├── roomRepository.ts       #   房间数据 + Socket 映射 + per-socket RTT + roomToSockets 反向索引（Map<string, RoomData>）
│   ├── chatRepository.ts       #   聊天记录（内存最多 200 条；永久房间同步持久化到 SQLite）
│   ├── playlistRepository.ts   #   本地账户歌单仓储（user_playlists / user_playlist_tracks；按 user_id 归属隔离、track_id 去重、position 排序、封顶、写入前剥离 streamUrl，封面派生自首曲）
│   └── audioProxyPolicyRepository.ts # 全局酷狗音频代理策略（SQLite server_settings）
│
├── middleware/                  # WebSocket 事件中间件
│   ├── types.ts                #   TypedServer, TypedSocket, HandlerContext
│   ├── withRoom.ts             #   房间成员身份校验
│   ├── withControl.ts          #   操作权限校验（包装 withRoom）
│   ├── socketRateLimiter.ts    #   普通事件与认证事件分桶限流；身份级条目按 TTL 清理
│   └── httpRateLimiter.ts      #   音乐元数据的身份/IP 分桶限流
│
├── routes/                     # Express REST 路由
│   ├── music.ts                #   GET /api/music/search|url|lyric|cover|playlist|ttml（统一 validated() 路由包装器消除重复 try/catch + Zod 模式）
│   ├── rooms.ts                #   GET /api/rooms/:roomId/check（房间预检）
│   ├── playlists.ts            #   /api/playlists* 本地账户歌单 CRUD + 加歌/移歌（requireAccount 守卫：仅已设密码账号，访客 401/403）
│   ├── admin.ts                #   /api/admin/* 管理端点（用户/平台授权/房间详情与移出/备份文件/代理策略/背景，均需服务器管理员）
│   └── adminSetup.ts           #   GET /api/admin/setup-status、POST /api/admin/setup（公开，仅初始化窗口可用；需挂载在受保护的 admin 路由之前）
│
├── types/
│   └── meting.d.ts             #   @meting/core 类型声明
│
└── utils/
    ├── logger.ts               #   结构化日志（基于 pino，info/warn/error + JSON context）
    └── roomUtils.ts            #   房间数据转换纯函数（toPublicRoomState / toPublicRoomStateForOwner，密码仅 owner 可见）
```

酷狗普通版的固定客户端身份、请求签名、flow/post 与 CSCC 封包不在此仓库。服务端通过 `remoteListeningWriter.ts` 调用独立私有 HTTPS 适配器；适配器不连接本地 SQLite、Redis 或应用数据目录。

## packages/shared/src/ — 共享代码

```
src/
├── index.ts           # 统一导出（re-export 所有模块）
├── types.ts           # 核心类型：ERROR_CODE, Track, RoomState, PlayState, ScheduledPlayState, PlayMode, AudioQuality, User, ChatMessage, VoteAction (incl. play-track, remove-track), VoteState, RoomListItem, Playlist
├── events.ts          # 事件常量：EVENTS 对象（room:*, player:*, queue:*, chat:*, auth:*, ntp:*, playlist:*）
├── socket-types.ts    # WebSocket 事件类型：ServerToClientEvents, ClientToServerEvents
├── constants.ts       # 业务常量：LIMITS（长度/数量限制）, TIMING（同步间隔/宽限期）, NTP（时钟同步参数）, QR_STATUS（扫码状态码）, QR_TIMING（轮询间隔）
├── schemas.ts         # Zod 验证 schema
├── soloPlaybackClock.ts # 独播连续片段计时，网页与服务端分别使用各自的单调时钟
└── abilities.ts       # CASL 权限定义（Actions incl. set-mode, Subjects, defineAbilityFor）
```

## packages/admin/src/ — 管理后台前端源码

独立 Vite 应用（端口 5174），复用 `@music-together/shared` 类型，仅通过现有 REST 接口（`/api/admin`、`/api/auth`、`/api/settings` 等）与后端交互，开发时经 Vite 代理转发到服务端（默认 `localhost:3001`）。

```
src/
├── main.tsx                    # 入口：RouterProvider + ThemeProvider + AuthProvider + ToastProvider
├── router.tsx                  # 路由定义：RequireAdmin / RedirectIfAdmin 守卫
├── index.css                   # Tailwind v4 全局样式与 markdown 渲染样式
│
├── lib/                        # 数据与认证层（无 Zustand，仅 Context）
│   ├── api.ts                  #   fetch 封装（credentials: 'include'、401 统一处理、authApi / publicApi / adminApi）
│   ├── auth.tsx                #   AuthProvider：recover 登录 + /api/auth/me 会话恢复 + role === 'admin' 校验
│   ├── theme.tsx               #   ThemeProvider：浅色/深色/跟随系统主题切换（.dark 类 + localStorage 持久化）
│   ├── types.ts                #   管理端专用响应类型（MeProfile / AdminUser / AdminRoom 等）
│   └── cn.ts                   #   class 拼接工具
│
├── components/                 # 通用组件
│   ├── Layout.tsx              #   侧边栏布局（@iconify/react 图标导航 + 路由切换过渡动效）
│   ├── ui.tsx                  #   Button / Card / Dialog / Switch / Table 等基础组件（浅色/深色双主题）
│   └── toast.tsx               #   轻量 Toast 通知
│
├── pages/                      # 页面
│   ├── LoginPage.tsx           #   管理员登录（账号恢复 + 角色校验）
│   ├── DashboardPage.tsx       #   概览：单次 /api/admin/overview 聚合版本、健康状态、用户/房间统计
│   ├── UsersPage.tsx           #   用户列表、删除、重置密码、平台授权查看/解除（/api/admin/users）
│   ├── RoomsPage.tsx           #   房间列表、解散、详情与移出成员（/api/admin/rooms）
│   ├── SettingsPage.tsx        #   音频代理策略、备份设置与备份文件管理（/api/admin/audio-proxy-policy、/api/admin/backups）
│   ├── BackgroundPage.tsx      #   全局背景管理（/api/admin/background）
│   ├── DocsPage.tsx            #   接口文档（marked 渲染内置 Markdown）
│   └── ThemePage.tsx           #   主题设置（浅色/深色/跟随系统）
│
└── docs/
    └── api.md                  # 全部 REST 与 /ws 协议清单（供 DocsPage 渲染）
```

---
