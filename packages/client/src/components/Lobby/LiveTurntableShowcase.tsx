import { memo, useCallback, useEffect, useMemo, useState } from 'react'
import { ArrowRight, ChevronLeft, ChevronRight, Disc3, Lock, Pin, Plus, Users } from 'lucide-react'
import { motion, useReducedMotion } from 'motion/react'
import type { RoomListItem } from '@music-together/shared'
import { OdometerNumber } from '@/components/ui/odometer-number'
import { getDirectCoverUrl, getProxiedCoverUrl } from '@/lib/cover'
import { triggerMicroSparks } from '@/lib/microSparks'
import { cn } from '@/lib/utils'

interface LiveTurntableShowcaseProps {
  rooms: RoomListItem[]
  isLoading: boolean
  onRoomClick: (room: RoomListItem) => void
  onCreateClick: () => void
}

const CRATE_SPRING = {
  type: 'spring' as const,
  stiffness: 340,
  damping: 23,
  mass: 0.88,
}

function selectFeaturedRooms(rooms: RoomListItem[]): RoomListItem[] {
  if (rooms.length === 0) return []
  const playing = rooms
    .filter((r) => Boolean(r.currentTrackTitle))
    .sort((a, b) => b.userCount - a.userCount)
  if (playing.length > 0) return playing.slice(0, 5)
  return [...rooms].sort((a, b) => b.userCount - a.userCount).slice(0, 5)
}

interface CrateCoverProps {
  rawCover?: string | null
  title: string
  onLoadedUrl?: (url: string | null) => void
}

function CrateCover({ rawCover, title, onLoadedUrl }: CrateCoverProps) {
  const candidates = useMemo(() => {
    const trimmed = rawCover?.trim()
    if (!trimmed) return []
    const direct = getDirectCoverUrl(trimmed)
    const proxied = getProxiedCoverUrl(direct)
    return direct === proxied ? [direct] : [direct, proxied]
  }, [rawCover])

  const [candidateIndex, setCandidateIndex] = useState(0)
  const [loadedUrl, setLoadedUrl] = useState<string | null>(null)
  const activeUrl = candidates[candidateIndex] ?? null

  useEffect(() => {
    if (!activeUrl) onLoadedUrl?.(null)
  }, [activeUrl, onLoadedUrl])

  if (!activeUrl) {
    return (
      <div className="flex h-full w-full items-center justify-center bg-secondary/55">
        <Disc3 className="h-7 w-7 text-muted-foreground/55" aria-hidden="true" />
      </div>
    )
  }

  return (
    <div className="relative h-full w-full bg-secondary/55">
      <div className="absolute inset-0 flex items-center justify-center">
        <Disc3 className="h-7 w-7 text-muted-foreground/35" aria-hidden="true" />
      </div>
      <img
        src={activeUrl}
        alt={title}
        decoding="async"
        referrerPolicy="no-referrer"
        draggable={false}
        onLoad={() => {
          setLoadedUrl(activeUrl)
          onLoadedUrl?.(activeUrl)
        }}
        onError={() => {
          setLoadedUrl(null)
          onLoadedUrl?.(null)
          setCandidateIndex((idx) => idx + 1)
        }}
        className={cn(
          'relative h-full w-full object-cover transition-opacity duration-300',
          loadedUrl === activeUrl ? 'opacity-100' : 'opacity-0',
        )}
      />
    </div>
  )
}

