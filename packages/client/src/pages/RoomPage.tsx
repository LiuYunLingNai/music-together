import { useState, useEffect, useCallback, useContext, useMemo, useRef, type CSSProperties } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { EVENTS, ERROR_CODE, TIMING, type VoteAction } from '@music-together/shared'
import { AnimatePresence, motion } from 'motion/react'
import { toast } from 'sonner'
import { Flame, Loader2, MessageSquare } from 'lucide-react'
import { InteractionGate } from '@/components/InteractionGate'
import { GlobalBackground } from '@/components/GlobalBackground'
import { AudioPlayer } from '@/components/Player/AudioPlayer'
import { StageSwitcher } from '@/components/Player/stages/StageSwitcher'
import { isFoliaModeId } from '@/components/Player/folia/registry'
import { resolveStageFamily, type StageMode } from '@/components/Player/stages/registry'
import { useVisualStageSupport } from '@/hooks/useVisualStageSupport'
import { runViewTransition } from '@/lib/viewTransition'
import { ChatPanel } from '@/components/Chat/ChatPanel'
import { ChatCometsOverlay } from '@/components/Chat/ChatCometsOverlay'
import { HotSongsPanel } from '@/components/Room/HotSongsPanel'
import { RoomHeader } from '@/components/Room/RoomHeader'
import { RoomSidePanel } from '@/components/Room/RoomSidePanel'
import {
  CHAT_PANEL_WIDTH,
  HOT_SONGS_PANEL_WIDTH,
  getPlayerSafeInset,
  readStoredSidePanelSizes,
  resolveSidePanelDimensions,
  writeStoredSidePanelSizes,
  type RoomSidePanelSizes,
  type SidePanelId,
  type SidePanelSize,
} from '@/components/Room/sidePanelLayout'
import { SearchDialog } from '@/components/Overlays/SearchDialog'
import { QueueDrawer } from '@/components/Overlays/QueueDrawer'
import { SettingsDialog, type SettingsTab } from '@/components/Overlays/SettingsDialog'
import { AccountDialog } from '@/components/Overlays/AccountDialog'
import { ArtistDialog } from '@/components/Overlays/ArtistDialog'
import { useArtistPageStore } from '@/stores/artistPageStore'
import { AddToPlaylistDialog } from '@/components/Overlays/AddToPlaylistDialog'
import { ManualFallbackDialog } from '@/components/Overlays/ManualFallbackDialog'
import { PlaybackFailureDialog } from '@/components/Overlays/PlaybackFailureDialog'
import { PasswordDialog } from '@/components/Lobby/PasswordDialog'
import { Drawer, DrawerContent, DrawerHeader, DrawerTitle } from '@/components/ui/drawer'
import { OdometerNumber } from '@/components/ui/odometer-number'
import { passwordErrorText } from '@/lib/passwordErrorText'
import { isAudioUnlocked, unlockAudio } from '@/lib/audioUnlock'
import { SERVER_URL } from '@/lib/config'
import { useRoom } from '@/hooks/useRoom'
import { useVote } from '@/hooks/useVote'
import { usePlayer } from '@/hooks/usePlayer'
import { useQueue } from '@/hooks/useQueue'
import { useMediaQuery } from '@/hooks/useMediaQuery'
import { useRoomStore } from '@/stores/roomStore'
import { useChatStore } from '@/stores/chatStore'
import { useSocketContext } from '@/providers/socket-context'
import { AbilityProvider } from '@/providers/AbilityProvider'
import { AbilityContext } from '@/providers/ability-context'
import { useClockSync } from '@/hooks/useClockSync'
import { useFloatingIslandFx } from '@/hooks/room/useFloatingIslandFx'
import { COARSE_POINTER_QUERY } from '@/lib/pointer'
import { storage } from '@/lib/storage'
import { useSettingsStore } from '@/stores/settingsStore'
import { usePlayerStore } from '@/stores/playerStore'

/** Invisible component that runs NTP clock-sync only while in a room. */
function ClockSyncRunner() {
  useClockSync()
  return null
}

interface PlaybackSpaceShortcutProps {
  enabled: boolean
  blocked: boolean
  onPlay: () => void
  onPause: () => void
  onStartVote: (action: VoteAction) => void
}

