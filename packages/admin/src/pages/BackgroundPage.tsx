import { useEffect, useRef, useState, type ChangeEvent } from 'react'
import { Icon } from '@iconify/react'
import type {
  BackgroundLibraryItem,
  ColorPreset,
  GlobalBackgroundSettings,
  HomeFramePreset,
  HomeMusicMotif,
  HomeStylePreset,
  HomeTypeFxMode,
  HomeWallpaperFitMode,
} from '@music-together/shared'
import { Button, Card, ConfirmDialog, Field, Input, PageLoading, SectionCard, Select, Switch } from '../components/ui'
import { useToast } from '../components/toast'
import { adminApi } from '../lib/api'
import { cn } from '../lib/cn'

const DEFAULT_HOME_STUDIO_SETTINGS: {
  homeStyle: HomeStylePreset
  homeMotif: HomeMusicMotif
  homeFrame: HomeFramePreset
  homeWallpaperFit: HomeWallpaperFitMode
  homeTypeFx: HomeTypeFxMode
  homeFocalX: number
  homeFocalY: number
} = {
  homeStyle: 's1',
  homeMotif: 't1',
  homeFrame: 'f10',
  homeWallpaperFit: 'smart',
  homeTypeFx: 'gradient',
  homeFocalX: 50,
  homeFocalY: 22,
}

const HOME_STYLE_OPTIONS: ReadonlyArray<{ value: HomeStylePreset; label: string; description: string }> = [
  { value: 's1', label: 'S1 氛围融景', description: '随壁纸自动取色，柔光融景与自适应字体' },
  { value: 's2', label: 'S2 纯黑画廊', description: '纯黑无彩色展柜 + 极细白灰描边' },
  { value: 's3', label: 'S3 暖木暗房', description: '胡桃暗底 + 虚线软木边框 + 暖奶油字色' },
  { value: 's4', label: 'S4 极简指令台', description: '黑曜石暗底 + 靛蓝精密描边' },
  { value: 's5', label: 'S5 声学遥测', description: '锐利工业倒角 + 编号索引 + 信号绿状态色' },
]

const HOME_MOTIF_OPTIONS: ReadonlyArray<{ value: HomeMusicMotif; label: string; description: string }> = [
  { value: 't1', label: 'T1 唱针黑胶', description: '金属唱臂落针/抬针 + 旋入换碟' },
  { value: 't2', label: 'T2 声波电台', description: '20 阶声波律动 + 下一个房间预告' },
  { value: 't3', label: 'T3 透明磁带', description: '双卷轴快卷换带 + 熏黑机身' },
  { value: 't4', label: 'T4 3D 封面流', description: '两侧渐隐边缘 + 持久 DOM 3D 滑行' },
  { value: 't5', label: 'T5 透明 CD 机', description: '镭射彩虹光盘折射 + 透明轴心' },
  { value: 't6', label: 'T6 同步歌词台', description: '3 行实时滚动歌词 + 房间状态播报' },
  { value: 't7', label: 'T7 VU 指针表', description: '复古双声道模拟发光电平指针摆动' },
  { value: 't8', label: 'T8 极简悬浮条', description: '最小体积透明胶囊，几乎不遮挡壁纸' },
]

