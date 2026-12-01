import { memo, useCallback, useEffect, useMemo, useRef, useState, type MouseEvent as ReactMouseEvent } from 'react'
import { ArrowRight, Disc3, Lock, Pin, Users } from 'lucide-react'
import { AnimatePresence, motion, useReducedMotion } from 'motion/react'
import type { RoomListItem } from '@music-together/shared'
import { LobbyAvatarStack } from '@/components/Lobby/LobbyAvatarStack'
import { OdometerNumber } from '@/components/ui/odometer-number'
import { getDirectCoverUrl, getProxiedCoverUrl } from '@/lib/cover'
import { fetchLobbyLyrics, findActiveLyricIndex, type LobbyLyricLine } from '@/lib/lobbyLyrics'
import { cn } from '@/lib/utils'

export type RoomCardTier = 'lead' | 'active' | 'idle'

interface RoomCardProps {
  room: RoomListItem
  index: number
  tier: RoomCardTier
  onClick: (room: RoomListItem, origin?: { x: number; y: number }) => void
  featured?: boolean
}

interface RoomCoverImageProps {
  candidates: string[]
  title: string
  size: number
  onLoadedUrl: (url: string | null) => void
}

function RoomCoverImage({ candidates, title, size, onLoadedUrl }: RoomCoverImageProps) {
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
        width={size}
        height={size}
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

function formatDurationClock(seconds: number): string {
  const safe = Math.max(0, Math.floor(seconds))
  const mins = Math.floor(safe / 60)
  const secs = safe % 60
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`
}

export const RoomCard = memo(function RoomCard({
  room,
  index,
  tier,
  onClick,
  featured = false,
}: RoomCardProps) {
  const prefersReducedMotion = Boolean(useReducedMotion())
  const hasTrack = Boolean(room.currentTrackTitle)
  const isLead = tier === 'lead'
  const isIdle = tier === 'idle'
  const [ambientCover, setAmbientCover] = useState<{ key: string; url: string } | null>(null)
  const [userPulse, setUserPulse] = useState(false)
  const prevUserCountRef = useRef(room.userCount)

  // Live playback clock for progress hairline, artist duration line, and lead lyric quote
  const duration = typeof room.currentTrackDuration === 'number' && room.currentTrackDuration > 0 ? room.currentTrackDuration : 0
  const clockRunning = hasTrack && Boolean(room.isPlaying) && !prefersReducedMotion
  const clockSample = useMemo(
    () => ({ roomId: room.id, title: room.currentTrackTitle, base: room.currentPlayTime ?? 0, clockRunning, duration }),
    [room.id, room.currentTrackTitle, room.currentPlayTime, clockRunning, duration],
  )
  const [clockTick, setClockTick] = useState<{ sample: typeof clockSample; time: number } | null>(null)
  const livePlayTime = clockTick?.sample === clockSample ? clockTick.time : clockSample.base

  useEffect(() => {
    if (!clockSample.clockRunning) return
    const anchoredAt = Date.now()
    const timer = window.setInterval(() => {
      const elapsed = (Date.now() - anchoredAt) / 1000
      const next = clockSample.base + elapsed
      const time = clockSample.duration > 0 ? Math.min(next, clockSample.duration) : next
      setClockTick({ sample: clockSample, time })
    }, 1000)
    return () => window.clearInterval(timer)
  }, [clockSample])

  // Lead card reuses cached lobby lyrics to display the live active lyric line
  const lyricSource = room.currentTrackSource ?? null
  const lyricId = room.currentTrackLyricId ?? null
  const lyricKey = isLead && hasTrack && lyricSource && lyricId ? `${lyricSource}:${lyricId}` : ''
  const [leadLyrics, setLeadLyrics] = useState<{ key: string; lines: LobbyLyricLine[] }>({ key: '', lines: [] })

  useEffect(() => {
    if (!lyricKey || !lyricSource || !lyricId || lyricSource === 'bilibili') return
    const controller = new AbortController()
    void fetchLobbyLyrics(lyricSource, lyricId, controller.signal).then((lines) => {
      if (!controller.signal.aborted) {
        setLeadLyrics({ key: lyricKey, lines })
      }
    })
    return () => controller.abort()
  }, [lyricId, lyricKey, lyricSource])

  const activeLeadLyric = useMemo(() => {
    if (!isLead || leadLyrics.key !== lyricKey || leadLyrics.lines.length === 0) return null
    const idx = findActiveLyricIndex(leadLyrics.lines, livePlayTime)
    return leadLyrics.lines[idx]?.text ?? null
  }, [isLead, leadLyrics.key, leadLyrics.lines, livePlayTime, lyricKey])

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

  const handleCardClick = useCallback(
    (event: ReactMouseEvent<HTMLButtonElement>) => {
      const rect = event.currentTarget.getBoundingClientRect()
      const x = event.clientX > 0 ? event.clientX : rect.left + rect.width / 2
      const y = event.clientY > 0 ? event.clientY : rect.top + rect.height / 2
      onClick(room, { x, y })
    },
    [onClick, room],
  )

  const songTitle = hasTrack ? room.currentTrackTitle! : '等待点歌'
  const artistMeta = useMemo(() => {
    if (!hasTrack) return '进去点第一首歌'
    const artist = room.currentTrackArtist?.trim() || '同步播放中'
    if (duration > 0) {
      return `${artist} · ${formatDurationClock(livePlayTime)} / ${formatDurationClock(duration)}`
    }
    return artist
  }, [duration, hasTrack, livePlayTime, room.currentTrackArtist])

  const progressPct = duration > 0 ? Math.max(0, Math.min(100, (livePlayTime / duration) * 100)) : 0
  const coverSize = isLead ? 84 : isIdle ? 40 : 54
  const hasAvatars = Boolean(room.memberPreviews && room.memberPreviews.length > 0)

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
      className={cn(
        'mt-room-card-perspective',
        isLead && 'hs-room-card-wrap--lead',
        isIdle && 'hs-room-card-wrap--idle',
      )}
    >
      <button
        type="button"
        onClick={handleCardClick}
        data-tier={tier}
        data-featured={featured ? 'true' : undefined}
        className={cn(
          'mt-card mt-room-card hs-room-card group relative flex h-full w-full justify-between overflow-hidden rounded-2xl p-4 text-left sm:p-5',
          isIdle ? 'flex-col gap-3 sm:flex-row sm:items-center sm:gap-4' : 'flex-col',
          'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/60 focus-visible:ring-offset-2 focus-visible:ring-offset-background',
        )}
      >
        {/* Ambient cover color bleed */}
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

        {/* Original glowing audio wave ribbon preserved for active rooms */}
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

        {/* Top content: Tier-scaled Vinyl artwork + Preview-synced room hierarchy */}
        <div className={cn('relative z-10 flex items-center', isIdle ? 'min-w-0 flex-1 gap-3' : isLead ? 'w-full gap-4 sm:gap-5' : 'w-full gap-3.5')}>
          <div
            className={cn(
              'mt-vinyl-stage shrink-0',
              isLead && '!h-[84px] !w-[96px]',
              isIdle && '!h-[40px] !w-[40px]',
              !isLead && !isIdle && '!h-[54px] !w-[62px]',
            )}
            data-has-track={hasTrack ? 'true' : 'false'}
          >
            {hasTrack && (
              <div
                aria-hidden="true"
                className={cn(
                  'mt-vinyl-disc',
                  isLead && '!h-[76px] !w-[76px] !left-[24px] !top-[4px]',
                  !isLead && !isIdle && '!h-[46px] !w-[46px] !left-[15px] !top-[4px]',
                )}
              >
                <div className="mt-vinyl-disc__spin" />
              </div>
            )}
            <div
              className={cn(
                'mt-vinyl-sleeve',
                isLead && '!h-[84px] !w-[84px] !rounded-2xl',
                isIdle && '!h-[40px] !w-[40px] !rounded-[9px]',
                !isLead && !isIdle && '!h-[54px] !w-[54px] !rounded-[11px]',
              )}
            >
              <AnimatePresence mode="wait" initial={false}>
                <motion.div
                  key={hasTrack && coverKey ? coverKey : `idle:${hasTrack ? 'track' : 'empty'}`}
                  initial={{ opacity: 0 }}
                  animate={{ opacity: 1 }}
                  exit={{ opacity: 0 }}
                  transition={{ duration: prefersReducedMotion ? 0.12 : 0.22, ease: [0.22, 1, 0.36, 1] }}
                  className="h-full w-full"
                >
                  {hasTrack && coverKey ? (
                    <RoomCoverImage
                      candidates={coverCandidates}
                      title={room.currentTrackTitle ?? room.name}
                      size={coverSize}
                      onLoadedUrl={handleCoverLoaded}
                    />
                  ) : (
                    <div className="flex h-full w-full items-center justify-center bg-secondary/45">
                      <Disc3
                        className={cn('h-5 w-5', hasTrack ? 'text-primary/70' : 'text-muted-foreground/35')}
                        aria-hidden="true"
                      />
                    </div>
                  )}
                </motion.div>
              </AnimatePresence>
            </div>
          </div>

          <div className="min-w-0 flex-1">
            <div className="flex items-center justify-between gap-2">
              <div className="flex min-w-0 items-center gap-2">
                {isLead && <span className="hs-lead-badge shrink-0">热门同听</span>}
                <h3 className="hs-card-title truncate text-foreground">{room.name}</h3>
              </div>
              <div className="hs-rc-badges">
                {room.permanent && <Pin className="hs-rc-pin h-3.5 w-3.5" aria-label="永久房间" />}
                {room.hasPassword && <Lock className="h-3.5 w-3.5 opacity-75" aria-label="密码保护" />}
              </div>
            </div>

            {/* Track title with inline 4-bar equalizer */}
            <div className={cn('relative overflow-hidden', isLead ? 'mt-1.5 h-[22px]' : 'mt-1 h-[19px]')}>
              <AnimatePresence mode="popLayout" initial={false}>
                <motion.div
                  key={songTitle}
                  initial={prefersReducedMotion ? false : { opacity: 0, y: 7 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={prefersReducedMotion ? { opacity: 0 } : { opacity: 0, y: -6 }}
                  transition={{ duration: 0.34, ease: [0.22, 1, 0.36, 1] }}
                  className="hs-rc-track-line"
                >
                  {hasTrack && (
                    <span
                      className="hs-rc-eq"
                      data-paused={String(room.isPlaying === false || prefersReducedMotion)}
                      aria-hidden="true"
                    >
                      <i />
                      <i />
                      <i />
                      <i />
                    </span>
                  )}
                  <span className="hs-rc-song" data-idle={String(!hasTrack)}>
                    {songTitle}
                  </span>
                </motion.div>
              </AnimatePresence>
            </div>

            {/* Artist + live playback clock (hidden on slim idle bar) */}
            {!isIdle && <p className="hs-rc-artist">{artistMeta}</p>}
          </div>
        </div>

        {/* Lead spotlight quote strip: live active lyric + up-next preview */}
        {isLead && hasTrack && (
          <div className="hs-lead-quote relative z-10 mt-4">
            <strong className="truncate font-semibold text-white">
              {activeLeadLyric
                ? `♪ ${activeLeadLyric}`
                : room.permanent
                  ? '♪ 永久听歌房 · 离线成员常驻'
                  : '♪ 服务端权威时间线实时同步中'}
            </strong>
            <span className="shrink-0 text-[11.5px] tabular-nums text-[var(--hs-fg-muted)]">
              {room.nextTrackTitle
                ? `下一首：${room.nextTrackTitle}`
                : room.isPlaying === false
                  ? '待机中'
                  : '同步播放中'}
            </span>
          </div>
        )}

        {/* Footer: stacked avatars + listener count + room code + enter cue */}
        <div
          className={cn(
            'hs-rc-foot relative z-10',
            isLead
              ? 'mt-4 w-full border-t border-white/10 pt-3'
              : isIdle
                ? 'w-full shrink-0 border-t border-white/[0.07] pt-2.5 sm:w-auto sm:gap-4 sm:border-t-0 sm:pt-0'
                : 'mt-3 w-full border-t border-white/[0.07] pt-2.5',
          )}
        >
          <div className="hs-rc-meta-left">
            {hasAvatars ? (
              <LobbyAvatarStack members={room.memberPreviews} />
            ) : (
              <Users className="h-3.5 w-3.5 shrink-0 opacity-70" aria-hidden="true" />
            )}
            <span className={cn('hs-rc-users', userPulse && 'mt-user-pill--pulse')}>
              <OdometerNumber value={room.userCount} reducedMotion={prefersReducedMotion} /> 人同听
            </span>
            <span className="hs-rc-code font-mono">#{room.id}</span>
          </div>

          {isLead ? (
            <span className="hs-enter-btn !min-h-[32px] !px-3.5 !text-xs">
              <span>{room.hasPassword ? '验证进入' : '进入同听'}</span>
              <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
            </span>
          ) : (
            <span className="hs-rc-enter">
              <span>{room.hasPassword ? '验证进入' : '进入同听'}</span>
              <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
            </span>
          )}
        </div>

        {/* Bottom 2px glowing accent playback progress hairline */}
        {hasTrack && duration > 0 && (
          <span className="hs-rc-progress" aria-hidden="true">
            <i style={{ width: `${progressPct.toFixed(1)}%` }} />
          </span>
        )}
      </button>
    </motion.div>
  )
})
