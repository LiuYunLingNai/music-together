import { Button } from '@/components/ui/button'
import { OdometerNumber } from '@/components/ui/odometer-number'
import { AudioFFTVisualizer } from './AudioFFTVisualizer'
import { BouncingSlider } from './BouncingSlider'
import { Tooltip, TooltipContent, TooltipTrigger } from '@/components/ui/tooltip'
import { formatTime } from '@/lib/format'
import { getActiveTransitionCue, shouldDrawCue, subscribeTransitionCue } from '@/lib/automix/transitionCue'
import { getHeatRevision, getTrackHeatBins, subscribeTrackHeat } from '@/lib/roomAtmosphere'
import { AbilityContext } from '@/providers/ability-context'
import { useSocketContext } from '@/providers/socket-context'
import { usePlayerStore } from '@/stores/playerStore'
import { useRoomStore } from '@/stores/roomStore'
import { useSettingsStore } from '@/stores/settingsStore'
import type { CSSProperties } from 'react'
import type { PlayMode, VoteAction } from '@music-together/shared'
import { EVENTS, TIMING, effectivePlayMode } from '@music-together/shared'
import { ArrowRightToLine, ListMusic, Repeat, Repeat1, Shuffle, SkipBack, SkipForward } from 'lucide-react'
import { AnimatePresence, motion, useReducedMotion } from 'motion/react'
import { memo, useContext, useEffect, useLayoutEffect, useRef, useState, useSyncExternalStore } from 'react'

// Pause bars <-> Play triangle (split into two halves for smooth vertex morphing)
const PAUSE_LEFT = [6, 5, 10, 5, 10, 19, 6, 19] as const
const PAUSE_RIGHT = [14, 5, 18, 5, 18, 19, 14, 19] as const
const PLAY_LEFT = [7.5, 4.5, 13.5, 8.25, 13.5, 15.75, 7.5, 19.5] as const
const PLAY_RIGHT = [13.5, 8.25, 19.5, 12, 19.5, 12, 13.5, 15.75] as const

function lerpQuadPath(a: readonly number[], b: readonly number[], t: number): string {
  const p = a.map((v, i) => v + (b[i]! - v) * t)
  return `M${p[0]!.toFixed(2)} ${p[1]!.toFixed(2)} L${p[2]!.toFixed(2)} ${p[3]!.toFixed(2)} L${p[4]!.toFixed(2)} ${p[5]!.toFixed(2)} L${p[6]!.toFixed(2)} ${p[7]!.toFixed(2)} Z`
}

const PlayPauseMorphIcon = memo(function PlayPauseMorphIcon({
  isPlaying,
  reducedMotion,
}: {
  isPlaying: boolean
  reducedMotion: boolean
}) {
  const leftRef = useRef<SVGPathElement | null>(null)
  const rightRef = useRef<SVGPathElement | null>(null)
  const progressRef = useRef(isPlaying ? 0 : 1)

  useEffect(() => {
    const target = isPlaying ? 0 : 1
    const left = leftRef.current
    const right = rightRef.current
    if (!left || !right) return

    if (reducedMotion || typeof requestAnimationFrame !== 'function') {
      progressRef.current = target
      left.setAttribute('d', lerpQuadPath(PAUSE_LEFT, PLAY_LEFT, target))
      right.setAttribute('d', lerpQuadPath(PAUSE_RIGHT, PLAY_RIGHT, target))
      return
    }

    const startVal = progressRef.current
    if (Math.abs(target - startVal) < 0.001) return
    const startTime = performance.now()
    const duration = 240
    let raf = 0

    const tick = (now: number) => {
      const p = Math.min(1, (now - startTime) / duration)
      const eased = 1 - Math.pow(1 - p, 3)
      const value = startVal + (target - startVal) * eased
      progressRef.current = value
      left.setAttribute('d', lerpQuadPath(PAUSE_LEFT, PLAY_LEFT, value))
      right.setAttribute('d', lerpQuadPath(PAUSE_RIGHT, PLAY_RIGHT, value))
      if (p < 1) raf = requestAnimationFrame(tick)
    }

    raf = requestAnimationFrame(tick)
    return () => cancelAnimationFrame(raf)
  }, [isPlaying, reducedMotion])

  const initialT = isPlaying ? 0 : 1
  return (
    <svg className="size-7" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
      <path ref={leftRef} d={lerpQuadPath(PAUSE_LEFT, PLAY_LEFT, initialT)} />
      <path ref={rightRef} d={lerpQuadPath(PAUSE_RIGHT, PLAY_RIGHT, initialT)} />
    </svg>
  )
})

