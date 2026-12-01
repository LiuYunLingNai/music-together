# UI 设计规范

## 组件库

- **shadcn/ui**：`new-york` 风格变体，`neutral` 基色
- **配置**：非 RSC（`"rsc": false`），使用 CSS 变量，Lucide 图标
- **安装路径**：`@/components/ui/`，工具函数 `@/lib/utils`

## 颜色系统

使用 **oklch 色彩空间**，单一深色主题，CSS 变量直接定义在 `:root`（无亮/暗切换）：

```css
:root {
  --background: oklch(0.178 0.005 265); /* 深蓝灰 */
  --foreground: oklch(0.985 0 0); /* 近白 */
  --primary: oklch(0.922 0 0); /* 亮色主色 */
  --card: oklch(0.235 0.008 265); /* 微蓝灰卡片 */
  --accent: oklch(0.35 0.008 265); /* 强调色 */
  /* ... */
}
```

## 字体

- **主字体**：Plus Jakarta Sans（通过 `@fontsource/plus-jakarta-sans` 本地打包）
- **回退**：system-ui, -apple-system, sans-serif

## 圆角

基准值 `--radius: 0.625rem`，其他圆角通过计算派生：

```css
--radius-sm: calc(var(--radius) - 4px); /* 小 */
--radius-md: calc(var(--radius) - 2px); /* 中 */
--radius-lg: var(--radius); /* 标准 */
--radius-xl: calc(var(--radius) + 4px); /* 大 */
```

## 图标

使用 **lucide-react**，按需导入：

```typescript
import { Play, Pause, SkipForward, Volume2 } from 'lucide-react'
```

成员列表使用浏览器、手机和桌面端图标展示服务端识别出的粗粒度连接设备；同一账号在多个设备在线时并列显示全部标签，相同标签显示连接数量。离线成员保留最后一次识别到的标签，未知或无法安全识别的 User-Agent 不展示设备信息。

## 动画

- **motion (Framer Motion)**：组件进入/退出动画、列表动画
- **tw-animate-css**：Tailwind 动画预设类
- **自定义动画**：`float` 关键帧（6s 缓动上下浮动）、`marquee` 关键帧（文本溢出自动滚动）

```css
@keyframes float {
  0%,
  100% {
    transform: translateY(0);
  }
  50% {
    transform: translateY(-6px);
  }
}

@keyframes marquee {
  0%,
  15% {
    transform: translateX(0);
  }
  45%,
  55% {
    transform: translateX(var(--marquee-distance));
  }
  85%,
  100% {
    transform: translateX(0);
  }
}
```

## MarqueeText 组件

`marquee-text.tsx` 通用文本溢出自动滚动组件，用于播放列表项、SongInfoBar、NowPlaying compact 模式等场景：

- 使用 `ResizeObserver` 检测文本是否溢出容器（`scrollWidth > clientWidth`）
- 溢出时通过 CSS `translateX` 动画实现 pause-scroll-pause 循环（GPU 加速）
- 动画时长根据溢出距离动态计算（`Math.max(5, 4 + overflow / 30)`），长文本滚动更慢
- 未溢出时无动画，等同普通文本
- 遵循 `prefers-reduced-motion` 系统偏好（已有全局 `animation-duration: 0.01ms` 降级）

## 滚动条

自定义 WebKit 滚动条：6px 宽/高，透明轨道，半透明滑块。Firefox 使用 `scrollbar-width: thin`。`.scrollbar-hide` 工具类隐藏滚动条但保持滚动功能（用于移动端设置导航栏等）。

## 歌词渲染