export const LiveTurntableShowcase = memo(function LiveTurntableShowcase({
  rooms,
  isLoading,
  onRoomClick,
  onCreateClick,
}: LiveTurntableShowcaseProps) {
  const prefersReducedMotion = Boolean(useReducedMotion())
  const [selectedRoomId, setSelectedRoomId] = useState<string | null>(null)
  const [isHovered, setIsHovered] = useState(false)
  const [loadedCovers, setLoadedCovers] = useState<Record<string, string | null>>({})

  const featuredRooms = useMemo(() => selectFeaturedRooms(rooms), [rooms])

  const activeIndex = useMemo(() => {
    if (featuredRooms.length === 0) return 0
    if (!selectedRoomId) return 0
    const found = featuredRooms.findIndex((r) => r.id === selectedRoomId)
    return found >= 0 ? found : 0
  }, [featuredRooms, selectedRoomId])

  const stepCrate = useCallback(
    (delta: 1 | -1) => {
      if (featuredRooms.length <= 1) return
      const nextIdx = (activeIndex + delta + featuredRooms.length) % featuredRooms.length
      const next = featuredRooms[nextIdx]
      if (next) setSelectedRoomId(next.id)
    },
    [activeIndex, featuredRooms],
  )

  // Gentle auto-flip when idle & multiple rooms exist.
  useEffect(() => {
    if (prefersReducedMotion || isHovered || featuredRooms.length <= 1) return
    const timer = window.setTimeout(() => {
      stepCrate(1)
    }, 7000)
    return () => window.clearTimeout(timer)
  }, [featuredRooms.length, isHovered, prefersReducedMotion, stepCrate])

  const visibleStack = useMemo(() => {
    const count = Math.min(featuredRooms.length, 3)
    const items: Array<{ room: RoomListItem; depth: number }> = []
    for (let depth = 0; depth < count; depth++) {
      const idx = (activeIndex + depth) % featuredRooms.length
      const room = featuredRooms[idx]
      if (room) items.push({ room, depth })
    }
    return items
  }, [activeIndex, featuredRooms])

  const registerCoverUrl = useCallback((coverKey: string, url: string | null) => {
    setLoadedCovers((prev) => {
      if (prev[coverKey] === url) return prev
      return { ...prev, [coverKey]: url }
    })
  }, [])

  if (isLoading) {
    return (
      <div className="flex w-full justify-start lg:justify-end">
        <div className="h-[196px] w-full max-w-[436px] animate-pulse rounded-[24px] border border-white/[0.08] bg-card/60 p-5" />
      </div>
    )
  }

  if (featuredRooms.length === 0) {
    return (
      <div className="flex w-full justify-start lg:justify-end">
        <motion.button
          type="button"
          onClick={(e) => {
            triggerMicroSparks(e.clientX, e.clientY, e.currentTarget)
            onCreateClick()
          }}
          whileHover={prefersReducedMotion ? undefined : { y: -3, scale: 1.015 }}
          whileTap={prefersReducedMotion ? undefined : { scaleX: 1.03, scaleY: 0.96 }}
          transition={CRATE_SPRING}
          className="mt-crate-card group relative flex h-[196px] w-full max-w-[436px] items-center gap-5 overflow-hidden rounded-[24px] p-5 text-left focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/60"
        >
          <div className="mt-crate-sleeve-unit relative z-10 shrink-0">
            <div aria-hidden="true" className="mt-crate-vinyl" data-playing="false">
              <div className="mt-crate-vinyl__spin">
                <span className="mt-crate-vinyl__label">
                  <span className="mt-crate-vinyl__hole" />
                </span>
              </div>
            </div>
            <div className="mt-crate-cover flex items-center justify-center bg-secondary/60">
              <Disc3 className="h-8 w-8 text-muted-foreground/55 transition-transform duration-500 group-hover:rotate-45" />
            </div>
          </div>
          <div className="relative z-10 min-w-0 flex-1">
            <p className="text-xs text-muted-foreground">暂无活跃房间</p>
            <p className="mt-1 text-base font-semibold tracking-tight text-foreground">建一个房间开始听歌</p>
            <span className="mt-crate-enter-pill mt-4 inline-flex items-center gap-1.5 rounded-full px-3.5 py-1.5 text-xs font-semibold">
              <Plus className="h-3.5 w-3.5" aria-hidden="true" />
              <span>创建房间</span>
              <ArrowRight className="mt-crate-enter-pill__arrow h-3.5 w-3.5" aria-hidden="true" />
            </span>
          </div>
        </motion.button>
      </div>
    )
  }

  return (
    <div
      className="flex w-full flex-col items-start lg:items-end"
      onPointerEnter={() => setIsHovered(true)}
      onPointerLeave={() => setIsHovered(false)}
      onFocusCapture={() => setIsHovered(true)}
      onBlurCapture={() => setIsHovered(false)}
    >
      {/* Stacked Physical Vinyl Crate */}
      <div className={cn('relative w-full max-w-[436px]', featuredRooms.length > 1 ? 'h-[210px] pt-3' : 'h-[196px]')}>
        {visibleStack.map(({ room, depth }) => {
          const isFront = depth === 0
          const hasTrack = Boolean(room.currentTrackTitle)
          const coverKey = `${room.id}:${room.currentTrackCover ?? ''}`
          const ambientUrl = isFront && hasTrack ? loadedCovers[coverKey] ?? null : null
          const targetX = depth * 12
          const targetY = -depth * 10
          const targetScale = 1 - depth * 0.048
          const targetOpacity = depth === 0 ? 1 : depth === 1 ? 0.56 : 0.26

          return (
            <motion.button
              key={room.id}
              type="button"
              onClick={(e) => {
                if (isFront) {
                  triggerMicroSparks(e.clientX, e.clientY, e.currentTarget)
                  onRoomClick(room)
                } else {
                  setSelectedRoomId(room.id)
                }
              }}
              initial={false}
              animate={{
                x: targetX,
                y: targetY,
                scale: targetScale,
                opacity: targetOpacity,
              }}
              whileHover={
                !prefersReducedMotion && isFront
                  ? { y: -4, scale: 1.015 }
                  : !prefersReducedMotion
                    ? { y: targetY - 3, opacity: Math.min(targetOpacity + 0.16, 0.85) }
                    : undefined
              }
              whileTap={
                !prefersReducedMotion && isFront
                  ? { scaleX: 1.03, scaleY: 0.96, y: 1 }
                  : undefined
              }
              transition={prefersReducedMotion ? { duration: 0.01 } : CRATE_SPRING}
              style={{ zIndex: 10 - depth }}
              aria-label={isFront ? `进入房间 ${room.name}` : `切换到房间 ${room.name}`}
              className={cn(
                'mt-crate-card group absolute inset-x-0 bottom-0 flex h-[196px] w-full items-center gap-5 overflow-hidden rounded-[24px] p-5 text-left',
                'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/60',
              )}
            >
              {/* Soft album-tinted surface cushion (reuses already-loaded cover image) */}
              {ambientUrl && (
                <>
                  <span
                    aria-hidden="true"
                    className="mt-crate-card__tint"
                    style={{ backgroundImage: `url("${ambientUrl}")` }}
                  />
                  <span aria-hidden="true" className="mt-crate-card__scrim" />
                </>
              )}

              {/* Left Sleeve + Clearly Visible Glossy Spinning Vinyl */}
              <div className="mt-crate-sleeve-unit relative z-10 shrink-0">
                <div
                  aria-hidden="true"
                  className="mt-crate-vinyl"
                  data-playing={isFront && hasTrack ? 'true' : 'false'}
                >
                  <div className="mt-crate-vinyl__spin">
                    <span className="mt-crate-vinyl__label">
                      <span className="mt-crate-vinyl__hole" />
                    </span>
                  </div>
                </div>
                <div className="mt-crate-cover">
                  <CrateCover
                    key={coverKey}
                    rawCover={hasTrack ? room.currentTrackCover : null}
                    title={room.currentTrackTitle ?? room.name}
                    onLoadedUrl={(url) => registerCoverUrl(coverKey, url)}
                  />
                </div>
              </div>

              {/* Right Track, Status Pill & Tactile Enter Pill */}
              <div className="relative z-10 flex h-full min-w-0 flex-1 flex-col justify-between py-0.5">
                <div className="min-w-0">
                  <div className="flex items-center gap-1.5 text-xs text-foreground/70">
                    {room.permanent && <Pin className="h-3 w-3 shrink-0 text-primary/80" aria-hidden="true" />}
                    <span className="truncate font-medium">{room.name}</span>
                    {room.userCount > 0 && (
                      <>
                        <span className="shrink-0 text-white/25">·</span>
                        <span className="inline-flex shrink-0 items-center gap-1 tabular-nums text-foreground/75">
                          <Users className="h-3 w-3 opacity-70" aria-hidden="true" />
                          <OdometerNumber value={room.userCount} reducedMotion={prefersReducedMotion} />
                        </span>
                      </>
                    )}
                  </div>

                  <p className="mt-1.5 truncate text-[17px] font-bold tracking-tight text-foreground sm:text-[18px]">
                    {room.currentTrackTitle || '等待点歌'}
                  </p>

                  <p className="mt-0.5 truncate text-[13px] text-foreground/65">
                    {room.currentTrackTitle ? room.currentTrackArtist || '正在播放' : '房间空闲中'}
                  </p>
                </div>

                {/* Live rhythm chip + tactile cushion Enter pill */}
                <div className="flex items-center justify-between gap-2">
                  <span className="inline-flex min-w-0 items-center gap-1.5 rounded-full border border-white/[0.1] bg-black/25 px-2.5 py-1 text-[11px] font-medium text-foreground/75 backdrop-blur-sm">
                    {hasTrack ? (
                      <>
                        <span className="flex h-2.5 items-end gap-[2px] text-primary" aria-hidden="true">
                          <i className="mt-crate-eq-bar" />
                          <i className="mt-crate-eq-bar" style={{ animationDelay: '160ms' }} />
                          <i className="mt-crate-eq-bar" style={{ animationDelay: '320ms' }} />
                        </span>
                        <span className="truncate font-mono text-[10.5px] opacity-80">#{room.id}</span>
                      </>
                    ) : (
                      <span className="truncate font-mono text-[10.5px] opacity-80">#{room.id}</span>
                    )}
                  </span>

                  <span className="mt-crate-enter-pill inline-flex shrink-0 items-center gap-1 rounded-full px-3.5 py-1.5 text-xs font-semibold">
                    {room.hasPassword && <Lock className="h-3 w-3 opacity-80" aria-hidden="true" />}
                    <span>{room.hasPassword ? '验证' : '进入'}</span>
                    <ArrowRight className="mt-crate-enter-pill__arrow h-3.5 w-3.5" aria-hidden="true" />
                  </span>
                </div>
              </div>
            </motion.button>
          )
        })}
      </div>

      {/* Minimalist Crate Navigation */}
      {featuredRooms.length > 1 && (
        <div className="mt-3 flex w-full max-w-[436px] items-center justify-between text-xs text-muted-foreground">
          <span className="tabular-nums">
            正在播放 · {activeIndex + 1} / {featuredRooms.length}
          </span>
          <div className="flex items-center gap-1.5">
            <button
              type="button"
              onClick={() => stepCrate(-1)}
              aria-label="上一张唱片"
              className="mt-bouncy-icon-btn inline-flex h-9 w-9 items-center justify-center rounded-xl border border-white/[0.1] bg-card/80 text-muted-foreground hover:border-white/22 hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/60 sm:h-8 sm:w-8"
            >
              <ChevronLeft className="h-4 w-4" />
            </button>
            <button
              type="button"
              onClick={() => stepCrate(1)}
              aria-label="下一张唱片"
              className="mt-bouncy-icon-btn inline-flex h-9 w-9 items-center justify-center rounded-xl border border-white/[0.1] bg-card/80 text-muted-foreground hover:border-white/22 hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/60 sm:h-8 sm:w-8"
            >
              <ChevronRight className="h-4 w-4" />
            </button>
          </div>
        </div>
      )}
    </div>
  )
})
