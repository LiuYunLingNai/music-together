# Music Together Android 项目速查手册

> 供开发者和 AI 助手快速理解 Android 分支的项目结构与关键数据流。

## 1. 项目概览

Music Together Android 是 Music Together 的原生 Android 客户端。应用连接兼容的 Music Together 服务端，在 Android 设备上提供多服务器房间大厅、同步播放、聊天、队列、平台账号和逐词歌词。

当前分支不包含 Web 客户端、服务端或共享 TypeScript 包。相关源码位于仓库的 `main` 分支，上游项目说明见 [Yueby/music-together 项目速查手册](https://github.com/Yueby/music-together/blob/main/docs/PROJECT_ARCHITECTURE.md)。

### 核心功能

Android 客户端包含以下主要能力：

| 功能 | 说明 |
| --- | --- |
| 多服务器大厅 | 同时连接多个服务端并聚合房间列表 |
| 房间系统 | 创建、加入、密码房间、隐藏房间、离开和断线重进 |
| 同步播放 | 服务端校时、计划执行、进度上报和漂移修正 |
| 房间互动 | 队列、聊天、成员权限、播放模式和投票 |
| 多音源 | 网易云音乐、QQ 音乐、酷狗音乐、酷狗概念版和 B 站 |
| 平台账号 | 扫码或 Cookie 登录、歌单、收藏夹和音质权限 |
| 歌词 | TTML、YRC、LRC、逐词歌词、翻译、音译、Ruby 和本地偏移 |
| Android 集成 | ExoPlayer、MediaSession、媒体通知和应用内更新 |

### 技术栈

当前工程配置如下：

| 项目 | 当前配置 |
| --- | --- |
| 语言 | Kotlin 2.5.0（AGP 内置 Kotlin 显式对齐），Java Virtual Machine (JVM) 21 |
| 构建 | Gradle 9.7.1，Android Gradle Plugin 9.5.3 |
| Android | `minSdk 26`，`targetSdk 36`，`compileSdk 37.2` |
| 用户界面 | Jetpack Compose 1.13.0（BOM 2026.11.01），MIUIX 0.9.5-rc07（含 `miuix-icons-symbol-android`），Activity 1.13.0，Lifecycle 2.11.0，Navigation Event 1.2.0 |
| 网络 | OkHttp 4.12，HTTP API，原生 WebSocket |
| 播放 | Media3 ExoPlayer，MediaSessionService |
| 沉浸舞台 | AndroidX WebKit 本地资源宿主、Folia React/Pixi/Three 渲染器，Node.js 24 构建 |
| 图片与取色 | Coil 3，AndroidX Palette |
| 状态 | Kotlin Flow，Compose State |
| 测试 | JUnit 4 JVM 单元测试 |

## 2. 目录结构

Android 客户端的构建、源码和测试文件集中在 `packages/android-client/`。

```text
music-together/
├── .github/workflows/android.yml
├── AGENTS.md
├── docs/
│   └── PROJECT_ARCHITECTURE.md
├── README.md
└── packages/android-client/
    ├── app/
    │   ├── build.gradle.kts
    │   └── src/
    │       ├── main/
    │       │   ├── AndroidManifest.xml
    │       │   ├── java/io/github/yueby/musictogether/
    │       │   └── res/
    │       └── test/java/io/github/yueby/musictogether/
    ├── build.gradle.kts
    ├── gradle/
    ├── gradle.properties
    ├── gradlew
    ├── gradlew.bat
    └── settings.gradle.kts
```

### Kotlin 源码

Kotlin 入口和功能包位于应用主命名空间：

```text
io/github/yueby/musictogether/
├── account/
├── catalog/
├── library/
├── MainActivity.kt
├── MusicTogetherViewModel.kt
├── logging/
├── lyrics/
├── model/
├── network/
├── notifications/
├── overlay/
├── player/
├── queue/
├── settings/
├── offline/
├── share/
├── updates/
└── ui/
    ├── designsystem/
    └── player/
```

| 路径 | 内容 |
| --- | --- |
| `MainActivity.kt` | 应用入口、主题和 Compose 挂载 |
| `MusicTogetherViewModel.kt` | 应用状态、主 WebSocket 事件和业务模块编排 |
| `account/` | 身份资料、头像、密码和管理员操作流程 |
| `catalog/` | 网易云歌手主页与发现首页的目录数据加载，独立于 `AppState` 持有 `CatalogState` |
| `library/` | 服务器账户歌单（`/api/playlists` 增删改查），按服务器、身份和密码状态隔离，独立持有 `UserPlaylistsState` |
| `model/` | 房间、曲目、歌词、账号和界面状态 |
| `network/` | 服务端连接、协议转换和多服务器房间发现 |
| `player/` | 后台播放、系统媒体控制和同步 |
| `queue/` | 点歌操作的乐观占用、去重和服务端确认 |
| `settings/` | 应用本地设置、房间重进凭据和平台凭据 |
| `offline/` | 已下载歌曲的索引、应用私有音频文件和下载流程 |
| `share/` | 房间分享卡片的布局计算、二维码编码、可配置背景和图片渲染导出 |
| `updates/` | 应用更新检查、下载校验和安装流程 |
| `lyrics/` | 歌词解析、跨源逐词叠合（`LyricOverlayMerger`）、多语种短语分词（`LyricPhraseTokenizer`）与 AMLL 数据处理 |
| `ui/` | 根导航（超宽屏内联双区与预测性返回）、四个主标签页（宽窄栏弹簧切换）、房间、设置、账号和平台界面 |
| `ui/designsystem/` | MIUIX 主题桥接、公共组件与独立液态玻璃底栏（`liquid/`） |
| `ui/player/` | 播放器布局、AMLL 歌词绘制与 Folia 沉浸舞台（保留原版 Web 配置面板） |
| `notifications/` | 聊天通知、Android 16+ `ProgressStyle` 实况歌词通知与歌词面协调器（`LyricSurfaceCoordinator`） |
| `overlay/` | 状态栏/自由悬浮歌词悬浮窗控制器（`FloatingLyricController`，默认关闭） |
| `logging/` | Debug 日志记录与导出 |

## 3. 架构与数据流

应用采用单 Activity、Compose 界面、ViewModel 编排和 MediaSession 后台播放的结构。

```text
MainActivity
  -> MusicTogetherApp
    -> NavDisplay(AppRoute 回退栈)
      -> AppShell: MainTabsScreen(一起听 / 发现 / 媒体库 / 我的) + RoomScreen(播放器)
      -> 二级整页: 搜索、歌单、歌手、账户歌单、房间与同步、设置各页

UI 操作
  -> MusicTogetherViewModel
    -> AccountCoordinator / QueueActionTracker / AppUpdateCoordinator
    -> DiscoveryConnectionCoordinator / MusicTogetherApi / MusicTogetherSocket
    -> AppPreferences
    -> NativePlayer
      -> MediaController
        -> PlaybackService
          -> ExoPlayer + MediaSession

服务端事件
  -> MusicTogetherSocket
    -> MusicTogetherViewModel.handleEvent()
      -> AppState / NativePlayer
        -> Compose UI
```

### 应用状态

`MusicTogetherViewModel` 持有 `StateFlow<AppState>`，并作为 Compose 使用的统一操作门面。账号、队列待确认状态、应用更新、本地设置和多服务器发现分别由独立协调组件管理；这些组件通过显式状态变换回调更新 `AppState`，不直接持有第二份应用状态。

`AppState` 包含服务器、房间、账号、搜索、平台推荐、当前歌曲下载、歌词、平台中心、主题模式、底栏与播放器显示设置、同步设置、服务端音频代理策略和应用更新状态。界面和播放器偏好由 `AppPreferences` 持久化，切换时只替换 Compose 表现层，不重建 ViewModel、网络连接或播放会话。平台推荐、完整歌单加载、下载选项和文件下载分别使用可取消任务；切换歌单或歌曲、离开房间及释放 ViewModel 时取消对应旧任务。旧服务端没有代理策略事件时，酷狗默认强制代理。

已下载歌曲由统一离线索引关联曲目元数据和可播放 URI：应用私有下载与 Android 公共 Download 目录中的系统保存文件都会写入该索引，旧版公共下载会在启动时迁移。下载请求沿用当前播放目标和平台请求头策略，B 站及需要代理的酷狗资源下载服务器可播放版本。房间播放曲目时先查询离线索引，命中后仍按房间的同步时间、计划操作和漂移校正播放本地文件；未命中时继续使用网络资源。主页的本地音乐页只在未加入房间时启动本地播放，避免与房间同步播放意图冲突。

播放器通过独立的 `StateFlow<PlayerUiState>` 发布当前曲目、播放状态、进度、时长、缓冲和错误。Compose 页面同时收集两个状态流。

### 界面入口

`MusicTogetherApp.kt` 持有全应用唯一的 `miuix-nav` 回退栈（`AppNavigation.kt` 中的 `AppRoute` 与 `AppNavigator`，经 `LocalAppNavigator` 下发）。栈底固定为 `AppRoute.Shell`：它通过 `PlayerMinimizeTransitionHost` 在主标签页 `MainTabsScreen` 与房间播放器 `RoomScreen` 之间切换，播放器最小化状态按房间保存。其余功能都是压在 Shell 之上的整页，使用 MIUIX 默认横向转场、预测返回和向右滑动返回，页面外壳为 `ui/designsystem/AppPage`（可随滚动收起的大标题 `TopAppBar`）。因此在房间内打开搜索等页面时页面叠在播放器之上，返回即回到播放器；在主页打开时返回主页，全局只有一套返回语义。Shell 内的 `BackHandler` 只在栈中仅剩 Shell 时生效：播放器展开时依次关闭停靠面板、菜单、收起播放器，主页时先回到「一起听」标签。

`AppNavigator.open` 对歌单详情、歌手页和账户歌单采用单实例策略：再次打开同类页面会先弹出栈中已有的同类页面及其上方页面，保证 ViewModel 中单份的详情状态与可见页面一致，也避免 NavDisplay 出现重复键。`AppRouteLifecycleEffects` 监听回退栈，同类页面离开栈时调用 `closePlaylist`、`closeArtist` 或 `closeUserPlaylist` 取消加载任务。房间 ID 变化时：加入新房间弹回 Shell 以显示播放器，离开房间只移除依赖房间的页面（推荐点歌、房间与同步、下载当前歌曲、音乐平台账号、平台歌单详情）。

主标签页共四个：「一起听」展示正在收听的房间卡片和按服务器分组的公开房间，右上角菜单进入创建/加入房间整页表单；「发现」顶部为搜索入口，进入全屏搜索页，在房间内可切换到平台「为你推荐」；「媒体库」分为账户歌单、下载和平台歌单（平台歌单依赖房间内的平台凭据）；「我的」为账号卡片和扁平分组的设置入口。搜索、推荐、歌单、歌手和账户歌单在房间内外共用同一套页面与 `MusicTrackItem` 歌曲行：在房间内点歌曲即点歌，右侧提供点歌按钮；不在房间时点歌曲打开操作菜单。操作菜单统一提供点歌、下一首播放、下载、添加到账户歌单、查看歌手、收藏到网易云（`/api/music/liked`，仅房间内网易云歌曲）以及在账户歌单内移出。平台歌单与专辑详情不再要求在房间内，未加入房间时请求不带 `roomId`，按公开内容加载。

房间播放器舞台对齐 main 经典舞台与 AMLL 的 `AutoLyricLayout`：按容器宽高比选择竖屏或横屏，两者都只包含封面、歌曲信息、进度与控制栏和歌词，不再内嵌队列、聊天或热歌面板。竖屏（`ClassicPortraitStage`）只有一个持久封面节点：大封面位与歌词页缩略位各放一个不可见占位块，测量占位块后用弹簧（AMLL `VerticalLayout` 的 stiffness 200、damping 30）动画封面矩形（封面每次移动只按较大的一端布局一次，过程中只变换图层；弹簧是逐帧积分的单个连续状态，目标中途改变时只改去向、不取消飞行，亚像素抖动不会让封面停在半路），点封面切换封面视图与歌词视图；与 AMLL 一样两套视图始终常驻，只交换透明度（歌词 0.5 秒淡入并延迟 0.5 秒等封面落位，淡出 0.5 秒），歌词列表不随切换重建，歌名与歌手沿用 main 的共享过渡（两处文字在各自位置之间平移缩放并交叉淡化），歌词页小封面为 72dp（宽屏 96dp），歌词区向两侧各外扩 20dp 使文字左缘与封面对齐，隐藏的一侧被移出触摸范围，封面的目标位置在切换瞬间即固定；默认开启的「沉浸封面」把封面放大为 `max(占位中心高度 × 2.4, 舞台宽 × 1.2)` 并向下渐隐，暂停时缩至 0.75；查到动态封面的曲目即使未开该设置也自动进入沉浸。进入播放器停在封面视图，不自动切到歌词。两个视图共用同一组留白（参照 AMLL `VerticalLayout`：宽度不超过 480dp 时两侧 24dp，否则 48dp），控件位置不随视图切换移动。横屏（`ClassicLandscapeStage`）先按可用容器宽高计算共享内容轴与左右列；左侧由实际可用高度测量信息、控制区，空间足够时封面、歌名/歌手、进度与控制键严格同宽，空间不足或大字导致信息换行时切为小封面与信息并排、底部完整控制栏，控制区触控尺寸优先于封面。右侧歌词按 AMLL 的逐行声部方向、字重与内距排布，背景词独立读取自身声部标记。换歌时歌名和歌手由 `SongHandoff` 做 500ms 上飘淡出与 6dp 上浮淡入。队列、聊天、热歌榜、成员均为 `AppRoute` 整页（`Queue`、`Chat`、`HotSongs`、`Members`），从舞台底部按钮和房间菜单进入，右滑返回；打开聊天页期间 `setChatVisible(true)` 以清除未读。歌曲信息行显示服务端注入的实际音质徽标（`audioQuality`、`audioBitrate`、`qualityDowngraded`，降级时加箭头，无损档位高亮），网易云曲目在房间内显示喜欢按钮（`GET/POST /api/music/liked`），并带聊天入口。进度左侧时间点按可在已播放与剩余时间间切换并持久化；「控制栏频谱」开启后在播放按钮上方显示频谱，数据来自 `PlaybackService` 通过直通 `TeeAudioProcessor` 接入的 `AudioSpectrum`：只读本机输出 PCM、不修改音频，仅在频谱可见时做 2048 点滑动窗口 FFT，输出对齐 Web `AnalyserNode` 的 80–2000 Hz 字节频谱，界面按 main `AudioFFTVisualizer` 的平滑与绘制规则逐帧绘制。热歌榜页对应 main 的 `/api/music/hot`（网易云、QQ 音乐、酷狗，需在房间内），由 `HotSongsCoordinator` 加载与分页，离开房间时重置。混音过渡期间 `NativePlayer` 在 `PlayerUiState.transitionCue` 给出过渡时长和出歌每拍秒数，`PlayerProgressSlider` 与时间行对齐 main 的「过渡」提示：进度条粗细和亮度按四拍一次呼吸、下方垫一层柔光、时间行中央显示同拍明灭的「过渡」；短于 1 秒的过渡不提示，可在播放器显示设置的「过渡提示」关闭。

经典横屏舞台为左侧封面与歌曲信息、右侧歌词，底部横向排布播放模式、上一首、播放暂停、下一首、进度与时间、喜欢和队列。`LandscapeStageSpec` 限制总内容宽度为 1280dp，`MeasuredLandscapeColumn` 在一轮布局中每个槽位仅测量一次。封面与歌曲信息等宽，底部播放模式按图案可见边缘对齐并保留 48dp 触控区；常规横屏四边采用统一内距，矮屏按可用高度收敛。横屏静置时保留播放暂停和进度，两侧操作与时间收起，轨道扩展；极窄窗口分行避免压缩轨道。`LandscapeRoomFrame` 使用同一显隐进度伸缩房间头部和舞台上沿，底边保持不动。横屏时间在轨道上方、竖屏在下方；两者共用进度手势、时间切换、过渡提示、实时频谱和 `ClassicCoverContent`。横屏歌词自动对齐使用实测封面中心和歌词边界，Folia 不走这套布局。

`CoverVideo` 只负责静音动态封面。启用动画时在片尾预备同源第二路，收到首帧后用最多 400ms 交叉淡化衔接；低内存、省电、关闭动画、短片或备用路不可用时降为单路循环。后台释放视频实例，独立于歌曲音频和播放时间轴。

`RoomScreen` 竖屏保持内联头部，横屏在安全区内连续调整舞台上沿。播放时静置 4 秒后收起非必要控件，触摸期间暂停宽度过渡，抬手唤回；暂停、触控探索、菜单或校准期间保留控制。Folia 单独渲染。

大厅扣除横向系统栏和刘海后，可用宽度达到 840dp 时，使用 `LobbyWideNavigationRail` 纵排四项，不预留折叠按钮空间。液态样式复用竖屏的 `liquidGlassSurface` 和 `liquidNavigationIndicator`；官方玻璃样式复用 `GlassNavigationBarDefaults`，标准样式保留普通表面。常规字号下侧栏宽度为 144–160dp，大字号按标签宽度保留空间，最大 176dp。展开和收起时正文起始侧始终让出 `leftInset + railWidth + 24.dp`，避免滚动时列表换列。四个标签共用 `LobbyTabLayout` 的滚动监听，用户上滑累计超过 24dp 时收成 64dp 图标栏，迷你播放器同步收成封面、播放暂停和队列胶囊，回滑或切页复原。侧栏复用液态底栏的 `DampedDragAnimation`，拖动选区预览、抬手落位，取消时回到当前项；空间不足时优先允许滚动到四个入口。侧栏和附件是内容录制层的兄弟节点，不同时发布窄屏 Dock 背景；两者共用底栏偏好和同一背景采样层，关闭模糊或设备不支持时走普通表面。缩窄后恢复用户的底栏偏好。`AppPage` 和 `AppListPage` 正文居中、最大 640dp，顶栏保持全宽。房间卡片在竖屏固定单列，横屏且宽度与字号满足条件（单卡至少约 400dp、`fontScale ≤ 1.3`）时最多两列。房间卡按单行标题和单行摘要的实际高度测量、对齐文字基线，不按潜在换行预留空间；歌单卡片沿用原分列规则，歌曲与队列保持单列。聊天由页壳避让键盘，弹窗正文与底部面板按窗口高度设限。

房间菜单的「沉浸模式」进入全屏 Folia 舞台，默认商籁，对齐固定上游 `chthollyphile/folia-major`（`dee99ca420`）及 `furry-maimai-fork/folia-lite` 移动端覆盖补丁（含 `Cappella` PR `#1553` 气泡修复），包含全部 20 种上游内建歌词舞台（新增米偌、隐喻、调谐，移除旧 `folia-sonnet` 独有的文字 PV 与提示词）以及安卓本地「纯背景」；配置面板接入 5 种离线内建背景（移除声波与粒子，Folium 模组除外）。舞台只渲染视觉：曲目、歌词、播放位置、暂停和本机五频段频谱（`AudioSpectrum.bands`，20 Hz–12 kHz）来自原生状态，播放控制、Seek 与投票继续通过 ViewModel。进入后双系统栏隐藏、保持屏幕点亮；控制栏 4.5 秒无操作后收起，点屏幕唤出；右上角滑条图标直接打开原版 Folia Web 配置面板（竖屏底部面板、横屏侧栏），完整保留 20 种舞台与 5 种离线背景的全部参数与素材上传；返回依次关闭配置/舞台选择、退出沉浸模式、最小化播放器。被二级页面覆盖或应用后台时销毁 WebView、worker 与 WebGL 上下文，窗口效果恢复；回到前台按当前曲目和进度重建，不触碰 MediaSession。

Folia 原始渲染源码保存在 `folia-stage/upstream-source.tar.gz`（最小依赖闭包、固定上游提交、SHA-256 校验和 AGPL 授权）。`folia-stage/src/` 适配窗口壳、舞台本地设置、素材缓存、导航与音频分析边界，原账号/媒体库不进入舞台包。Gradle `buildFoliaStage` 将 Vite 输出写入 `app/build/generated/foliaAssets`，两个 flavor 共用，本地与 CI 首次构建都需 Node.js 24 和 `npm ci --prefix folia-stage --ignore-scripts`。原生歌词使用一份 AMLL 共享时钟，背景人声、对唱、翻译、音译、Ruby 转成 Folia 的秒单位输入；本地偏移先从播放位置扣除，歌词跳转再加回。舞台根布局在渲染器初始化前将 `innerHeight` 写为 CSS 像素高度，原生尺寸变化与浏览器 resize 会重新校准，避免沉浸系统栏下部分 WebView 把 `100%` / `100vh` 解析为零高度；共享舞台外壳保留 Folia 的纵向 Flex 居中，原始 `70vh` 歌词区使用已校准的视口高度。流光、云阶和倾诉在动画层外测量整组歌词的布局尺寸，长句或放大字号超过可用高度/宽度时等比缩放，避免顶部裁切；测量由 ResizeObserver 和内容变化触发，不跟随逐词动画逐帧重算；云阶宽度候选全部超出行预算时保留原始分组交给外层适配，不返回空歌词布局。Debug 构建允许 WebView 本地调试。Web 消息仅允许本地 HTTPS 来源的主 frame，外部导航被拦截。频谱沿用现有 80–2000Hz 本机分析，神经网络拍点/人声分离、AI 主题、联网素材市场、MV/URL 嵌入背景、场景、陀螺仪和文件导出未接入；雾笺笔顺下载不可用时沿用字体骨架回退。详细移植范围见 `folia-stage/README.md`。

`folia-stage/src/tuningStore.ts` 按上游 tuning 声明构建舞台/背景设置字段与操作，沿用范围校验和默认值；`runtimeRegistry.ts` 收集原始舞台入口、参数面板与离线背景条目，`StageSettingsPanel.tsx` 负责面板壳和舞台/背景组，`StageDisplayTabs.tsx` 负责文字、字幕与性能通用设置。参数改动先经过上游 tuning.apply，再调用舞台 entry.render，保留雾笺入口注入参数和心象字号适配，不绕过原始入口；`stageCapabilities.ts` 标出每种舞台实际使用的静态、动画强度与画布质量设置，不适用时禁用并说明。参数改动直接更新当前渲染 props，不重建播放会话；滑条拖动时只更新画面，松手、失焦或离开页面提交本地存储。各舞台覆盖与全局渲染质量通过原始解析器合并。逐词和云阶词组挂载/重分词后从共享 MotionValue 初始化可见状态，暂停时不依赖下一帧事件。

`folia-stage/src/overrides/cappella/` 镜像 `folia-lite` 覆盖组件，`vite.config.mjs` 以 `resolveId` 与 `enforce: 'pre'` 宽容正则 `patchCode` 应用移动端补丁。舞台独立字号、字重、配色、字幕内容/布局和静态模式保存在 WebView 本地存储，未覆盖时沿用原生播放器偏好；数据桥保留翻译/音译正文供面板独立启用，渲染时再按有效偏好筛选。`stageAssets.ts` / `StageFonts.tsx` 负责群唱表情/头像、莫奈肖像/背景、凝彩画布图片和上传字体的恢复及 Blob URL / FontFace 释放，二进制数据由 `db.ts` 存入专用 IndexedDB。`FoliaWebView` 的 WebChromeClient 委托 `FoliaPlayer` 打开系统文档选择器，`FoliaChosenFiles.kt` 使用 ACTION_OPEN_DOCUMENT 并解析 data/ClipData，保留多选，兼容旧 WebView 对 Android Photo Picker URI 的读取限制；选择界面暂停 Activity 时保留发起请求的 WebView 至结果回传，帧/FFT 任务仍暂停。面板横竖屏以 stageViewport 的实际 CSS 宽高判断，避免部分 WebView 的 aspect-ratio 媒体查询与竖屏尺寸不一致；旧 WebView 不支持 color-mix 时设置令牌及滑条轨道使用深色回退。`StillStage.tsx` 保留上游静止舞台的三行阅读布局并复用共享字幕，字幕行数、音译、底板和不透明度与其他舞台一致。背景静态偏好同时下发 staticMode 与 paused；雾笺选择共用背景时宿主挂载背景层。

房间头部 `RoomHeader` 是叠在播放器背景上的半透明叠层，按钮触控热区为 48dp，复合标题点击打开成员页（保留锁与延迟信息）；宽度小于 400dp 时推荐点歌入口收进「更多」菜单，宽屏保留独立按钮。「更多」为锚定在按钮上的弹出菜单（推荐点歌（窄屏）、房间与同步、分享、复制链接、音乐平台账号、下载当前歌曲、离开房间）。歌手主页与发现页由 `CatalogCoordinator` 加载，服务端目前仅网易云支持；歌手入口来自播放器歌名下方的歌手名、歌曲操作菜单和发现页热门歌手，专辑请求使用 `type=album`。

`RoomScreen.kt` 负责房间整体布局和面板切换。房间一级菜单采样覆盖头部的独立背景层，不录制舞台及其控件。「更多 → 分享」是唯一的 `GlassSecondaryPopup` 入口：以父菜单行定位，仅当子菜单存在时录制主菜单，退场结束释放；返回先关闭子菜单，再关闭主菜单，随后才可最小化播放器。非玻璃路径直接显示分享卡片与复制房间链接。

`MainActivity.kt` 在 Compose 根节点读取持久化的主题模式、MIUIX 纯黑背景和显示偏好，并通过 `MusicTogetherTheme` 提供 MIUIX 色彩上下文。主题支持跟随系统、浅色与深色；Android 12 及以上可选系统动态色，默认关闭。纯黑背景是 MIUIX 深色模式的独立偏好。应用不再依赖 Material 3 库，MIUIX 与同版本 `miuix-glass` 共同构成唯一 Compose 组件与玻璃效果体系；`ui/designsystem/` 将 `GlassTopAppBar`、Glass 分段标签、搜索与锚点菜单、Glass 对话框/底部面板以及玻璃输入框收敛为公共组件，并保留关闭模糊和 Android 12 及以下的 MIUIX 不透明回退。`AppScaffold` 与房间播放器根节点提供全页 BoxScope，`AppAnchorMenu` 统一锚点和动作；仅在有效页面 backdrop 下使用 `GlassTransformPopup` / `GlassPopupItem`，否则回退到 MIUIX `DropdownMenu`（`WindowListPopup`），回退行使用 `BasicComponent` 并保留危险色、禁用和进度槽。一级菜单不用 `GlassIconDropdownMenu` 是因为它不支持危险色和进度插槽，`GlassSecondaryPopup` 仅用于二级子菜单。歌单、房间、歌曲等页面只声明菜单项和业务动作，不各自实现锚点定位或弹窗动画。公共组件 `AppListItem`、`AppSectionHeader`、`AppChip`、`AppButton`、`AppTextAction`、`AppTextField`、`AppDialog` 位于该目录：`AppListItem` 基于 `BasicComponent` 的 `startAction` / `endActions` 插槽与自带 `onClick`（不叠加外层 `clickable`，静态行传空 `onClick`），`AppSectionHeader` 基于 `SmallTitle` 并为右侧操作保留 48dp 热区，`AppChip` 为 48dp 并带 `selected` 语义；`LocalInGlassSurface` 为真时 `AppButton` / `AppTextAction` 使用 `GlassDialogButton`，普通页面保持 MIUIX `TextButton` / `Button`，列表行与页面卡片保持 MIUIX 默认实色/透明底而不逐行模糊。业务页面不直接管理主题与玻璃 backdrop；新增界面优先组合这些公共入口。设置中的「页面玻璃」为独立持久化偏好，默认开启且受「界面模糊」和 Android 13+ RuntimeShader 能力约束。

「我的」页把账号与安全、音乐平台账号、服务器连接、房间与同步（仅房间内）、外观与主题、歌词与播放器、通用、应用更新和服务器管理（仅管理员）放在同一列表中，设置各页都是根回退栈中的整页，进入后自然覆盖底部导航。播放同步相关开关只保留在「房间与同步」页，不再在设置中重复。底栏可在标准底栏、iOS 风格液态悬浮胶囊与 MIUIX 官方 `GlassNavigationBar` 之间切换；后两者沿用迷你播放器附件、收起交互和底部安全区，Glass 底栏不再启动液态底栏的双重高光/折射管线。`BottomDock` 统一拥有系统导航栏 Insets、导航胶囊、迷你播放器附件和页面底部占位，禁止页面使用固定偏移分别定位这些元素。iOS 悬浮导航基于 MIUIX `v0.9.4` 官方示例的 Apache-2.0 实现，已适配 `0.9.5-rc06` 的 `miuix-material` 双峰 `EdgeStroke`、浮点降采样及单次背景录制：外层为 64 dp 胶囊，并保留阻尼拖动、橡皮筋位移、双 Backdrop、折射、色散、设备倾斜高光、RTL 与无障碍语义。`MusicTogetherTheme` 在卡片色与页面底色几乎相同时（MIUIX 暗色非纯黑）把 `surfaceContainer` / `surfaceContainerHigh` 提亮一档，分组卡片因此保有可见边界；直接铺在页面上的控件使用 `appRaisedSurfaceColor()`。迷你播放器副标题显示当前歌词行（无歌词时为歌手），播放键外圈为播放进度环。二级页面的预测性返回由 miuix-nav 的 `NavDisplay` 提供；播放器的“返回即最小化”通过 `PredictiveBackHandler` 驱动 `PlayerMinimizeTransitionHost` 的 `SeekableTransitionState`（`LocalPlayerMinimizeGesture`），手势中途预览最小化过渡，取消时回弹。歌曲列表统一为无分割线的行样式，队列页行基于 `BasicComponent`，以圆角浅色底加主色标题标记当前播放，点行或尾部「更多」打开操作菜单（无控制权限时显示投票播放/投票移除），有控制权限时长按左侧 48dp 拖拽手柄（`GripVertical`）排序（`sh.calvin.reorderable` 的 `longPressDraggableHandle` 只挂在手柄上，松手后以 `queue:reorder` 提交完整顺序），清空队列走确认弹窗。成员行与公开房间行同样使用 `BasicComponent`（成员管理按钮置于 `bottomAction` 避免嵌套开关与行点击串触），创建/加入表单的服务器选择用 `RadioButtonPreference`（消除行与单选框双重点击）。歌曲列表在房间内点行始终是点歌（重复时由 ViewModel 提示），房间外点行打开菜单。所有二级页面都开启左缘滑动返回。成员页为分组卡片；MIUIX 没有对应令牌的状态色集中在 `AppSemanticColors`（随明暗主题变化），平台角标保留品牌色。悬浮底栏存在迷你播放器时，静止状态下播放器独占一行、完整导航胶囊在其下方；页面内容向下滚动超过 24dp 后导航收成左侧一个显示当前页图标的圆钮，播放器落到同一行并占满剩余宽度，向上滚动、切换页面或点圆钮即恢复（`MainTabsScreen` 以嵌套滚动监听实际消费的位移，底部占位高度始终按展开状态计算）。迷你播放器、收起后的圆钮与液态导航胶囊默认共用 `designsystem/liquid/LiquidGlassSurface.kt` 的 `liquidGlassSurface`（按钮 44dp）；仅 `BottomBarStyle.Glass` 时 `MinimizedPlayerBar` 外壳改用官方 `Modifier.glassPanel`（采样活动页共享 `blurBackdrop`，保留进度环且不叠加旧液态效果，无 backdrop 时实色回退）并将播放与队列按钮热区提到 48dp；MIUIX Glass 底栏使用官方表面与 `GlassFloatingActionButton`，标签页正文只录制一次背景并把该录制发布给 Dock 采样，底栏、顶栏与弹层作为同级采样对象，不再在标签页外层重复录制。`GlassCard` 不自行采样，只用于玻璃弹窗/面板等玻璃表面内部，普通页面分组仍使用 MIUIX `Card`。（与导航胶囊相同的 vibrancy、模糊、折射和高光配方；模糊关闭时退化为实色加描边），迷你播放器按压时以弹簧驱动玻璃轻微外扩。没有迷你播放器时导航胶囊占完整 Dock 宽度。主页内容延伸至悬浮 Dock 后方并用滚动内容 Padding 保证末项可达，禁止用不透明底部占位制造黑色条带。实时光学效果不可用或用户关闭玻璃效果时，仍使用官方实色 iOS 胶囊路径，不切换到 Material 组件，也不自行发明另一套降级外观。

主标签页使用 `AppTabPage`、二级页使用 `AppPage`，两者都以 MIUIX `Scaffold` 与大标题 `TopAppBar` 消费状态栏和横向安全区，并通过 `nestedScroll` 让大标题随列表滚动收起；启用页面玻璃时由 `GlassTopAppBar` 承载顶栏与搜索/标签 header。支持连续透底的页面让正文从顶栏后方滚过；全屏队列和聊天传入实际 `LazyListState`，用真实滚动位置驱动顶栏按钮状态，并由 Scaffold 实测顶栏高度约束列表视口，避免跳转后标题压住行。经典舞台、房间菜单和迷你播放器共用队列弹层：竖屏及窄窗使用 MIUIX 底部面板，宽横屏使用右侧面板。`RoomPanelOverlay` 显式选择 MIUIX 深浅色 `GlassDefaults.style`，复用底部面板玻璃材质和描边，以主题表面色降低封面透色强度。经典房间的队列、聊天、搜索、推荐以及超宽屏房间内打开的其他二级页（成员、房间与同步、热歌榜、下载、平台账号、歌手、歌单等）统一复用 `GlassSideDrawerOverlay`（`RoomPanelOverlay`）玻璃浮窗：保持底层舞台全幅完整与清晰暗化焦点层级，`AppPage` / `AppListPage` 在 `LocalInGlassPanel` 下透明透底并切换紧凑 `RoomPanelHeader`（支持二级栈返回 `<` 与关闭 `×`），同时下发透明 body backdrop 与 `AppAnchorMenuHost`，使浮窗与底栏内的菜单、卡片、标签页、输入框和按钮分别自动使用 `GlassTransformPopup`、`GlassCard`、`GlassSegmentedTabRow`/`GlassScrollableTabRow`、`GlassIconButton`、`GlassTextField` 与 `GlassDialogButton`；非玻璃回退路径的 `DropdownMenu` 使用紧凑 `Column + verticalScroll` 避免 `ListPopupColumn` 上下大留白。大厅（`MainTabsScreen`）在超宽屏下继续保留内联左右双区。两者复用 `QueuePane`，从顶部开始，按需「定位当前播放」，不随换歌抢滚动位置；聊天仍滚至末条。正文采样层与顶栏、底栏和根 popup host 同级，`LocalPageBackdrop`、`LocalHeaderBackdrop` 只在页面玻璃开启时限定页面内部采样边界，`LocalDockGlassEnabled`、`LocalDockBackdropPublisher` 让激活标签页的正文录制供底栏采样，避免组件采到自身；`GlassCard` 不自行采样，只用于玻璃表面容器内的分组内容，不用于歌曲或歌词长列表逐行模糊。`AppPage` 额外消费导航栏与输入法的底部 Insets，列表只消费 Scaffold 返回的内容 Padding；页面 Scaffold、顶栏、系统栏衔接区和底部 Dock 后方必须读取同一个解析后页面背景，纯黑开关关闭时不得由 `surface` 默认值重新引入局部纯黑。自定义卡片内容必须保留不受圆角裁剪的内边距，不得用页面级圆角裁剪正文。经典舞台使用 AMLL 风格的 `MobilePlayerControls` 和 `StageButton`，不使用 MIUIX 播放工具栏；Folia 继续使用已有共享控件。歌词校准 `LyricOffsetPanel` 使用原有 8dp 圆角半透明深色面板，保留基础调节滑杆，不套 Glass 工具栏。MIUIX 弹出偏好依赖 Activity 提供的 Navigation Event 环境，Compose、Activity、Lifecycle、Navigation Event 与 MIUIX 必须作为同一兼容矩阵升级，禁止单独提升其中一个库。弹窗只用于确认、命名和短表单（如删除歌单、新建歌单、房间密码），B 站分集与添加到歌单等长选择使用 `AppModalBottomSheet`（玻璃底部面板或窗口回退），前台错误与通知通过根 `Scaffold` 的 MIUIX `SnackbarHost` 显示，表单与列表均使用整页。窗口级弹层内的下拉选择必须使用 `WindowDropdownPreference`，不得使用依赖主窗口 `MiuixPopupHost` 的 `OverlayDropdownPreference`。仪器测试应覆盖 MIUIX Overlay/Window 下拉弹窗的实际展开路径。

经典舞台通过 `classicStage` 启用独立的按压反馈与热区布局，不给播放区加 MIUIX 工具栏；Folia 沿用原分支。间奏三点读取同一歌词时间轴，减少动效时静止，末句结束后按歌词时间边界选择收束弹簧，不改变播放器结束事件。音乐操作使用按需打包的 Material Symbols Rounded 矢量（许可见 `app/src/main/assets/licenses/material-symbols.txt`），通用操作继续使用 Lucide。

`ui/designsystem/` 提供 `AppSwipeActionRow`（COUI 风格左滑操作行，已用于队列与账户歌单）、`AppModalBottomSheet`（包装 `WindowBottomSheet`）；搜索页支持本地持久化 `searchHistory` 词条与清空（`AppPreferences`），搜索结果、队列、账户歌单与设置页接入 MIUIX 官方 `verticalScrollBar`（`miuix-glass-android:0.9.5-rc07` 不含 `GlassSwitch`/`GlassSlider`，继续使用官方 `SwitchPreference`/`SliderPreference`）。

`RoomQueuePane` 以拖动开始时的队列做预览快照，提交前由 ViewModel 复核房间、权限和原队列；重复 ID 禁止拖拽及上移/下移。排序发送的是 `trackIds`，客户端校验不能代替服务端并发控制。`QueuePlaybackIndicator` 只为可见的当前曲目，在页面处于 RESUMED、本机正在播放且允许动效时借用 `AudioSpectrum`；无信号时静态显示，不申请录音权限。聊天草稿按服务器、房间和用户隔离，发送未入本地发送队列时保留。

`RoomEntry` 记录建房/入房的目标和本地尝试编号，`RoomSettingsSync` 按字段保存期望值，收到匹配的权威值才核销。`ROOM_ERROR` 不含请求编号，不能当作任意操作的精确回执。平台状态、扫码与按平台加载歌单的等待任务在重置连接时取消，平台歌单分页使用原始返回条数推进 offset，展示和点歌独立去重。同步间隔只在拖动结束后提交。缓存清理在 IO 线程统计失败项；应用更新采用独立临时文件，校验完成后再原子替换目标，取消时中断网络读取并清理临时文件。

| 文件 | 内容 |
| --- | --- |
| `RoomHeader.kt` | 房间标题、连接状态和「更多」弹出菜单 |
| `player/folia/` | 沉浸模式、20 种 Folia 舞台选择、受来源约束的 WebView 数据桥、全屏窗口生命周期、歌词载荷转换与舞台配置/文件选择入口 |
| `player/ClassicStage.kt` | 竖屏单封面节点舞台与横屏 AMLL 风格舞台 |
| `player/PlayerStageParts.kt` | 换歌文字过渡、音质徽标、喜欢按钮与控制栏频谱 |
| `player/CoverVideo.kt` | 动态视频封面：静音循环的独立 ExoPlayer，仅竖屏沉浸封面使用，数据来自 `/api/music/dynamic-cover` |
| `player/StageIcons.kt` | 舞台用的 Lucide 实心图标（播放、暂停、切歌、喜欢）；全应用图标统一使用 `icons-lucide`，不再依赖 Material 图标 |

睡眠定时和均衡器只作用于本机：睡眠定时到期后由 `NativePlayer` 的本机保持（local hold）拦截播放，房间时间线不受影响，用户点播放键后解除并由漂移校正追回进度；均衡器是 `PlaybackService` 给两个播放器的音频会话各挂一个的系统 `Equalizer`，开关和预设经 `PlaybackCommandBridge` 下发。

媒体缓存、预加载与响度平衡全部在本机完成、不依赖服务端。`player/PlaybackCache.kt` 是播放、预加载和分析共用的一份 Media3 `SimpleCache`（`cacheDir/track-cache`，最近最少使用淘汰，上限在首次打开时读取）：播放器通过 `CacheDataSource` 边播边存，`MediaItem` 的自定义缓存键来自 `MediaCache.kt` 的 `trackCacheKey`（来源、曲目标识、时长、房间音质，不含会过期的播放地址），所以重播和预加载都能命中，响度分析只补下载播放尚未取到的片段，一首歌只下载一次。`MediaCacheCoordinator` 在当前曲目播放 8 秒后预取队列里的下一首（随机和单曲循环不预取，计费网络不下载），并用 `LoudnessMeter`（K 加权、400 ms 窗口、绝对与相对门限，与网页端一致）测量整曲响度；`LoudnessBalance` 移植网页端的增益与缓入规则，增益经 `PlaybackCommandBridge.setReplayGain` 交给播放器音频链首的 `GainAudioProcessor`，既能衰减也能在峰值余量内提升。

自动混音的执行端是 `NativePlayer` 加 `PlaybackDecks`：服务端在上一首结束前就把房间推进到下一首，并在 `PLAYER_PLAY` 里带 `automix`（重叠时长、交接位置、频段与变速参数）。`PlaybackDecks` 持有两个配置相同的 ExoPlayer，各用自己的音频会话（带音效的会话上，系统不允许另一路输出再建音轨，共用会话会导致 AudioTrack 初始化失败；系统偶尔分配失败会给出 `-1`，`repairAudioSessions()` 在加载前、交接时和 AudioTrack 初始化报错后重新申请并重试），同一时刻只有一个持有媒体会话和音频焦点。收到过渡时不重启出歌：媒体会话经 `MediaSession.setPlayer` 交给空闲的那个播放器，出歌留在原播放器上原样继续，因此交接没有接缝；入歌按服务端时间点起播后，`AutomixCurves`（移植网页端的等功率曲线与三频段曲线）按进度驱动两侧音量，`ToneAudioProcessor`（低搁架 250 Hz、中频钟形 1 kHz、高搁架 4 kHz）执行低频换手、出歌高频收束和入歌音色倾斜。每个播放器的 `DeckState` 让响度增益和频谱分析只跟随持有会话的一侧。出歌变速只在房间内只有本设备时执行，与网页端一致。过渡期间暂停漂移校正，被打断或失败时由超时兜底恢复。回声抛送和分轨暂未执行，`player:automix_plan` 未消费。

曲目画像在本机测量后经 `player:track_profile` 上报，服务端据此规划过渡点；没有画像时服务端使用默认重叠。房间开启自动混音且过渡模式为 `automix` 时，在线用户中 id 最小的设备负责分析（与网页端选主规则一致，`MusicTogetherViewModel.automixAnalysisRoom`），顺序是当前曲目、再是预加载完成的下一首。`MediaCacheCoordinator` 从共享缓存读取整曲，`PcmDecoder` 一次解码同时喂给响度测量（`LoudnessSink`）和画像（`ProfileSink`）：后者经 `MidSideResampler`（加窗 sinc 多相滤波）降到 22.05 kHz 的中、侧声道，逐样本送入 `TrackProfileBuilder`，整曲不驻留内存。`TrackProfileBuilder` 与 `SignalAnalysis` 移植网页端 `analyseTrack` 的无模型路径（`gridless`）：首尾静音与电平、响度、三频段音色、自相关速度与拍相位、低频与和声投票的小节线、Krumhansl 调性、Foote 新颖度段落边界、中置人声起点，画像版本号与网页端相同。结果按缓存键存入 `cacheDir/track-profile`，同一首歌换房间时直接复用；试听片段（不足声明时长一半）不产出画像。神经网络拍点（beat_this）与分轨（htdemucs）在网页端依赖 WebGPU 自研推理，本端未实现。
| `player/MeshBackdrop.kt` | Android 13 及以上的 AMLL `MeshGradientRenderer` 移植：封面（有动态封面时改取视频的一帧，与上游把视频交给渲染器取色一致）缩成 32px 色场贴到双三次 Hermite 网格上，用带纹理坐标的顶点绘制交给 AGSL 片元着色器（旋转、低频收缩、暗角、抖动），换歌时新网格淡入；低版本回退 `PlayerBackdrop.kt` 的模糊封面 |
| `player/MeshGradient.kt` | AMLL 控制点预设、随机控制点生成与 Hermite 曲面网格计算（纯函数） |
| `HotSongsPane.kt` | 房间热歌榜 |
| `RoomMembersPane.kt` | 房间成员列表 |
| `RoomQueuePane.kt` | 播放队列、固定操作栏和队列控制 |
| `DiscoverTab.kt` | 发现标签页与全屏搜索页 |
| `TrackItem.kt` | 统一歌曲行、歌曲操作菜单和添加到账户歌单弹窗 |
| `BilibiliMatchDialogs.kt` | B 站合集/分 P 选择和元数据匹配 |
| `RecommendationsPane.kt` | 已登录音乐平台的原生推荐内容和快捷点歌 |
| `MusicDownloadPane.kt` | 当前歌曲的可用下载音质与 Android 系统保存流程 |
| `RoomChatPane.kt` | 房间聊天 |
| `RoomSettingsPane.kt` | 房间与同步页：房间信息、分享、同步、音质、可见性、权限和漫游 |
| `AccountSettingsPane.kt` | 身份账号和服务器管理 |
| `PlatformPane.kt` | 平台页面入口与账号列表 |
| `PlatformLoginPane.kt` | 平台登录和二维码流程 |
| `PlatformPlaylistPane.kt` | 平台歌单与专辑详情 |
| `LibraryTab.kt` / `UserPlaylistScreen.kt` | 媒体库标签页与账户歌单详情 |
| `TogetherTab.kt` / `RoomForms.kt` | 一起听标签页与创建/加入房间表单 |
| `MeTab.kt` / `SettingsPages.kt` | 我的标签页与外观、歌词、通用设置页 |
| `AppUpdatePane.kt` | 更新检查、下载和安装 |
| `ui/player/` | 横竖屏播放器、播放控制和歌词 |

## 4. 网络与服务端协议

客户端通过 HTTP API 获取音乐、账号和管理数据，通过 `/ws` WebSocket 处理房间实时事件。

### 服务端地址

`ServerAddress.kt` 统一处理用户输入的 HTTP 或 HTTPS 地址，并派生以下端点：

- HTTP API：在基础路径后添加 `/api/*`
- WebSocket：在基础路径后添加 `/ws`
- 反向代理：保留地址中已有的基础路径

`ServerCatalog.kt` 保存多个服务端地址。大厅为每个服务端建立 discovery socket，并将房间列表合并到统一界面。

主服务端连接失败后最多自动重试 5 次，间隔依次为 2、4、8、15 和 30 秒。用户主动连接、切换服务端或连接成功时重置计数；达到阈值后停止后台重试，由用户在连接设置中手动发起新连接。

`/api/music/search` 的普通音源关键词最多为 100 个字符。B 站搜索兼容关键词、BV 号、可信 B 站视频链接和 `b23.tv` 分享链接，输入最多为 2000 个字符；短链解析与目标域名校验由服务端完成。点歌前客户端会通过 `/api/music/bilibili-collection` 读取合集或分 P，并将选中分 P 的 `cid` 保留在 `urlId`，使服务端解析并播放对应音频。B 站歌词和封面可从网易云、QQ、酷狗和酷狗概念版匹配；旧服务端缺少合集接口时按单视频流程回退。

房间状态包含临时管理员标识以及“删除单曲”“清空歌单”两个独立权限。Android 仅向房主或服务器管理员展示开关；临时管理员根据服务端下发的对应权限执行队列操作，旧服务端缺少字段时默认关闭。房主或服务器管理员还可从成员列表通过 `room:set_role` 将其他普通成员切换为管理员或成员；客户端不向本人、房主和服务器管理员展示该操作，并通过 `room:role_changed` 或后续完整房间状态更新角色。房间设置还兼容可选的 `roamingEnabled`、`roamingSource` 和 `roamingMode`：队列无后续点歌时可使用房主自己的网易云、QQ 音乐、酷狗或酷狗概念版账号继续推荐，网易云支持默认、熟悉、探索、运动、专注、深夜和 AI DJ 模式，其他平台固定使用默认模式；旧服务端缺少字段时默认关闭漫游。

房间用户和离线成员可携带可选的 `client` 信息，包括粗粒度客户端类型与不含版本号的可读标签；同一账号的多个活动连接还可通过 `clients` 列表聚合，相同标签带有可选连接数量。成员列表对在线成员显示当前设备或浏览器列表，对离线成员显示上次使用的客户端列表；旧服务端未下发该字段、字段不完整或出现未知客户端类型时安全回退，不影响成员和权限状态解析。Android 的 OkHttp 握手由服务端识别为 Android 客户端，不上传或展示原始 User-Agent。

成员页合并 `users` 中的在线访客与 `members` 持久名册，访客离线后不留存。服务端下发 `bannedMembers` 后，房主和服务器管理员可确认移出、封禁或解封操作；本人、房主和服务器管理员不可被移出。封禁列表只在同房间且仍具备管理权限时保留，普通成员不显示管理入口。收到 `KICKED_FROM_ROOM` 时立即清理本机房间会话、停止音频并清除对应重进票据；`BANNED_FROM_ROOM` 清除被拒绝房间的票据，保留其他房间及平台 Cookie。

房间分享链接使用当前房间所属服务端的 HTTPS 入口：`https://当前服务端/join?ROMMid=<房间号>`，不会强制跳转官方域名。Android 收到该链接后复用 `RoomJoinTargetParser` 和跨服务器加入流程；网页服务端的 `/join` 页面再调用 `musictogether://join` Scheme 唤起应用。旧版生成的 `musictogether://join`、`intent://` 以及带 `room`/`server` 参数的链接继续兼容。分享卡片二维码和系统分享文本均携带当前服务端链接；未安装应用时可回退到当前服务端的网页版房间。分享卡片背景可使用默认渐变、当前歌曲封面、复制到应用私有目录的本地图片或网络图片 URL，并可调整模糊、暗化以及封面、二维码和链接的显示；网络或本地背景不可用时继续生成渐变卡片。只有配置 Android App Links 时才需要对应服务端部署匹配签名的 `/.well-known/assetlinks.json`。

`/api/music/recommendations` 按当前身份和房间返回已登录平台的原生推荐内容。请求携带 `roomId`、1 至 50 的 `limit`，并可使用 `radarPage` 与 `playlistOffset` 继续读取 QQ 雷达歌曲和推荐歌单；响应按平台提供 `tracks`、`playlists` 与独立的 `pagination` 游标。Android 按歌曲身份和 `source:id` 合并、去重分页结果；新增字段缺失时分别回退为空列表和无后续页。`unavailableReason` 区分空推荐与上游暂时不可用，旧服务端缺少接口时显示可重试错误，不影响搜索和点歌流程。

搜索页的“全部音源”调用 `/api/music/search-all`，携带当前房间和最多 100 字符的关键词。结果沿用服务端 `groups` / `candidates` 的版本分组，用户选择平台后复用现有点歌与去重流程；`failedSources` 单独提示部分平台不可用。统一搜索每个平台取前 10 条且不使用分页，B 站继续走单源视频流程；旧服返回 404/405 时提示切回单源搜索。切换查询、房间或服务器会取消请求并拒绝旧结果。

歌单详情继续按 100 首分页浏览。点击“添加全部”时，Android 从当前歌单第一页开始读取全部分页，按稳定歌曲身份去重，排除房间队列和本地待确认项，最多填充至 1000 首容量，并按每批 200 首发送 `queue:add_batch`。切换歌单或离开房间会取消未完成的全量读取。

`/api/music/download-options` 仅为当前房间正在播放的曲目返回可下载音质、实际码率、格式和可选文件大小；`/api/music/download` 按所选音质流式返回附件。Android 复用按服务器隔离的 OkHttp Cookie，默认保存到 `/storage/emulated/0/Download/music-together`，并允许在下载页修改为公共 `Download` 下的其他子目录。Android 10 及以上通过 MediaStore 写入，Android 8/9 首次下载时请求旧版外部存储权限；保存成功后将 MediaStore URI 和曲目元数据登记到本地音乐索引，应用启动时会迁移该应用此前保存但尚未索引的文件。文件名会清理非法字符并自动避让重名。下载通知显示字节或百分比进度及当前下载速度，完成后显示整段下载的平均速度；失败和取消也会更新通知，取消、切歌或离房会终止请求并清理未完成文件。旧服务端缺少接口时显示“不支持”，其他失败保留重试入口。

### WebSocket 协议

`MusicTogetherSocket.kt` 使用 OkHttp 原生 WebSocket。消息采用统一信封：

```json
{
  "event": "room:state",
  "data": {}
}
```

`Events.kt` 保存 Android 端事件名，`Json.kt` 将服务端 JSON 转换为 Kotlin 模型。`MusicTogetherViewModel.handleEvent()` 根据事件更新状态或调用播放器。

事件分为以下类别：

- 服务器级音频代理策略
- 房间生命周期与房间列表
- 播放控制与同步
- 队列更新
- 聊天
- 角色与投票
- 网络时间协议 (NTP) 校时
- 平台认证与歌单

### 身份与 Cookie

`PersistentCookieJar.kt` 按 `scheme://host:port` 保存网络 Cookie，避免多个服务端之间共享身份。

应用还会保存平台登录 Cookie，并在加入房间后恢复平台认证。平台账号跟随用户在该服务器上的身份：房间外连接服务器后即可通过 `auth:get_status` 读取账号状态、扫码或 Cookie 登录、退出、切换共享与打卡偏好并浏览平台歌单；房间外请求 3 秒内没有收到 `auth:my_status` 时视为旧服务端（`PlatformHubState.roomRequired`），界面回退为“加入房间后管理”。平台 Cookie 的生命周期与用户主动登录、退出操作保持一致；自动恢复失败默认保留凭据，只有 QQ 明确返回 `reauth_required` 时才删除当前服务器下对应 Cookie 并提示重新扫码，`expired` 和 `error` 仍留待下次进入房间重试。

`PlatformPreferenceCoordinator` 处理账号共享与网易云听歌打卡开关，按服务器、房间和身份隔离待确认操作。`auth:sharing_result` / `auth:reporting_result` 成功后才更新对应设置，8 秒无响应恢复可操作状态；退出平台或离开房间取消请求。共享开关不清除平台 Cookie，打卡默认关闭且只提供网易云入口；旧服务端没有 `shareWithRoom` / `reportListening` 字段时显示不支持，不发送设置请求。

## 5. 播放同步

播放模块将 Android 媒体能力与房间同步逻辑分开。

### 播放组件

播放模块由以下组件组成：

| 文件 | 职责 |
| --- | --- |
| `PlaybackService.kt` | 持有 ExoPlayer 和 MediaSession |
| `NativePlayer.kt` | 连接 MediaSession、执行计划动作、发布播放器状态 |
| `ClockSync.kt` | 估算服务端时间和网络往返延迟 |
| `PlaybackDriftController.kt` | 选择变速修正或硬 Seek |
| `PlaybackRequestHeaders.kt` | 按播放域名添加必要请求头 |
| `PlaybackCommandBridge.kt` | 将系统媒体按钮转回房间操作 |
| `PlaybackRecoveryCoordinator.kt` | 按服务器、房间与曲目隔离的有限恢复流程和可取消超时 |
| `LocalPlaybackGate.kt` | 本机中断原因、恢复轮次和房间进度换算 |

B站音频始终通过服务器代理播放，播放所需 Cookie 只保留在服务端。服务器管理员通过受保护的 HTTP API 控制酷狗是否强制代理，策略通过 `server:audio_proxy_policy` 实时下发，默认行为为强制代理。

关闭酷狗强制代理后，Android 对酷狗明文资源优先使用服务端解析出的 CDN 地址，并保留服务器代理地址作为一次性回退。直连加载失败时 `NativePlayer` 保持当前进度切换到代理；重新开启强制代理时，正在直连的酷狗曲目也会切回代理。该策略同时覆盖标准版和概念版；服务端通过可选的 `Track.requiresServerProxy` 标记需要 QMC2 解密的资源，Android 对这些资源直接使用服务器代理。其他来源继续使用服务端下发的直连地址。

### 同步流程

客户端先校准服务端时间，再执行和修正播放进度：

1. 客户端通过 NTP ping/pong 采集服务端时间偏移和往返延迟
2. 服务端在播放状态中附带 `serverTimestamp`
3. 离散操作可以附带 `serverTimeToExecute`
4. `NativePlayer` 在目标服务端时间执行播放、暂停或 Seek
5. 周期同步比较本地进度与服务端期望进度
6. 开启自动变速时，小漂移通过保持音高的限幅变速修正
7. 持续的大漂移可以独立启用淡出、Seek 和淡入修正

可选的 `PlayState.revision` 用于丢弃过期播放、暂停、恢复和 Seek 动作；旧服未提供版本号时继续接受。同步响应若带 `trackId`，只应用到房间和本机正在持有的同一曲目，并拒绝早于最新播放动作的快照。媒体仍在缓冲时到达的暂停/Seek 会更新待加载意图，避免解码完成后执行旧的自动播放。

自动变速和大偏差硬 Seek 默认关闭并分别持久化；升级到该设置架构时会执行一次迁移，之后保留用户选择。

MediaSession 的外部播放、暂停、上一首、下一首和 Seek 通过 `PlaybackCommandBridge` 返回 ViewModel，根据房间权限直接控制或发起已有投票；内部 MediaController 执行服务端动作时直接操作本机。播放和暂停保留系统请求的明确意图，避免缓冲时按本机状态反向切换房间。Seek 携带当前曲目 `trackId`；进度条切歌时取消旧手势，客户端和服务端共同拒绝过期目标。

### 本机中断与恢复

断开耳机、失去音频焦点和睡眠定时只暂停本机，并取消混音尾轨与漂移修正，不发送房间暂停、换源或切歌事件。中断状态跨房间切歌保留，房间恢复播放也不会自动解除。界面提示中断原因，播放按钮用于恢复本机；本地文件直接恢复，在线曲目通过只读 `player:sync_request` 获取新的房间时间线，按实际就绪时刻换算进度，先 Seek 再按房间意图播放。该恢复独立于自动变速和大偏差硬 Seek 开关，不通过加速追赶。取消、超时或旧恢复轮次的响应不能解除本机暂停；恢复期间发生房间暂停或 Seek 时，以最新动作更新待执行意图。

### 播放故障恢复

网络音频在原有直连转代理回退后仍失败时，`NativePlayer` 将网络或解码错误交给 `PlaybackRecoveryCoordinator`。自动恢复仅调用 `GET /api/music/url` 解析本机地址并重新加载，不修改房间曲目、音质或时间线。每个曲目身份最多尝试两次；解码/格式错误直接降至 128，首次重新加载仍失败时第二次降档。每次解析最多 8 秒，加载最多 15 秒；超时或解析失败结束本机恢复，保留手动入口。请求携带可选 `forceRefresh=true` 绕过服务端地址缓存，旧服忽略此字段时仍可解析，但不保证返回新地址。本机重载使用独立缓存键，避免反复读取同一份故障缓存。

`player:stream_refreshed` 是房间广播，Android 只更新曲目元数据，不打断正常播放。只有用户主动选择换源时才发送 `player:request_source_fallback`，并继续校验房间控制权限。`player:source_switched` 保持队列 ID，以新音源和服务端进度重建音频并重载歌词；换源后的失败不重启无限循环。切歌、暂停、本机中断、离房、断线、切换服务器和释放会取消待解析任务及恢复超时；过期服务器、房间或音源的结果不能重载当前曲目。自然播完和手动下一首携带 `trackId`，避免过期请求跳过新曲。

`player:playback_failure` 按失败原因展示 MIUIX 弹窗，支持重试、降音质、换源和下一首/投票；服务端停止的曲目由有权限用户通过 `player:retry_track` 重试。普通成员仅能刷新本机地址或发起已有切歌投票，服务端 `nextAction` 决定自动跳过。网络恢复不作用于离线文件。待同步能力与验证进度见 [main 同步清单](ANDROID_MAIN_SYNC.md)。

## 6. 歌词系统

歌词模块负责来源解析、时间整形、播放时间轴和 Compose 绘制。

### 歌词数据流

歌词数据从接口响应流向解析器、时间轴和 Compose 组件：

```text
MusicTogetherApi
  -> LyricsParser
    -> LyricsState
      -> AmllLyricsEngine
        -> AmllPlaybackTimeline
          -> AmllLyrics / AmllKaraokeText
```

### 解析层

`LyricsParser.kt` 支持：

- TTML 逐词歌词
- 服务端逐词 JSON
- 网易云 YRC
- QQ 音乐 `wordLyric` / QRC（绝对毫秒逐字时间），以及 `wordFormat` 指定的 YRC/TTML
- LRC 行级歌词
- 翻译和音译合并
- Ruby、背景人声和对唱标记

### AMLL 数据层

AMLL 纯算法按职责分布：

- `AmllLyricsEngine.kt` 清理和校正歌词时间，并组合主歌词与背景人声
- `AmllInterludeEngine.kt` 识别间奏和计算行切换弹簧参数
- `AmllWordLayout.kt` 按字素和词块组织歌词并计算平衡换行
- `AmllLyricEffects.kt` 计算遮罩、强调曲线和逐词进度
- `AmllLyricsModels.kt` 保存以上算法共享的不可变数据结构

`AmllPlaybackTimeline.kt` 使用共享单调时钟推进热行、缓冲行和间奏。Seek 会更新代际并重新校准焦点。普通 LRC 保留原始行时间戳作为高亮边界，在正常播放且行间距允许时将滚动焦点提前 300ms 预定位；暂停、Seek 和快速连续行严格按原时间逐行对齐。逐字歌词继续使用 AMLL 的提前时间优化。

### Compose 绘制层

`AmllLyrics.kt` 负责歌词视口组合，列表模型与锚点计算位于 `AmllLyricsLayout.kt`，手动浏览选择推导位于 `AmllLyricsBrowse.kt`，行级跟随参数位于 `AmllLineMotion.kt`，逐行错峰位移位于 `AmllLineCascade.kt`；行绘制、时间预览和间奏分别位于 `AmllLyricLine.kt`、`AmllLyricPreview.kt` 和 `AmllInterlude.kt`。歌词页首次组合时直接从当前焦点行开始列表测量，再做一次无动画锚点校正，避免从第一行组合后又跳转到播放位置。目标行高度实际变化时才重新校准锚点，不使用固定帧数的重复修正。换行时列表一步滚到新锚点，`AmllLineCascade` 再让每一行用各自的弹簧补回这段位移：屏幕内的行自上而下依次延迟 0.05 秒启动，越过目标行后间隔按 1.05 递减，与 AMLL `calcLayout` 的逐行错峰一致；连续换行的位移线性叠加；Seek 时目标行仍在屏幕内则不带错峰地弹过去，否则清空后直接定位。行缩放和背景人声展开与位移使用同一段延迟，非当前行模糊按与焦点行的距离逐级加深（`amllBlurLevel`，上限 5 级）。为让滑出顶部的行继续可见，列表比歌词区高出 40% 并整体上移，列表项的 `offset` 从顶部内容边距之后起算，这段缓冲已含在边距里，因此锚点计算只需把视口高度减去 `overscanPx`，不能再从 `offset` 里扣一次。手动浏览沿用当前横竖屏焦点锚点，不建立独立选线基准；左对齐歌词的时间标签固定在歌词区右侧，对唱右对齐歌词固定在左侧，并依据主歌词换行后的实际可视行边界判断碰撞，固定侧空间不足时直接隐藏而不跳到另一侧。选中框由覆盖层绘制，只使用与当前选中行索引匹配的最新几何快照，不参与歌词测量、换行或列表间距。

`AmllKaraokeText.kt` 负责逐词行入口；平衡布局、词层与字素动画分别位于 `AmllKaraokeLayout.kt`、`AmllKaraokeWord.kt` 和 `AmllKaraokeGlyph.kt`。这些文件共享同一播放时间轴，不得各自创建独立时钟。

等待点与 AMLL 一致，由独立覆盖层按下一句边界定位并使用单个 Canvas 绘制；上一句仅在等待期间保留圆点高度与行间距，不改变歌词索引且避免覆盖相邻歌词。Seek 进入间奏中段时从 Seek 时刻重新播放入场。暂停播放时共享歌词时钟停止逐帧更新；正常模式将时间轴限制到最高约 60 帧，省电模式或系统关闭动画时限制到约 30 帧并关闭强调光晕。动态歌词只在激活与退场阶段保留渐变离屏层，稳定未激活后切回纯色渲染。播放器显示设置可独立控制翻译、音译、字号、字重、竖屏焦点位置、弹簧、缩放、非当前行模糊和动态背景强度；非当前行模糊默认关闭，避免无意增加 GPU 压力。含对唱行的曲目按 AMLL 为普通行右侧、对唱行左侧保留 15% 布局安全区。

竖屏歌词视口使用顶部锚点和 10% 垂直位置，横屏自动对齐使用封面中心在歌词视口的相对位置（限制在 35%–39%），换算列表坐标时扣除顶部渐隐留白；关闭自动对齐后仍使用手动顶部锚点；边缘遮罩范围为 10% 至 91%。主歌词字号取屏宽的 6.4%（AMLL `index.css` 手机端 8vw 的 0.8 倍；屏宽超过 768dp 时取 `max(屏高 5%, 屏宽 2.5%)`）再乘用户字号倍率，行高 1.2，翻译与音译为主歌词的 0.5 倍且不小于 10sp；相邻歌词行保持 0.4em 间距，主歌词与背景人声间距为 0.3em。只有 TTML、YRC 和逐词来源进入 AMLL 逐字遮罩时间轴，普通 LRC 使用整行明暗切换且不再叠加歌词组级暗化。激活遮罩使用 300ms 进入和 450ms 退场且只应用一次，背景人声的透明度、位移和内部缩放分别使用 AMLL 对应的过渡与弹簧参数。手动浏览或暂停时进入低开销阅读状态，适度提亮主歌词、翻译和罗马音，恢复未激活行缩放并展开背景人声；播放进度以函数形式传给词与字，只在图层和绘制阶段读取，激活行不随每帧重组；行的明暗、缩放和背景人声的展开同样以图层属性读取，行切换不触发词级重组；强调字的辉光是文字阴影，按 AMLL 的 32 帧量化后才触发重组。Seek 会重建可见行动画状态，暂停、恢复或等待态改变实际行高后按布局事件校准焦点，不运行固定帧数的追踪任务。

竖屏播放器由 `PortraitPlayer.kt` 编排宽度和模式切换，`PortraitPlayerHeroes.kt` 管理封面与歌词视觉区，`PortraitPlayerControls.kt` 管理歌曲信息、进度和播放控制。横屏播放器继续由 `LandscapePlayer.kt` 编排，双方复用 `PlayerArtwork`、`PlayerBackdrop`、`PlayerChrome` 和 `PlayerProgressSlider`。

完整播放器与主页迷你播放器由 `PlayerMinimizeTransition.kt` 执行双向容器变换，不加入播放器内部封面与歌词使用的共享元素作用域。收起时完整播放器轻微缩小并淡出、主页短距离上浮进入，迷你播放器的材质背景、封面、歌曲信息和控制按钮按顺序出现；展开时反向执行。过渡期间两侧短暂共存并暂停背景持续漂移，避免额外动画负载干扰播放器内部布局。房间内的系统返回键和返回手势会先关闭当前弹层或菜单，随后收起为迷你播放器；只有右上角菜单中的“离开房间”会真正退出房间。

竖屏播放器使用顶部焦点锚点，横屏播放器使用中心焦点锚点；竖屏尺寸与区块间距继续按 Android 可用空间自适应，歌词模式以 300ms 淡入和 20dp 上移动画进入。歌词偏移按曲目和歌词来源保存，B 站曲目还包含元数据来源。

播放器背景复用 Coil 缓存并单独解码低分辨率软件位图，通过 AndroidX Palette 提取少量主色。封面、背景和曲目信息在切歌时交叉过渡；打开房间弹层、处于低内存或省电模式、或系统关闭动画时停止持续背景运动。

## 7. 本地数据与 Android 集成

应用使用 SharedPreferences 保存以下数据：

- 服务端列表和当前服务端
- 昵称与身份相关设置
- 房间重进令牌
- 平台登录 Cookie
- 网络 Cookie
- 歌词偏移
- 播放同步间隔、自动变速和大偏差硬 Seek 设置
- 主题、动态色、应用模糊、底栏样式与玻璃效果
- 歌词显示、动画和播放器动态背景设置
- 更新下载源
- 音乐默认下载目录

`ChatNotificationManager.kt` 负责后台聊天通知。`AppLogger.kt` 只在 Debug 构建中写入和导出日志。

`AndroidManifest.xml` 声明网络、媒体前台服务、通知、应用内安装权限，以及仅限 Android 8/9 的公共下载目录写入权限。`PlaybackService` 作为 MediaSessionService 提供系统媒体通知和锁屏控制。

## 8. 构建与发布

工程包含两个 distribution flavor：

构建产物包括 Android Package (APK) 和 Android App Bundle (AAB)。

| Flavor | applicationId | 产物 |
| --- | --- | --- |
| `standard` | `io.github.yueby.musictogether` | Standard APK、AAB |
| `vivo` | `cmccwm.mobilemusic` | vivo/iQOO APK |

`.github/workflows/android.yml` 在 Android 文件变化时运行：

- Standard Debug 单元测试
- Standard Debug Lint
- Standard Debug APK 构建
- Vivo Debug APK 构建
- SHA-256 生成和 Debug 产物上传

推送中 `versionName` 发生变化时，CI 会触发签名 Release 构建，与提交类型无关。发布任务生成 Standard/Vivo APK、Standard AAB 和 SHA-256，并创建或更新对应的 GitHub Release。若存在版本专用说明 `docs/releases/<version>.md`，Release 正文直接采用该文件；否则以最近的上一版本标签为基线，逐条列出到当前构建提交之间所有非合并提交的标题与短 SHA，并附带 GitHub 比较链接。同版本重新发布时也会同步刷新正文。

本地构建与验证命令见根目录 [AGENTS.md](../AGENTS.md)。

## 歌词和 HTTP 生命周期补充

TTML 与平台歌词并行请求，先展示可用结果，再按逐字动画、有效时间、正文完整度、重复副歌覆盖和背景人声/对唱结构综合选择。高质量逐字歌词缺少外语译文或正文、副歌不完整时，通过服务端多歌词源补全；译文和音译按全局顺序、正文相似度及稳定时间偏移对齐，只填空缺字段，不改写 Android AMLL 使用的行时间、逐字时间和已有背景/对唱标记。结构迁移仅在 TTML 与选中时间轴达到足够覆盖时启用。歌词解析和对齐在 Dispatchers.Default 执行；按服务器与音源标识隔离的缓存最多保留 30 首、有效期 30 分钟。当前歌词完成后以相同策略预取顺序或列表循环的下一曲，切歌与离开取消当前歌词任务及其预取。

MusicTogetherApi 使用 OkHttp 异步回调读取响应，协程取消会取消底层 Call，响应体在回调线程内读取并关闭。TTML 依次尝试当前服务端 `/api/music/ttml` 代理、`/api/music/amll-ttml`（精确平台 ID 及歌曲信息匹配）、旧版直连地址，整条链总超时 8 秒、单次最多 3 秒，正文限制为 2 MiB；旧服不支持时仍可直连。B 站绑定歌词使用选中歌曲的元数据来源和歌词 ID，不误用视频 ID。搜索和平台歌词 15 秒，其他现有普通请求保持 60 秒。跨源补词的格式标记独立保留，QRC/YRC 等逐字来源进入原有共享 AMLL 时间轴，LRC 继续整行高亮。
