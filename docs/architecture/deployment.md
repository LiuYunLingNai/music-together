# 部署方案

## 架构

采用**纯 Node.js 单镜像**方案：Express 同时托管前端 SPA 静态文件和后端 API/WebSocket，无需 Nginx。

```
Docker 容器 (:3001)
├── / 静态文件        → client/dist（Vite 产物）
├── /admin 静态文件   → admin/dist（管理后台，base: /admin/）
├── /api/*           → REST API
└── /ws              → 原生 WebSocket JSON 事件协议
```

## CI/CD 流程

1. **面向 main 的 PR、main 推送或手动运行** → 按锁文件审计生产依赖，冻结安装，运行服务端和 Vitest 测试，构建四个工作区包并检查客户端 lint。各包的构建脚本均执行 TypeScript 类型检查。pnpm 版本由根目录 `package.json` 的 `packageManager` 指定。
2. **仅 main 推送或在 main 手动运行且验证通过** → 构建 Docker 镜像并推送到 GHCR（`ghcr.io`），同时更新 `latest` 和提交 SHA 标签。
3. **服务器上** Watchtower 每 5 分钟检查镜像更新 → 自动拉取并重启容器

发布任务使用 GitHub 自动签发的 `GITHUB_TOKEN`，仅该任务申请 `packages: write`。镜像带 `org.opencontainers.image.source` 标签。若登录 GHCR 成功但推送报 `permission_denied: write_package`，在镜像包设置中检查关联仓库和 Manage Actions access，确认当前仓库有写入权限。同名重建仓库后尤其需要核对。

## Docker 多阶段构建

- **阶段 1（deps）**：`pnpm install --frozen-lockfile` 安装全部依赖
- **阶段 2（build）**：分别构建 shared、server（tsc）、client（vite build）、admin（vite build，base `/admin/`）
- **阶段 3（production）**：仅安装 server 生产依赖（`--filter @music-together/server...`），复制构建产物

生产镜像沿用旧版直接启动方式，不主动修改历史绑定目录的属主或权限；容器通过 `/api/health` 执行健康检查。

## QQ 音乐搜索

单曲搜索只需服务端能够通过 HTTPS 访问 `u.y.qq.com`，无需额外部署搜索代理。升级后旧的 `QQ_MUSIC_API_URL` 和 `QQ_MUSIC_API_KEY` 不再读取，可以从 `.env` 或容器配置中删除。

## 酷狗普通版远程上报适配器

主镜像不包含酷狗普通版的固定客户端身份、签名、flow/post 或 CSCC 请求构造，也不需要常驻额外本地服务。功能只在以下配置全部存在时启用：

- `KUGOU_REPORT_ADAPTER_URL`：仅包含 origin 的 HTTPS 地址；
- `KUGOU_REPORT_INSTANCE_ID`：当前部署独立实例 ID；
- `KUGOU_REPORT_INSTANCE_SECRET`：不少于 32 字符的请求签名密钥；
- `KUGOU_REPORT_ADAPTER_PUBLIC_KEY`：用于加密 Cookie 临时密钥的适配器 RSA 公钥，支持 PEM 或 PEM 的 Base64；
- `KUGOU_REPORT_TIMEOUT_MS`：可选，默认 10 秒。

任一必需项缺失时普通版上报保持关闭，主服务不会回退到内置协议。主服务只调用 `/v1/kugou/start` 和 `/v1/kugou/finish`，请求携带实例 HMAC、时间戳、一次性 nonce 和加密 Cookie，不携带任意上游 URL 或 Header。

适配器是独立私有工作区，不连接 Music Together SQLite、Docker 数据卷或 Redis。生产实现需要可事务持久化的非敏感幂等状态；纯无状态函数不能可靠拒绝有效时钟窗口内的重放。

排查时先确认四项配置已传入主服务进程。用同一普通版账号供源，在 Web 前台开启共享和上报，正常出声超过 30 秒，再切到同账号的另一首普通版歌曲。开关下的实听和站内核实秒数只代表本地与服务端计时。

在主服务日志中按以下事件筛选，无需提供账号凭据或请求正文。

- `player.remote_listening_report_skipped` 的 `RECORDING_UNAVAILABLE` 表示本次取流信息不完整。过渡模式下的 `NO_ELIGIBLE_NEXT` 表示没有符合条件的下一首，仅在 debug 级别显示。
- `player.remote_listening_report_failed` 的 `stage` 标明配置、开始或结束阶段。配置不全或地址、公钥不合规时检查主服务环境变量。`AUTHENTICATION_FAILED` 时检查两侧实例配置，`REQUEST_EXPIRED` 时核对系统时间，`TIMEOUT` 或 `NETWORK_ERROR` 时检查连接和证书。`INVALID_RECEIPT` 表示未取得有效回执。
- `player.remote_listening_report` 且 `outcome=accepted` 表示适配器接受了结算。平台累计可能延迟更新，需稍后回读账号累计秒数 `d_sec`。结果不明确时不补报。