/** Design-time width (px) at which the controls are laid out — CSS zoom scales from this baseline */
const DESIGN_WIDTH = 300

const PLAY_MODE_CYCLE: PlayMode[] = ['sequential', 'loop-all', 'loop-one', 'shuffle']
/** A queue consumed as it plays never comes round again, so looping modes are not offered. */
const CONSUMING_PLAY_MODE_CYCLE: PlayMode[] = ['sequential', 'shuffle']

const PLAY_MODE_CONFIG: Record<PlayMode, { icon: typeof Repeat; label: string }> = {
  sequential: { icon: ArrowRightToLine, label: '顺序播放' },
  'loop-all': { icon: Repeat, label: '列表循环' },
  'loop-one': { icon: Repeat1, label: '单曲循环' },
  shuffle: { icon: Shuffle, label: '随机播放' },
}

interface PlayerControlsProps {
  onPlay: () => void
  onPause: () => void
  onSeek: (time: number) => void
  onNext: () => void
  onPrev: () => void
  onOpenQueue: () => void
  onStartVote: (action: VoteAction, payload?: Record<string, unknown>) => void
}

interface ProgressControlProps {
  disabled: boolean
  canSeek: boolean
  onSeek: (time: number) => void
}

/** Smooth emotion heatmap silhouette hovering above the progress rail (updates only on reaction/chat spikes). */
const ProgressHeatmapOverlay = memo(function ProgressHeatmapOverlay() {
  const trackId = usePlayerStore((s) => s.currentTrack?.id ?? null)
  const rev = useSyncExternalStore(subscribeTrackHeat, getHeatRevision, getHeatRevision)
  const bins = rev >= 0 ? getTrackHeatBins(trackId) : null
  if (!bins) return null

  let peak = 0
  for (let i = 0; i < bins.length; i++) {
    if (bins[i]! > peak) peak = bins[i]!
  }
  if (peak < 0.02) return null

  const w = 300
  const h = 22
  const pts = bins.map((v, i) => [(i / (bins.length - 1)) * w, h - 1 - v * (h - 3)] as const)
  let linePath = `M ${pts[0]![0].toFixed(1)} ${pts[0]![1].toFixed(1)}`
  for (let i = 1; i < pts.length; i++) {
    const prev = pts[i - 1]!
    const curr = pts[i]!
    const mx = (prev[0] + curr[0]) / 2
    const my = (prev[1] + curr[1]) / 2
    linePath += ` Q ${prev[0].toFixed(1)} ${prev[1].toFixed(1)} ${mx.toFixed(1)} ${my.toFixed(1)}`
  }
  const last = pts[pts.length - 1]!
  linePath += ` L ${last[0].toFixed(1)} ${last[1].toFixed(1)}`
  const areaPath = `${linePath} L ${w} ${h} L 0 ${h} Z`

  return (
    <svg
      aria-hidden="true"
      viewBox={`0 0 ${w} ${h}`}
      preserveAspectRatio="none"
      className="mt-heatmap-wave pointer-events-none absolute -top-4 left-0 h-[18px] w-full overflow-visible"
    >
      <path d={areaPath} className="mt-heatmap-wave__area" />
      <path d={linePath} className="mt-heatmap-wave__line" />
    </svg>
  )
})

