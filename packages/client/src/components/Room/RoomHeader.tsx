import {
  CircleUserRound,
  Copy,
  Download,
  Ellipsis,
  Flame,
  LogOut,
  MessageSquare,
  Search,
  Settings,
  Share2,
  SlidersHorizontal,
  Users,
  WifiOff,
} from 'lucide-react'
import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react'
import { EVENTS } from '@music-together/shared'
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
import { useRoomStore } from '@/stores/roomStore'
import { usePlayerStore } from '@/stores/playerStore'
import { useSocketContext } from '@/providers/socket-context'
import { toast } from 'sonner'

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
}: RoomHeaderProps) {
  const roomName = useRoomStore((s) => s.room?.name)
  const roomId = useRoomStore((s) => s.room?.id)
  const userCount = useRoomStore((s) => s.room?.users.length ?? 0)
  const hasCurrentTrack = usePlayerStore((s) => Boolean(s.currentTrack))
  const prefersReducedMotion = Boolean(useReducedMotion())
  const { isConnected } = useSocketContext()
  const [downloadOpen, setDownloadOpen] = useState(false)
  const [shareOpen, setShareOpen] = useState(false)
  const [userRippleKey, setUserRippleKey] = useState(0)
  const [syncRippleKey, setSyncRippleKey] = useState(0)
  const prevUserCountRef = useRef(userCount)

  useEffect(() => {
    const previous = prevUserCountRef.current
    prevUserCountRef.current = userCount
    if (prefersReducedMotion || previous === 0 || userCount === previous) return
    const frame = requestAnimationFrame(() => setUserRippleKey((k) => k + 1))
    return () => cancelAnimationFrame(frame)
  }, [userCount, prefersReducedMotion])

  const triggerSyncRipple = useCallback(() => {
    if (prefersReducedMotion) return
    setSyncRippleKey((k) => k + 1)
  }, [prefersReducedMotion])

  useSocketEvent(EVENTS.PLAYER_SEEK, triggerSyncRipple)
  useSocketEvent(EVENTS.PLAYER_PLAY, triggerSyncRipple)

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
    }
  }

  return (
    <header className="pointer-events-none absolute inset-x-0 top-0 z-30 px-3 pt-2.5 sm:px-4 sm:pt-3.5">
      <div className="mx-auto flex max-w-[1560px] items-center justify-between gap-2 md:grid md:grid-cols-[minmax(0,1fr)_auto_minmax(0,1fr)] md:gap-3">
        {/* Left Island: Unified room identity pill */}
        <div className="flex min-w-0 items-center justify-start">
          <div className="mt-floating-island pointer-events-auto inline-flex max-w-full items-center gap-2 rounded-full py-1 pl-3 pr-2 text-xs">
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
                      className="hidden items-center gap-1 rounded-full px-1.5 py-0.5 font-mono text-[11px] text-white/55 transition-colors hover:bg-white/8 hover:text-white focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-primary sm:inline-flex"
                    >
                      <span>{roomId}</span>
                      <Copy className="h-3 w-3" />
                    </button>
                  </TooltipTrigger>
                  <TooltipContent>复制房间链接</TooltipContent>
                </Tooltip>

                <span className="hidden h-3.5 w-px bg-white/12 sm:inline-block" aria-hidden="true" />

                <Tooltip>
                  <TooltipTrigger asChild>
                    <button
                      type="button"
                      onClick={onOpenMembers}
                      aria-label="查看成员"
                      className="relative hidden items-center gap-1 rounded-full bg-white/[0.06] px-2 py-0.5 text-xs text-white/85 transition-colors hover:bg-white/12 focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-primary sm:inline-flex"
                    >
                      {userRippleKey > 0 && <span key={userRippleKey} aria-hidden="true" className="mt-sync-ring" />}
                      <Users className="h-3 w-3 text-primary" />
                      <OdometerNumber value={userCount} reducedMotion={prefersReducedMotion} />
                    </button>
                  </TooltipTrigger>
                  <TooltipContent>查看成员</TooltipContent>
                </Tooltip>
              </>
            )}
          </div>
        </div>

        {/* Center Island: Spotlight search pill (md+ desktop / tablet) */}
        <div className="hidden items-center justify-center md:flex">
          <button
            type="button"
            onClick={onOpenSearch}
            aria-label="搜索点歌"
            className="mt-floating-island group pointer-events-auto flex h-9 w-[min(320px,28vw)] items-center justify-between gap-2 rounded-full px-3.5 text-xs text-white/55 transition-[border-color,color,background-color] duration-200 hover:border-white/24 hover:text-white/90 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/60"
          >
            <span className="flex min-w-0 items-center gap-2">
              <Search className="h-3.5 w-3.5 shrink-0 text-primary transition-transform duration-200 group-hover:scale-105" />
              <span className="truncate">搜索歌曲、歌手或链接点歌…</span>
            </span>
            <kbd className="hidden shrink-0 rounded border border-white/12 bg-white/[0.06] px-1.5 py-0.5 font-mono text-[10px] text-white/45 lg:inline">
              Ctrl K
            </kbd>
          </button>
        </div>

        {/* Right Island: Merged stage switcher + unified action pill */}
        <div className="flex items-center justify-end gap-1.5 sm:gap-2">
          {stageSwitcher ? <div className="pointer-events-auto hidden md:flex">{stageSwitcher}</div> : null}

          <div className="mt-floating-island pointer-events-auto flex items-center gap-0.5 rounded-full p-1">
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
                  className="hidden h-7 w-7 rounded-full text-white/75 hover:bg-white/10 hover:text-white xl:flex"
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
                  className="hidden h-7 w-7 rounded-full text-white/75 hover:bg-white/10 hover:text-white sm:flex"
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
                  className="hidden h-7 w-7 rounded-full text-white/60 hover:bg-destructive/20 hover:text-destructive sm:flex"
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