- **AMLL** (`@applemusic-like-lyrics/react`)：Apple Music 风格逐行/逐词歌词动画；歌词设置可控制渐变宽度、已播放行隐藏、敏感词遮罩和末尾歌曲信息，同时保留逐曲时间偏移校准。末尾歌曲信息使用 AMLL 官方 `bottomLine` 插槽，不进入可播放歌词时间轴。播放器准备音频时即预取歌词，当前平台歌词与 TTML 并行加载，并使用短暂质量等待窗口避免为较慢的优质候选长期阻塞首屏；最终结果存入客户端有界缓存
- **多源逐词择优**：当前平台没有通过质量门槛的逐词歌词，或 TTML 仍有无效时间行时，服务端才并行搜索其他平台。候选必须通过标准化歌名、全部歌手和 ±3 秒时长校验，避免误用翻唱、Live 或同名歌曲。客户端以忽略制作信息和平台断句差异的整首有序文本为共同基准，统一评估实际逐词动画覆盖率、歌词完整度、有效时间轴覆盖率和独立计时行数量；带有 AMLL 对唱或背景人声结构的完整候选优先保留，无结构的 YRC/KRC 只能用于补全，不能整份覆盖。普通 LRC 仅用于时间轴修复或最终回退，不会伪装成逐词动画
- **逐词来源**：TTML 在线库（网易云/QQ）、平台原生 YRC（网易云）、平台原生 KRC（酷狗，服务端解析后以 `wordByWord` 返回）。TTML 只是候选之一，不是跨平台补充的前提
- **时间轴修复**：无有效时长的 TTML 行可使用同源或严格匹配的跨平台逐词/LRC 候选补全；仅替换异常行并估算来源整体偏移，随后以“主歌词＋附属背景人声”为组稳定排序，避免破坏既有逐字、对唱、短语气词和背景人声结构
- **PixiJS 背景**：`BackgroundRender` 组件使用 PixiJS 渲染动态专辑封面背景
- **单击跳转**：房主和管理员可单击真实歌词行，通过服务端权威 Seek 同步房间进度；跳转时间包含当前歌曲的歌词偏移校准，并排除末尾歌曲信息行和时长未就绪状态。歌词点击不提前改写本地播放时间，在服务端预定时刻只执行一次 AMLL Seeking 弹簧滚动，避免乐观更新与权威广播重复定位造成抽搐；进度条仍保留本地预览。网络硬纠偏等恢复操作继续强制定位，避免动画损害同步精度
- 歌词设置可调：对齐锚点、弹簧动画、模糊效果、缩放效果、字重、字体大小、翻译字体大小
- 房主设置提供私人漫游开关、平台选择和模式选择。网易云展示默认、熟悉、探索、运动、专注、深夜、AI DJ；QQ 音乐和酷狗的模式选择禁用并显示固定默认推荐。
- 私人漫游设置在移动端继续使用 `SettingRow`、`Switch` 和 `Select`，控件宽度限制在视口内；房主未登录所选平台时显示就地说明并阻止开启，服务端仍执行最终校验。
- 房主设置提供“播放后移除歌曲”开关，默认关闭；开启后由服务端在成功切到不同歌曲时更新队列，客户端只展示权威房间状态。

## Folia 播放器

播放器右上角通过单个 **Folia** 按钮进入，再次点击或点击底栏设置按钮打开**歌词样式工作窗口**（上游 `VisPlayground` 原样移植）：1240×780 居中大窗，左侧是实时画面与样式画廊，右侧是「歌词动画 / 背景 / 通用 / 字幕 / 全局」五个页签，每页只有一个「默认」复位动作。样式画廊按缩略图选择二十种动画，选中样式自己的参数面板按上游分组铺开；背景页是三列缩略图画廊加该背景自己的参数卡片；通用页管预览内容、字体、字号、字重与画面不透明度；字幕页管副字幕与和声字幕；全局页是智能动感模式三档。窗口左上可切换预览来源（内置示例 / 实时当前歌曲），并可用暂停键冻结当前画面。设置面板「播放器」页按经典 / 3D / Folia 三族分页，Folia 族只提供 Folia 相关选项；沿用现有触摸设备禁用视觉舞台的约束。