const SPACE_SHORTCUT_INTERACTIVE_SELECTOR = [
  'input',
  'textarea',
  'select',
  'button',
  'a[href]',
  '[contenteditable]:not([contenteditable="false"])',
  '[role="button"]',
  '[role="link"]',
  '[role="slider"]',
  '[role="textbox"]',
  '[role="combobox"]',
  '[role="menuitem"]',
  '[role="option"]',
  '[role="dialog"]',
  '[role="alertdialog"]',
  '[role="menu"]',
  '[role="listbox"]',
  '[role="tab"]',
  '[role="switch"]',
  '[role="checkbox"]',
  '[role="radio"]',
  '[role="separator"]',
].join(',')

function PlaybackSpaceShortcut({ enabled, blocked, onPlay, onPause, onStartVote }: PlaybackSpaceShortcutProps) {
  const ability = useContext(AbilityContext)
  const currentTrack = usePlayerStore((state) => state.currentTrack)
  const isPlaying = usePlayerStore((state) => state.isPlaying)
  const cooldownRef = useRef(false)
  const cooldownTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null)

  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if (
        !enabled ||
        blocked ||
        event.defaultPrevented ||
        event.repeat ||
        event.code !== 'Space' ||
        event.altKey ||
        event.ctrlKey ||
        event.metaKey ||
        event.shiftKey ||
        document.visibilityState !== 'visible' ||
        cooldownRef.current ||
        !currentTrack
      ) {
        return
      }

      const target = event.target
      if (target instanceof Element && target.closest(SPACE_SHORTCUT_INTERACTIVE_SELECTOR)) return

      const action = isPlaying ? 'pause' : 'resume'
      const canControl = ability.can(isPlaying ? 'pause' : 'play', 'Player')
      const canVote = ability.can('vote', 'Player')
      if (!canControl && !canVote) return

      event.preventDefault()
      if (canControl) {
        if (isPlaying) onPause()
        else onPlay()
      } else {
        onStartVote(action)
      }

      cooldownRef.current = true
      cooldownTimerRef.current = setTimeout(() => {
        cooldownRef.current = false
        cooldownTimerRef.current = null
      }, TIMING.PLAYER_NEXT_DEBOUNCE_MS)
    }

    document.addEventListener('keydown', handleKeyDown)
    return () => document.removeEventListener('keydown', handleKeyDown)
  }, [ability, blocked, currentTrack, enabled, isPlaying, onPause, onPlay, onStartVote])

  useEffect(() => {
    return () => {
      if (cooldownTimerRef.current) clearTimeout(cooldownTimerRef.current)
    }
  }, [])

  return null
}

interface RoomCheckInfo {
  name: string
  hasPassword: boolean
  userCount: number
}

