import { useEffect, useMemo, useRef, useState, type MouseEvent } from 'react'
import { Flame, Loader2, Music2, Plus, RefreshCw, X } from 'lucide-react'
import { motion, useReducedMotion } from 'motion/react'
import type { HotSongsSource, Track } from '@music-together/shared'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { Tooltip, TooltipContent, TooltipTrigger } from '@/components/ui/tooltip'
import { useHotSongs } from '@/hooks/useHotSongs'
import { launchFlyToQueue } from '@/lib/flyToQueue'
import { cn, trackKey } from '@/lib/utils'
import { useRoomStore } from '@/stores/roomStore'
import { toast } from 'sonner'

interface HotSongsPanelProps {
  roomId: string
  onAddTrack: (track: Track) => void
  onCollapse?: () => void
  className?: string
  enabled?: boolean
}

const EMPTY_QUEUE: Track[] = []
const SOURCE_STORAGE_KEY = 'music-together:hot-songs-source'
const SOURCE_ORDER: HotSongsSource[] = ['netease', 'tencent', 'kugou']
const SOURCE_LABELS: Record<HotSongsSource, string> = {
  netease: '网易',
  tencent: 'QQ',
  kugou: '酷狗',
}

function readStoredSource(): HotSongsSource {
  try {
    const value = localStorage.getItem(SOURCE_STORAGE_KEY)
    if (value === 'netease' || value === 'tencent' || value === 'kugou') return value
  } catch {
    // localStorage may be unavailable in private mode.
  }
  return 'netease'
}

function storeSource(source: HotSongsSource) {
  try {
    localStorage.setItem(SOURCE_STORAGE_KEY, source)
  } catch {
    // Keep the in-memory choice when localStorage is unavailable.
  }
}