「隐喻」提供切镜、运镜、流体、融球、网点、颗粒、反相和转场设置；「提示词」使用自带词表呈现逐句输入框、逐词落字与推拉镜头。「文字 PV」直接在歌词样式窗口中设置，不再打开原版编辑台：构图组选择二十七种风格、项目主题/风格原色、自动或指定布局、种子与重新编排；特效组提供动态、故障、色彩错位、装饰、镜头密度、质感、背景切换和画面标记；素材组控制扩展、和风、悬疑、文字 PV 和逐词动态排版。滑块沿用拖动时预览、松手提交的草稿机制。

文字 PV 顶部提供「全局模式 / 逐曲模式」。全局模式统一修改 `foliaSettings.tunings.kinetic`，忽略已存逐曲工程；逐曲模式自动读取当前歌曲的风格参数，缺少独立配置时沿用全局设置，首次调整后存入本设备 `kinetic_projects`。调参不自动切换模式；切回全局时保留逐曲工程与原有全局参数。两种模式的滑块都在拖动时预览、松手时提交；逐曲模式的“默认”和“恢复全局配置”仅清除当前歌曲配置，全局模式的“默认”仅重置全局参数。无歌曲或歌词未加载时暂停逐曲编辑，全局仍可编辑。

逐曲区域支持修改歌词文字、保存歌词以及工程 JSON 导入导出。工程按音源与曲目 ID 保存在本设备，更换房间队列 ID 不影响还原。实时预览展示当前歌曲工程；内置演示使用当前面板的风格参数，不加载真实歌曲的改词和排版快照。改词必须保留原有 LRC 时间标签，时间校准仍使用播放器入口；原版逐镜头时间轴和 MP4/PNG 导出未接入本体窗口。已存的旧工程与排版快照可继续播放；调整配置会放弃旧快照并重算，避免新滑块被旧 plan 覆盖。

样式窗口的内置演示、实时预览和画廊从统一的 `FOLIA_MODES` 注册表解析上游 ID，使用与主播放器相同的样式组件，避免新增样式遗漏窗口映射后回退为流光。画廊制作静态缩略图时暂停样式；文字 PV 只在 JIZURA 的本地 iframe 画布绘制完成后保存像素快照，缓存不保留 iframe 或引擎脚本，也不读取任意嵌入网页。

Folia 使用圆角悬浮玻璃胶囊：播放按钮、居中歌曲信息、聊天/音量/队列入口与进度条，悬停或键盘聚焦展开切歌与模式按钮，可设为始终展开。可调离底距离同时抬高字幕；自动隐藏在播放闲置 3 秒后生效，鼠标移动或键盘操作恢复，暂停、投票、正在打开的设置/音量面板及键盘焦点保留控制栏。鼠标点击后留下的按钮焦点和静止悬停不会阻止隐藏；隐藏后关闭指针命中，避免透明底栏挡住舞台。窄窗口按两行布置，触控目标至少 44px 高。

背景完整包含上游通用、莫奈、漫游、隐现、Sora 和嵌入网页六类，保留柔焦、几何及纯色快捷选项。漫游可选择图像抖色、磨砂玻璃、纸张纹理、半色调网点和镜头畸变；隐现可组合抖色与网格并响应音频。支持压暗、动画开关和模式参数；网页地址仅接受 http/https，iframe 使用 `sandbox="allow-scripts"`。暂停、隐藏页面及减少动态效果停止背景运动；音频响应只写 MotionValue，不逐帧更新 React。歌词通过 `MotionConfig reducedMotion="user"` 尊重系统偏好。

Folia 的文字层保持上游播放器页的可见状态，不以当前激活行有无作为整层开关。歌词激活使用上游 `startTime <= time <= renderEndTime`，保留唱完后的余辉与退场；短间隙、末句结束后的文字停留和场景效果由各模式自行处理，长于 3 秒的歌词间隙按上游生成时间化间奏行。整首没有真实歌词时继续保留模式的纯音乐场景与特效，不额外展示封面或“等待音乐”占位提示；等待提示使用独立开关关闭，不影响动画。底栏歌曲信息仍由播放栏及其自动隐藏设置控制。