## 分析模型权重

实验性功能（高精度拍点、真实分轨）的权重不进 git、不进镜像，也不在服务端保存。客户端第一次打开对应开关时按「加速镜像 → GitHub 官方」直连分块下载（4 MB Range），校验字节数与 sha256 后写入浏览器 Cache Storage；之后同一浏览器不再联网。服务端没有 `/models` 路由，也不占用数据卷。

- 观看端的浏览器需要能访问镜像；加速镜像支持 CORS 与 Range，GitHub 官方最终 CDN 无 CORS，主要作为下载工具/代理场景的回退。
- 可用构建时环境变量 `VITE_MODEL_BASE_URL` 把默认源换成自建 CDN（目录需提供 `beat_this-wgsl.bin` 与 `htdemucs-wgsl.bin`）。
- 下载被外部工具接管或网络完全不可用时，在设置里点「导入模型」选择已下载的 `.bin` 文件；客户端同样做长度与 sha256 校验。

## CORS 策略

- `CLIENT_URL` 未设置 → 自动模式，允许所有来源访问（适用于单镜像同域部署、局域网、公网反代）
- `CLIENT_URL` 显式设置 → 严格白名单模式（适用于前后端分离跨域部署）

## Identity Cookie 策略

- 新部署首次启动前必须设置独立的 `IDENTITY_SECRET`（不少于 32 个字符，例如 `openssl rand -base64 48` 的输出）。未设置时服务端仍会使用公开的默认值启动以兼容旧部署，但每次启动都会输出警告：知道默认值的人可以伪造任意身份，包括服务器管理员
- 已在运行的部署更换 `IDENTITY_SECRET` 前要知道：现有身份 Cookie 全部失效，已保存的平台 Cookie 无法解密需要重新登录，设置了密码的永久房间因密码无法解密而不再加载（数据库行保留）。目前没有自动迁移
- 未显式设置 `IDENTITY_COOKIE_SECURE` 时，服务端会根据当前请求协议自动决定是否添加 `Secure`
- 局域网 HTTP 访问会下发非 Secure cookie
- 公网 HTTPS / 反代 HTTPS 访问会下发 Secure cookie
- 自动判断 HTTPS 依赖代理正确透传 `X-Forwarded-Proto`
- 仅在需要强制行为时才手动设置 `IDENTITY_COOKIE_SECURE`

## 前端同域适配

`SERVER_URL` 默认使用 `window.location.origin`，同域部署时自动指向当前页面的 origin，无需配置。

## 静态文件托管

`packages/server/src/index.ts` 在启动时分别检测 `client/dist/index.html` 与 `admin/dist/index.html` 是否存在：

- **存在**（生产环境）：挂载 `express.static` + SPA fallback；admin 挂载在 `/admin` 路径且位于客户端 catch-all 之前，深层路由（如 `/admin/users`）回退到 admin 的 `index.html`
- **不存在**（本地开发）：跳过，零影响；开发时用 `pnpm --filter @music-together/admin dev` 通过 Vite 代理访问

## 管理后台首次初始化

服务器尚无任何管理员（数据库无 `admin` 角色且未配置 `SERVER_ADMIN_IDS`）时，访问 `/admin` 会引导阅读使用声明并同意后创建首个管理员（公开端点 `GET /api/admin/setup-status`、`POST /api/admin/setup`，事务保证并发下仅创建一个）；初始化完成后该窗口永久关闭，追加管理员需配置 `SERVER_ADMIN_IDS`。

## 服务器部署命令

```bash
# 启动应用容器
docker run -d --name music-together --restart unless-stopped \
  -p 3001:3001 \
  -v /srv/music-together/data:/app/data \
  -v /srv/music-together/backups:/app/backups \
  ghcr.io/<owner>/music-together:latest

# 启动 Watchtower 自动更新
docker run -d --name watchtower --restart unless-stopped \
  -v /var/run/docker.sock:/var/run/docker.sock \
  -e WATCHTOWER_CLEANUP=true \
  containrrr/watchtower --interval 300 music-together
```

## 自动备份

启用自动备份后，服务进程启动时立即创建一份在线 SQLite 快照，并在运行期间按配置继续定时备份。新安装默认关闭自动备份；每份备份包含根目录 `.env`、数据库快照和数据库同级的其他数据文件，默认写入 `backups/` 并保留 7 天。

服务器管理员可在“设置 -> 服务器管理 -> 备份”中更改开关、间隔、保留天数和定期清理开关，保存后立即生效，无需设置环境变量或重启进程。关闭定期清理后仍会创建备份，但不会自动删除旧备份。备份目录固定为项目根目录的 `backups/`。Docker 部署时，需要将该目录挂载到宿主机。

如使用 1Panel，创建反向代理网站指向 `127.0.0.1:3001`，启用 WebSocket 和 HTTPS。