export function HotSongsPanel({ roomId, onAddTrack, onCollapse, className, enabled = true }: HotSongsPanelProps) {
  const prefersReducedMotion = Boolean(useReducedMotion())
  const [source, setSource] = useState<HotSongsSource>(readStoredSource)
  const [pulsingKeys, setPulsingKeys] = useState<ReadonlySet<string>>(() => new Set())
  const pulseTimersRef = useRef<Map<string, number>>(new Map())
  const { tracks, name, loading, loadingMore, hasMore, error, refresh, loadMore } = useHotSongs(
    roomId,
    source,
    30,
    enabled,
  )
  const queue = useRoomStore((state) => state.room?.queue ?? EMPTY_QUEUE)
  const queueKeys = useMemo(() => new Set(queue.map(trackKey)), [queue])

  useEffect(() => {
    const timers = pulseTimersRef.current
    return () => {
      for (const id of timers.values()) window.clearTimeout(id)
      timers.clear()
    }
  }, [])

  const handleSourceChange = (value: string) => {
    const nextSource = value as HotSongsSource
    setSource(nextSource)
    storeSource(nextSource)
  }

  const handleAdd = (track: Track, originEl?: HTMLElement | null) => {
    const key = trackKey(track)
    if (queueKeys.has(key)) {
      toast.info(`「${track.title}」已在队列中`)
      return
    }
    if (originEl) launchFlyToQueue(originEl, track.thumbnailCover || track.cover)
    if (!prefersReducedMotion) {
      setPulsingKeys((prev) => new Set(prev).add(key))
      const existing = pulseTimersRef.current.get(key)
      if (existing !== undefined) window.clearTimeout(existing)
      const timer = window.setTimeout(() => {
        pulseTimersRef.current.delete(key)
        setPulsingKeys((prev) => {
          const next = new Set(prev)
          next.delete(key)
          return next
        })
      }, 650)
      pulseTimersRef.current.set(key, timer)
    }
    onAddTrack(track)
    toast.success(`已提交「${track.title}」`)
  }

  return (
    <section className={cn('mt-card flex h-full min-h-0 flex-col overflow-hidden rounded-2xl', className)}>
      <div className="flex shrink-0 items-center justify-between border-b border-white/[0.06] px-3 py-2.5">
        <div className="flex min-w-0 items-center gap-2">
          <Flame className="h-4 w-4 shrink-0 text-orange-400" />
          <h2 className="truncate text-sm font-semibold">{name}</h2>
        </div>
        <div className="flex items-center gap-0.5">
          <Tooltip>
            <TooltipTrigger asChild>
              <Button
                variant="ghost"
                size="icon"
                className="h-8 w-8 rounded-full"
                onClick={refresh}
                disabled={loading}
                aria-label="刷新热歌榜"
              >
                <RefreshCw className={cn('h-3.5 w-3.5', loading && 'animate-spin')} />
              </Button>
            </TooltipTrigger>
            <TooltipContent>刷新热歌榜</TooltipContent>
          </Tooltip>
          {onCollapse && (
            <Tooltip>
              <TooltipTrigger asChild>
                <Button
                  variant="ghost"
                  size="icon"
                  className="h-8 w-8 rounded-full"
                  onClick={onCollapse}
                  aria-label="收起热歌榜"
                >
                  <X className="h-3.5 w-3.5" />
                </Button>
              </TooltipTrigger>
              <TooltipContent>收起热歌榜</TooltipContent>
            </Tooltip>
          )}
        </div>
      </div>

      <Tabs
        value={source}
        onValueChange={handleSourceChange}
        className="shrink-0 gap-0 border-b border-white/[0.06] px-2 py-2"
      >
        <TabsList className="grid w-full grid-cols-3 bg-white/[0.05]">
          {SOURCE_ORDER.map((item) => {
            const active = source === item
            return (
              <TabsTrigger
                key={item}
                value={item}
                className="relative z-10 text-xs data-[state=active]:bg-transparent data-[state=active]:shadow-none"
              >
                {active && (
                  <motion.span
                    layoutId="hot-songs-source-pill"
                    aria-hidden="true"
                    transition={
                      prefersReducedMotion
                        ? { duration: 0 }
                        : { type: 'spring', stiffness: 420, damping: 32, mass: 0.7 }
                    }
                    className="pointer-events-none absolute inset-0 rounded-md border border-primary/25 bg-primary/15 shadow-sm"
                  />
                )}
                <span className="relative z-10">{SOURCE_LABELS[item]}</span>
              </TabsTrigger>
            )
          })}
        </TabsList>
      </Tabs>

      <div
        className="mt-scroll-feather min-h-0 flex-1 overflow-y-auto px-2 py-3"
        onScroll={(event) => {
          const target = event.currentTarget
          if (!error && target.scrollHeight - target.scrollTop - target.clientHeight < 160) loadMore()
        }}
      >
        {loading && tracks.length === 0 && (
          <div className="space-y-2 p-1">
            {Array.from({ length: 8 }, (_, index) => (
              <div className="flex items-center gap-2" key={index}>
                <Skeleton className="h-5 w-5 rounded-md" />
                <Skeleton className="h-10 w-10 rounded-lg" />
                <div className="min-w-0 flex-1 space-y-1.5">
                  <Skeleton className="h-3 w-4/5" />
                  <Skeleton className="h-2.5 w-3/5" />
                </div>
              </div>
            ))}
          </div>
        )}
        {error && tracks.length === 0 && <p className="p-4 text-center text-xs text-muted-foreground">{error}</p>}
        {!loading && !error && tracks.length === 0 && (
          <p className="p-4 text-center text-xs text-muted-foreground">暂无热歌</p>
        )}
        <div key={source} className="space-y-1">
          {tracks.map((track, index) => {
            const key = trackKey(track)
            const added = queueKeys.has(key)
            const pulsing = pulsingKeys.has(key)
            const coverSrc = track.thumbnailCover || track.cover
            const cascade = !prefersReducedMotion && index < 12
            return (
              <div
                className={cn(
                  'mt-hot-song-row group relative flex min-h-14 items-center gap-2.5 overflow-hidden rounded-xl px-2 py-1.5',
                  cascade && 'mt-hot-row-cascade',
                )}
                style={cascade ? { animationDelay: `${index * 22}ms` } : undefined}
                key={`${track.source}:${track.sourceId}`}
                onDoubleClick={(event: MouseEvent<HTMLDivElement>) => handleAdd(track, event.currentTarget)}
              >
                {/* Hover ambient cover bleed (reuses cached thumbnail URL, desktop fine pointer only) */}
                {coverSrc && (
                  <div
                    aria-hidden="true"
                    className="mt-hot-row-bleed"
                    style={{ backgroundImage: `url("${coverSrc}")` }}
                  />
                )}

                <span
                  className={cn(
                    'mt-rank-badge relative z-10',
                    index === 0 && 'mt-rank-badge--1',
                    index === 1 && 'mt-rank-badge--2',
                    index === 2 && 'mt-rank-badge--3',
                    index > 2 && 'text-muted-foreground/65',
                  )}
                >
                  {index + 1}
                </span>

                <div className="mt-hot-cover-wrap relative z-10 h-10 w-10 shrink-0">
                  {coverSrc && (
                    <div
                      aria-hidden="true"
                      className="mt-hot-cover-glow"
                      style={{ backgroundImage: `url("${coverSrc}")` }}
                    />
                  )}
                  {pulsing && <span aria-hidden="true" className="mt-hot-cover-ring" />}
                  {coverSrc ? (
                    <img
                      src={coverSrc}
                      alt=""
                      loading="lazy"
                      decoding="async"
                      className="mt-hot-cover-img relative z-10 h-10 w-10 rounded-lg border border-white/10 object-cover"
                      referrerPolicy="no-referrer"
                    />
                  ) : (
                    <div className="mt-hot-cover-img relative z-10 flex h-10 w-10 items-center justify-center rounded-lg border border-white/10 bg-muted/70">
                      <Music2 className="h-4 w-4 text-muted-foreground" />
                    </div>
                  )}
                </div>

                <div className="relative z-10 min-w-0 flex-1">
                  <p className="truncate text-xs font-medium text-foreground/92">{track.title}</p>
                  <p className="truncate text-[11px] text-muted-foreground/80">{track.artist.join(' / ')}</p>
                </div>

                <Tooltip>
                  <TooltipTrigger asChild>
                    <Button
                      variant="ghost"
                      size="icon"
                      className={cn(
                        'relative z-10 h-8 w-8 shrink-0 rounded-full border transition-all duration-200',
                        added
                          ? 'border-emerald-400/35 bg-emerald-400/12 text-emerald-400 hover:bg-emerald-400/12 hover:text-emerald-400'
                          : 'border-white/12 bg-white/[0.05] text-white/75 hover:scale-105 hover:border-primary/45 hover:bg-primary/20 hover:text-white active:scale-95',
                      )}
                      onClick={(event: MouseEvent<HTMLButtonElement>) => handleAdd(track, event.currentTarget)}
                      disabled={added}
                      aria-label={added ? '已在队列中' : '加入队列'}
                    >
                      {added ? (
                        <svg
                          className="h-3.5 w-3.5"
                          viewBox="0 0 24 24"
                          fill="none"
                          stroke="currentColor"
                          strokeWidth="2.5"
                          strokeLinecap="round"
                          strokeLinejoin="round"
                          aria-hidden="true"
                        >
                          <path className="mt-check-draw" d="M5 13l4 4L19 7" />
                        </svg>
                      ) : (
                        <Plus className="h-3.5 w-3.5" />
                      )}
                    </Button>
                  </TooltipTrigger>
                  <TooltipContent>{added ? '已在队列中' : '加入队列'}</TooltipContent>
                </Tooltip>
              </div>
            )
          })}
        </div>
        {loadingMore && (
          <div className="flex items-center justify-center gap-2 py-4 text-xs text-muted-foreground">
            <Loader2 className="h-3.5 w-3.5 animate-spin" />
            正在加载更多
          </div>
        )}
        {error && tracks.length > 0 && (
          <div className="flex flex-col items-center gap-2 py-4 text-center text-xs text-muted-foreground">
            <span>{error}</span>
            <Button variant="ghost" size="sm" onClick={loadMore} disabled={loadingMore}>
              重试加载
            </Button>
          </div>
        )}
        {!loading && !loadingMore && !error && tracks.length > 0 && !hasMore && (
          <p className="py-4 text-center text-xs text-muted-foreground">已加载全部 {tracks.length} 首</p>
        )}
      </div>
    </section>
  )
}