舞台左上角提供独立的“隐藏播放栏 / 恢复播放栏”眼睛按钮。手动隐藏优先于自动隐藏，鼠标、键盘、暂停、切换歌词模式及重置外观参数均不会自动恢复；只有恢复按钮会解除手动隐藏。选择保存在此设备，恢复后继续遵循原来的自动隐藏设置。按钮保持可见，投票横幅独立保留，手动隐藏也会关闭底栏内的浮层。

## 样式工具函数

```typescript
// cn() — 条件 class 合并（clsx + tailwind-merge）
import { cn } from '@/lib/utils'

<div className={cn('base-class', isActive && 'active-class')} />
```

## Toast 通知

使用 **sonner**，定位在顶部居中：

```typescript
<Toaster position="top-center" richColors />
```

## 首页房间卡片

首页活跃房间列表（`RoomListSection` / `RoomCard`）采用黑胶抽拉与玻璃折射风格，兼容无封面空闲房间和旧服务端响应：

- **封面与氛围底色**：展示 `RoomListItem.currentTrackCover`（服务端优先下发缩略图，可选字段），客户端优先直连 CDN，失败后自动回退 `/api/music/cover-proxy`，无封面或加载失败回退 `Disc3` 占位。桌面端复用已加载的同一缓存图片渲染低透明度模糊氛围底色，不触发额外网络或代理请求。
- **桌面精细指针动效**：仅在 `(hover: hover) and (pointer: fine)` 且未开启 `prefers-reduced-motion` 下启用。`RoomListSection` 通过 `requestAnimationFrame` 更新网格内全部卡片的指针变量，实现相邻卡片联动的 1px 玻璃边框追光、单卡轻 3D 磁吸倾角与扫光；悬停或键盘聚焦时，正在放歌的房间从封套背后弹簧抽出并匀速旋转黑胶唱片，右下角从房间号平滑切为进入提示，卡片底部展示低透明度流动声波丝带。
- **实时微动效与降级**：大厅房间切歌时歌名纵向交叉淡入淡出，在线人数按位纵向滚轮变化并在增加时短暂脉冲，列表增删时弹簧补位。移动端/粗指针设备与 `prefers-reduced-motion` 环境下关闭 3D 倾角、边框追光、模糊氛围层、声波丝带与黑胶滑出，保持轻量稳定。

## 房间高级动效体系

