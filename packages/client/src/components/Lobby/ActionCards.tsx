import { useCallback, useEffect, useRef, type PointerEvent as ReactPointerEvent } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { ArrowRight, Home, LogIn } from 'lucide-react'
import { motion, useReducedMotion } from 'motion/react'

interface ActionCardsProps {
  directRoomId: string
  onDirectRoomIdChange: (value: string) => void
  onCreateClick: () => void
  onDirectJoin: () => void
  actionLoading: boolean
}

const CARD_EASE = [0.22, 1, 0.36, 1] as const

export function ActionCards({
  directRoomId,
  onDirectRoomIdChange,
  onCreateClick,
  onDirectJoin,
  actionLoading,
}: ActionCardsProps) {
  const prefersReducedMotion = Boolean(useReducedMotion())
  const gridRef = useRef<HTMLDivElement | null>(null)
  const rafRef = useRef<number | null>(null)
  const pointerRef = useRef<{ x: number; y: number; activeCard: HTMLElement | null }>({
    x: -9999,
    y: -9999,
    activeCard: null,
  })

  const resetCards = useCallback(() => {
    const grid = gridRef.current
    if (!grid) return
    delete grid.dataset.spotlight
    grid.querySelectorAll<HTMLElement>('.mt-action-card').forEach((card) => {
      card.dataset.tilting = 'false'
      card.style.setProperty('--mt-tilt-rx', '0deg')
      card.style.setProperty('--mt-tilt-ry', '0deg')
    })
  }, [])

  const flushPointerFx = useCallback(() => {
    rafRef.current = null
    const grid = gridRef.current
    if (!grid || prefersReducedMotion) return

    const { x: clientX, y: clientY, activeCard } = pointerRef.current
    grid.querySelectorAll<HTMLElement>('.mt-action-card').forEach((card) => {
      const rect = card.getBoundingClientRect()
      const localX = clientX - rect.left
      const localY = clientY - rect.top
      card.style.setProperty('--mt-card-glow-x', `${localX.toFixed(1)}px`)
      card.style.setProperty('--mt-card-glow-y', `${localY.toFixed(1)}px`)

      if (card === activeCard && rect.width > 0 && rect.height > 0) {
        const nx = localX / rect.width - 0.5
        const ny = localY / rect.height - 0.5
        card.dataset.tilting = 'true'
        card.style.setProperty('--mt-tilt-rx', `${(-ny * 4.2).toFixed(2)}deg`)
        card.style.setProperty('--mt-tilt-ry', `${(nx * 4.8).toFixed(2)}deg`)
      } else if (card.dataset.tilting === 'true') {
        card.dataset.tilting = 'false'
        card.style.setProperty('--mt-tilt-rx', '0deg')
        card.style.setProperty('--mt-tilt-ry', '0deg')
      }
    })
  }, [prefersReducedMotion])

  const handleGridPointerMove = useCallback(
    (event: ReactPointerEvent<HTMLDivElement>) => {
      if (event.pointerType !== 'mouse' || prefersReducedMotion) return
      const grid = gridRef.current
      if (!grid) return
      grid.dataset.spotlight = 'true'
      const activeCard = event.target instanceof Element ? event.target.closest<HTMLElement>('.mt-action-card') : null
      pointerRef.current = { x: event.clientX, y: event.clientY, activeCard }
      if (rafRef.current === null) {
        rafRef.current = requestAnimationFrame(flushPointerFx)
      }
    },
    [flushPointerFx, prefersReducedMotion],
  )

  const handleGridPointerLeave = useCallback(() => {
    pointerRef.current.activeCard = null
    if (rafRef.current !== null) {
      cancelAnimationFrame(rafRef.current)
      rafRef.current = null
    }
    resetCards()
  }, [resetCards])

  useEffect(() => {
    return () => {
      if (rafRef.current !== null) {
        cancelAnimationFrame(rafRef.current)
        rafRef.current = null
      }
    }
  }, [])

  const joinReady = directRoomId.trim().length > 0

  return (
    <div
      ref={gridRef}
      onPointerMove={handleGridPointerMove}
      onPointerLeave={handleGridPointerLeave}
      className="mt-action-grid mb-10 grid gap-4 sm:grid-cols-2"
    >
      {/* Create room card */}
      <motion.div
        initial={prefersReducedMotion ? { opacity: 1 } : { opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.46, delay: prefersReducedMotion ? 0 : 0.14, ease: CARD_EASE }}
        className="mt-card mt-action-card flex flex-col justify-between rounded-2xl p-5"
      >
        <span aria-hidden="true" className="mt-action-card__border-glow" />
        <span aria-hidden="true" className="mt-action-card__inner-glow" />

        <div className="relative z-10 mb-4">
          <div className="mb-2 flex items-center gap-2">
            <div className="mt-icon-box mt-action-card__icon h-9 w-9">
              <Home className="h-4 w-4 text-primary" />
            </div>
            <h2 className="text-base font-semibold text-foreground">创建房间</h2>
          </div>
          <p className="text-xs text-muted-foreground">新建一个房间，分享房间号邀请朋友加入</p>
        </div>
        <Button onClick={onCreateClick} className="mt-btn-shimmer relative z-10 w-full">
          <Home className="mr-2 h-4 w-4" />
          创建房间
        </Button>
      </motion.div>

      {/* Join room card */}
      <motion.div
        initial={prefersReducedMotion ? { opacity: 1 } : { opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.46, delay: prefersReducedMotion ? 0 : 0.22, ease: CARD_EASE }}
        className="mt-card mt-action-card flex flex-col justify-between rounded-2xl p-5"
      >
        <span aria-hidden="true" className="mt-action-card__border-glow" />
        <span aria-hidden="true" className="mt-action-card__inner-glow" />

        <div className="relative z-10 mb-4">
          <div className="mb-2 flex items-center gap-2">
            <div className="mt-icon-box mt-action-card__icon h-9 w-9">
              <LogIn className="h-4 w-4 text-primary" />
            </div>
            <h2 className="text-base font-semibold text-foreground">加入房间</h2>
          </div>
          <p className="text-xs text-muted-foreground">输入房间号直接加入已有房间</p>
        </div>
        <div className="relative z-10 flex gap-2">
          <Input
            placeholder="输入房间号..."
            value={directRoomId}
            onChange={(e) => onDirectRoomIdChange(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && onDirectJoin()}
            className="mt-join-input flex-1"
          />
          <Button
            variant="secondary"
            onClick={onDirectJoin}
            disabled={actionLoading}
            data-ready={joinReady ? 'true' : undefined}
            className="mt-join-btn gap-1"
          >
            <span>加入</span>
            <ArrowRight className="mt-join-btn__arrow h-3.5 w-3.5" />
          </Button>
        </div>
      </motion.div>
    </div>
  )
}