const HOME_FRAME_OPTIONS: ReadonlyArray<{ value: HomeFramePreset; label: string; description: string }> = [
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

const HOME_WALLPAPER_FIT_OPTIONS: ReadonlyArray<{ value: HomeWallpaperFitMode; label: string; description: string }> = [
  { value: 'smart', label: '全比例智能适配', description: '自动识别竖屏、方图、横屏与超宽屏并切换最佳构图' },
  { value: 'contain', label: '强制完整展示', description: '保留壁纸完整画面，不裁切人物主体' },
  { value: 'cover', label: '强制裁切铺满', description: '铺满画框区域，可配合 X/Y 焦点自由微调取景' },
]

const HOME_TYPE_FX_OPTIONS: ReadonlyArray<{ value: HomeTypeFxMode; label: string; description: string }> = [
  { value: 'gradient', label: '壁纸渐变', description: '提取壁纸主辅双色生成柔和丝光渐变标题' },
  { value: 'duotone', label: '双色点缀', description: '瓷白主标题搭配壁纸主题色高亮关键词' },
  { value: 'pure', label: '纯净白字', description: '简洁高对比纯白排版，壁纸色彩仅用于边框与光晕' },
]

const COLOR_PRESETS: Array<{ value: ColorPreset; label: string }> = [
  { value: 'gold', label: '琥珀金' },
  { value: 'ocean', label: '海洋蓝' },
  { value: 'rose', label: '玫瑰粉' },
  { value: 'violet', label: '紫罗兰' },
  { value: 'sunset', label: '落日橙' },
  { value: 'mint', label: '薄荷绿' },
  { value: 'mono', label: '单色灰' },
]

const MAX_UPLOAD_BYTES = 6 * 1024 * 1024

export default function BackgroundPage() {
  const toast = useToast()
  const [settings, setSettings] = useState<GlobalBackgroundSettings | null>(null)
  const [libraryItems, setLibraryItems] = useState<BackgroundLibraryItem[]>([])
  const [localDirHint, setLocalDirHint] = useState('backgrounds/')
  const [libraryLoading, setLibraryLoading] = useState(false)
  const [importProgress, setImportProgress] = useState<{ current: number; total: number } | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [uploading, setUploading] = useState(false)
  const [imageUrl, setImageUrl] = useState('')
  const [removeConfirmOpen, setRemoveConfirmOpen] = useState(false)
  const [actionLoading, setActionLoading] = useState(false)
  const fileInputRef = useRef<HTMLInputElement>(null)
  const folderInputRef = useRef<HTMLInputElement>(null)
  const patchQueue = useRef<Promise<void>>(Promise.resolve())
  const patchVersion = useRef(0)
  const pendingPatch = useRef<Partial<Omit<GlobalBackgroundSettings, 'backgroundUrl'>>>({})
  const patchTimer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const flushPendingPatch = useRef<(() => void) | null>(null)

  const refreshLibrary = async (silent = false) => {
    setLibraryLoading(true)
    try {
      const result = await adminApi.listBackgroundLibrary()
      setLibraryItems(result.items)
      setLocalDirHint(result.localDirHint)
      if (!silent) toast.show(`壁纸库已刷新（共 ${result.items.length} 张）`, 'success')
    } catch (err) {
      if (!silent) toast.show(err instanceof Error ? err.message : '加载壁纸库失败', 'error')
    } finally {
      setLibraryLoading(false)
    }
  }

  useEffect(() => {
    let cancelled = false
    Promise.all([adminApi.getBackground(), adminApi.listBackgroundLibrary().catch(() => null)])
      .then(([bgResult, libResult]) => {
        if (cancelled) return
        setSettings(bgResult)
        if (libResult) {
          setLibraryItems(libResult.items)
          setLocalDirHint(libResult.localDirHint)
        }
      })
      .catch((err: unknown) => {
        if (!cancelled) setError(err instanceof Error ? err.message : '加载失败')
      })
    return () => {
      cancelled = true
      if (patchTimer.current) {
        clearTimeout(patchTimer.current)
        flushPendingPatch.current?.()
      }
    }
  }, [])

  const patch = (patchData: Partial<Omit<GlobalBackgroundSettings, 'backgroundUrl'>>) => {
    if (!settings) return
    ++patchVersion.current
    setSettings((current) => (current ? { ...current, ...patchData } : current))
    pendingPatch.current = { ...pendingPatch.current, ...patchData }
    if (patchTimer.current) clearTimeout(patchTimer.current)
    const flush = () => {
      patchTimer.current = null
      flushPendingPatch.current = null
      const version = patchVersion.current
      const nextPatch = pendingPatch.current
      pendingPatch.current = {}
      // Preserve server ordering as well as optimistic UI ordering.
      const request = patchQueue.current.then(() => adminApi.patchBackground(nextPatch))
      patchQueue.current = request.then(
        () => undefined,
        () => undefined,
      )
      void (async () => {
        try {
          const updated = await request
          if (version !== patchVersion.current) return
          setSettings(updated)
          toast.show('背景设置已更新', 'success')
        } catch (err) {
          if (version !== patchVersion.current) return
          try {
            const actual = await adminApi.getBackground()
            if (version === patchVersion.current) setSettings(actual)
          } catch {
            // Keep the draft visible for an explicit retry; do not roll back newer fields.
          }
          toast.show(err instanceof Error ? err.message : '保存失败', 'error')
        }
      })()
    }
    flushPendingPatch.current = flush
    patchTimer.current = setTimeout(flush, 180)
  }

  const handleFileChange = async (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return
    if (file.size > MAX_UPLOAD_BYTES) {
      toast.show('图片必须小于等于 6MB', 'error')
      return
    }
    setUploading(true)
    try {
      const base64 = await readFileAsDataUrl(file)
      const updated = await adminApi.setBackgroundImage({ image: base64 })
      setSettings(updated)
      toast.show('背景图已上传', 'success')
    } catch (err) {
      toast.show(err instanceof Error ? err.message : '上传失败', 'error')
    } finally {
      setUploading(false)
    }
  }

  const handleFolderImport = async (event: ChangeEvent<HTMLInputElement>) => {
    const rawFiles = Array.from(event.target.files ?? [])
    event.target.value = ''
    if (rawFiles.length === 0) return

    const imageExtRe = /\.(png|jpe?g|webp)$/i
    const validFiles = rawFiles.filter(
      (file) =>
        (['image/png', 'image/jpeg', 'image/webp'].includes(file.type) || imageExtRe.test(file.name)) &&
        file.size > 0 &&
        file.size <= MAX_UPLOAD_BYTES,
    )
    const skippedCount = rawFiles.length - validFiles.length
    if (validFiles.length === 0) {
      toast.show('所选文件夹中没有可导入的图片（仅支持 ≤ 6MB 的 PNG / JPEG / WebP）', 'error')
      return
    }

    setUploading(true)
    setImportProgress({ current: 0, total: validFiles.length })
    let importedCount = 0
    let failedCount = 0
    let firstImported: BackgroundLibraryItem | null = null

    try {
      for (let i = 0; i < validFiles.length; i += 1) {
        const file = validFiles[i]!
        setImportProgress({ current: i + 1, total: validFiles.length })
        try {
          const base64 = await readFileAsDataUrl(file)
          const item = await adminApi.importBackgroundLibraryItem({ image: base64, name: file.name })
          if (!firstImported) firstImported = item
          importedCount += 1
        } catch {
          failedCount += 1
        }
      }

      const libResult = await adminApi.listBackgroundLibrary().catch(() => null)
      if (libResult) {
        setLibraryItems(libResult.items)
        setLocalDirHint(libResult.localDirHint)
      }

      if (firstImported && !settings?.backgroundUrl) {
        const applied = await adminApi.selectBackgroundLibraryItem(firstImported.id).catch(() => null)
        if (applied) setSettings(applied)
      }

      const skipNote = skippedCount + failedCount > 0 ? `，跳过 ${skippedCount + failedCount} 个` : ''
      if (importedCount > 0) {
        toast.show(`已导入 ${importedCount} 张壁纸到壁纸库${skipNote}`, 'success')
      } else {
        toast.show('导入失败，请检查图片格式与大小', 'error')
      }
    } finally {
      setUploading(false)
      setImportProgress(null)
    }
  }

  const handleSelectLibraryItem = async (item: BackgroundLibraryItem) => {
    setActionLoading(true)
    try {
      const updated = await adminApi.selectBackgroundLibraryItem(item.id)
      setSettings(updated)
      toast.show(`已切换壁纸：${item.name}`, 'success')
    } catch (err) {
      toast.show(err instanceof Error ? err.message : '切换失败', 'error')
    } finally {
      setActionLoading(false)
    }
  }

  const handleRandomLibraryItem = async () => {
    if (libraryItems.length === 0) return
    const activeBase = settings?.backgroundUrl?.split('?')[0] ?? ''
    const pool = libraryItems.filter((item) => item.url.split('?')[0] !== activeBase)
    const target = (pool.length > 0 ? pool : libraryItems)[Math.floor(Math.random() * (pool.length > 0 ? pool.length : libraryItems.length))]
    if (target) await handleSelectLibraryItem(target)
  }

  const handleDeleteLibraryItem = async (item: BackgroundLibraryItem) => {
    setActionLoading(true)
    try {
      const result = await adminApi.deleteBackgroundLibraryItem(item.id)
      setSettings(result.settings)
      setLibraryItems((prev) => prev.filter((x) => x.id !== item.id))
      toast.show(`已删除壁纸：${item.name}`, 'success')
    } catch (err) {
      toast.show(err instanceof Error ? err.message : '删除失败', 'error')
    } finally {
      setActionLoading(false)
    }
  }

  const handleImageUrlSubmit = async () => {
    const url = imageUrl.trim()
    if (!url) return
    if (!/^https?:\/\//.test(url)) {
      toast.show('仅支持 HTTP/HTTPS 图片链接', 'error')
      return
    }
    setActionLoading(true)
    try {
      const updated = await adminApi.setBackgroundImage({ imageUrl: url })
      setSettings(updated)
      setImageUrl('')
      toast.show('背景图已设置', 'success')
    } catch (err) {
      toast.show(err instanceof Error ? err.message : '设置失败', 'error')
    } finally {
      setActionLoading(false)
    }
  }

  const handleRemove = async () => {
    setActionLoading(true)
    try {
      const updated = await adminApi.removeBackground()
      setSettings(updated)
      setRemoveConfirmOpen(false)
      toast.show('已移除全局背景', 'success')
    } catch (err) {
      toast.show(err instanceof Error ? err.message : '移除失败', 'error')
    } finally {
      setActionLoading(false)
    }
  }

  if (error) {
    return (
      <Card title="全局背景">
        <p className="text-sm text-[#ff4d4f] dark:text-[#ff7875]">{error}</p>
      </Card>
    )
  }
  if (!settings) return <PageLoading />

  return (
    <div className="space-y-6">
      {/* 当前背景预览 */}
      <SectionCard label="当前背景">
        {settings.backgroundUrl ? (
          <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
            <img
              src={settings.backgroundUrl}
              alt="当前全局背景"
              className="h-52 w-full rounded-xl border border-zinc-200 bg-zinc-950/80 object-contain dark:border-zinc-700"
            />
            <Button variant="danger" onClick={() => setRemoveConfirmOpen(true)} className="shrink-0">
              <Icon icon="mdi:image-remove-outline" className="size-4" />
              移除背景
            </Button>
          </div>
        ) : (
          <p className="text-sm text-zinc-400 dark:text-zinc-500">尚未设置全局背景，客户端将使用默认主题。</p>
        )}
      </SectionCard>

      {/* 设置背景 */}
      <SectionCard label="设置背景">
        <div className="space-y-5">
          <Field label="上传单张图片或导入本地文件夹">
            <input
              ref={fileInputRef}
              type="file"
              accept="image/png,image/jpeg,image/webp"
              className="hidden"
              onChange={handleFileChange}
            />
            <input
              ref={folderInputRef}
              type="file"
              multiple
              accept="image/png,image/jpeg,image/webp"
              className="hidden"
              onChange={handleFolderImport}
              {...({ webkitdirectory: '', directory: '' } as Record<string, string>)}
            />
            <div className="flex flex-wrap items-center gap-2.5">
              <Button variant="ghost" loading={uploading && !importProgress} disabled={uploading} onClick={() => fileInputRef.current?.click()}>
                <Icon icon="mdi:upload-outline" className="size-4" />
                选择单张图片
              </Button>
              <Button variant="ghost" loading={Boolean(importProgress)} disabled={uploading} onClick={() => folderInputRef.current?.click()}>
                <Icon icon="mdi:folder-multiple-image" className="size-4" />
                {importProgress ? `导入中 ${importProgress.current} / ${importProgress.total}...` : '导入本地文件夹'}
              </Button>
            </div>
          </Field>

          <Field label="或填写图片链接">
            <div className="flex gap-2">
              <Input
                value={imageUrl}
                onChange={(event) => setImageUrl(event.target.value)}
                placeholder="https://example.com/background.jpg"
              />
              <Button
                variant="ghost"
                loading={actionLoading}
                disabled={!imageUrl.trim()}
                onClick={handleImageUrlSubmit}
                className="whitespace-nowrap"
              >
                应用
              </Button>
            </div>
          </Field>

          <p className="text-xs text-zinc-400 dark:text-zinc-500">
            支持 PNG / JPEG / WebP，单张不超过 6MB；导入后会自动压缩为 2560×1440 以内 WebP 并存入壁纸库。也可直接将图片放进服务端数据目录的{' '}
            <code className="rounded bg-zinc-100 px-1 py-0.5 text-[11px] dark:bg-zinc-800">{localDirHint}</code> 文件夹后点击刷新。
          </p>
        </div>
      </SectionCard>

      {/* 本地壁纸库 */}
      <SectionCard label={`本地壁纸库 (${libraryItems.length})`}>
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="text-xs text-zinc-400 dark:text-zinc-500">
              点击任意缩略图即可立即切换全站背景；支持批量从本地文件夹导入或扫描服务端本地目录。
            </p>
            <div className="flex items-center gap-2">
              {libraryItems.length >= 2 && (
                <Button variant="ghost" disabled={actionLoading || uploading} onClick={() => void handleRandomLibraryItem()}>
                  <Icon icon="mdi:shuffle-variant" className="size-4" />
                  随机切换
                </Button>
              )}
              <Button variant="ghost" loading={libraryLoading} onClick={() => void refreshLibrary(false)}>
                <Icon icon="mdi:refresh" className="size-4" />
                刷新壁纸库
              </Button>
            </div>
          </div>

          {libraryItems.length === 0 ? (
            <div className="rounded-xl border border-dashed border-zinc-200 px-4 py-8 text-center text-xs text-zinc-400 dark:border-zinc-800 dark:text-zinc-500">
              壁纸库还是空的，点击上方「导入本地文件夹」即可批量导入电脑里的壁纸。
            </div>
          ) : (
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4">
              {libraryItems.map((item) => {
                const isActive = (settings.backgroundUrl?.split('?')[0] ?? '') === (item.url.split('?')[0] ?? '')
                return (
                  <div
                    key={item.id}
                    className={cn(
                      'group relative overflow-hidden rounded-xl border transition-all',
                      isActive
                        ? 'border-[#1890ff] ring-2 ring-[#1890ff]/25 dark:border-[#40a9ff] dark:ring-[#40a9ff]/30'
                        : 'border-zinc-200 hover:border-zinc-300 dark:border-zinc-800 dark:hover:border-zinc-700',
                    )}
                  >
                    <button
                      type="button"
                      disabled={actionLoading}
                      onClick={() => void handleSelectLibraryItem(item)}
                      className="block w-full text-left focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#1890ff]"
                      title={`设为当前背景：${item.name}`}
                    >
                      <div className="relative aspect-[16/10] w-full overflow-hidden bg-zinc-950">
                        <img src={item.url} alt={item.name} loading="lazy" className="h-full w-full object-cover transition-transform duration-300 group-hover:scale-[1.03]" />
                        {isActive && (
                          <span className="absolute left-2 top-2 inline-flex items-center gap-1 rounded-full bg-[#1890ff] px-2 py-0.5 text-[10px] font-semibold text-white shadow">
                            <Icon icon="mdi:check" className="size-3" />
                            当前使用
                          </span>
                        )}
                        <span className="absolute bottom-1.5 left-1.5 rounded bg-black/65 px-1.5 py-0.5 text-[10px] text-zinc-200 backdrop-blur-sm">
                          {item.source === 'folder' ? '本地目录' : '已导入'}
                        </span>
                      </div>
                      <div className="truncate px-2.5 py-2 text-[11px] font-medium text-zinc-700 dark:text-zinc-300">
                        {item.name}
                      </div>
                    </button>
                    <button
                      type="button"
                      disabled={actionLoading}
                      onClick={() => void handleDeleteLibraryItem(item)}
                      aria-label={`删除壁纸 ${item.name}`}
                      title="从壁纸库移除"
                      className="absolute right-1.5 top-1.5 grid size-7 place-items-center rounded-lg bg-black/60 text-zinc-200 opacity-0 backdrop-blur-sm transition-opacity hover:bg-red-600 hover:text-white focus-visible:opacity-100 group-hover:opacity-100"
                    >
                      <Icon icon="mdi:trash-can-outline" className="size-3.5" />
                    </button>
                  </div>
                )
              })}
            </div>
          )}
        </div>
      </SectionCard>

      {/* 显示设置 */}
      <SectionCard label="显示设置">
        <div className="space-y-0">
          <ToggleRow
            title="玻璃遮罩"
            description="在背景上叠加磨砂玻璃层，提升前景内容可读性"
            checked={settings.glassOverlay}
            onChange={(next) => patch({ glassOverlay: next })}
          />
          <ToggleRow
            title="自动色调"
            description="根据背景图主色调自动调整界面配色"
            checked={settings.autoTint}
            onChange={(next) => patch({ autoTint: next })}
          />
          <ToggleRow
            title="封面色调联动"
            description="播放时跟随当前歌曲封面的主色调"
            checked={settings.coverAutoTint}
            onChange={(next) => patch({ coverAutoTint: next })}
          />

          <div className="grid max-w-md grid-cols-2 gap-4 pt-6">
            <Field label="色彩预设">
              <Select
                value={settings.colorPreset}
                onChange={(event) => patch({ colorPreset: event.target.value as ColorPreset })}
              >
                {COLOR_PRESETS.map((preset) => (
                  <option key={preset.value} value={preset.value}>
                    {preset.label}
                  </option>
                ))}
              </Select>
            </Field>
            <Field label={`背景亮度 ${settings.backgroundBrightness}%`}>
              <input
                type="range"
                min={20}
                max={100}
                value={settings.backgroundBrightness}
                onChange={(event) => patch({ backgroundBrightness: Number(event.target.value) })}
                className="mt-2.5 w-full accent-[#1890ff] dark:accent-[#40a9ff]"
              />
            </Field>
          </div>
        </div>
      </SectionCard>

      {/* 首页视觉风格与组合 */}
      <SectionCard label="首页视觉风格与组合">
        <div className="space-y-6">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-xs text-zinc-500 dark:text-zinc-400">
              自由组合首页视觉风格、音乐台表达形式、画框构图与多比例壁纸适配，保存后将实时推送给所有在线大厅页面。
            </p>
            <Button
              variant="ghost"
              onClick={() => patch({ ...DEFAULT_HOME_STUDIO_SETTINGS })}
              className="shrink-0"
            >
              <Icon icon="mdi:restore" className="size-4" />
              恢复默认组合
            </Button>
          </div>

          <Field label="视觉风格 (S1 ~ S5)">
            <div className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
              {HOME_STYLE_OPTIONS.map((option) => {
                const active = (settings.homeStyle ?? DEFAULT_HOME_STUDIO_SETTINGS.homeStyle) === option.value
                return (
                  <OptionTile
                    key={option.value}
                    label={option.label}
                    description={option.description}
                    active={active}
                    onClick={() => patch({ homeStyle: option.value })}
                  />
                )
              })}
            </div>
          </Field>

          <Field label="音乐台表达 (T1 ~ T8)">
            <div className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-4">
              {HOME_MOTIF_OPTIONS.map((option) => {
                const active = (settings.homeMotif ?? DEFAULT_HOME_STUDIO_SETTINGS.homeMotif) === option.value
                return (
                  <OptionTile
                    key={option.value}
                    label={option.label}
                    description={option.description}
                    active={active}
                    onClick={() => patch({ homeMotif: option.value })}
                  />
                )
              })}
            </div>
          </Field>

          <Field label="画框融景构图 (F1 ~ F10)">
            <div className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-5">
              {HOME_FRAME_OPTIONS.map((option) => {
                const active = (settings.homeFrame ?? DEFAULT_HOME_STUDIO_SETTINGS.homeFrame) === option.value
                return (
                  <OptionTile
                    key={option.value}
                    label={option.label}
                    description={option.description}
                    active={active}
                    onClick={() => patch({ homeFrame: option.value })}
                  />
                )
              })}
            </div>
          </Field>

          <Field label="壁纸取色字体效果">
            <div className="grid gap-2.5 sm:grid-cols-3">
              {HOME_TYPE_FX_OPTIONS.map((option) => {
                const active = (settings.homeTypeFx ?? DEFAULT_HOME_STUDIO_SETTINGS.homeTypeFx) === option.value
                return (
                  <OptionTile
                    key={option.value}
                    label={option.label}
                    description={option.description}
                    active={active}
                    onClick={() => patch({ homeTypeFx: option.value })}
                  />
                )
              })}
            </div>
          </Field>

          <div className="grid gap-4 border-t border-zinc-100 pt-5 sm:grid-cols-3 dark:border-zinc-800/60">
            <Field label="多比例壁纸适配">
              <Select
                value={settings.homeWallpaperFit ?? DEFAULT_HOME_STUDIO_SETTINGS.homeWallpaperFit}
                onChange={(event) =>
                  patch({
                    homeWallpaperFit: event.target.value as HomeWallpaperFitMode,
                  })
                }
              >
                {HOME_WALLPAPER_FIT_OPTIONS.map((option) => (
                  <option key={option.value} value={option.value}>
                    {option.label}
                  </option>
                ))}
              </Select>
            </Field>
            <Field label={`横向焦点 X (${settings.homeFocalX ?? DEFAULT_HOME_STUDIO_SETTINGS.homeFocalX}%)`}>
              <input
                type="range"
                min={0}
                max={100}
                value={settings.homeFocalX ?? DEFAULT_HOME_STUDIO_SETTINGS.homeFocalX}
                onChange={(event) =>
                  patch({
                    homeFocalX: Number(event.target.value),
                  })
                }
                className="mt-2.5 w-full accent-[#1890ff] dark:accent-[#40a9ff]"
              />
            </Field>
            <Field label={`纵向焦点 Y (${settings.homeFocalY ?? DEFAULT_HOME_STUDIO_SETTINGS.homeFocalY}%)`}>
              <input
                type="range"
                min={0}
                max={100}
                value={settings.homeFocalY ?? DEFAULT_HOME_STUDIO_SETTINGS.homeFocalY}
                onChange={(event) =>
                  patch({
                    homeFocalY: Number(event.target.value),
                  })
                }
                className="mt-2.5 w-full accent-[#1890ff] dark:accent-[#40a9ff]"
              />
            </Field>
          </div>
        </div>
      </SectionCard>

      <ConfirmDialog
        open={removeConfirmOpen}
        title="移除全局背景"
        danger
        confirmText="移除"
        loading={actionLoading}
        message={<p>确定移除当前全局背景吗？客户端将恢复默认主题背景。</p>}
        onConfirm={handleRemove}
        onClose={() => !actionLoading && setRemoveConfirmOpen(false)}
      />
    </div>
  )
}

function OptionTile({
  label,
  description,
  active,
  onClick,
}: {
  label: string
  description: string
  active: boolean
  onClick: () => void
}) {
  return (
    <button
      type="button"
      aria-pressed={active}
      onClick={onClick}
      className={cn(
        'flex flex-col items-start gap-1 rounded-xl border p-3 text-left transition-all active:scale-[0.98]',
        active
          ? 'border-[#1890ff]/50 bg-[#e6f4ff] dark:border-[#40a9ff]/60 dark:bg-[#40a9ff]/12'
          : 'border-zinc-200/80 bg-white hover:bg-zinc-50 dark:border-zinc-800 dark:bg-[#15171e] dark:hover:bg-white/[0.03]',
      )}
    >
      <span className="flex w-full items-center justify-between gap-2">
        <span className={cn('text-xs font-semibold', active ? 'text-[#1890ff] dark:text-[#69b1ff]' : 'text-zinc-800 dark:text-zinc-100')}>
          {label}
        </span>
        {active && <Icon icon="mdi:check-circle" className="size-4 shrink-0 text-[#1890ff] dark:text-[#69b1ff]" />}
      </span>
      <span className="text-[11px] leading-snug text-zinc-500 dark:text-zinc-400">{description}</span>
    </button>
  )
}

function ToggleRow({
  title,
  description,
  checked,
  onChange,
}: {
  title: string
  description: string
  checked: boolean
  onChange: (next: boolean) => void
}) {
  return (
    <div className="flex items-center justify-between border-b border-zinc-100 py-5 last:border-0 dark:border-zinc-800/60">
      <div>
        <p className="text-sm font-medium text-zinc-900 dark:text-zinc-50">{title}</p>
        <p className="mt-1 text-xs text-zinc-400 dark:text-zinc-500">{description}</p>
      </div>
      <Switch checked={checked} onChange={onChange} label={title} />
    </div>
  )
}

function readFileAsDataUrl(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve(String(reader.result))
    reader.onerror = () => reject(new Error('读取文件失败'))
    reader.readAsDataURL(file)
  })
}