- **经典舞台桌面封面与鼓点微光**：桌面端大封面在播放时浮起并扩散主题色环境影，暂停时弹簧回落至 `0.92`；精细指针滑过时通过 `requestAnimationFrame` 驱动轻 3D 视差倾斜与超大画布斜向反光。桌面播放且页面可见时，单个只读 `requestAnimationFrame` 循环从 `getLowFreqAnalyser()` 采样低频能量写入 `--mt-beat-energy`，零重渲染驱动舞台顶部 1.5px 细流光带（`.mt-stage-rim`）与封面背光呼吸。
- **核心控件微交互**：播放/暂停按钮采用双路径 SVG 形变（三角 ↔ 双竖条）与加载态旋转流光环；通用 `OdometerNumber` 组件用于房间在线人数、RTT 延迟、队列角标、大厅人数与投票票数；`StageSwitcher` 与热歌榜平台切换使用 `motion` `layoutId` 弹簧滑块；`VoteBanner` 统一由父级 `AnimatePresence` 管理进退场，采用 GPU `scaleX` 倒计时条并在投票结束时展示通过/否决微反馈；全站 `TooltipContent` 采用暗色毛玻璃无尖角浮标，桌面端侧栏收起态使用贴边呼吸光条把手（`.mt-edge-handle`），悬停或键盘聚焦时原地展开毛玻璃胶囊。
- **液态转场与主题融色**：封面动态取色（`data-cover-tint`）通过 CSS `@property` 对主色、背景、卡片与边框进行 800ms 平滑插值；切换舞台族（经典 / 3D / Folia）与大厅进房通过 `runViewTransition` 使用原生 View Transitions API（光圈扩散 / 路由过渡），不支持或减弱动效环境自动回退同步切换。
- **社交共鸣反馈**：热歌榜点击加歌时发射微缩封面沿二次贝塞尔抛物线飞向当前可见队列按钮（`data-queue-target="true"`）并触发角标弹跳；队列新插入曲目自动闪过一次扫光高亮；成员人数变动与同步切歌/Seek 在顶栏胶囊泛起声波涟漪；`RoomReactionsOverlay` 监听可选事件 `room:reaction`，在舞台上层以单循环 rAF 渲染可随低频鼓点微脉冲的漂浮 SVG 共鸣粒子。
- **首页背景融景、壁纸取色排版、非对称主次卡片与进房过渡**：首页（`HomePage` + `HeroSection` + `HomeMusicDeck` + `RoomListSection` + `RoomCard` + `LobbyAvatarStack` + `RoomEntryTransitionOverlay` + `homeWallpaperAnalyzer.ts` + `lobbyLyrics.ts` + `styles/home-studio.css`）采用 `Geist Mono` + `Maple Mono CN` 等宽混排字体栈并接入管理员全局背景配置（`GlobalBackgroundSettings` 可选字段 `homeStyle`、`homeMotif`、`homeFrame`、`homeWallpaperFit`、`homeTypeFx`、`homeFocalX`、`homeFocalY`，旧客户端安全忽略）。管理后台（`packages/admin/src/pages/BackgroundPage.tsx`）与客户端内置管理面板（`AdminSection.tsx`）均可实时组合配置 5 套视觉风格（`S1 氛围融景` ~ `S5 声学遥测`）、8 种音乐台表达（`T1 唱针黑胶` ~ `T8 极简悬浮条`）、10 种壁纸画框构图（`F1` ~ `F10`，开启毛玻璃遮罩时画框依旧完整呈现，仅叠加柔和环境极光与卡片玻璃质感）、3 种壁纸取色字体效果（`壁纸渐变` / `双色点缀` / `纯净白字`）及 `9:16` / `1:1` / `16:9` / `21:9` 全比例壁纸自动识别与双轴焦点调节。`F8`/`F10` 竖屏与方图默认干净铺满无模糊留边；`homeWallpaperAnalyzer.ts` 在 `S1` 模式下自动提取壁纸主/辅双色并按 WCAG AA 对比度保底驱动主标题渐变、主卡标题与强调数字色温。`T6 同步歌词台` 与主推房间卡消费 `RoomListItem` 可选播放/歌词/队列/成员摘要（`currentTrackSource`、`currentTrackLyricId`、`currentTrackDuration`、`currentPlayTime`、`isPlaying`、`nextTrackTitle`、`memberPreviews`）与 `/api/music/lyric`，提供 3 行平滑滚动同步歌词、实时句引与下一首预告、成员堆叠头像、4 柱音律与底部 2px 实时进度细线，并保留原有黑胶滑出、3D 指针追光与底部流动声波丝带。`HomeMusicDeck` 切换房间与 `RoomCard` 切歌封面均使用 `AnimatePresence mode="wait"` 平滑淡入淡出，且音乐台采用独立合成层避免 hover 重绘撕裂。活跃房间列表按非对称编辑级 Bento 分层（左列跨两行主推热门卡 `lead` → 右列紧凑在播卡 `active` → 底部全宽虚线空闲条 `idle`）并拉开 5 档光学字阶；点击任意房间或主操作按钮时，由点击坐标展开 `RoomEntryTransitionOverlay` 光圈过渡并在 `ROOM_STATE` 到达时衔接原生 View Transitions API `iris` 进房，异常或超时自动回收，并在 `prefers-reduced-motion` 下退化为轻柔淡入淡出。
- **主页与播放页细节动效**：主页包含 Header 品牌耳机律动与头像旋转渐变光环、活跃房间 Live 脉动圆点与 `OdometerNumber` 计数、悬浮声波空状态与斜向极光骨架屏。播放页补充了红心收藏烟花、切歌方向推力、音量弹跳、当前播放队列行独立订阅 `isPlaying` 的迷你频谱与玻璃操作条滑入、搜索弹窗点歌打勾及进房引导卡声波光球。
- **悬浮岛物理与灵动岛（`hooks/room/useFloatingIslandFx.ts`）**：顶栏中岛在收到点歌、成员加入、切歌或发起投票事件时液体弹簧膨胀为灵动岛摘要并在 3.2 秒后缩回搜索胶囊；所有桌面悬浮岛统一接入单循环 rAF 的 VisionOS 1px 镜面玻璃倒角高光与轻磁吸悬浮；切歌时触发左→中→右→底胶囊依次扫过的跨岛主题色光波；Folia 底部胶囊接入低频节拍底光呼吸；Folia 队列浮岛通过 `AnimatePresence` + `clip-path` 从右下角队列按钮锚点水滴拉展与回收；连续播放 6 秒无操作时顶栏三岛轻柔半潜，指针靠近顶部或产生事件时即刻唤醒。以上效果均在触屏与 `prefers-reduced-motion: reduce` 下自动降级。
- **多人同频互动（`lib/roomAtmosphere.ts` / `ChatCometsOverlay.tsx`）**：桌面聊天栏收起时，好友新消息在右上角以最多 3 条毛玻璃流星气泡飘过（悬停暂停、点击直达聊天）；3 秒内 ≥ 2 人同时发共鸣或长按共鸣键 / `H` 键蓄力满格时触发全房「同频共振」（全屏极光边缘波纹 + 金色星尘粒子雨 + 灵动岛金光摘要）；顶栏左岛人数胶囊悬停展开在线听众星轨卡并标注「本首点歌人」；经典舞台桌面端静态封面后方支持播放时探出旋转、暂停时缩回的实体黑胶封套；进度条上方实时绘制由共鸣与聊天汇总的半透明情绪热力波形。