export default function RoomPage() {
  const { roomId } = useParams<{ roomId: string }>()
  const navigate = useNavigate()
  const { socket, isConnected } = useSocketContext()
  const { leaveRoom, updateSettings, setUserRole, kickUser, unbanUser } = useRoom()
  const { play, pause, seek, requestSeek, next, prev } = usePlayer()
  const { addTrack, insertAfterCurrent, removeTrack, reorderTracks, updateBilibiliMetadata, clearQueue } = useQueue()
  const setVisualStage = useSettingsStore((s) => s.setVisualStage)
  const setFoliaSettings = useSettingsStore((s) => s.setFoliaSettings)
  const { disabled: visualDisabled, effectiveVisualStage } = useVisualStageSupport()
  const activeStageFamily = resolveStageFamily(effectiveVisualStage)
  const activeStageMode: StageMode = activeStageFamily !== null ? (effectiveVisualStage as StageMode) : 'classic'
  const isFoliaStage = activeStageFamily === 'folia'

  const handleSelectStage = useCallback(
    (next: StageMode) => {
      if (visualDisabled) return
      const commit = () => {
        setVisualStage(next)
        if (isFoliaModeId(next)) setFoliaSettings({ lyricMode: next, randomMode: false })
      }
      if (resolveStageFamily(next) !== activeStageFamily) {
        runViewTransition(commit, { kind: 'iris' })
      } else {
        commit()
      }
    },
    [visualDisabled, setVisualStage, setFoliaSettings, activeStageFamily],
  )

  const room = useRoomStore((s) => s.room)
  const chatOpen = useChatStore((s) => s.isChatOpen)
  const setChatOpen = useChatStore((s) => s.setIsChatOpen)
  const chatUnreadCount = useChatStore((s) => s.unreadCount)
  const allowBothSidePanels = useMediaQuery('(min-width: 1600px)')
  const showDesktopHotSongs = useMediaQuery('(min-width: 1024px)')
  const showDesktopChat = useMediaQuery('(min-width: 768px)')
  const supportsDesktopShortcuts = useMediaQuery('(hover: hover) and (pointer: fine)')

  // --- Pre-check state ---
  const [checking, setChecking] = useState(true)
  const [roomInfo, setRoomInfo] = useState<RoomCheckInfo | null>(null)

  // Gate: audio must be unlocked before joining the room.
  // From lobby: isAudioUnlocked() is already true → gate skipped, auto-join runs immediately.
  // Direct URL / page refresh: gate blocks until user clicks "开始收听".
  const [gateOpen, setGateOpen] = useState(() => isAudioUnlocked())
  const [gatePasswordError, setGatePasswordError] = useState<string | null>(null)

  const [searchOpen, setSearchOpen] = useState(false)
  const [queueOpen, setQueueOpen] = useState(false)
  const [settingsOpen, setSettingsOpen] = useState(false)
  const [accountsOpen, setAccountsOpen] = useState(false)
  const artistPageOpen = useArtistPageStore((s) => s.target !== null)
  const [settingsInitialTab, setSettingsInitialTab] = useState<SettingsTab | undefined>(undefined)
  // Default collapsed so the full-bleed cover & lyrics stage stays centered on entry;
  // desktop users can reveal hot songs anytime via the left edge breathing handle.
  const [hotSongsOpen, setHotSongsOpen] = useState(false)
  const [hotSongsMobileOpen, setHotSongsMobileOpen] = useState(false)
  const [panelSizes, setPanelSizes] = useState<RoomSidePanelSizes>(readStoredSidePanelSizes)
  const [resizingSidePanel, setResizingSidePanel] = useState(false)
  const [viewport, setViewport] = useState(() => ({
    width: typeof window !== 'undefined' ? window.innerWidth : 1440,
    height: typeof window !== 'undefined' ? window.innerHeight : 900,
  }))

  useEffect(() => {
    const handleViewportResize = () => {
      setViewport((prev) =>
        prev.width === window.innerWidth && prev.height === window.innerHeight
          ? prev
          : { width: window.innerWidth, height: window.innerHeight },
      )
    }
    window.addEventListener('resize', handleViewportResize)
    return () => window.removeEventListener('resize', handleViewportResize)
  }, [])

  const { activeVote, voteOutcome, startVote, castVote } = useVote()
  const hotSongsPanelVisible = showDesktopHotSongs && hotSongsOpen
  const chatPanelVisible = showDesktopChat && chatOpen
  const resolvedPanelLayout = useMemo(
    () => resolveSidePanelDimensions(panelSizes, viewport, { hotSongs: hotSongsPanelVisible, chat: chatPanelVisible }),
    [panelSizes, viewport, hotSongsPanelVisible, chatPanelVisible],
  )

  const updatePanelSize = useCallback((panel: SidePanelId, next: SidePanelSize, commit: boolean) => {
    setPanelSizes((prev) => {
      const updated: RoomSidePanelSizes = { ...prev, [panel]: next }
      if (commit) writeStoredSidePanelSizes(updated)
      return updated
    })
  }, [])

  const resetPanelWidth = useCallback((panel: SidePanelId) => {
    const defaultWidth = panel === 'hotSongs' ? HOT_SONGS_PANEL_WIDTH : CHAT_PANEL_WIDTH
    setPanelSizes((prev) => {
      const updated: RoomSidePanelSizes = { ...prev, [panel]: { ...prev[panel], width: defaultWidth } }
      writeStoredSidePanelSizes(updated)
      return updated
    })
  }, [])

  const resetPanelHeight = useCallback((panel: SidePanelId) => {
    setPanelSizes((prev) => {
      const updated: RoomSidePanelSizes = { ...prev, [panel]: { ...prev[panel], height: null } }
      writeStoredSidePanelSizes(updated)
      return updated
    })
  }, [])

  const resetPanelBoth = useCallback((panel: SidePanelId) => {
    const defaultWidth = panel === 'hotSongs' ? HOT_SONGS_PANEL_WIDTH : CHAT_PANEL_WIDTH
    setPanelSizes((prev) => {
      const updated: RoomSidePanelSizes = { ...prev, [panel]: { width: defaultWidth, height: null } }
      writeStoredSidePanelSizes(updated)
      return updated
    })
  }, [])

  const handleHotSongsResize = useCallback(
    (next: SidePanelSize, commit: boolean) => updatePanelSize('hotSongs', next, commit),
    [updatePanelSize],
  )
  const handleHotSongsResetWidth = useCallback(() => resetPanelWidth('hotSongs'), [resetPanelWidth])
  const handleHotSongsResetHeight = useCallback(() => resetPanelHeight('hotSongs'), [resetPanelHeight])
  const handleHotSongsResetBoth = useCallback(() => resetPanelBoth('hotSongs'), [resetPanelBoth])

  const handleChatResize = useCallback(
    (next: SidePanelSize, commit: boolean) => updatePanelSize('chat', next, commit),
    [updatePanelSize],
  )
  const handleChatResetWidth = useCallback(() => resetPanelWidth('chat'), [resetPanelWidth])
  const handleChatResetHeight = useCallback(() => resetPanelHeight('chat'), [resetPanelHeight])
  const handleChatResetBoth = useCallback(() => resetPanelBoth('chat'), [resetPanelBoth])

  const playerStageStyle = {
    '--mt-player-safe-left': hotSongsPanelVisible ? getPlayerSafeInset(resolvedPanelLayout.hotSongs.width) : '0px',
    '--mt-player-safe-right': chatPanelVisible ? getPlayerSafeInset(resolvedPanelLayout.chat.width) : '0px',
  } as CSSProperties

  const openHotSongs = useCallback(() => {
    if (!allowBothSidePanels) setChatOpen(false)
    if (showDesktopHotSongs) {
      setHotSongsOpen(true)
      setHotSongsMobileOpen(false)
      return
    }
    setHotSongsMobileOpen(true)
  }, [allowBothSidePanels, setChatOpen, showDesktopHotSongs])

  const openChat = useCallback(() => {
    if (!allowBothSidePanels) {
      setHotSongsOpen(false)
      setHotSongsMobileOpen(false)
    }
    setChatOpen(true)
  }, [allowBothSidePanels, setChatOpen])

  const toggleChat = useCallback(() => {
    const nextOpen = !useChatStore.getState().isChatOpen
    if (nextOpen) {
      openChat()
      return
    }
    setChatOpen(false)
  }, [openChat, setChatOpen])

  useEffect(() => {
    if (!showDesktopHotSongs) return
    const frame = requestAnimationFrame(() => setHotSongsMobileOpen(false))
    return () => cancelAnimationFrame(frame)
  }, [showDesktopHotSongs])

  useEffect(() => {
    if (allowBothSidePanels || !showDesktopHotSongs || !showDesktopChat || !hotSongsOpen || !chatOpen) return
    const frame = requestAnimationFrame(() => setChatOpen(false))
    return () => cancelAnimationFrame(frame)
  }, [allowBothSidePanels, chatOpen, hotSongsOpen, setChatOpen, showDesktopChat, showDesktopHotSongs])

  // Fallback password dialog state (edge case: password changed after pre-check)
  const [passwordNeeded, setPasswordNeeded] = useState(false)
  const [passwordError, setPasswordError] = useState<string | null>(null)
  const [passwordLoading, setPasswordLoading] = useState(false)

  const joiningRef = useRef(false)
  const isLeavingRef = useRef(false)
  const passwordRef = useRef<string | undefined>(undefined)

  // --- Pre-check: fetch room existence & password requirement ---
  useEffect(() => {
    if (!roomId) {
      navigate('/', { replace: true })
      return
    }

    // If already in this room (e.g. navigated from lobby), skip pre-check
    if (room && room.id === roomId) {
      setChecking(false)
      return
    }

    let cancelled = false
    const controller = new AbortController()

    async function checkRoom() {
      try {
        const res = await fetch(`${SERVER_URL}/api/rooms/${roomId}/check`, {
          signal: controller.signal,
          credentials: 'include',
        })
        if (cancelled) return

        if (res.status === 404 || res.status === 400) {
          toast.error('房间不存在')
          navigate('/', { replace: true })
          return
        }
        // 限流、5xx、反代短暂不可用不能说明房间不存在：和网络错误一样，仍允许尝试加入。
        if (!res.ok) {
          setRoomInfo(null)
          return
        }

        const data = await res.json()
        setRoomInfo({
          name: data.name,
          hasPassword: data.hasPassword,
          userCount: data.userCount,
        })
      } catch (err) {
        if (cancelled) return
        // Network error — still allow the user to try (gate will show, join may fail)
        console.warn('Room pre-check failed:', err)
        setRoomInfo(null)
      } finally {
        if (!cancelled) setChecking(false)
      }
    }

    checkRoom()
    return () => {
      cancelled = true
      controller.abort()
    }
    // `room` is excluded intentionally — this effect only runs on mount / roomId change.
    // `navigate` is stable (React Router guarantee) and would cause unnecessary re-runs if included.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [roomId])

  // --- Gate start handler (receives password from gate if applicable) ---
  const handleGateStart = useCallback(async (password?: string) => {
    await unlockAudio()
    if (password) passwordRef.current = password
    setGatePasswordError(null)
    setGateOpen(true)
  }, [])

  // --- Auto-join if room state is missing (e.g. page refresh, direct URL access) ---
  // Only after the interaction gate is open — avoids autoplay warnings.
  useEffect(() => {
    if (!gateOpen) return
    if (isLeavingRef.current) return
    if (!room && isConnected && !joiningRef.current && roomId) {
      joiningRef.current = true
      const nickname = storage.getNickname()
      if (!nickname) {
        joiningRef.current = false
        setGateOpen(false) // Re-show InteractionGate so user can set nickname
        return
      }
      socket.emit(EVENTS.ROOM_JOIN, {
        roomId,
        nickname,
        password: passwordRef.current || undefined,
        rejoinToken: storage.getRejoinToken(roomId) ?? undefined,
      })
    }
    if (room) {
      joiningRef.current = false
    }
  }, [gateOpen, room, isConnected, socket, roomId])

  // --- Handle ROOM_ERROR — password errors, fallback dialog ---
  useEffect(() => {
    const onRoomError = (error: { code: string; message: string }) => {
      joiningRef.current = false

      if (error.code === ERROR_CODE.WRONG_PASSWORD) {
        // If we came through the gate, revert to gate with error
        if (!passwordNeeded && !gateOpen) {
          // Gate was not yet open — shouldn't happen, but handle gracefully
          setPasswordNeeded(true)
          return
        }

        if (gateOpen && !passwordNeeded) {
          // Password was sent from gate but rejected (e.g. race condition / password changed)
          // Reset gate so user can re-enter password
          setGateOpen(false)
          setGatePasswordError(passwordErrorText(error.message))
          passwordRef.current = undefined
          return
        }

        // Fallback password dialog path
        if (passwordNeeded) {
          setPasswordError(passwordErrorText(error.message))
          setPasswordLoading(false)
        } else {
          setPasswordNeeded(true)
          setPasswordLoading(false)
        }
      }
    }

    // On successful join, dismiss any password state
    const onRoomState = () => {
      if (passwordNeeded) {
        setPasswordNeeded(false)
        setPasswordError(null)
        setPasswordLoading(false)
      }
      setGatePasswordError(null)
    }

    socket.on(EVENTS.ROOM_ERROR, onRoomError)
    socket.on(EVENTS.ROOM_STATE, onRoomState)
    return () => {
      socket.off(EVENTS.ROOM_ERROR, onRoomError)
      socket.off(EVENTS.ROOM_STATE, onRoomState)
    }
  }, [socket, passwordNeeded, gateOpen])

  // No unmount cleanup needed — the server handles room membership:
  // - On disconnect: server's disconnect handler removes user
  // - On join/create another room: server auto-leaves old room
  // - On explicit leave: user clicks the leave button below

  const handlePasswordSubmit = useCallback(
    (password: string) => {
      if (!roomId) return
      const nickname = storage.getNickname()
      if (!nickname) return
      setPasswordLoading(true)
      setPasswordError(null)
      socket.emit(EVENTS.ROOM_JOIN, {
        roomId,
        nickname,
        password,
        rejoinToken: storage.getRejoinToken(roomId) ?? undefined,
      })
    },
    [socket, roomId],
  )

  // If password dialog is dismissed without submitting, navigate home
  const handlePasswordOpenChange = useCallback(
    (open: boolean) => {
      if (!open) {
        setPasswordNeeded(false)
        setPasswordError(null)
        navigate('/', { replace: true })
      }
    },
    [navigate],
  )

  const handleOpenMembers = useCallback(() => {
    setSettingsInitialTab('members')
    setSettingsOpen(true)
  }, [])

  const handleOpenPlayerSettings = useCallback(() => {
    setSettingsInitialTab('player')
    setSettingsOpen(true)
  }, [])

  // 页面卸载且不是主动离开（返回键、路由切换、错误边界重置）时离开房间，否则服务端仍把本机当成成员，
  // 音频却已停止。延后一个宏任务判断：StrictMode 的模拟重挂载会在计时器触发前把 mountedRef 置回 true；
  // 断线时服务端已移除本机且连接守卫已重置状态，此时发送会在重连后被补发，所以直接跳过。
  const mountedRef = useRef(false)
  const leaveRoomRef = useRef(leaveRoom)
  leaveRoomRef.current = leaveRoom
  useEffect(() => {
    mountedRef.current = true
    return () => {
      mountedRef.current = false
      setTimeout(() => {
        if (mountedRef.current || isLeavingRef.current) return
        if (!socket.connected) return
        if (!useRoomStore.getState().room && !joiningRef.current) return
        leaveRoomRef.current()
      }, 0)
    }
  }, [socket])

  // Global Ctrl+K / Cmd+K shortcut to open track search from the full-bleed room stage.
  useEffect(() => {
    if (!supportsDesktopShortcuts) return
    const onKeyDown = (event: KeyboardEvent) => {
      if (!(event.ctrlKey || event.metaKey) || event.altKey || event.shiftKey) return
      if (event.key.toLowerCase() !== 'k') return
      if (settingsOpen || accountsOpen || passwordNeeded || artistPageOpen) return
      event.preventDefault()
      setSearchOpen((prev) => !prev)
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [supportsDesktopShortcuts, settingsOpen, accountsOpen, passwordNeeded, artistPageOpen])

  const [stageContainer, setStageContainer] = useState<HTMLDivElement | null>(null)
  const coarsePointer = useMediaQuery(COARSE_POINTER_QUERY)
  const currentTrackId = usePlayerStore((s) => s.currentTrack?.id ?? null)
  const { headerSubmerged, wakeHeader } = useFloatingIslandFx({
    container: stageContainer,
    blocked:
      searchOpen ||
      queueOpen ||
      settingsOpen ||
      accountsOpen ||
      artistPageOpen ||
      passwordNeeded ||
      activeVote !== null ||
      hotSongsMobileOpen ||
      (!showDesktopChat && chatOpen),
    trackId: currentTrackId,
    coarsePointer,
  })

  const handleLeaveRoom = useCallback(() => {
    isLeavingRef.current = true
    leaveRoom()
    navigate('/', { replace: true })
  }, [leaveRoom, navigate])

  // --- Loading state during pre-check ---
  if (checking) {
    return (
      <div className="fixed inset-0 z-50 flex items-center justify-center bg-background">
        <motion.div initial={{ opacity: 0 }} animate={{ opacity: 1 }} className="flex flex-col items-center gap-4">
          <Loader2 className="h-8 w-8 animate-spin text-muted-foreground" />
          <p className="text-sm text-muted-foreground">正在检查房间...</p>
        </motion.div>
      </div>
    )
  }

  // --- Interaction gate (audio unlock + optional password) ---
  if (!gateOpen) {
    return (
      <motion.div
        initial={{ opacity: 0 }}
        animate={{ opacity: 1 }}
        exit={{ opacity: 0 }}
        transition={{ duration: 0.2 }}
        className="mt-room-page"
      >
        <GlobalBackground roomScoped />
        <InteractionGate
          onStart={handleGateStart}
          roomName={roomInfo?.name}
          hasPassword={roomInfo?.hasPassword || !!gatePasswordError}
          passwordError={gatePasswordError}
        />
      </motion.div>
    )
  }

  return (
    <AbilityProvider>
      <ClockSyncRunner />
      <PlaybackSpaceShortcut
        enabled={supportsDesktopShortcuts}
        blocked={
          searchOpen ||
          queueOpen ||
          settingsOpen ||
          accountsOpen ||
          artistPageOpen ||
          passwordNeeded ||
          activeVote !== null ||
          hotSongsMobileOpen ||
          (!showDesktopChat && chatOpen) ||
          resizingSidePanel
        }
        onPlay={play}
        onPause={pause}
        onStartVote={startVote}
      />
      <motion.div
        initial={{ opacity: 0 }}
        animate={{ opacity: 1 }}
        exit={{ opacity: 0 }}
        transition={{ duration: 0.2 }}
        className="mt-room-page mt-page-surface"
      >
        <GlobalBackground roomScoped />
        <div
          ref={setStageContainer}
          data-panel-resizing={resizingSidePanel ? 'true' : undefined}
          className="relative h-dvh w-full overflow-hidden bg-transparent"
          style={playerStageStyle}
        >
          <div className="mt-player-stage h-full w-full">
            <AudioPlayer
              onPlay={play}
              onPause={pause}
              onSeek={seek}
              onLyricSeek={requestSeek}
              onNext={next}
              onPrev={prev}
              onOpenChat={toggleChat}
              onOpenQueue={() => setQueueOpen(true)}
              queueOpen={queueOpen}
              onQueueOpenChange={setQueueOpen}
              chatUnreadCount={chatUnreadCount}
              activeVote={activeVote}
              voteOutcome={voteOutcome}
              onCastVote={castVote}
              onStartVote={startVote}
              hideStageSwitcher
            />
          </div>

          <RoomHeader
            onOpenSearch={() => setSearchOpen(true)}
            onOpenChat={openChat}
            onOpenSettings={() => setSettingsOpen(true)}
            onOpenPlayerSettings={handleOpenPlayerSettings}
            onOpenAccounts={() => setAccountsOpen(true)}
            onOpenMembers={handleOpenMembers}
            onOpenHotSongs={openHotSongs}
            onLeaveRoom={handleLeaveRoom}
            chatUnreadCount={chatUnreadCount}
            submerged={headerSubmerged}
            onDynamicEvent={wakeHeader}
            stageSwitcher={
              !visualDisabled ? <StageSwitcher mode={activeStageMode} onSelect={handleSelectStage} /> : undefined
            }
          />

          <AnimatePresence initial={false}>
            {hotSongsPanelVisible ? (
              <RoomSidePanel
                key="hot-songs"
                side="left"
                label="热歌榜"
                width={resolvedPanelLayout.hotSongs.width}
                height={resolvedPanelLayout.hotSongs.height}
                minWidth={resolvedPanelLayout.hotSongs.minWidth}
                maxWidth={resolvedPanelLayout.hotSongs.maxWidth}
                minHeight={resolvedPanelLayout.hotSongs.minHeight}
                maxHeight={resolvedPanelLayout.hotSongs.maxHeight}
                onResize={handleHotSongsResize}
                onResetWidth={handleHotSongsResetWidth}
                onResetHeight={handleHotSongsResetHeight}
                onResetBoth={handleHotSongsResetBoth}
                onResizingChange={setResizingSidePanel}
              >
                <HotSongsPanel
                  roomId={room?.id ?? ''}
                  onAddTrack={addTrack}
                  onCollapse={() => setHotSongsOpen(false)}
                />
              </RoomSidePanel>
            ) : null}
          </AnimatePresence>

          <AnimatePresence initial={false}>
            {chatPanelVisible ? (
              <RoomSidePanel
                key="chat"
                side="right"
                label="聊天"
                width={resolvedPanelLayout.chat.width}
                height={resolvedPanelLayout.chat.height}
                minWidth={resolvedPanelLayout.chat.minWidth}
                maxWidth={resolvedPanelLayout.chat.maxWidth}
                minHeight={resolvedPanelLayout.chat.minHeight}
                maxHeight={resolvedPanelLayout.chat.maxHeight}
                onResize={handleChatResize}
                onResetWidth={handleChatResetWidth}
                onResetHeight={handleChatResetHeight}
                onResetBoth={handleChatResetBoth}
                onResizingChange={setResizingSidePanel}
              >
                <div className="mt-card flex h-full w-full flex-col overflow-hidden rounded-2xl">
                  <ChatPanel onCollapse={() => setChatOpen(false)} />
                </div>
              </RoomSidePanel>
            ) : null}
          </AnimatePresence>

          <ChatCometsOverlay enabled={showDesktopChat && !chatOpen} onOpenChat={openChat} />

          {showDesktopHotSongs && !hotSongsOpen ? (
            <button
              type="button"
              className="mt-edge-handle mt-edge-handle--left"
              onClick={openHotSongs}
              aria-label="展开热歌榜"
            >
              <span aria-hidden="true" className="mt-edge-handle__bar" />
              <span aria-hidden="true" className="mt-edge-handle__pill">
                <Flame className="h-3.5 w-3.5 shrink-0 text-orange-400" />
                <span>展开热歌榜</span>
              </span>
            </button>
          ) : null}

          {showDesktopChat && !chatOpen ? (
            <button
              type="button"
              className="mt-edge-handle mt-edge-handle--right"
              data-lifted={isFoliaStage && queueOpen ? 'true' : undefined}
              onClick={openChat}
              aria-label={chatUnreadCount > 0 ? `展开聊天（${chatUnreadCount} 条未读）` : '展开聊天'}
            >
              <span
                aria-hidden="true"
                className="mt-edge-handle__bar"
                data-unread={chatUnreadCount > 0 ? 'true' : undefined}
              />
              <span aria-hidden="true" className="mt-edge-handle__pill">
                <span>展开聊天</span>
                {chatUnreadCount > 0 ? (
                  <span className="inline-flex h-4 min-w-4 items-center justify-center rounded-full bg-primary px-1 text-[10px] font-bold leading-none text-primary-foreground">
                    <OdometerNumber value={chatUnreadCount} max={99} />
                  </span>
                ) : null}
                <MessageSquare className="h-3.5 w-3.5 shrink-0 text-primary" />
              </span>
            </button>
          ) : null}

          {/* Narrow layouts: hot songs drawer from bottom */}
          <Drawer open={hotSongsMobileOpen} onOpenChange={setHotSongsMobileOpen}>
            <DrawerContent className="flex h-[78vh] flex-col p-0">
              <DrawerHeader className="sr-only">
                <DrawerTitle>热歌榜</DrawerTitle>
              </DrawerHeader>
              <HotSongsPanel
                roomId={room?.id ?? ''}
                onAddTrack={addTrack}
                onCollapse={() => setHotSongsMobileOpen(false)}
                enabled={!showDesktopHotSongs && hotSongsMobileOpen}
              />
            </DrawerContent>
          </Drawer>

          {/* Mobile: chat drawer from bottom */}
          {!showDesktopChat ? (
            <Drawer open={chatOpen} onOpenChange={setChatOpen}>
              <DrawerContent className="flex h-[70vh] flex-col p-0">
                <DrawerHeader className="sr-only">
                  <DrawerTitle>聊天</DrawerTitle>
                </DrawerHeader>
                <ChatPanel onCollapse={() => setChatOpen(false)} />
              </DrawerContent>
            </Drawer>
          ) : null}

          <SearchDialog
            open={searchOpen}
            onOpenChange={setSearchOpen}
            onAddToQueue={addTrack}
            onInsertAfterCurrent={insertAfterCurrent}
          />
          {/* folia 舞台：浮岛由 FoliaPlayerStage 在 folia-root 内渲染（需要它的
              定位变量与坐标系），这里不再渲染抽屉，避免双份 DOM。 */}
          {!isFoliaStage && (
            <QueueDrawer
              open={queueOpen}
              onOpenChange={setQueueOpen}
              onRemoveFromQueue={removeTrack}
              onReorderQueue={reorderTracks}
              onUpdateBilibiliMetadata={updateBilibiliMetadata}
              onClearQueue={clearQueue}
            />
          )}
          <SettingsDialog
            open={settingsOpen}
            onOpenChange={(open) => {
              setSettingsOpen(open)
              if (!open) setSettingsInitialTab(undefined)
            }}
            onUpdateSettings={updateSettings}
            onSetUserRole={setUserRole}
            onKickUser={kickUser}
            onUnbanUser={unbanUser}
            initialTab={settingsInitialTab}
          />
          <AccountDialog open={accountsOpen} onOpenChange={setAccountsOpen} />
          <ArtistDialog />
          <AddToPlaylistDialog />
          <ManualFallbackDialog />
          <PlaybackFailureDialog onOpenAccounts={() => setAccountsOpen(true)} />
        </div>

        {/* Fallback password dialog for edge cases (password changed after pre-check) */}
        <PasswordDialog
          open={passwordNeeded}
          onOpenChange={handlePasswordOpenChange}
          roomName={room?.name ?? roomId ?? ''}
          onSubmit={handlePasswordSubmit}
          error={passwordError}
          isLoading={passwordLoading}
        />
      </motion.div>
    </AbilityProvider>
  )
}