/** Keep the 10 Hz playback clock isolated from the buttons and tooltips. */
const ProgressControl = memo(function ProgressControl({ disabled, canSeek, onSeek }: ProgressControlProps) {
  const currentTime = usePlayerStore((s) => s.currentTime)
  const isPlaying = usePlayerStore((s) => s.isPlaying)
  const duration = usePlayerStore((s) => s.duration)
  const [isSeeking, setIsSeeking] = useState(false)
  const [seekTime, setSeekTime] = useState(0)
  /**
   * 过渡提示：交叉淡化期间进度条本体随出歌节拍缓慢呼吸（粗细与亮度），
   * 下方垫一层很淡的呼吸柔光，时间行中央「过渡」同拍明灭。全部由 CSS 驱动，
   * 只动 opacity / transform，这里不跑 rAF。
   */
  const cue = useSyncExternalStore(subscribeTransitionCue, getActiveTransitionCue, getActiveTransitionCue)
  const cueEnabled = useSettingsStore((s) => s.transitionCueEnabled)
  const showRemainingTime = useSettingsStore((s) => s.showRemainingTime)
  const setShowRemainingTime = useSettingsStore((s) => s.setShowRemainingTime)
  const position = isSeeking ? seekTime : currentTime
  const transitioning = cue !== null && shouldDrawCue(cue, cueEnabled)
  // 与出歌速度同步呼吸：四拍一个来回；没测到 BPM 时用固定的 2.4 秒。
  const pulseSec = Math.min(3.2, Math.max(1.4, (cue?.periodSec ?? 0.6) * 4))

  return (
    <div
      className="mt-progress flex w-full flex-col gap-1"
      data-transition={transitioning ? 'true' : undefined}
      style={{ '--mt-transition-pulse': `${pulseSec}s` } as CSSProperties}
    >
      <div className="relative">
        <ProgressHeatmapOverlay />
        <span aria-hidden="true" className="mt-transition-glow">
          <span className="mt-transition-glow-inner" />
        </span>
        <BouncingSlider
          value={currentTime}
          max={duration}
          isPlaying={isPlaying}
          breathing={transitioning}
          breathPeriodSec={pulseSec}
          disabled={disabled || !canSeek}
          onPreview={setSeekTime}
          onSeeking={setIsSeeking}
          onCommit={(time) => {
            if (duration > 0) onSeek(time)
          }}
        />
      </div>
      <div className="relative flex w-full justify-between">
        <button
          type="button"
          onClick={() => setShowRemainingTime(!showRemainingTime)}
          className="text-xs tabular-nums text-white/50 transition-colors hover:text-white/80"
          aria-label={showRemainingTime ? '显示已播放时间' : '显示剩余时间'}
        >
          {showRemainingTime ? `-${formatTime(Math.max(0, duration - position))}` : formatTime(position)}
        </button>
        <span aria-hidden={!transitioning} className="mt-transition-label">
          <span className="mt-transition-label-inner">过渡</span>
        </span>
        <span className="text-xs tabular-nums text-white/50">{formatTime(duration)}</span>
      </div>
    </div>
  )
})