## 房间播放页布局与热歌榜

房间播放页采用**全屏无界舞台 + 顶部悬浮三段式玻璃岛**构图：流体背景、3D 与 Folia 舞台铺满 `100dvh`，不再包裹外层黑边相框与静态装饰环。顶栏（`RoomHeader`）直接悬浮于舞台上方，分为左岛（同步状态绿点、房间名、房间号复制与在线人数）、中岛（`md:` 及以上的居中搜索点歌药丸，支持 `Ctrl/Cmd + K` 快捷键）与右岛（合并 `StageSwitcher` 舞台切换器与紧凑工具玻璃胶囊，消除双层工具栏）。桌面端经典舞台采用 `max-w-[1220px]` 黄金居中约束，进房默认收起热歌榜，让专辑封面与歌词居中展示。

桌面端的热歌榜和聊天面板以通透黑曜石毛玻璃悬浮层覆盖在播放器舞台两侧（位于顶部悬浮岛下方 `top-[68px]`），播放器外框和流体背景尺寸保持不变；封面、歌词和控件所在的前景安全区随面板平滑缩进，继续触发播放器现有的横竖布局、封面宽度和控件缩放适配，避免遮挡核心信息。`1600px` 及以上允许同时展开两侧，`1024px` 至 `1599px` 的热歌榜和聊天互斥；热歌榜在 `1024px` 以下、聊天在 `768px` 以下继续使用底部抽屉。精细指针悬停时，面板高光通过 `requestAnimationFrame` 跟随指针且不触发 React 重渲染；触控和减少动态效果环境保持静态高光。

