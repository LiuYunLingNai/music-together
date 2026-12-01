import { HeroSection, type ClickOrigin } from '@/components/Lobby/HeroSection'
import { RoomEntryTransitionOverlay, type EnteringRoomPreview } from '@/components/Lobby/RoomEntryTransitionOverlay'
import { RoomListSection } from '@/components/Lobby/RoomListSection'
import { UserPopover } from '@/components/Lobby/UserPopover'
import { GlobalBackground } from '@/components/GlobalBackground'
import { resolveGlobalBackgroundUrl } from '@/lib/config'
import { useLobby } from '@/hooks/useLobby'
import { passwordErrorText } from '@/lib/passwordErrorText'
import { unlockAudio } from '@/lib/audioUnlock'
import { ACTION_LOADING_TIMEOUT_MS } from '@/lib/constants'
import { analyzeWallpaperArtwork, type WallpaperAnalysis } from '@/lib/homeWallpaperAnalyzer'
import { storage } from '@/lib/storage'
import { recordTransitionOrigin, runViewTransition } from '@/lib/viewTransition'
import { useSocketContext } from '@/providers/socket-context'
import { useGlobalBackgroundStore } from '@/stores/globalBackgroundStore'
import { useRoomStore } from '@/stores/roomStore'
import { useChatStore } from '@/stores/chatStore'
import { useVersionCheck } from '@/hooks/useVersionCheck'
import { EVENTS, ERROR_CODE, rejoinTicketExpiry, type RoomListItem, type RoomState } from '@music-together/shared'
import { Github, Headphones } from 'lucide-react'
import { motion } from 'motion/react'
import {
  lazy,
  Suspense,
  useCallback,
  useEffect,
  useEffectEvent,
  useMemo,
  useRef,
  useState,
  type CSSProperties,
  type PointerEvent as ReactPointerEvent,
} from 'react'
import { useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { useAccountStore } from '@/stores/accountStore'
import { fetchCurrentProfile, updateCurrentNickname } from '@/lib/profileApi'
import '@/styles/home-studio.css'

const loadCreateRoomDialog = () => import('@/components/Lobby/CreateRoomDialog')
const loadNicknameDialog = () => import('@/components/Lobby/NicknameDialog')
const loadPasswordDialog = () => import('@/components/Lobby/PasswordDialog')

const CreateRoomDialog = lazy(() =>
  loadCreateRoomDialog().then((module) => ({ default: module.CreateRoomDialog })),
)
const NicknameDialog = lazy(() =>
  loadNicknameDialog().then((module) => ({ default: module.NicknameDialog })),
)
const PasswordDialog = lazy(() =>
  loadPasswordDialog().then((module) => ({ default: module.PasswordDialog })),
)

export default function HomePage() {
  const navigate = useNavigate()
  const { socket } = useSocketContext()
  const { rooms, isLoading, createRoom, joinRoom } = useLobby()
  const hasUpdate = useVersionCheck()
  const backgroundUrl = useGlobalBackgroundStore((s) => s.backgroundUrl)
  const glassOverlay = useGlobalBackgroundStore((s) => s.glassOverlay)
  const backgroundBrightness = useGlobalBackgroundStore((s) => s.backgroundBrightness)
  const homeStyle = useGlobalBackgroundStore((s) => s.homeStyle)
  const homeMotif = useGlobalBackgroundStore((s) => s.homeMotif)
  const homeFrame = useGlobalBackgroundStore((s) => s.homeFrame)
  const homeWallpaperFit = useGlobalBackgroundStore((s) => s.homeWallpaperFit)
  const homeTypeFx = useGlobalBackgroundStore((s) => s.homeTypeFx)
  const homeFocalX = useGlobalBackgroundStore((s) => s.homeFocalX)
  const homeFocalY = useGlobalBackgroundStore((s) => s.homeFocalY)
  const resolvedBackgroundUrl = resolveGlobalBackgroundUrl(backgroundUrl)
  const [wallpaperAnalysis, setWallpaperAnalysis] = useState<WallpaperAnalysis | null>(null)
  const [selectedRoomId, setSelectedRoomId] = useState<string | null>(null)
  const [enteringRoom, setEnteringRoom] = useState<EnteringRoomPreview | null>(null)
  const entryOriginRef = useRef<ClickOrigin | null>(null)

  const beginRoomEntry = useCallback(
    (info: { id: string; name: string; trackTitle?: string | null; trackArtist?: string | null; cover?: string | null }, origin?: ClickOrigin) => {
      const resolvedOrigin = origin ?? {
        x: typeof window !== 'undefined' ? window.innerWidth / 2 : 640,
        y: typeof window !== 'undefined' ? window.innerHeight / 2 : 360,
      }
      entryOriginRef.current = resolvedOrigin
      recordTransitionOrigin(resolvedOrigin)
      setEnteringRoom({ ...info, origin: resolvedOrigin })
    },
    [],
  )

  useEffect(() => {
    if (!resolvedBackgroundUrl) {
      setWallpaperAnalysis(null)
      return
    }
    let cancelled = false
    void analyzeWallpaperArtwork(resolvedBackgroundUrl, backgroundBrightness / 100).then((result) => {
      if (!cancelled) setWallpaperAnalysis(result)
    })
    return () => {
      cancelled = true
    }
  }, [resolvedBackgroundUrl, backgroundBrightness])

  const activeAnalysis = wallpaperAnalysis?.url === resolvedBackgroundUrl ? wallpaperAnalysis : null

  const studioStyleVars = useMemo<CSSProperties>(() => {
    const vars: Record<string, string> = {
      '--hs-brightness': (backgroundBrightness / 100).toFixed(2),
      '--hs-art-x': `${homeFocalX}%`,
      '--hs-art-y': `${homeFocalY}%`,
    }
    if (homeStyle === 's1' && activeAnalysis?.palette) {
      vars['--hs-tint-bg'] = activeAnalysis.palette.tintHex
      vars['--hs-tint-bg-rgb'] = activeAnalysis.palette.tintRgb
      vars['--hs-surface-rgb'] = activeAnalysis.palette.surfaceRgb
      vars['--hs-atm-rgb'] = activeAnalysis.palette.atmRgb
      vars['--hs-accent-rgb'] = activeAnalysis.palette.accentRgb
      vars['--hs-accent2-rgb'] = activeAnalysis.palette.accent2Rgb
      vars['--hs-paper-tint'] = activeAnalysis.palette.paperTint
      vars['--hs-title-start'] = activeAnalysis.palette.titleStart
      vars['--hs-title-mid'] = activeAnalysis.palette.titleMid
      vars['--hs-title-end'] = activeAnalysis.palette.titleEnd
      vars['--hs-ink-accent'] = activeAnalysis.palette.inkAccent
      vars['--hs-fg'] = activeAnalysis.palette.fg
      vars['--hs-fg-sub'] = activeAnalysis.palette.fgSub
      vars['--hs-fg-muted'] = activeAnalysis.palette.fgMuted
      vars['--hs-left-scrim'] = String(activeAnalysis.palette.leftScrim)
    }
    return vars as CSSProperties
  }, [activeAnalysis, backgroundBrightness, homeFocalX, homeFocalY, homeStyle])

  const [createDialogOpen, setCreateDialogOpen] = useState(false)
  const [passwordDialog, setPasswordDialog] = useState<{ open: boolean; room: RoomListItem | null }>({
    open: false,
    room: null,
  })
  const [passwordError, setPasswordError] = useState<string | null>(null)
  const [actionLoading, setActionLoading] = useState(false)
  // 只响应本页发起的创建/加入：从房间页返回后，服务端对房间的广播不能把人又带回房间。
  const ownRoomActionRef = useRef(false)
  useEffect(() => {
    if (actionLoading) ownRoomActionRef.current = true
  }, [actionLoading])
  const actionTimeoutRef = useRef<ReturnType<typeof setTimeout> | null>(null)
  const [directRoomId, setDirectRoomId] = useState('')
  const [nicknameDialogOpen, setNicknameDialogOpen] = useState(false)
  const [createDialogMounted, setCreateDialogMounted] = useState(false)
  const [nicknameDialogMounted, setNicknameDialogMounted] = useState(false)
  const [passwordDialogMounted, setPasswordDialogMounted] = useState(false)
  const glowFrameRef = useRef<number | null>(null)
  const glowTargetRef = useRef<HTMLElement | null>(null)
  const glowPointerRef = useRef({ x: 0, y: 0 })

  // Keep dialogs out of the critical bundle, then warm their tiny chunks once
  // the first paint and urgent browser work have completed.
  useEffect(() => {
    const preload = () => {
      void Promise.all([loadCreateRoomDialog(), loadNicknameDialog(), loadPasswordDialog()]).catch(() => {
        // A transient chunk preload failure must not become an unhandled rejection.
        // React.lazy will retry the import if the user opens the dialog later.
      })
    }
    if ('requestIdleCallback' in window) {
      const idleId = window.requestIdleCallback(preload, { timeout: 1_500 })
      return () => window.cancelIdleCallback(idleId)
    }
    const timer = setTimeout(preload, 800)
    return () => clearTimeout(timer)
  }, [])

  const flushCardGlow = useCallback(() => {
    glowFrameRef.current = null
    const card = glowTargetRef.current
    if (!card) return
    const bounds = card.getBoundingClientRect()
    card.style.setProperty('--mt-card-glow-x', `${glowPointerRef.current.x - bounds.left}px`)
    card.style.setProperty('--mt-card-glow-y', `${glowPointerRef.current.y - bounds.top}px`)
  }, [])

  const handleCardGlow = useCallback(
    (event: ReactPointerEvent<HTMLElement>) => {
      if (event.pointerType !== 'mouse') return
      const target = event.target instanceof Element ? event.target.closest<HTMLElement>('.mt-card') : null
      // Room cards run their own neighbor-linked spotlight and 3D tilt loops.
      if (target?.classList.contains('mt-room-card')) {
        glowTargetRef.current = null
        return
      }
      glowTargetRef.current = target
      glowPointerRef.current = { x: event.clientX, y: event.clientY }
      if (target && glowFrameRef.current === null) glowFrameRef.current = requestAnimationFrame(flushCardGlow)
    },
    [flushCardGlow],
  )

  const clearCardGlow = useCallback(() => {
    glowTargetRef.current = null
    if (glowFrameRef.current !== null) {
      cancelAnimationFrame(glowFrameRef.current)
      glowFrameRef.current = null
    }
  }, [])

  useEffect(() => clearCardGlow, [clearCardGlow])

  // Stores the pending join action while waiting for nickname input
  const pendingJoinRef = useRef<
    { type: 'room'; room: RoomListItem; origin?: ClickOrigin } | { type: 'direct'; roomId: string; origin?: ClickOrigin } | null
  >(null)

  const lastJoinedRoomIdRef = useRef('')

  const setRoom = useRoomStore((s) => s.setRoom)
  const accountProfile = useAccountStore((state) => state.profile)
  const savedNickname = accountProfile?.nickname || storage.getNickname()

  const onRoomError = useEffectEvent((error: { code: string; message: string }) => {
    ownRoomActionRef.current = false
    setActionLoading(false)
    setEnteringRoom(null)
    if (error.code !== ERROR_CODE.WRONG_PASSWORD) {
      toast.error(error.message)
      return
    }

    if (passwordDialog.open) {
      setPasswordError(passwordErrorText(error.message))
      return
    }

    const targetRoomId = lastJoinedRoomIdRef.current || directRoomId.trim()
    if (!targetRoomId) {
      toast.error(error.message)
      return
    }

    setPasswordDialogMounted(true)
    setPasswordDialog({
      open: true,
      room: {
        id: targetRoomId,
        name: targetRoomId,
        hasPassword: true,
        permanent: false,
        userCount: 0,
        currentTrackTitle: null,
        currentTrackArtist: null,
      },
    })
    setPasswordError(null)
  })

  // Safety timeout: reset actionLoading after 15s to prevent stuck button
  useEffect(() => {
    if (actionLoading) {
      actionTimeoutRef.current = setTimeout(() => {
        setActionLoading(false)
        setEnteringRoom(null)
        toast.error('操作超时，请重试')
      }, ACTION_LOADING_TIMEOUT_MS)
    } else {
      if (actionTimeoutRef.current) {
        clearTimeout(actionTimeoutRef.current)
        actionTimeoutRef.current = null
      }
    }
    return () => {
      if (actionTimeoutRef.current) {
        clearTimeout(actionTimeoutRef.current)
        actionTimeoutRef.current = null
      }
    }
  }, [actionLoading])

  // Listen for room created / room state / chat history events for navigation
  useEffect(() => {
    const onCreated = (data: { roomId: string; userId: string }) => {
      // currentUser will be auto-derived when onState fires and calls setRoom
      storage.setUserId(data.userId)
      setActionLoading(false)
      setCreateDialogOpen(false)
      // Navigation is handled by onState which fires right after onCreated
    }

    const onState = (roomState: RoomState) => {
      if (!ownRoomActionRef.current) return
      ownRoomActionRef.current = false
      // setRoom automatically derives currentUser from room.users
      setRoom(roomState)
      if ('password' in roomState) {
        useRoomStore.getState().setRoomPassword(roomState.password ?? null)
      }
      setActionLoading(false)
      setPasswordDialog({ open: false, room: null })
      setPasswordError(null)
      void fetchCurrentProfile().catch(() => null)
      const origin = entryOriginRef.current ?? undefined
      entryOriginRef.current = null
      runViewTransition(() => {
        setEnteringRoom(null)
        navigate(`/room/${roomState.id}`)
      }, { kind: 'iris', origin })
    }

    const onRejoinToken = (data: { roomId: string; token: string; expiresAt: number; ttlMs?: number }) => {
      storage.setRejoinToken(data.roomId, data.token, rejoinTicketExpiry(data))
    }

    // 服务端先发送 CHAT_HISTORY，再发送会触发页面跳转的 ROOM_STATE，
    // 确保 RoomPage 监听器挂载前，历史消息已经写入 store。
    const onChatHistory = (messages: import('@music-together/shared').ChatMessage[]) => {
      useChatStore.getState().setMessages(messages)
    }

    socket.on(EVENTS.ROOM_CREATED, onCreated)
    socket.on(EVENTS.ROOM_STATE, onState)
    socket.on(EVENTS.ROOM_REJOIN_TOKEN, onRejoinToken)
    socket.on(EVENTS.CHAT_HISTORY, onChatHistory)
    socket.on(EVENTS.ROOM_ERROR, onRoomError)

    return () => {
      socket.off(EVENTS.ROOM_CREATED, onCreated)
      socket.off(EVENTS.ROOM_STATE, onState)
      socket.off(EVENTS.ROOM_REJOIN_TOKEN, onRejoinToken)
      socket.off(EVENTS.CHAT_HISTORY, onChatHistory)
      socket.off(EVENTS.ROOM_ERROR, onRoomError)
    }
  }, [socket, navigate, setRoom])

  const handleCreateRoom = async (nickname: string, roomName?: string, password?: string) => {
    await unlockAudio()
    await updateCurrentNickname(nickname).catch(() => null)
    beginRoomEntry({
      id: 'creating',
      name: roomName?.trim() || `${nickname} 的听歌房`,
    })
    setActionLoading(true)
    createRoom(nickname, roomName, password)
  }

  const handleRoomClick = useCallback(
    async (room: RoomListItem, origin?: ClickOrigin) => {
      if (actionLoading) return
      if (!savedNickname) {
        pendingJoinRef.current = { type: 'room', room, origin }
        setNicknameDialogMounted(true)
        setNicknameDialogOpen(true)
        return
      }

      await unlockAudio()

      if (room.hasPassword) {
        entryOriginRef.current = origin ?? null
        setPasswordDialogMounted(true)
        setPasswordDialog({ open: true, room })
        setPasswordError(null)
      } else {
        beginRoomEntry(
          {
            id: room.id,
            name: room.name,
            trackTitle: room.currentTrackTitle,
            trackArtist: room.currentTrackArtist,
            cover: room.currentTrackCover,
          },
          origin,
        )
        setActionLoading(true)
        joinRoom(room.id, savedNickname)
      }
    },
    [actionLoading, beginRoomEntry, joinRoom, savedNickname],
  )

  const handlePasswordSubmit = (password: string) => {
    if (!passwordDialog.room) return
    if (!savedNickname) return
    const room = passwordDialog.room
    beginRoomEntry(
      {
        id: room.id,
        name: room.name,
        trackTitle: room.currentTrackTitle,
        trackArtist: room.currentTrackArtist,
        cover: room.currentTrackCover,
      },
      entryOriginRef.current ?? undefined,
    )
    setActionLoading(true)
    setPasswordError(null)
    joinRoom(room.id, savedNickname, password)
  }

  const handleDirectJoin = async (origin?: ClickOrigin) => {
    if (actionLoading) return
    const trimmed = directRoomId.trim()
    if (!trimmed) {
      toast.error('请输入房间号')
      return
    }
    if (!savedNickname) {
      pendingJoinRef.current = { type: 'direct', roomId: trimmed, origin }
      setNicknameDialogMounted(true)
      setNicknameDialogOpen(true)
      return
    }
    await unlockAudio()
    lastJoinedRoomIdRef.current = trimmed
    const matched = rooms.find((r) => r.id.toLowerCase() === trimmed.toLowerCase())
    beginRoomEntry(
      {
        id: trimmed,
        name: matched?.name || `房间 #${trimmed}`,
        trackTitle: matched?.currentTrackTitle,
        trackArtist: matched?.currentTrackArtist,
        cover: matched?.currentTrackCover,
      },
      origin,
    )
    setActionLoading(true)
    joinRoom(trimmed, savedNickname)
  }

  /** Called after the user sets their nickname in NicknameDialog */
  const handleNicknameConfirm = useCallback(
    async (nickname: string) => {
      setNicknameDialogOpen(false)
      const pending = pendingJoinRef.current
      pendingJoinRef.current = null
      if (!pending) return

      await unlockAudio()
      await updateCurrentNickname(nickname).catch(() => null)

      if (pending.type === 'room') {
        const room = pending.room
        if (room.hasPassword) {
          entryOriginRef.current = pending.origin ?? null
          setPasswordDialogMounted(true)
          setPasswordDialog({ open: true, room })
          setPasswordError(null)
        } else {
          beginRoomEntry(
            {
              id: room.id,
              name: room.name,
              trackTitle: room.currentTrackTitle,
              trackArtist: room.currentTrackArtist,
              cover: room.currentTrackCover,
            },
            pending.origin,
          )
          setActionLoading(true)
          joinRoom(room.id, nickname)
        }
      } else {
        lastJoinedRoomIdRef.current = pending.roomId
        beginRoomEntry({ id: pending.roomId, name: `房间 #${pending.roomId}` }, pending.origin)
        setActionLoading(true)
        joinRoom(pending.roomId, nickname)
      }
    },
    [beginRoomEntry, joinRoom],
  )

  return (
    <motion.div
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      exit={{ opacity: 0 }}
      transition={{ duration: 0.2 }}
      data-home-style={homeStyle}
      data-home-motif={homeMotif}
      data-home-frame={homeFrame}
      data-home-glass={glassOverlay ? 'on' : 'off'}
      data-fit-mode={homeWallpaperFit}
      data-type-fx={homeTypeFx}
      data-img-ratio={activeAnalysis?.ratioBucket ?? 'landscape'}
      data-has-bg={resolvedBackgroundUrl ? 'true' : 'false'}
      style={studioStyleVars}
      className="mt-page-surface mt-home-page mt-home-studio flex min-h-screen flex-col"
      onPointerMove={handleCardGlow}
      onPointerLeave={clearCardGlow}
    >
      <GlobalBackground homeManaged />
      {resolvedBackgroundUrl && (
        <>
          <div className="hs-aurora-layer" aria-hidden="true">
            <img src={resolvedBackgroundUrl} alt="" decoding="async" />
          </div>
          <div className="hs-side-portrait-layer" aria-hidden="true">
            <img src={resolvedBackgroundUrl} alt="" decoding="async" />
          </div>
        </>
      )}

      {/* Header */}
      <header className="hs-header">
        <div className="hs-container flex items-center justify-between py-3">
          <div className="mt-home-brand flex items-center gap-2.5">
            <span className="mt-home-brand__icon" aria-hidden="true">
              <Headphones className="mt-home-brand__headphones h-4 w-4 text-primary" />
            </span>
            <span className="mt-home-brand__title text-base font-semibold tracking-tight text-foreground">
              Music Together
            </span>
          </div>
          <UserPopover />
        </div>
      </header>

      {/* Main */}
      <main className="relative z-10 flex-1">
        <HeroSection
          rooms={rooms}
          isLoading={isLoading}
          directRoomId={directRoomId}
          onDirectRoomIdChange={setDirectRoomId}
          onCreateClick={() => {
            setCreateDialogMounted(true)
            setCreateDialogOpen(true)
          }}
          onDirectJoin={handleDirectJoin}
          onRoomClick={handleRoomClick}
          actionLoading={actionLoading}
          wallpaperUrl={resolvedBackgroundUrl}
          motif={homeMotif}
          selectedRoomId={selectedRoomId}
          onSelectRoomId={setSelectedRoomId}
          tintHexLabel={activeAnalysis?.palette?.tintHex}
        />

        <section className="hs-rooms-wrap hs-container pb-10 pt-6">
          <RoomListSection
            rooms={rooms}
            isLoading={isLoading}
            onRoomClick={handleRoomClick}
            featuredRoomId={selectedRoomId}
          />
        </section>
      </main>

      {/* Footer */}
      <footer className="relative z-10 mt-[38px] border-t border-border bg-transparent">
        <div className="hs-container flex min-h-14 flex-wrap items-center justify-between gap-2 py-4">
          <span className="text-xs text-muted-foreground">
            Music Together · Made by Yueby - Forked by LiuYunLingNai && 15515151 && YuapXc ·{' '}
            <a
              href="https://github.com/LiuYunLingNai/music-together/blob/main/package.json"
              target="_blank"
              rel="noopener noreferrer"
              className="relative inline-flex items-center transition-colors hover:text-foreground"
            >
              v{__APP_VERSION__}
              {hasUpdate && (
                <span
                  className="mt-update-dot absolute -right-2.5 -top-1 h-2 w-2 rounded-full bg-red-500"
                  title="有新版本可用，刷新页面以更新"
                />
              )}
            </a>
          </span>
          <a
            href="https://github.com/LiuYunLingNai/music-together"
            target="_blank"
            rel="noopener noreferrer"
            className="mt-footer-gh flex items-center gap-1.5 text-xs text-muted-foreground transition-colors hover:text-foreground"
          >
            <Github className="mt-footer-gh__icon h-3.5 w-3.5" />
            GitHub
          </a>
        </div>
      </footer>

      <RoomEntryTransitionOverlay entering={enteringRoom} />

      {/* Dialog code is fetched only when the corresponding interaction is used. */}
      <Suspense fallback={null}>
        {createDialogMounted && (
          <CreateRoomDialog
            open={createDialogOpen}
            onOpenChange={setCreateDialogOpen}
            onCreateRoom={handleCreateRoom}
            defaultNickname={savedNickname}
            isLoading={actionLoading}
          />
        )}

        {nicknameDialogMounted && (
          <NicknameDialog
            open={nicknameDialogOpen}
            onOpenChange={setNicknameDialogOpen}
            onConfirm={handleNicknameConfirm}
          />
        )}

        {passwordDialogMounted && (
          <PasswordDialog
            open={passwordDialog.open}
            onOpenChange={(open: boolean) => {
              setPasswordDialog((prev) => ({ ...prev, open }))
              if (!open) setPasswordError(null)
            }}
            roomName={passwordDialog.room?.name ?? ''}
            onSubmit={handlePasswordSubmit}
            error={passwordError}
            isLoading={actionLoading}
          />
        )}
      </Suspense>
    </motion.div>
  )
}
