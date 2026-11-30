import {
  Check,
  CircleUserRound,
  Copy,
  Download,
  Ellipsis,
  Flame,
  LogOut,
  MessageSquare,
  Music,
  Search,
  Settings,
  Share2,
  SlidersHorizontal,
  Sparkles,
  Users,
  Vote,
  WifiOff,
} from 'lucide-react'
import { useCallback, useEffect, useRef, useState, type CSSProperties, type ReactNode } from 'react'
import { EVENTS, type Track, type User, type VoteState } from '@music-together/shared'
import { useReducedMotion } from 'motion/react'
import { Button } from '@/components/ui/button'
import { OdometerNumber } from '@/components/ui/odometer-number'
import { LyricCalibration } from '@/components/Player/LyricCalibration'
import { MusicDownloadDialog } from '@/components/Player/MusicDownloadDialog'
import { RoomShareDialog } from '@/components/Room/RoomShareDialog'
import { useSocketEvent } from '@/hooks/useSocketEvent'
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { Tooltip, TooltipContent, TooltipTrigger } from '@/components/ui/tooltip'
import { getMedianRTT } from '@/lib/clockSync'
import { getProxiedCoverUrl } from '@/lib/cover'
import { resolveAvatarUrl } from '@/lib/profileApi'
import { subscribeResonance } from '@/lib/roomAtmosphere'
import { useRoomStore } from '@/stores/roomStore'
import { usePlayerStore } from '@/stores/playerStore'
import { useSocketContext } from '@/providers/socket-context'
import { toast } from 'sonner'

const EMPTY_USERS: User[] = []

interface DynamicIslandNotice {
  id: number
  kind: 'queue' | 'join' | 'play' | 'vote' | 'resonance'
  title: string
  subtitle: string
  cover?: string
  initial?: string
}

const DYNAMIC_ISLAND_DURATION_MS = 3200

interface RoomHeaderProps {
  onOpenSearch: () => void
  onOpenChat: () => void
  onOpenSettings: () => void
  onOpenPlayerSettings?: () => void
  onOpenAccounts: () => void
  onOpenMembers: () => void
  onOpenHotSongs: () => void
  onLeaveRoom: () => void
  chatUnreadCount: number
  /** Desktop stage switcher merged into the top-right floating island. */
  stageSwitcher?: ReactNode
  /** Gently submerge the floating header islands during uninterrupted playback. */
  submerged?: boolean
  /** Wake header when a Dynamic Island event arrives. */
  onDynamicEvent?: () => void
}

