import { memo, useEffect, useRef } from 'react'
import { EVENTS, type RoomReactionEvent, type RoomReactionType } from '@music-together/shared'
import { Flame, Heart, Music, Sparkles } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover'
import { Tooltip, TooltipContent, TooltipTrigger } from '@/components/ui/tooltip'
import { useSocketEvent } from '@/hooks/useSocketEvent'
import { useSocketContext } from '@/providers/socket-context'
import { useState } from 'react'

const MAX_ACTIVE_PARTICLES = 24

const REACTION_META: ReadonlyArray<{
  type: RoomReactionType
  label: string
  icon: typeof Heart
  colorClass: string
  svgMarkup: string
}> = [
  {
    type: 'heart',
    label: '心动',
    icon: Heart,
    colorClass: 'text-rose-400',
    svgMarkup:
      '<svg viewBox="0 0 24 24" fill="currentColor" class="h-6 w-6 text-rose-400"><path d="M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z"/></svg>',
  },
  {
    type: 'note',
    label: '好听',
    icon: Music,
    colorClass: 'text-primary',
    svgMarkup:
      '<svg viewBox="0 0 24 24" fill="currentColor" class="h-6 w-6 text-primary"><path d="M12 3v10.55c-.59-.34-1.27-.55-2-.55-2.21 0-4 1.79-4 4s1.79 4 4 4 4-1.79 4-4V7h4V3h-6z"/></svg>',
  },
  {
    type: 'spark',
    label: '神仙副歌',
    icon: Sparkles,
    colorClass: 'text-sky-300',
    svgMarkup:
      '<svg viewBox="0 0 24 24" fill="currentColor" class="h-6 w-6 text-sky-300"><path d="M12 2l2.4 7.2L22 12l-7.6 2.8L12 22l-2.4-7.2L2 12l7.6-2.8z"/></svg>',
  },
  {
    type: 'flame',
    label: '燃起来',
    icon: Flame,
    colorClass: 'text-orange-400',
    svgMarkup:
      '<svg viewBox="0 0 24 24" fill="currentColor" class="h-6 w-6 text-orange-400"><path d="M13.5.67s.74 2.65.74 4.8c0 2.06-1.35 3.73-3.41 3.73-2.07 0-3.63-1.67-3.63-3.73l.03-.36C5.21 7.51 4 10.62 4 14c0 4.42 3.58 8 8 8s8-3.58 8-8C20 8.61 17.41 3.8 13.5.67z"/></svg>',
  },
]

const SVG_BY_TYPE: Record<RoomReactionType, string> = {
  heart: REACTION_META[0].svgMarkup,
  note: REACTION_META[1].svgMarkup,
  spark: REACTION_META[2].svgMarkup,
  flame: REACTION_META[3].svgMarkup,
}

interface ActiveParticle {
  el: HTMLDivElement
  start: number
  duration: number
  rise: number
  swayAmp: number
  swayDir: number
}

/**
 * Full-stage floating reaction overlay driven by a single zero-re-render rAF loop.
 * Listens to room:reaction broadcasts and cleans up all nodes on unmount.
 */
