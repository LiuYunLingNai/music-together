import { memo, useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { ArrowRight, Disc3, Lock, LockOpen, Music, Pin, Users } from 'lucide-react'
import { AnimatePresence, motion, useReducedMotion } from 'motion/react'
import type { RoomListItem } from '@music-together/shared'
import { OdometerNumber } from '@/components/ui/odometer-number'
import { getDirectCoverUrl, getProxiedCoverUrl } from '@/lib/cover'
import { cn } from '@/lib/utils'

interface RoomCardProps {
  room: RoomListItem
  index: number
  onClick: (room: RoomListItem) => void
}

interface RoomCoverImageProps {
  candidates: string[]
  title: string
  onLoadedUrl: (url: string | null) => void
}

function RoomCoverImage({ candidates, title, onLoadedUrl }: RoomCoverImageProps) {
  const [candidateIndex, setCandidateIndex] = useState(0)
  const [loadedUrl, setLoadedUrl] = useState<string | null>(null)
  const activeUrl = candidates[candidateIndex] ?? null

  useEffect(() => {
    if (!activeUrl) onLoadedUrl(null)
  }, [activeUrl, onLoadedUrl])

  if (!activeUrl) {
    return (
      <div className="flex h-full w-full items-center justify-center bg-secondary/45">
        <Disc3 className="h-5 w-5 text-muted-foreground/45" aria-hidden="true" />
      </div>
    )
  }

  return (
    <div className="relative h-full w-full bg-secondary/45">
      <div className="absolute inset-0 flex items-center justify-center">
        <Disc3 className="h-5 w-5 text-muted-foreground/35" aria-hidden="true" />
      </div>
      <img
        src={activeUrl}
        alt={title}
        loading="lazy"
        decoding="async"
        referrerPolicy="no-referrer"
        draggable={false}
        onLoad={() => {
          setLoadedUrl(activeUrl)
          onLoadedUrl(activeUrl)
        }}
        onError={() => {
          setLoadedUrl(null)
          onLoadedUrl(null)
          setCandidateIndex((index) => index + 1)
        }}
        className={cn(
          'relative h-full w-full object-cover transition-opacity duration-300',
          loadedUrl === activeUrl ? 'opacity-100' : 'opacity-0',
        )}
      />
    </div>
  )
}

export const RoomCard = memo(function RoomCard({ room, index, onClick }: RoomCardProps) {
  const prefersReducedMotion = Boolean(useReducedMotion())
  const hasTrack = Boolean(room.currentTrackTitle)
  const [ambientCover, setAmbientCover] = useState<{ key: string; url: string } | null>(null)
  const [userPulse, setUserPulse] = useState(false)
  const prevUserCountRef = useRef(room.userCount)

  const coverCandidates = useMemo(() => {
    const rawCover = room.currentTrackCover?.trim()
    if (!rawCover) return []
    const direct = getDirectCoverUrl(rawCover)
    const proxied = getProxiedCoverUrl(direct)
    return direct === proxied ? [direct] : [direct, proxied]
  }, [room.currentTrackCover])

  const coverKey = coverCandidates.join('|')
  const ambientCoverUrl = hasTrack && coverKey && ambientCover?.key === coverKey ? ambientCover.url : null
  const handleCoverLoaded = useCallback(
    (url: string | null) => {
      setAmbientCover(url ? { key: coverKey, url } : null)
    },
    [coverKey],
  )

  useEffect(() => {
    const previous = prevUserCountRef.current
    prevUserCountRef.current = room.userCount
    if (prefersReducedMotion || room.userCount <= previous) return

    const frame = requestAnimationFrame(() => setUserPulse(true))
    const timer = window.setTimeout(() => setUserPulse(false), 740)
    return () => {
      cancelAnimationFrame(frame)
      window.clearTimeout(timer)
    }
  }, [room.userCount, prefersReducedMotion])

  const trackLineText = room.currentTrackTitle
    ? `${room.currentTrackTitle}${room.currentTrackArtist ? ` - ${room.currentTrackArtist}` : ''}`
    : '空闲中 · 等待点歌'

  return (
    <motion.div
      layout={prefersReducedMotion ? false : 'position'}
      initial={prefersReducedMotion ? { opacity: 1 } : { opacity: 0, y: 18, scale: 0.98 }}
      animate={{ opacity: 1, y: 0, scale: 1 }}
      exit={prefersReducedMotion ? { opacity: 0 } : { opacity: 0, y: 10, scale: 0.96 }}
      transition={{
        duration: 0.36,
        delay: Math.min(index, 6) * 0.045,
        ease: [0.22, 1, 0.36, 1],
        layout: { type: 'spring', stiffness: 360, damping: 32 },
      }}
      className="mt-room-card-perspective"
    >
      <button
        type="button"
        onClick={() => onClick(room)}
        className={cn(
          'mt-card mt-room-card group relative flex w-full min-h-[126px] flex-col justify-between overflow-hidden rounded-2xl p-4 text-left sm:p-5',
          'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/60 focus-visible:ring-offset-2 focus-visible:ring-offset-background',
        )}
      >
        {/* Ambient cover color bleed (desktop only, reuses the cached cover URL) */}
        {hasTrack && ambientCoverUrl && (
          <>
            <div
              aria-hidden="true"
              className="mt-room-card__ambient"
              style={{ backgroundImage: `url("${ambientCoverUrl}")` }}
            />
            <div aria-hidden="true" className="mt-room-card__ambient-scrim" />
          </>
        )}

        {/* Flowing audio wave ribbon for active rooms */}
        {hasTrack && (
          <svg
            aria-hidden="true"
            className="mt-room-card__wave"
            viewBox="0 0 320 24"
            preserveAspectRatio="none"
          >
            <path
              className="mt-room-card__wave-path"
              d="M0 14 Q 20 6, 40 14 T 80 14 T 120 14 T 160 14 T 200 14 T 240 14 T 280 14 T 320 14 T 360 14 T 400 14 T 440 14 T 480 14"
            />
            <path
              className="mt-room-card__wave-path mt-room-card__wave-path--secondary"
              d="M0 18 Q 20 10, 40 18 T 80 18 T 120 18 T 160 18 T 200 18 T 240 18 T 280 18 T 320 18 T 360 18 T 400 18 T 440 18 T 480 18"
            />
          </svg>
        )}

        {/* Interactive light layers driven by RoomListSection rAF pointer tracking */}
        <div aria-hidden="true" className="mt-room-card__inner-glow" />
        <div aria-hidden="true" className="mt-room-card__glare" />
        <div aria-hidden="true" className="mt-room-card__border-glow" />

        {/* Top content: Vinyl peek artwork + Room info */}
        <div className="relative z-10 flex w-full items-start">
          <div className="mt-vinyl-stage" data-has-track={hasTrack ? 'true' : 'false'}>
            {hasTrack && (
              <div aria-hidden="true" className="mt-vinyl-disc">
                <div className="mt-vinyl-disc__spin" />
              </div>
            )}
            <div className="mt-vinyl-sleeve">
              {hasTrack && coverKey ? (
                <RoomCoverImage
                  key={coverKey}
                  candidates={coverCandidates}
                  title={room.currentTrackTitle ?? room.name}
                  onLoadedUrl={handleCoverLoaded}
                />
              ) : (
                <div className="flex h-full w-full items-center justify-center bg-secondary/45">
                  <Disc3
                    className={cn(
                      'h-5 w-5',
                      hasTrack ? 'text-primary/70' : 'text-muted-foreground/35',
                    )}
                    aria-hidden="true"
                  />
                </div>
              )}
            </div>
          </div>

          <div className="min-w-0 flex-1">
            <div className="flex items-start justify-between gap-2">
              <h3 className="truncate text-[15px] font-semibold tracking-tight text-foreground">{room.name}</h3>
              <div className="flex shrink-0 items-center gap-1.5 pt-0.5">
                {room.permanent && <Pin className="h-3.5 w-3.5 text-primary/75" aria-label="永久房间" />}
                {hasTrack && (
                  <div className="flex h-3 items-end gap-0.5" aria-hidden="true">
                    {[0, 1, 2].map((i) => (
                      <motion.div
                        key={i}
                        className="h-3 w-0.5 origin-bottom rounded-full bg-primary/65"
                        animate={prefersReducedMotion ? { scaleY: 0.66 } : { scaleY: [0.33, 1, 0.5, 0.85, 0.33] }}
                        transition={
                          prefersReducedMotion
                            ? undefined
                            : {
                                duration: 1.15,
                                repeat: Infinity,
                                delay: i * 0.16,
                                ease: 'easeInOut',
                              }
                        }
                      />
                    ))}
                  </div>
                )}
                {room.hasPassword ? (
                  <Lock className="h-3.5 w-3.5 text-muted-foreground/70" aria-label="密码保护" />
                ) : (
                  <LockOpen className="h-3.5 w-3.5 text-muted-foreground/40" aria-hidden="true" />
                )}
              </div>
            </div>

            {/* Track title / artist crossfade */}
            <div className="relative mt-1 h-[18px] overflow-hidden">
              <AnimatePresence mode="popLayout" initial={false}>
                <motion.p
                  key={trackLineText}
                  initial={prefersReducedMotion ? false : { opacity: 0, y: 7 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={prefersReducedMotion ? { opacity: 0 } : { opacity: 0, y: -6 }}
                  transition={{ duration: 0.36, ease: [0.22, 1, 0.36, 1] }}
                  className={cn(
                    'flex items-center gap-1.5 truncate text-xs leading-[18px]',
                    hasTrack ? 'text-muted-foreground' : 'text-muted-foreground/55',
                  )}
                >
                  {hasTrack && <Music className="h-3 w-3 shrink-0 text-primary" aria-hidden="true" />}
                  <span className="truncate">{trackLineText}</span>
                </motion.p>
              </AnimatePresence>
            </div>
          </div>
        </div>

        {/* Bottom row: Online count odometer + Hover enter swap */}
        <div className="relative z-10 mt-3.5 flex w-full items-center justify-between gap-2 text-xs text-muted-foreground">
          <span
            className={cn(
              'inline-flex items-center gap-1.5 rounded-full border border-white/10 bg-white/[0.04] px-2.5 py-0.5',
              userPulse && 'mt-user-pill--pulse',
            )}
          >
            <Users className="h-3 w-3 shrink-0" aria-hidden="true" />
            <OdometerNumber value={room.userCount} reducedMotion={prefersReducedMotion} />
          </span>

          <div className="mt-room-card__swap font-mono text-xs">
            <span className="mt-room-card__swap-idle text-muted-foreground/55">{room.id}</span>
            <span className="mt-room-card__swap-active font-sans text-xs font-medium" aria-hidden="true">
              {room.hasPassword ? '验证进入' : '进入房间'}
              <ArrowRight className="mt-room-card__swap-arrow h-3.5 w-3.5" />
            </span>
          </div>
        </div>
      </button>
    </motion.div>
  )
})