export const PlayerControls = memo(function PlayerControls({
  onPlay,
  onPause,
  onSeek,
  onNext,
  onPrev,
  onOpenQueue,
  onStartVote,
}: PlayerControlsProps) {
  const { socket } = useSocketContext()
  const prefersReducedMotion = Boolean(useReducedMotion())
  const isPlaying = usePlayerStore((s) => s.isPlaying)
  const duration = usePlayerStore((s) => s.duration)
  const controlsFft = useSettingsStore((s) => s.classicControlsFft)
  const currentTrack = usePlayerStore((s) => s.currentTrack)
  const isBuffering = Boolean(currentTrack && isPlaying && (!Number.isFinite(duration) || duration <= 0))
  const queueLength = useRoomStore((s) => s.room?.queue?.length ?? 0)
  const queueMode = useRoomStore((s) => s.room?.queueMode ?? 'keep')
  // What actually plays: a consumed queue does not honour a stored looping mode.
  const playMode = useRoomStore((s) => effectivePlayMode(s.room?.queueMode, s.room?.playMode ?? 'sequential'))
  const ability = useContext(AbilityContext)
  const canSeek = ability.can('seek', 'Player')
  const canPlay = ability.can('play', 'Player')
  const canSetMode = ability.can('set-mode', 'Player')
  const canVote = ability.can('vote', 'Player')
  const [skipCooldown, setSkipCooldown] = useState(false)
  const [playCooldown, setPlayCooldown] = useState(false)
  const [skipKick, setSkipKick] = useState<{ dir: 'prev' | 'next'; seq: number } | null>(null)
  const cooldownTimer = useRef<ReturnType<typeof setTimeout>>(null)
  const playCooldownTimer = useRef<ReturnType<typeof setTimeout>>(null)
  const wrapperRef = useRef<HTMLDivElement>(null)
  const innerRef = useRef<HTMLDivElement>(null)

  const disabled = !currentTrack
  // Clean up cooldown timers on unmount
  useEffect(() => {
    return () => {
      if (cooldownTimer.current) clearTimeout(cooldownTimer.current)
      if (playCooldownTimer.current) clearTimeout(playCooldownTimer.current)
    }
  }, [])

  // Scale entire controls area proportionally — like the cover image
  useLayoutEffect(() => {
    const wrapper = wrapperRef.current
    const inner = innerRef.current
    if (!wrapper || !inner) return
    const update = () => {
      inner.style.setProperty('zoom', String(wrapper.clientWidth / DESIGN_WIDTH))
    }
    update()
    const ro = new ResizeObserver(() => update())
    ro.observe(wrapper)
    return () => ro.disconnect()
  }, [])

  const handleSkip = (action: () => void, voteAction: 'next' | 'prev') => {
    if (skipCooldown) return
    setSkipKick((prev) => ({ dir: voteAction, seq: (prev?.seq ?? 0) + 1 }))
    if (ability.can(voteAction, 'Player')) {
      action()
    } else if (canVote) {
      onStartVote(voteAction)
    }
    setSkipCooldown(true)
    if (cooldownTimer.current) clearTimeout(cooldownTimer.current)
    cooldownTimer.current = setTimeout(() => setSkipCooldown(false), TIMING.PLAYER_NEXT_DEBOUNCE_MS)
  }

  const handlePlayPause = () => {
    if (playCooldown) return
    if (canPlay) {
      if (isPlaying) onPause()
      else onPlay()
    } else if (canVote) {
      onStartVote(isPlaying ? 'pause' : 'resume')
    }
    setPlayCooldown(true)
    if (playCooldownTimer.current) clearTimeout(playCooldownTimer.current)
    playCooldownTimer.current = setTimeout(() => setPlayCooldown(false), TIMING.PLAYER_NEXT_DEBOUNCE_MS)
  }

  const handlePlayModeToggle = () => {
    const cycle = queueMode === 'consume' ? CONSUMING_PLAY_MODE_CYCLE : PLAY_MODE_CYCLE
    const nextMode = cycle[(cycle.indexOf(playMode) + 1) % cycle.length]
    if (canSetMode) {
      socket.emit(EVENTS.PLAYER_SET_MODE, { mode: nextMode })
    } else if (canVote) {
      onStartVote('set-mode', { mode: nextMode })
    }
  }

  const modeConfig = PLAY_MODE_CONFIG[playMode]
  const ModeIcon = modeConfig.icon

  return (
    <div ref={wrapperRef} className="w-full">
      <div ref={innerRef} className="flex flex-col gap-6" style={{ width: DESIGN_WIDTH }}>
        {/* 1. Progress bar */}
        <ProgressControl disabled={disabled} canSeek={canSeek} onSeek={onSeek} />

        {/* 2. Controls row — left/right flex-1 keeps center truly centered */}
        {controlsFft ? (
          <AudioFFTVisualizer className="w-full" style={{ height: 48 }} />
        ) : (
          <div className="flex w-full items-center">
            {/* Left: play mode */}
            <div className="flex flex-1 items-center justify-start">
              <Tooltip delayDuration={300}>
                <TooltipTrigger asChild>
                  <motion.div whileTap={{ scale: 0.9 }}>
                    <Button
                      variant="ghost"
                      size="icon"
                      className="h-9 w-9 text-primary/75 hover:bg-primary/10 hover:text-primary"
                      onClick={handlePlayModeToggle}
                      disabled={!canSetMode && !canVote}
                      aria-label={modeConfig.label}
                    >
                      <AnimatePresence mode="wait" initial={false}>
                        <motion.div
                          key={playMode}
                          initial={{ scale: 0.6, opacity: 0 }}
                          animate={{ scale: 1, opacity: 1 }}
                          exit={{ scale: 0.6, opacity: 0 }}
                          transition={{ duration: 0.15 }}
                        >
                          <ModeIcon className="size-5" />
                        </motion.div>
                      </AnimatePresence>
                    </Button>
                  </motion.div>
                </TooltipTrigger>
                <TooltipContent>{modeConfig.label}</TooltipContent>
              </Tooltip>
            </div>

            {/* Center: prev + play/pause + next */}
            <div className="flex items-center gap-2">
              {queueMode === 'consume' ? (
                // What was heard has left a consumed queue, so there is nothing to go back to; keep the slot's size.
                <div className="h-9 w-9" aria-hidden="true" />
              ) : (
                <Tooltip delayDuration={300}>
                  <TooltipTrigger asChild>
                    <motion.div whileTap={{ scale: 0.9 }}>
                      <Button
                        variant="ghost"
                        size="icon"
                        className="h-9 w-9 text-primary/75 hover:bg-primary/10 hover:text-primary"
                        disabled={disabled || skipCooldown}
                        onClick={() => handleSkip(onPrev, 'prev')}
                        aria-label="上一首"
                      >
                        <span
                          key={skipKick?.dir === 'prev' ? skipKick.seq : 0}
                          className={skipKick?.dir === 'prev' ? 'mt-skip-kick-left inline-flex' : 'inline-flex'}
                        >
                          <SkipBack className="size-5" fill="currentColor" />
                        </span>
                      </Button>
                    </motion.div>
                  </TooltipTrigger>
                  <TooltipContent>上一首</TooltipContent>
                </Tooltip>
              )}

              <Tooltip delayDuration={300}>
                <TooltipTrigger asChild>
                  <motion.div whileHover={{ scale: 1.05 }} whileTap={{ scale: 0.92 }}>
                    <Button
                      variant="ghost"
                      size="icon"
                      data-buffering={isBuffering ? 'true' : undefined}
                      className="mt-play-btn relative h-14 w-14 rounded-full bg-primary/20 text-primary hover:bg-primary/30 hover:text-primary"
                      disabled={disabled || playCooldown}
                      onClick={handlePlayPause}
                      aria-label={isPlaying ? '暂停' : '播放'}
                    >
                      <span aria-hidden="true" className="mt-play-ring" />
                      <PlayPauseMorphIcon isPlaying={isPlaying} reducedMotion={prefersReducedMotion} />
                    </Button>
                  </motion.div>
                </TooltipTrigger>
                <TooltipContent>{isPlaying ? '暂停（空格）' : '播放（空格）'}</TooltipContent>
              </Tooltip>

              <Tooltip delayDuration={300}>
                <TooltipTrigger asChild>
                  <motion.div whileTap={{ scale: 0.9 }}>
                    <Button
                      variant="ghost"
                      size="icon"
                      className="h-9 w-9 text-primary/75 hover:bg-primary/10 hover:text-primary"
                      disabled={disabled || skipCooldown}
                      onClick={() => handleSkip(onNext, 'next')}
                      aria-label="下一首"
                    >
                      <span
                        key={skipKick?.dir === 'next' ? skipKick.seq : 0}
                        className={skipKick?.dir === 'next' ? 'mt-skip-kick-right inline-flex' : 'inline-flex'}
                      >
                        <SkipForward className="size-5" fill="currentColor" />
                      </span>
                    </Button>
                  </motion.div>
                </TooltipTrigger>
                <TooltipContent>下一首</TooltipContent>
              </Tooltip>
            </div>

            {/* Right: queue */}
            <div className="flex flex-1 items-center justify-end">
              <Tooltip delayDuration={300}>
                <TooltipTrigger asChild>
                  <motion.div whileTap={{ scale: 0.9 }}>
                    <Button
                      variant="ghost"
                      size="icon"
                      data-queue-target="true"
                      className="relative h-9 w-9 text-primary/75 hover:bg-primary/10 hover:text-primary"
                      onClick={onOpenQueue}
                      aria-label="播放列表"
                    >
                      <ListMusic className="size-5" />
                      {queueLength > 0 && (
                        <span className="absolute -right-1 -top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-white/90 px-1 text-[10px] font-semibold leading-none text-black">
                          <OdometerNumber value={queueLength} max={99} reducedMotion={prefersReducedMotion} />
                        </span>
                      )}
                    </Button>
                  </motion.div>
                </TooltipTrigger>
                <TooltipContent>播放列表</TooltipContent>
              </Tooltip>
            </div>
          </div>
        )}
      </div>
    </div>
  )
})