榜单顶部使用三段式弹簧胶囊切换 `网易 / QQ / 酷狗`，并记住用户上次选择；各平台分别加载和缓存，避免一次请求全部榜单。列表首批加载 30 首，滚动接近底部时按 30 首继续分页加载。榜单展示 Top 3 金/银/铜质感徽章、封面、歌名和歌手，切榜时首屏曲目错峰入场，桌面悬停复用已缓存封面生成柔焦微光渗色与封套轻抬；点击加号或双击点歌会复用房间现有点歌入口，触发 SVG 一笔画绿色对勾、封面脉冲波纹与抛物线飞入队列。聊天面板支持同发连贯消息 2 分钟内自动聚合圆角、方向感弹簧入场、暗玻璃/渐变气泡、上下滚动羽化、实时同步听歌微标、新消息数字滚轮悬浮药丸及一体化流光胶囊输入框（含纸飞机发送动效）。加载时使用 Skeleton，并提供错误、空列表、加载更多和手动刷新状态。

播放器可切换为房间歌单视图；歌单视图底部的迷你播放器在歌曲信息与播放控制之间展示当前歌词，右侧时间区域作为歌单入口。队列封面优先直接加载缩略图或完整 CDN 图片，失败后再回退服务器封面代理，减少长队列产生的不必要服务端流量。

## 触控与 Hover 双模式

项目将**布局**和**交互**解耦为两个正交维度：

| Hook            | 维度 | 媒体查询                  | 控制内容                                      |
| --------------- | ---- | ------------------------- | --------------------------------------------- |
| `useIsMobile()` | 布局 | `(orientation: portrait)` | Drawer 方向、面板高度、Dialog vs Drawer       |
| `useHasHover()` | 交互 | `(hover: hover)`          | hover 工具栏 vs tap 展开、Slider thumb 可见性 |

横屏手机 = `isMobile: false`（使用桌面布局）+ `hasHover: false`（使用触控交互）。

- **Slider Thumb**：进度条 Thumb 默认透明，桌面端 `group-hover` 显示，触控设备通过 `focus:opacity-100` 在触摸拖拽时显示
- **触控目标尺寸**：所有可点击按钮在移动端通过 `min-h-11 min-w-11`（44px）扩大触控热区，桌面端 `sm:min-h-0 sm:min-w-0` 还原视觉尺寸。涉及 QueueDrawer 工具栏、VoteBanner、RoomHeader
- **QueueDrawer tap-to-expand**：触控设备（`isTouch = !hasHover`）点击列表项展开操作工具栏；桌面端通过 `group-hover` 显示工具栏。两种模式在横屏手机上都能正确工作

## 封面图片 onError 回退

- **NowPlaying**：使用 `coverError` state 追踪加载失败，切歌时重置；失败后回退到 `Disc3` 占位图标
- **QueueDrawer**：`<img>` 的 `onError` 隐藏图片并显示 `Music` 占位图标（始终渲染占位 div，通过 `hidden` class 切换）

## 音频加载失败重试

`useHowl` 的 `onloaderror` 处理：

- 首次失败自动重试一次（`retryRef` flag + `howl.load()`）
- 重试仍失败则 toast 显示歌曲名（`trackTitleRef`）并跳到下一首
- `onloaderror` 开头有 stale guard（`howlRef.current !== howl`），防止旧 Howl 实例的重试回调影响新曲
- `loadTrack` 时重置 retry flag 和歌曲名 ref，并清理 `playErrorTimerRef`（防止上一首的 play-error 超时跳过新曲）
- `onload` 和 `onplay` 中对 `howl.duration()` 做 `Number.isFinite` + `> 0` 校验，防止流式加载时无效 duration 写入 store
- `queueAddSchema` 对 `duration` 做 `z.number().finite().nonnegative()` 校验，从数据入口杜绝无效时长

---