export function RoomHeader({
  onOpenSearch,
  onOpenChat,
  onOpenSettings,
  onOpenPlayerSettings,
  onOpenAccounts,
  onOpenMembers,
  onOpenHotSongs,
  onLeaveRoom,
  chatUnreadCount,
  stageSwitcher,
  submerged = false,
  onDynamicEvent,
}: RoomHeaderProps) {
  const roomName = useRoomStore((s) => s.room?.name)
  const roomId = useRoomStore((s) => s.room?.id)
  const users = useRoomStore((s) => s.room?.users ?? EMPTY_USERS)
  const currentUserId = useRoomStore((s) => s.currentUser?.id)
  const userCount = users.length
  const hasCurrentTrack = usePlayerStore((s) => Boolean(s.currentTrack))
  const currentRequestedBy = usePlayerStore((s) => s.currentTrack?.requestedBy)
  const prefersReducedMotion = Boolean(useReducedMotion())
  const { isConnected } = useSocketContext()
  const [downloadOpen, setDownloadOpen] = useState(false)
  const [shareOpen, setShareOpen] = useState(false)
  const [copiedId, setCopiedId] = useState(false)
  const [userRippleKey, setUserRippleKey] = useState(0)
  const [syncRippleKey, setSyncRippleKey] = useState(0)
  const [islandNotice, setIslandNotice] = useState<DynamicIslandNotice | null>(null)
  const prevUserCountRef = useRef(userCount)
  const copyTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null)
  const noticeTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null)
  const noticeHoverRef = useRef(false)
  const noticeSeqRef = useRef(0)
  const prevQueueIdsRef = useRef<Set<string> | null>(null)
  const prevPlayTrackIdRef = useRef<string | null>(usePlayerStore.getState().currentTrack?.id ?? null)

  const clearNoticeTimer = useCallback(() => {
    if (noticeTimerRef.current) {
      clearTimeout(noticeTimerRef.current)
      noticeTimerRef.current = null
    }
  }, [])

  const scheduleNoticeDismiss = useCallback(() => {
    clearNoticeTimer()
    noticeTimerRef.current = setTimeout(() => {
      noticeTimerRef.current = null
      if (!noticeHoverRef.current) setIslandNotice(null)
    }, DYNAMIC_ISLAND_DURATION_MS)
  }, [clearNoticeTimer])

  const pushDynamicNotice = useCallback(
    (payload: Omit<DynamicIslandNotice, 'id'>) => {
      onDynamicEvent?.()
      noticeSeqRef.current += 1
      setIslandNotice({ ...payload, id: noticeSeqRef.current })
      scheduleNoticeDismiss()
    },
    [onDynamicEvent, scheduleNoticeDismiss],
  )

  useEffect(() => {
    return () => {
      if (copyTimerRef.current) clearTimeout(copyTimerRef.current)
      clearNoticeTimer()
    }
  }, [clearNoticeTimer])

  // Seed initial queue IDs whenever the room changes so initial hydration never flashes Dynamic Island.
  useEffect(() => {
    const currentQueue = useRoomStore.getState().room?.queue ?? []
    prevQueueIdsRef.current = new Set(currentQueue.map((item) => item.id))
    prevPlayTrackIdRef.current = usePlayerStore.getState().currentTrack?.id ?? null
  }, [roomId])

  useEffect(() => {
    const previous = prevUserCountRef.current
    prevUserCountRef.current = userCount
    if (prefersReducedMotion || previous === 0 || userCount === previous) return
    const frame = requestAnimationFrame(() => setUserRippleKey((k) => k + 1))
    return () => cancelAnimationFrame(frame)
  }, [userCount, prefersReducedMotion])

  const handlePlayerPlay = useCallback(
    (data: { track: Track }) => {
      if (!prefersReducedMotion) setSyncRippleKey((k) => k + 1)
      const prevId = prevPlayTrackIdRef.current
      prevPlayTrackIdRef.current = data.track.id
      if (!prevId || prevId === data.track.id) return
      const artists = data.track.artist.filter(Boolean).join(' / ')
      pushDynamicNotice({
        kind: 'play',
        title: `正在播放 · ${data.track.title}`,
        subtitle: artists || '同步播放中',
        cover: data.track.cover ? getProxiedCoverUrl(data.track.cover) : undefined,
      })
    },
    [prefersReducedMotion, pushDynamicNotice],
  )

  const handlePlayerSeek = useCallback(() => {
    if (!prefersReducedMotion) setSyncRippleKey((k) => k + 1)
  }, [prefersReducedMotion])

  const handleQueueUpdated = useCallback(
    (data: { queue: Track[] }) => {
      const prevIds = prevQueueIdsRef.current
      const nextIds = new Set(data.queue.map((t) => t.id))
      prevQueueIdsRef.current = nextIds
      if (!prevIds) return
      const added = data.queue.filter((t) => !prevIds.has(t.id))
      if (added.length === 0) return
      const latest = added[added.length - 1]
      if (!latest) return
      pushDynamicNotice({
        kind: 'queue',
        title: added.length > 1 ? `已添加 ${added.length} 首歌曲` : `「${latest.title}」已加入队列`,
        subtitle: latest.requestedBy ? `由 ${latest.requestedBy} 点歌 · 队列共 ${data.queue.length} 首` : `队列共 ${data.queue.length} 首`,
        cover: latest.cover ? getProxiedCoverUrl(latest.cover) : undefined,
      })
    },
    [pushDynamicNotice],
  )

  const handleUserJoined = useCallback(
    (user: User) => {
      const myId = useRoomStore.getState().currentUser?.id
      if (myId && user.id === myId) return
      const count = useRoomStore.getState().room?.users.length ?? userCount + 1
      pushDynamicNotice({
        kind: 'join',
        title: `${user.nickname} 加入了房间`,
        subtitle: `当前 ${count} 人正在同步收听`,
        initial: user.nickname.trim().charAt(0).toUpperCase() || '?',
      })
    },
    [pushDynamicNotice, userCount],
  )

  const handleVoteStarted = useCallback(
    (vote: VoteState) => {
      pushDynamicNotice({
        kind: 'vote',
        title: `${vote.initiatorNickname} 发起了投票`,
        subtitle: `需 ${vote.requiredVotes} 票通过`,
      })
    },
    [pushDynamicNotice],
  )

  useSocketEvent(EVENTS.PLAYER_SEEK, handlePlayerSeek)
  useSocketEvent(EVENTS.PLAYER_PLAY, handlePlayerPlay)
  useSocketEvent(EVENTS.QUEUE_UPDATED, handleQueueUpdated)
  useSocketEvent(EVENTS.ROOM_USER_JOINED, handleUserJoined)
  useSocketEvent(EVENTS.VOTE_STARTED, handleVoteStarted)

  // #2 Chorus Resonance notice inside the center Dynamic Island
  useEffect(() => {
    return subscribeResonance((event) => {
      pushDynamicNotice({
        kind: 'resonance',
        title: event.participants >= 2 ? `全房同频共振 · ${event.participants} 人此刻心动` : '星光共鸣已点亮房间',
        subtitle: '此刻大家正沉浸在同一拍',
      })
    })
  }, [pushDynamicNotice])

  // Poll RTT from clockSync module every 3s
  const [rtt, setRtt] = useState(0)
  useEffect(() => {
    if (!isConnected) return
    const frame = requestAnimationFrame(() => setRtt(getMedianRTT()))
    const timer = setInterval(() => setRtt(getMedianRTT()), 3000)
    return () => {
      cancelAnimationFrame(frame)
      clearInterval(timer)
    }
  }, [isConnected])

  const displayedRtt = isConnected ? rtt : 0
  const dotClass = !isConnected
    ? 'bg-destructive animate-pulse'
    : displayedRtt < 100
      ? 'bg-emerald-400 shadow-[0_0_8px_rgba(52,211,153,0.75)]'
      : displayedRtt < 300
        ? 'bg-yellow-400 shadow-[0_0_8px_rgba(250,204,21,0.65)]'
        : 'bg-destructive shadow-[0_0_8px_rgba(239,68,68,0.65)]'

  const copyRoomLink = () => {
    if (roomId) {
      navigator.clipboard.writeText(window.location.href)
      toast.success('房间链接已复制')
      setCopiedId(true)
      if (copyTimerRef.current) clearTimeout(copyTimerRef.current)
      copyTimerRef.current = setTimeout(() => {
        setCopiedId(false)
        copyTimerRef.current = null
      }, 1500)
    }
  }

  return (
    <header
      data-submerged={submerged && !islandNotice ? 'true' : undefined}
      className="mt-room-header pointer-events-none absolute inset-x-0 top-0 z-30 px-3 pt-2.5 sm:px-4 sm:pt-3.5"
    >
      <div className="mx-auto flex max-w-[1560px] items-center justify-between gap-2 md:grid md:grid-cols-[minmax(0,1fr)_auto_minmax(0,1fr)] md:gap-3">
        {/* Left Island: Unified room identity pill */}
        <div className="flex min-w-0 items-center justify-start">
          <div
            data-floating-island=""
            data-island-magnetic="true"
            data-chroma-wave-target=""
            data-chroma-wave-order="0"
            style={{ '--mt-drop-delay': '30ms' } as CSSProperties}
            className="mt-floating-island mt-island-drop pointer-events-auto inline-flex max-w-full items-center gap-2 rounded-full py-1 pl-3 pr-2 text-xs"
          >
            <span aria-hidden="true" className="mt-island-chroma" />
            {/* Sync status dot + RTT tooltip */}
            <Tooltip>
              <TooltipTrigger asChild>
                <span
                  className="relative inline-flex h-4 items-center gap-1.5"
                  role="status"
                  aria-live="polite"
                  aria-label={isConnected ? `已连接 · 延迟 ${Math.round(displayedRtt)}ms` : '连接断开，正在重连'}
                >
                  {syncRippleKey > 0 && <span key={syncRippleKey} aria-hidden="true" className="mt-sync-ring" />}
                  {isConnected ? (
                    <span className={`h-2 w-2 shrink-0 rounded-full ${dotClass}`} />
                  ) : (
                    <WifiOff className="h-3.5 w-3.5 shrink-0 animate-pulse text-destructive" />
                  )}
                </span>
              </TooltipTrigger>
              <TooltipContent>
                {isConnected ? (
                  <span className="inline-flex items-center gap-1">
                    <span>已同步 ·</span>
                    <OdometerNumber value={Math.round(displayedRtt)} reducedMotion={prefersReducedMotion} />
                    <span>ms</span>
                  </span>
                ) : (
                  '连接断开，正在重连...'
                )}
              </TooltipContent>
            </Tooltip>

            {roomId && (
              <>
                <span
                  className="max-w-[110px] cursor-pointer truncate text-xs font-semibold text-foreground/95 active:opacity-70 sm:max-w-[160px] sm:cursor-default"
                  onClick={copyRoomLink}
                  title={roomName}
                >
                  {roomName}
                </span>

                <span className="hidden h-3.5 w-px bg-white/12 sm:inline-block" aria-hidden="true" />

                <Tooltip>
                  <TooltipTrigger asChild>
                    <button
                      type="button"
                      onClick={copyRoomLink}
                      aria-label="复制房间链接"
                      data-copied={copiedId ? 'true' : undefined}
                      className="mt-copy-id-btn hidden items-center gap-1 rounded-full px-1.5 py-0.5 font-mono text-[11px] text-white/55 transition-[background-color,color,transform] duration-200 hover:bg-white/8 hover:text-white active:scale-95 focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-primary sm:inline-flex"
                    >
                      <span>{roomId}</span>
                      {copiedId ? (
                        <Check className="mt-check-draw h-3 w-3 text-emerald-400" />
                      ) : (
                        <Copy className="h-3 w-3" />
                      )}
                    </button>
                  </TooltipTrigger>
                  <TooltipContent>{copiedId ? '已复制链接' : '复制房间链接'}</TooltipContent>
                </Tooltip>

                <span className="hidden h-3.5 w-px bg-white/12 sm:inline-block" aria-hidden="true" />

                <div className="mt-orbit-anchor relative hidden sm:inline-flex">
                  <button
                    type="button"
                    onClick={onOpenMembers}
                    aria-label="查看成员"
                    className="relative inline-flex items-center gap-1 rounded-full bg-white/[0.06] px-2 py-0.5 text-xs text-white/85 transition-colors hover:bg-white/12 focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-primary"
                  >
                    {userRippleKey > 0 && <span key={userRippleKey} aria-hidden="true" className="mt-sync-ring" />}
                    <Users className="h-3 w-3 text-primary" />
                    <OdometerNumber value={userCount} reducedMotion={prefersReducedMotion} />
                  </button>

                  {/* #3 Live Listener Orbit hover card */}
                  {users.length > 0 && (
                    <div className="mt-listener-orbit" role="region" aria-label="在线听众">
                      <div className="mb-2 flex items-center justify-between text-[11px] text-white/55">
                        <span className="font-semibold text-white/85">实时同频听众 ({userCount})</span>
                        <span>{isConnected ? `延迟 ${Math.round(displayedRtt)}ms` : '重连中'}</span>
                      </div>
                      <div className="flex flex-col gap-1.5">
                        {users.slice(0, 8).map((u) => {
                          const isRequester = Boolean(currentRequestedBy && currentRequestedBy === u.nickname)
                          const isSelf = u.id === currentUserId
                          const initial = u.nickname.trim().charAt(0).toUpperCase() || '?'
                          return (
                            <div
                              key={u.id}
                              className="flex items-center gap-2 rounded-xl border border-white/[0.06] bg-white/[0.03] px-2 py-1.5"
                            >
                              <span className="mt-orbit-avatar relative flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-primary/20 text-[11px] font-semibold text-primary">
                                {u.avatarUrl ? (
                                  <img
                                    src={resolveAvatarUrl(u.avatarUrl)}
                                    alt=""
                                    className="h-full w-full rounded-full object-cover"
                                  />
                                ) : (
                                  initial
                                )}
                              </span>
                              <div className="min-w-0 flex-1">
                                <div className="flex items-center gap-1.5">
                                  <span className="truncate text-xs font-medium text-white/90">
                                    {u.nickname}
                                    {isSelf ? '（你）' : ''}
                                  </span>
                                  {isRequester && (
                                    <span className="mt-requester-badge shrink-0 rounded-full px-1.5 py-0.5 text-[9.5px] font-semibold leading-none">
                                      本首点歌人
                                    </span>
                                  )}
                                </div>
                                <div className="truncate text-[10.5px] text-white/45">
                                  {[
                                    u.role === 'owner' ? '房主' : u.role === 'admin' ? '管理员' : null,
                                    u.client?.label ?? '同步收听中',
                                  ]
                                    .filter(Boolean)
                                    .join(' · ')}
                                </div>
                              </div>
                            </div>
                          )
                        })}
                        {users.length > 8 && (
                          <div className="pt-0.5 text-center text-[10.5px] text-white/45">
                            还有 {users.length - 8} 位听众 · 点击查看全部
                          </div>
                        )}
                      </div>
                    </div>
                  )}
                </div>
              </>
            )}
          </div>
        </div>

        {/* Center Island: Dynamic Island (Spotlight search pill <-> live room event morph) */}
        <div className="hidden items-center justify-center md:flex">
          <button
            type="button"
            onClick={() => {
              if (islandNotice) {
                clearNoticeTimer()
                setIslandNotice(null)
              }
              onOpenSearch()
            }}
            onPointerEnter={() => {
              noticeHoverRef.current = true
            }}
            onPointerLeave={() => {
              noticeHoverRef.current = false
              if (islandNotice) scheduleNoticeDismiss()
            }}
            aria-label={islandNotice ? `${islandNotice.title}，点击搜索点歌` : '搜索点歌'}
            data-floating-island=""
            data-island-magnetic="true"
            data-chroma-wave-target=""
            data-chroma-wave-order="1"
            data-mode={islandNotice ? 'event' : 'search'}
            data-resonance={islandNotice?.kind === 'resonance' ? 'true' : undefined}
            style={{ '--mt-drop-delay': '90ms' } as CSSProperties}
            className="mt-floating-island mt-island-drop mt-search-pill mt-dynamic-island group pointer-events-auto relative flex items-center justify-between gap-2 overflow-hidden rounded-full text-left text-xs text-white/55 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/60"
          >
            <span aria-hidden="true" className="mt-island-chroma" />

            <span className="mt-di-search flex w-full min-w-0 items-center justify-between gap-2 px-3.5">
              <span className="flex min-w-0 items-center gap-2">
                <Search className="mt-search-pill__icon h-3.5 w-3.5 shrink-0 text-primary" />
                <span className="truncate">搜索歌曲、歌手或链接点歌…</span>
              </span>
              <kbd className="mt-search-pill__kbd hidden shrink-0 rounded border border-white/12 bg-white/[0.06] px-1.5 py-0.5 font-mono text-[10px] text-white/45 lg:inline">
                Ctrl K
              </kbd>
            </span>

            <span className="mt-di-event flex items-center justify-between gap-2.5 px-2.5 pr-3.5" aria-live="polite">
              {islandNotice ? (
                <>
                  <span className="flex min-w-0 flex-1 items-center gap-2.5">
                    {islandNotice.cover ? (
                      <img
                        src={islandNotice.cover}
                        alt=""
                        referrerPolicy="no-referrer"
                        className="mt-di-thumb h-7 w-7 shrink-0 rounded-full object-cover shadow-md"
                      />
                    ) : (
                      <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-primary/20 text-[11px] font-semibold text-primary">
                        {islandNotice.kind === 'resonance' ? (
                          <Sparkles className="h-3.5 w-3.5 text-amber-300" />
                        ) : islandNotice.kind === 'vote' ? (
                          <Vote className="h-3.5 w-3.5" />
                        ) : islandNotice.initial ? (
                          islandNotice.initial
                        ) : (
                          <Music className="h-3.5 w-3.5" />
                        )}
                      </span>
                    )}
                    <span className="min-w-0 flex-1">
                      <span className="block truncate text-xs font-semibold text-white/95">{islandNotice.title}</span>
                      <span className="block truncate text-[10.5px] text-white/55">{islandNotice.subtitle}</span>
                    </span>
                  </span>
                  <span className="mt-queue-eq shrink-0" data-playing="true" aria-hidden="true">
                    <i />
                    <i />
                    <i />
                  </span>
                </>
              ) : null}
            </span>
          </button>
        </div>

        {/* Right Island: Merged stage switcher + unified action pill */}
        <div
          style={{ '--mt-drop-delay': '150ms' } as CSSProperties}
          className="mt-island-drop flex items-center justify-end gap-1.5 sm:gap-2"
        >
          {stageSwitcher ? <div className="pointer-events-auto hidden md:flex">{stageSwitcher}</div> : null}

          <div
            data-floating-island=""
            data-island-magnetic="true"
            data-chroma-wave-target=""
            data-chroma-wave-order="3"
            className="mt-floating-island pointer-events-auto flex items-center gap-0.5 rounded-full p-1"
          >
            <span aria-hidden="true" className="mt-island-chroma" />
            {/* Tablet hot songs button (when left edge panel isn't active yet) */}
            <Tooltip>
              <TooltipTrigger asChild>
                <Button
                  variant="ghost"
                  size="icon"
                  className="hidden h-7 w-7 rounded-full sm:flex lg:hidden"
                  onClick={onOpenHotSongs}
                  aria-label="热歌榜"
                >
                  <Flame className="h-3.5 w-3.5 text-orange-400" />
                </Button>
              </TooltipTrigger>
              <TooltipContent>热歌榜</TooltipContent>
            </Tooltip>

            {/* Mobile chat button */}
            <Tooltip>
              <TooltipTrigger asChild>
                <Button
                  variant="ghost"
                  size="icon"
                  className="relative h-8 w-8 min-h-11 min-w-11 rounded-full sm:hidden"
                  onClick={onOpenChat}
                  aria-label="聊天"
                >
                  <MessageSquare className="h-4 w-4" />
                  {chatUnreadCount > 0 && (
                    <span className="absolute right-1 top-1 flex min-w-4 items-center justify-center rounded-full bg-primary px-1 text-[10px] leading-4 text-primary-foreground">
                      {chatUnreadCount > 99 ? '99+' : chatUnreadCount}
                    </span>
                  )}
                </Button>
              </TooltipTrigger>
              <TooltipContent>聊天</TooltipContent>
            </Tooltip>

            {/* Narrow/mobile search button (md+ uses the center spotlight pill) */}
            <Tooltip>
              <TooltipTrigger asChild>
                <Button
                  variant="ghost"
                  size="icon"
                  className="h-8 w-8 min-h-11 min-w-11 rounded-full sm:h-7 sm:w-7 sm:min-h-0 sm:min-w-0 md:hidden"
                  onClick={onOpenSearch}
                  aria-label="搜索点歌"
                >
                  <Search className="h-4 w-4 sm:h-3.5 sm:w-3.5" />
                </Button>
              </TooltipTrigger>
              <TooltipContent>搜索点歌</TooltipContent>
            </Tooltip>

            {/* Lyric calibration (always accessible on desktop xl+ and mobile) */}
            <div className="flex sm:hidden xl:flex">
              <LyricCalibration />
            </div>

            {/* XL+ direct action buttons */}
            <Tooltip>
              <TooltipTrigger asChild>
                <Button
                  variant="ghost"
                  size="icon"
                  className="mt-hdr-btn mt-hdr-btn--share hidden h-7 w-7 rounded-full text-white/75 hover:bg-white/10 hover:text-white xl:flex"
                  onClick={() => setShareOpen(true)}
                  aria-label="分享房间"
                >
                  <Share2 className="h-3.5 w-3.5" />
                </Button>
              </TooltipTrigger>
              <TooltipContent>分享房间</TooltipContent>
            </Tooltip>

            <Tooltip>
              <TooltipTrigger asChild>
                <Button
                  variant="ghost"
                  size="icon"
                  className="hidden h-7 w-7 rounded-full text-white/75 hover:bg-white/10 hover:text-white xl:flex"
                  onClick={() => setDownloadOpen(true)}
                  disabled={!hasCurrentTrack}
                  aria-label="下载音乐"
                >
                  <Download className="h-3.5 w-3.5" />
                </Button>
              </TooltipTrigger>
              <TooltipContent>下载音乐</TooltipContent>
            </Tooltip>

            {onOpenPlayerSettings && (
              <Tooltip>
                <TooltipTrigger asChild>
                  <Button
                    variant="ghost"
                    size="icon"
                    className="hidden h-7 w-7 rounded-full text-white/75 hover:bg-white/10 hover:text-white sm:flex"
                    onClick={onOpenPlayerSettings}
                    aria-label="播放器设置"
                  >
                    <SlidersHorizontal className="h-3.5 w-3.5" />
                  </Button>
                </TooltipTrigger>
                <TooltipContent>播放器外观与歌词</TooltipContent>
              </Tooltip>
            )}

            <Tooltip>
              <TooltipTrigger asChild>
                <Button
                  variant="ghost"
                  size="icon"
                  className="hidden h-7 w-7 rounded-full text-white/75 hover:bg-white/10 hover:text-white sm:flex"
                  onClick={onOpenAccounts}
                  aria-label="音乐账号"
                >
                  <CircleUserRound className="h-3.5 w-3.5" />
                </Button>
              </TooltipTrigger>
              <TooltipContent>音乐账号</TooltipContent>
            </Tooltip>

            <Tooltip>
              <TooltipTrigger asChild>
                <Button
                  variant="ghost"
                  size="icon"
                  className="mt-hdr-btn mt-hdr-btn--gear hidden h-7 w-7 rounded-full text-white/75 hover:bg-white/10 hover:text-white sm:flex"
                  onClick={onOpenSettings}
                  aria-label="设置"
                >
                  <Settings className="h-3.5 w-3.5" />
                </Button>
              </TooltipTrigger>
              <TooltipContent>设置</TooltipContent>
            </Tooltip>

            {/* Compact overflow menu for sm..lg desktop & mobile (modal=false avoids Radix body pointer-events lock) */}
            <DropdownMenu modal={false}>
              <DropdownMenuTrigger asChild>
                <Button
                  variant="ghost"
                  size="icon"
                  className="h-8 w-8 min-h-11 min-w-11 rounded-full text-white/75 hover:bg-white/10 hover:text-white sm:h-7 sm:w-7 sm:min-h-0 sm:min-w-0 xl:hidden"
                  aria-label="更多操作"
                >
                  <Ellipsis className="h-4 w-4 sm:h-3.5 sm:w-3.5" />
                </Button>
              </DropdownMenuTrigger>
              <DropdownMenuContent align="end">
                <DropdownMenuItem className="sm:hidden" disabled={!roomId} onClick={onOpenMembers}>
                  <Users className="mr-2 h-4 w-4" />
                  成员 {userCount}
                </DropdownMenuItem>
                <DropdownMenuItem className="sm:hidden" onClick={onOpenHotSongs}>
                  <Flame className="mr-2 h-4 w-4 text-orange-400" />
                  热歌榜
                </DropdownMenuItem>
                <DropdownMenuSeparator className="sm:hidden" />
                <DropdownMenuItem className="sm:hidden" onClick={onOpenAccounts}>
                  <CircleUserRound className="mr-2 h-4 w-4" />
                  音乐账号
                </DropdownMenuItem>
                <DropdownMenuItem className="sm:hidden" onClick={onOpenSettings}>
                  <Settings className="mr-2 h-4 w-4" />
                  设置
                </DropdownMenuItem>
                <DropdownMenuSeparator className="sm:hidden" />
                <DropdownMenuItem disabled={!hasCurrentTrack} onClick={() => setDownloadOpen(true)}>
                  <Download className="mr-2 h-4 w-4" />
                  下载音乐
                </DropdownMenuItem>
                <DropdownMenuItem onClick={() => setShareOpen(true)}>
                  <Share2 className="mr-2 h-4 w-4" />
                  分享房间
                </DropdownMenuItem>
                <DropdownMenuItem onClick={copyRoomLink}>
                  <Copy className="mr-2 h-4 w-4" />
                  复制房间链接
                </DropdownMenuItem>
                <DropdownMenuItem className="text-destructive focus:text-destructive sm:hidden" onClick={onLeaveRoom}>
                  <LogOut className="mr-2 h-4 w-4" />
                  离开房间
                </DropdownMenuItem>
              </DropdownMenuContent>
            </DropdownMenu>

            <Tooltip>
              <TooltipTrigger asChild>
                <Button
                  variant="ghost"
                  size="icon"
                  className="mt-hdr-btn mt-hdr-btn--leave hidden h-7 w-7 rounded-full text-white/60 hover:bg-destructive/20 hover:text-destructive sm:flex"
                  onClick={onLeaveRoom}
                  aria-label="离开房间"
                >
                  <LogOut className="h-3.5 w-3.5" />
                </Button>
              </TooltipTrigger>
              <TooltipContent>离开房间</TooltipContent>
            </Tooltip>
          </div>
        </div>
      </div>

      <MusicDownloadDialog open={downloadOpen} onOpenChange={setDownloadOpen} />
      <RoomShareDialog open={shareOpen} onOpenChange={setShareOpen} />
    </header>
  )
}