export const RoomReactionsOverlay = memo(function RoomReactionsOverlay() {
  const containerRef = useRef<HTMLDivElement | null>(null)
  const particlesRef = useRef<ActiveParticle[]>([])
  const rafRef = useRef<number | null>(null)

  const tick = (now: number) => {
    const host = containerRef.current
    const list = particlesRef.current
    if (!host || list.length === 0) {
      rafRef.current = null
      return
    }

    const stage = host.closest<HTMLElement>('.mt-player-stage')
    const rawBeat = stage ? Number.parseFloat(stage.style.getPropertyValue('--mt-beat-energy') || '0') : 0
    const beatBoost = Number.isFinite(rawBeat) ? rawBeat * 0.2 : 0

    for (let i = list.length - 1; i >= 0; i--) {
      const p = list[i]!
      const progress = Math.min(1, (now - p.start) / p.duration)
      if (progress >= 1) {
        p.el.remove()
        list.splice(i, 1)
        continue
      }

      const y = -p.rise * (1 - Math.pow(1 - progress, 1.85))
      const x = Math.sin(progress * Math.PI * 2.1) * p.swayAmp * p.swayDir
      const baseScale = progress < 0.14 ? (progress / 0.14) * 1.12 : 1 - progress * 0.22
      const scale = baseScale * (1 + beatBoost)
      const opacity = progress < 0.12 ? progress / 0.12 : progress > 0.72 ? (1 - progress) / 0.28 : 1

      p.el.style.transform = `translate3d(${x.toFixed(1)}px, ${y.toFixed(1)}px, 0) scale(${scale.toFixed(2)})`
      p.el.style.opacity = opacity.toFixed(2)
    }

    if (list.length > 0) {
      rafRef.current = requestAnimationFrame(tick)
    } else {
      rafRef.current = null
    }
  }

  useSocketEvent(EVENTS.ROOM_REACTION, (event: RoomReactionEvent) => {
    const host = containerRef.current
    if (!host) return
    if (typeof window !== 'undefined' && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) return

    const list = particlesRef.current
    while (list.length >= MAX_ACTIVE_PARTICLES) {
      const oldest = list.shift()
      oldest?.el.remove()
    }

    const el = document.createElement('div')
    el.className = 'mt-reaction-particle'
    el.style.left = `${(18 + Math.random() * 64).toFixed(1)}%`
    el.innerHTML = SVG_BY_TYPE[event.reaction] ?? SVG_BY_TYPE.note
    host.appendChild(el)

    list.push({
      el,
      start: performance.now(),
      duration: 1700 + Math.random() * 500,
      rise: 220 + Math.random() * 140,
      swayAmp: 14 + Math.random() * 20,
      swayDir: Math.random() > 0.5 ? 1 : -1,
    })

    if (rafRef.current === null) {
      rafRef.current = requestAnimationFrame(tick)
    }
  })

  useEffect(() => {
    return () => {
      if (rafRef.current !== null) {
        cancelAnimationFrame(rafRef.current)
        rafRef.current = null
      }
      for (const p of particlesRef.current) p.el.remove()
      particlesRef.current = []
    }
  }, [])

  return (
    <div
      ref={containerRef}
      aria-hidden="true"
      className="pointer-events-none absolute inset-0 z-25 overflow-hidden"
    />
  )
})

/** Compact popover trigger button to emit room-wide floating reactions. */
export const RoomReactionButton = memo(function RoomReactionButton({ className }: { className?: string }) {
  const { socket } = useSocketContext()
  const [open, setOpen] = useState(false)

  const emitReaction = (reaction: RoomReactionType) => {
    socket.emit(EVENTS.ROOM_REACTION, { reaction })
  }

  return (
    <Tooltip delayDuration={300} open={open ? false : undefined}>
      <Popover open={open} onOpenChange={setOpen}>
        <TooltipTrigger asChild>
          <PopoverTrigger asChild>
            <Button
              type="button"
              variant="ghost"
              size="icon"
              className={className}
              aria-label="发送共鸣互动"
            >
              <Sparkles className="size-[1.15em]" />
            </Button>
          </PopoverTrigger>
        </TooltipTrigger>
        <TooltipContent>打 Call 共鸣</TooltipContent>
        <PopoverContent
          side="top"
          align="center"
          className="flex w-auto items-center gap-1 rounded-full border-white/12 bg-background/90 p-1.5 shadow-xl backdrop-blur-xl"
        >
          {REACTION_META.map(({ type, label, icon: Icon, colorClass }) => (
            <Button
              key={type}
              type="button"
              variant="ghost"
              size="icon"
              className="h-9 w-9 min-h-11 min-w-11 rounded-full transition-transform hover:scale-110 hover:bg-white/10 active:scale-90 sm:min-h-0 sm:min-w-0"
              onClick={() => emitReaction(type)}
              aria-label={label}
              title={label}
            >
              <Icon className={`size-4 ${colorClass}`} fill="currentColor" />
            </Button>
          ))}
        </PopoverContent>
      </Popover>
    </Tooltip>
  )
})
