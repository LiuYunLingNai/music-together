import { memo, useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { ArrowRight, Check, ChevronLeft, ChevronRight, Copy, Disc3, Lock, Pause, Play, Plus, Users } from 'lucide-react'
import { AnimatePresence, motion, useReducedMotion } from 'motion/react'
import type { HomeMusicMotif, RoomListItem } from '@music-together/shared'
import { OdometerNumber } from '@/components/ui/odometer-number'
import { LobbyAvatarStack } from '@/components/Lobby/LobbyAvatarStack'
import { getDirectCoverUrl, getProxiedCoverUrl } from '@/lib/cover'
import { fetchLobbyLyrics, findActiveLyricIndex, type LobbyLyricLine } from '@/lib/lobbyLyrics'
import { triggerMicroSparks } from '@/lib/microSparks'
import { toast } from 'sonner'

interface HomeMusicDeckProps {
  rooms: RoomListItem[]
  isLoading: boolean
  motif: HomeMusicMotif
  selectedRoomId: string | null
  onSelectRoomId: (roomId: string) => void
  onRoomClick: (room: RoomListItem, origin?: { x: number; y: number }) => void
  onCreateClick: () => void
}

const EMPTY_LOBBY_LYRICS: readonly LobbyLyricLine[] = []

const SPECTRUM_PROFILE = [
  0.28, 0.44, 0.66, 0.85, 0.72, 0.96, 0.88, 0.64, 0.92, 1.0,
  0.78, 0.9, 0.68, 0.84, 0.74, 0.56, 0.72, 0.52, 0.4, 0.26,
]

function selectFeaturedRooms(rooms: readonly RoomListItem[]): RoomListItem[] {
  const rankedRooms = [...rooms].sort((a, b) => b.userCount - a.userCount)
  const playingRooms = rankedRooms.filter((room) => Boolean(room.currentTrackTitle))
  return (playingRooms.length ? playingRooms : rankedRooms).slice(0, 6)
}

function DeckCoverImage({ rawCover, title }: { rawCover?: string | null; title: string }) {
  const candidates = useMemo(() => {
    const trimmed = rawCover?.trim()
    if (!trimmed) return []
    const direct = getDirectCoverUrl(trimmed)
    const proxied = getProxiedCoverUrl(direct)
    return direct === proxied ? [direct] : [direct, proxied]
  }, [rawCover])

  const [candidateIndex, setCandidateIndex] = useState(0)
  const activeUrl = candidates[candidateIndex] ?? null

  if (!activeUrl) {
    return <Disc3 className="h-6 w-6 text-white/45" aria-hidden="true" />
  }

  return (
    <img
      src={activeUrl}
      width={94}
      height={94}
      alt={title}
      decoding="async"
      referrerPolicy="no-referrer"
      draggable={false}
      onError={() => setCandidateIndex((idx) => idx + 1)}
    />
  )
}

const LYRIC_ROW_HEIGHT = 28

function classifyLyricLength(text: string): 'short' | 'medium' | 'long' | 'xlong' {
  let units = 0
  for (const ch of text) {
    units += ch.charCodeAt(0) > 255 ? 2 : 1
  }
  if (units <= 16) return 'short'
  if (units <= 34) return 'medium'
  if (units <= 50) return 'long'
  return 'xlong'
}

interface LiveLyricViewportProps {
  room: RoomListItem
  hasTrack: boolean
  songTitle: string
  songArtist: string
  paused: boolean
  reducedMotion: boolean
}

const LiveLyricViewport = memo(function LiveLyricViewport({
  room,
  hasTrack,
  songTitle,
  songArtist,
  paused,
  reducedMotion,
}: LiveLyricViewportProps) {
  const lyricSource = room.currentTrackSource ?? null
  const lyricId = room.currentTrackLyricId ?? null
  const lyricKey = hasTrack && lyricSource && lyricId ? `${lyricSource}:${lyricId}` : ''

  const [fetched, setFetched] = useState<{ key: string; lines: LobbyLyricLine[] }>({
    key: '',
    lines: [],
  })

  useEffect(() => {
    if (!lyricKey || !lyricSource || !lyricId || lyricSource === 'bilibili') return
    const controller = new AbortController()
    void fetchLobbyLyrics(lyricSource, lyricId, controller.signal).then((lines) => {
      if (!controller.signal.aborted) {
        setFetched({ key: lyricKey, lines })
      }
    })
    return () => controller.abort()
  }, [lyricId, lyricKey, lyricSource])

  const realLines = fetched.key === lyricKey ? fetched.lines : EMPTY_LOBBY_LYRICS
  const hasRealLyrics = realLines.length > 0

  const fallbackLines = useMemo(() => {
    const roomKind = `${room.permanent ? '永久听歌房' : '即时同听房'} · 房间号 #${room.id}`
    if (!hasTrack) {
      return [
        roomKind,
        '队列空闲中，进来点第一首歌',
        room.hasPassword ? '该房间已开启密码保护，点击验证加入' : '支持多平台点歌与实时同步播放',
      ]
    }
    return [
      roomKind,
      `正在同听《${songTitle}》`,
      `${songArtist} · 服务端实时同步`,
      room.hasPassword
        ? '该房间已开启密码保护，点击验证加入'
        : `${room.userCount} 位好友在线共享同一条播放进度`,
    ]
  }, [hasTrack, room.hasPassword, room.id, room.permanent, room.userCount, songArtist, songTitle])

  const displayLines = useMemo(
    () => (hasRealLyrics ? realLines.map((line) => line.text) : fallbackLines),
    [fallbackLines, hasRealLyrics, realLines],
  )

  const initialIndex = useMemo(() => {
    if (hasRealLyrics) {
      return findActiveLyricIndex(realLines, room.currentPlayTime ?? 0)
    }
    return 1
  }, [hasRealLyrics, realLines, room.currentPlayTime])

  const syncPoint = useMemo(
    () => ({ roomId: room.id, lyricKey, baseTime: room.currentPlayTime ?? 0, initialIndex }),
    [room.id, lyricKey, room.currentPlayTime, initialIndex],
  )
  const [lyricTick, setLyricTick] = useState<{ syncPoint: typeof syncPoint; index: number } | null>(null)
  const activeIndex = lyricTick?.syncPoint === syncPoint ? lyricTick.index : initialIndex
  const anchoredAtRef = useRef(0)

  useEffect(() => {
    anchoredAtRef.current = Date.now()
  }, [syncPoint])

  useEffect(() => {
    if (paused || reducedMotion || !hasTrack || displayLines.length <= 1) return

    if (hasRealLyrics && room.isPlaying) {
      const duration = room.currentTrackDuration ?? 0
      const timer = window.setInterval(() => {
        const elapsed = (Date.now() - anchoredAtRef.current) / 1000
        let playTime = syncPoint.baseTime + elapsed
        if (duration > 0 && playTime > duration) {
          playTime = duration
        }
        const nextIdx = findActiveLyricIndex(realLines, playTime)
        setLyricTick((prev) => {
          const previousIndex = prev?.syncPoint === syncPoint ? prev.index : syncPoint.initialIndex
          return previousIndex === nextIdx ? prev : { syncPoint, index: nextIdx }
        })
      }, 250)
      return () => window.clearInterval(timer)
    }

    const intervalMs = hasRealLyrics ? 3200 : 3400
    const timer = window.setInterval(() => {
      setLyricTick((prev) => {
        const previousIndex = prev?.syncPoint === syncPoint ? prev.index : syncPoint.initialIndex
        return { syncPoint, index: (previousIndex + 1) % displayLines.length }
      })
    }, intervalMs)
    return () => window.clearInterval(timer)
  }, [displayLines.length, hasRealLyrics, hasTrack, paused, realLines, reducedMotion, room.currentTrackDuration, room.isPlaying, syncPoint])

  const clampedIndex = Math.max(0, Math.min(activeIndex, Math.max(0, displayLines.length - 1)))
  const offsetY = (1 - clampedIndex) * LYRIC_ROW_HEIGHT

  return (
    <div
      className="hs-lounge-box"
      aria-live="off"
      aria-label={hasRealLyrics ? '同步歌词滚动预览' : '房间播放状态'}
    >
      <div className="hs-lyric-viewport">
        <div
          className="hs-lyric-track"
          style={{ transform: `translate3d(0, ${offsetY}px, 0)` }}
        >
          {displayLines.map((line, idx) => {
            const dist = Math.abs(idx - clampedIndex)
            const state = dist === 0 ? 'active' : dist === 1 ? 'near' : 'far'
            const lenBucket = classifyLyricLength(line)
            return (
              <div
                key={idx}
                className="hs-lyric-line"
                data-state={state}
                data-len={lenBucket}
                title={line}
              >
                <span className="block w-full truncate">{line}</span>
              </div>
            )
          })}
        </div>
      </div>
    </div>
  )
})

export const HomeMusicDeck = memo(function HomeMusicDeck({
  rooms,
  isLoading,
  motif,
  selectedRoomId,
  onSelectRoomId,
  onRoomClick,
  onCreateClick,
}: HomeMusicDeckProps) {
  const prefersReducedMotion = Boolean(useReducedMotion())
  const [animPaused, setAnimPaused] = useState(prefersReducedMotion)
  const [changing, setChanging] = useState(false)
  const [switchDir, setSwitchDir] = useState<1 | -1>(1)
  const [copiedId, setCopiedId] = useState<string | null>(null)
  const [isHovered, setIsHovered] = useState(false)

  const deckRef = useRef<HTMLElement | null>(null)
  const shockwaveRef = useRef<HTMLSpanElement | null>(null)
  const activeAnimsRef = useRef<Animation[]>([])
  const tonearmTimerRef = useRef<number | null>(null)
  const copyTimerRef = useRef<number | null>(null)

  const featuredRooms = useMemo(() => selectFeaturedRooms(rooms), [rooms])

  const activeIndex = useMemo(() => {
    if (featuredRooms.length === 0) return 0
    if (!selectedRoomId) return 0
    const found = featuredRooms.findIndex((r) => r.id === selectedRoomId)
    return found >= 0 ? found : 0
  }, [featuredRooms, selectedRoomId])

  const currentRoom = featuredRooms[activeIndex] ?? null
  const nextRoom = featuredRooms.length > 1 ? featuredRooms[(activeIndex + 1) % featuredRooms.length] ?? null : null

  const triggerDeckFlourish = useCallback(() => {
    activeAnimsRef.current.forEach((anim) => anim.cancel())
    activeAnimsRef.current = []

    if (prefersReducedMotion) return
    const easeOut = 'cubic-bezier(0.22, 1, 0.36, 1)'

    const wave = shockwaveRef.current
    if (wave && typeof wave.animate === 'function') {
      activeAnimsRef.current.push(
        wave.animate(
          [
            { opacity: 0.48, transform: 'scale(0.985)' },
            { opacity: 0, transform: 'scale(1.03)' },
          ],
          { duration: 360, easing: easeOut },
        ),
      )
    }

    if (motif === 't1') {
      setChanging(true)
      if (tonearmTimerRef.current) window.clearTimeout(tonearmTimerRef.current)
      tonearmTimerRef.current = window.setTimeout(() => setChanging(false), 180)
    }
  }, [motif, prefersReducedMotion])

  const stepRoom = useCallback(
    (delta: 1 | -1) => {
      if (featuredRooms.length <= 1) return
      const nextIdx = (activeIndex + delta + featuredRooms.length) % featuredRooms.length
      const next = featuredRooms[nextIdx]
      if (!next) return
      setSwitchDir(delta)
      onSelectRoomId(next.id)
      triggerDeckFlourish()
    },
    [activeIndex, featuredRooms, onSelectRoomId, triggerDeckFlourish],
  )

  useEffect(() => {
    if (prefersReducedMotion || animPaused || isHovered || featuredRooms.length <= 1) return
    const timer = window.setTimeout(() => {
      stepRoom(1)
    }, 8000)
    return () => window.clearTimeout(timer)
  }, [animPaused, featuredRooms.length, isHovered, prefersReducedMotion, stepRoom])

  useEffect(() => {
    return () => {
      if (tonearmTimerRef.current) window.clearTimeout(tonearmTimerRef.current)
      if (copyTimerRef.current) window.clearTimeout(copyTimerRef.current)
      activeAnimsRef.current.forEach((anim) => anim.cancel())
    }
  }, [])

  const handleCopyCode = useCallback((roomId: string) => {
    const onDone = () => {
      setCopiedId(roomId)
      if (copyTimerRef.current) window.clearTimeout(copyTimerRef.current)
      copyTimerRef.current = window.setTimeout(() => setCopiedId(null), 1400)
      toast.success(`已复制房间号 #${roomId}`)
    }
    if (navigator.clipboard?.writeText) {
      void navigator.clipboard.writeText(roomId).then(onDone).catch(() => toast.info(`房间号 #${roomId}`))
    } else {
      toast.info(`房间号 #${roomId}`)
    }
  }, [])

  if (isLoading) {
    return (
      <div className="hs-deck-shell">
        <div className="hs-music-deck">
          <div className="flex items-center gap-4">
            <div className="h-20 w-20 shrink-0 animate-pulse rounded-xl bg-white/10" />
            <div className="flex-1 space-y-2.5">
              <div className="h-3 w-1/2 animate-pulse rounded bg-white/10" />
              <div className="h-4 w-4/5 animate-pulse rounded bg-white/15" />
              <div className="h-3 w-3/5 animate-pulse rounded bg-white/10" />
            </div>
          </div>
        </div>
      </div>
    )
  }

  if (!currentRoom) {
    return (
      <div className="hs-deck-shell">
        <article className="hs-music-deck" data-idle="true" aria-label="暂无播放中的音乐房间">
          <div className="flex items-center justify-between gap-4 py-3">
            <div className="flex min-w-0 items-center gap-3">
              <div className="grid h-11 w-11 shrink-0 place-items-center rounded-xl border border-white/15 bg-white/[0.06]">
                <Disc3 className="h-5 w-5 text-white/70" aria-hidden="true" />
              </div>
              <div className="min-w-0">
                <p className="text-sm font-semibold text-white">暂无播放中的房间</p>
                <p className="mt-0.5 text-xs text-white/65">建一间听歌房放第一首歌</p>
              </div>
            </div>
            <button
              type="button"
              onClick={(e) => {
                triggerMicroSparks(e.clientX, e.clientY, e.currentTarget)
                onCreateClick()
              }}
              className="hs-enter-btn shrink-0"
            >
              <Plus className="h-3.5 w-3.5" aria-hidden="true" />
              <span>创建房间</span>
            </button>
          </div>
        </article>
      </div>
    )
  }

  const hasTrack = Boolean(currentRoom.currentTrackTitle)
  const songTitle = hasTrack ? currentRoom.currentTrackTitle! : '等待点歌'
  const songArtist = hasTrack ? currentRoom.currentTrackArtist || '正在同步播放' : '房间空闲中，进入即可点第一首歌'
  const coverKey = `${currentRoom.id}:${currentRoom.currentTrackCover ?? ''}`

  const swapTransition = prefersReducedMotion
    ? { duration: 0.14, ease: 'easeOut' as const }
    : { duration: 0.22, ease: [0.22, 1, 0.36, 1] as const }
  const swapInitial = prefersReducedMotion
    ? { opacity: 0 }
    : { opacity: 0, x: switchDir * 12, scale: 0.992 }
  const swapExit = prefersReducedMotion
    ? { opacity: 0 }
    : { opacity: 0, x: switchDir * -10, scale: 0.994 }

  return (
    <div
      className="hs-deck-shell"
      onPointerEnter={() => setIsHovered(true)}
      onPointerLeave={() => setIsHovered(false)}
      onFocusCapture={() => setIsHovered(true)}
      onBlurCapture={() => setIsHovered(false)}
    >
      <article
        ref={deckRef}
        className="hs-music-deck"
        data-idle={String(!hasTrack)}
        data-paused={String(animPaused || prefersReducedMotion)}
        data-changing={String(changing)}
        aria-label="热门正在播放音乐房间"
      >
        <span ref={shockwaveRef} className="hs-deck-shockwave" aria-hidden="true" />

        {/* Shared Top Header */}
        <div className="hs-deck-top">
          <AnimatePresence mode="wait" initial={false}>
            <motion.div
              key={currentRoom.id}
              initial={prefersReducedMotion ? { opacity: 0 } : { opacity: 0, x: switchDir * 8 }}
              animate={{ opacity: 1, x: 0 }}
              exit={prefersReducedMotion ? { opacity: 0 } : { opacity: 0, x: switchDir * -8 }}
              transition={{ duration: prefersReducedMotion ? 0.12 : 0.18, ease: [0.22, 1, 0.36, 1] }}
              className="hs-deck-room-meta"
            >
              <span className="hs-lead-badge shrink-0">{hasTrack ? '热播房' : '空闲房'}</span>
              <span className="hs-deck-room-name">{currentRoom.name}</span>
              {motif === 't8' && (
                <span className="inline-flex shrink-0 items-center gap-1 text-[11px] tabular-nums text-white/70">
                  <Users className="h-3 w-3 opacity-75" aria-hidden="true" />
                  <OdometerNumber value={currentRoom.userCount} reducedMotion={prefersReducedMotion} />
                  <span>人</span>
                </span>
              )}
            </motion.div>
          </AnimatePresence>

          <div className="hs-deck-ctrls">
            {featuredRooms.length > 1 && (
              <>
                <span className="hs-deck-idx">
                  {activeIndex + 1} / {featuredRooms.length}
                </span>
                <button
                  type="button"
                  onClick={() => stepRoom(-1)}
                  className="hs-icon-btn"
                  title="上一个音乐房间"
                  aria-label="上一个音乐房间"
                >
                  <ChevronLeft className="h-3.5 w-3.5" />
                </button>
                <button
                  type="button"
                  onClick={() => stepRoom(1)}
                  className="hs-icon-btn"
                  title="下一个音乐房间"
                  aria-label="下一个音乐房间"
                >
                  <ChevronRight className="h-3.5 w-3.5" />
                </button>
              </>
            )}
            <button
              type="button"
              onClick={() => setAnimPaused((prev) => !prev)}
              disabled={!hasTrack || prefersReducedMotion}
              className="hs-icon-btn"
              title={animPaused ? '恢复动态动效' : '暂停动态动效'}
              aria-label={animPaused ? '恢复动态动效' : '暂停动态动效'}
              aria-pressed={animPaused}
            >
              {animPaused ? <Play className="h-3 w-3" /> : <Pause className="h-3 w-3" />}
            </button>
          </div>
        </div>

        {/* T4 keeps its persistent-DOM 3D Cover Flow gliding continuously while caption crossfades */}
        {motif === 't4' ? (
          <div className="mt-2.5">
            <div className="hs-cf-stage" aria-label="3D 房间专辑封面流">
              {featuredRooms.map((room, idx) => {
                const count = featuredRooms.length
                let diff = idx - activeIndex
                if (diff > count / 2) diff -= count
                if (diff < -count / 2) diff += count
                const pos =
                  diff === 0
                    ? 'center'
                    : diff === -1
                      ? 'left'
                      : diff === 1
                        ? 'right'
                        : diff < 0
                          ? 'far-left'
                          : 'far-right'
                return (
                  <button
                    key={room.id}
                    type="button"
                    data-pos={pos}
                    className="hs-cf-item"
                    aria-label={diff === 0 ? `进入房间 ${room.name}` : `切换至房间 ${room.name}`}
                    onClick={(e) => {
                      if (diff === 0) {
                        const rect = e.currentTarget.getBoundingClientRect()
                        onRoomClick(room, {
                          x: e.clientX || rect.left + rect.width / 2,
                          y: e.clientY || rect.top + rect.height / 2,
                        })
                      } else {
                        setSwitchDir(diff > 0 ? 1 : -1)
                        onSelectRoomId(room.id)
                        triggerDeckFlourish()
                      }
                    }}
                  >
                    <DeckCoverImage
                      key={`${room.id}:${room.currentTrackCover ?? ''}`}
                      rawCover={room.currentTrackTitle ? room.currentTrackCover : null}
                      title={room.currentTrackTitle || room.name}
                    />
                  </button>
                )
              })}
            </div>
            <AnimatePresence mode="wait" initial={false}>
              <motion.div
                key={currentRoom.id}
                initial={swapInitial}
                animate={{ opacity: 1, x: 0, scale: 1 }}
                exit={swapExit}
                transition={swapTransition}
                className="mt-2 text-center"
              >
                <h2 className="hs-track-title !block truncate !text-[15.5px]">{songTitle}</h2>
                <p className="hs-track-artist">{songArtist}</p>
              </motion.div>
            </AnimatePresence>
          </div>
        ) : (
          <AnimatePresence mode="wait" initial={false}>
            <motion.div
              key={`${motif}:${currentRoom.id}`}
              initial={swapInitial}
              animate={{ opacity: 1, x: 0, scale: 1 }}
              exit={swapExit}
              transition={swapTransition}
            >
              {/* T1: Turntable + Tonearm */}
              {motif === 't1' && (
                <div className="hs-t1-stage mt-3.5">
                  <div className="hs-turntable-bay" aria-hidden="true">
                    <span className="hs-platter-glow" />
                    <div className="hs-platter-rim">
                      <div className="hs-platter-vinyl">
                        <div className="hs-platter-art">
                          <DeckCoverImage key={coverKey} rawCover={hasTrack ? currentRoom.currentTrackCover : null} title={songTitle} />
                        </div>
                        <span className="hs-platter-spindle" />
                      </div>
                    </div>
                    <div className="hs-tonearm">
                      <div className="hs-tonearm-pivot" />
                      <div className="hs-tonearm-rod" />
                      <div className="hs-tonearm-head" />
                    </div>
                  </div>
                  <div className="hs-track-col">
                    <h2 className="hs-track-title">{songTitle}</h2>
                    <p className="hs-track-artist">{songArtist}</p>
                    <p className="mt-3 flex items-center gap-2 text-[11px] text-white/60">
                      {hasTrack && (
                        <span className="hs-mini-eq" aria-hidden="true">
                          <i />
                          <i />
                          <i />
                        </span>
                      )}
                      <span>{hasTrack ? '服务端权威时间线实时同步中' : '等待添加播放队列'}</span>
                    </p>
                  </div>
                </div>
              )}

              {/* T2: Radio Spectrum */}
              {motif === 't2' && (
                <div className="mt-3.5">
                  <div className="hs-t2-head">
                    <div className="hs-art-thumb">
                      <DeckCoverImage key={coverKey} rawCover={hasTrack ? currentRoom.currentTrackCover : null} title={songTitle} />
                    </div>
                    <div className="hs-track-col">
                      <h2 className="hs-track-title">{songTitle}</h2>
                      <p className="hs-track-artist">{songArtist}</p>
                    </div>
                  </div>
                  <div className="hs-spectrum-bay">
                    <div className="hs-spectrum-bars" aria-hidden="true">
                      {SPECTRUM_PROFILE.map((max, idx) => (
                        <i
                          key={idx}
                          style={
                            {
                              '--min': (max * 0.26).toFixed(2),
                              '--max': max.toFixed(2),
                              '--dur': `${0.75 + (idx % 5) * 0.14}s`,
                              '--del': `${idx * 55}ms`,
                            } as React.CSSProperties
                          }
                        />
                      ))}
                    </div>
                    <div className="mt-2 flex items-center justify-between gap-2 text-[11px] text-white/60">
                      <span className="truncate">
                        {nextRoom ? `下一间电台：${nextRoom.name}` : '单间同步电台'}
                      </span>
                      <span className="shrink-0 font-mono">#{currentRoom.id}</span>
                    </div>
                  </div>
                </div>
              )}

              {/* T3: Smoked Cassette */}
              {motif === 't3' && (
                <div className="mt-3.5">
                  <div className="hs-cassette-shell">
                    <div className="hs-cassette-head">
                      <div className="hs-art-thumb !h-12 !w-12 !rounded-[9px]">
                        <DeckCoverImage key={coverKey} rawCover={hasTrack ? currentRoom.currentTrackCover : null} title={songTitle} />
                      </div>
                      <div className="hs-track-col">
                        <h2 className="hs-track-title !text-[15.5px]">{songTitle}</h2>
                        <p className="hs-track-artist">{songArtist}</p>
                      </div>
                    </div>
                    <div className="hs-cassette-window" aria-hidden="true">
                      <div className="hs-tape-reel" />
                      <div className="flex-1 text-center font-mono text-[10.5px] text-white/60">
                        SIDE A · #{currentRoom.id}
                      </div>
                      <div className="hs-tape-reel" />
                    </div>
                  </div>
                </div>
              )}

              {/* T5: Translucent CD Player */}
              {motif === 't5' && (
                <div className="hs-t1-stage mt-3.5">
                  <div className="hs-cd-bay" aria-hidden="true">
                    <div className="hs-cd-disc">
                      <DeckCoverImage key={coverKey} rawCover={hasTrack ? currentRoom.currentTrackCover : null} title={songTitle} />
                    </div>
                    <span className="hs-cd-ring" />
                  </div>
                  <div className="hs-track-col">
                    <h2 className="hs-track-title">{songTitle}</h2>
                    <p className="hs-track-artist">{songArtist}</p>
                    <p className="mt-3 flex items-center gap-2 text-[11px] text-white/60">
                      {hasTrack && (
                        <span className="hs-mini-eq" aria-hidden="true">
                          <i />
                          <i />
                          <i />
                        </span>
                      )}
                      <span>{currentRoom.permanent ? '永久听歌房 · 离线成员常驻' : '实时同听房间'}</span>
                    </p>
                  </div>
                </div>
              )}

              {/* T6: Live Synchronized Lyrics Stage */}
              {motif === 't6' && (
                <div className="mt-3.5">
                  <div className="hs-t2-head">
                    <div className="hs-art-thumb !h-[52px] !w-[52px] !rounded-[10px]">
                      <DeckCoverImage key={coverKey} rawCover={hasTrack ? currentRoom.currentTrackCover : null} title={songTitle} />
                    </div>
                    <div className="hs-track-col">
                      <h2 className="hs-track-title !text-[16px]">{songTitle}</h2>
                      <p className="hs-track-artist">{songArtist}</p>
                    </div>
                  </div>
                  <LiveLyricViewport
                    room={currentRoom}
                    hasTrack={hasTrack}
                    songTitle={songTitle}
                    songArtist={songArtist}
                    paused={animPaused}
                    reducedMotion={prefersReducedMotion}
                  />
                </div>
              )}

              {/* T7: Dual Analog VU Meter */}
              {motif === 't7' && (
                <div className="mt-3.5">
                  <div className="hs-vu-grid" aria-hidden="true">
                    <div className="hs-vu-dial">
                      <div className="flex justify-between font-mono text-[9px] text-white/55">
                        <span>-20</span>
                        <span>-6</span>
                        <span>0</span>
                        <span className="font-bold text-rose-400">+3 L</span>
                      </div>
                      <div className="hs-vu-arc" />
                      <div className="hs-vu-needle left" />
                    </div>
                    <div className="hs-vu-dial">
                      <div className="flex justify-between font-mono text-[9px] text-white/55">
                        <span>-20</span>
                        <span>-6</span>
                        <span>0</span>
                        <span className="font-bold text-rose-400">+3 R</span>
                      </div>
                      <div className="hs-vu-arc" />
                      <div className="hs-vu-needle right" />
                    </div>
                  </div>
                  <div className="mt-2.5 flex items-center gap-3">
                    <div className="hs-art-thumb !h-12 !w-12 !rounded-[9px]">
                      <DeckCoverImage key={coverKey} rawCover={hasTrack ? currentRoom.currentTrackCover : null} title={songTitle} />
                    </div>
                    <div className="hs-track-col">
                      <h2 className="hs-track-title !text-[15.5px]">{songTitle}</h2>
                      <p className="hs-track-artist">{songArtist}</p>
                    </div>
                  </div>
                </div>
              )}

              {/* T8: Minimal Floating Listening Pill */}
              {motif === 't8' && (
                <div className="flex items-center gap-3">
                  <div className="hs-art-thumb !h-12 !w-12 !rounded-[10px]">
                    <DeckCoverImage key={coverKey} rawCover={hasTrack ? currentRoom.currentTrackCover : null} title={songTitle} />
                  </div>
                  <div className="hs-track-col">
                    <h2 className="hs-track-title !text-[15px]">{songTitle}</h2>
                    <p className="hs-track-artist">{songArtist}</p>
                  </div>
                  <button
                    type="button"
                    onClick={(e) => {
                      triggerMicroSparks(e.clientX, e.clientY, e.currentTarget)
                      const rect = e.currentTarget.getBoundingClientRect()
                      onRoomClick(currentRoom, {
                        x: e.clientX || rect.left + rect.width / 2,
                        y: e.clientY || rect.top + rect.height / 2,
                      })
                    }}
                    className="hs-enter-btn shrink-0"
                  >
                    {currentRoom.hasPassword && <Lock className="h-3 w-3" aria-hidden="true" />}
                    <span>{currentRoom.hasPassword ? '验证' : '同听'}</span>
                    <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                  </button>
                </div>
              )}
            </motion.div>
          </AnimatePresence>
        )}

        {/* Shared Footer (omitted in T8 minimal pill) */}
        {motif !== 't8' && (
          <div className="hs-deck-footer">
            <div className="flex min-w-0 flex-wrap items-center gap-2.5">
              <button
                type="button"
                onClick={() => handleCopyCode(currentRoom.id)}
                className="hs-code-btn font-mono"
                title="点击复制房间号"
                aria-label={`复制当前房间号 ${currentRoom.id}`}
              >
                <AnimatePresence mode="wait" initial={false}>
                  <motion.span
                    key={currentRoom.id}
                    initial={{ opacity: 0 }}
                    animate={{ opacity: 1 }}
                    exit={{ opacity: 0 }}
                    transition={{ duration: 0.14 }}
                  >
                    #{currentRoom.id}
                  </motion.span>
                </AnimatePresence>
                {copiedId === currentRoom.id ? (
                  <Check className="h-3 w-3 text-emerald-400" aria-hidden="true" />
                ) : (
                  <Copy className="h-3 w-3 opacity-70" aria-hidden="true" />
                )}
              </button>
              <span className="inline-flex shrink-0 items-center gap-1.5 text-[12px] tabular-nums text-white/75">
                {currentRoom.memberPreviews && currentRoom.memberPreviews.length > 0 ? (
                  <LobbyAvatarStack members={currentRoom.memberPreviews} />
                ) : (
                  <Users className="h-3.5 w-3.5 opacity-75" aria-hidden="true" />
                )}
                <OdometerNumber value={currentRoom.userCount} reducedMotion={prefersReducedMotion} />
                <span>人同听</span>
              </span>
            </div>

            <button
              type="button"
              onClick={(e) => {
                triggerMicroSparks(e.clientX, e.clientY, e.currentTarget)
                const rect = e.currentTarget.getBoundingClientRect()
                onRoomClick(currentRoom, {
                  x: e.clientX || rect.left + rect.width / 2,
                  y: e.clientY || rect.top + rect.height / 2,
                })
              }}
              className="hs-enter-btn"
            >
              {currentRoom.hasPassword && <Lock className="h-3 w-3" aria-hidden="true" />}
              <span>{currentRoom.hasPassword ? '验证并加入' : '立即加入同听'}</span>
              <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
            </button>
          </div>
        )}
      </article>
    </div>
  )
})
