import { useCallback, useEffect, useRef, type PointerEvent as ReactPointerEvent } from 'react'
import { Music } from 'lucide-react'
import { AnimatePresence, motion, useReducedMotion } from 'motion/react'
import type { RoomListItem } from '@music-together/shared'
import { RoomCard } from './RoomCard'
import { Skeleton } from '@/components/ui/skeleton'
import { OdometerNumber } from '@/components/ui/odometer-number'

interface RoomListSectionProps {
  rooms: RoomListItem[]
  isLoading: boolean
  onRoomClick: (room: RoomListItem) => void
}

export function RoomListSection({ rooms, isLoading, onRoomClick }: RoomListSectionProps) {
  const prefersReducedMotion = Boolean(useReducedMotion())
  const gridRef = useRef<HTMLDivElement | null>(null)
  const rafRef = useRef<number | null>(null)
  const pointerRef = useRef<{ x: number; y: number; activeCard: HTMLElement | null }>({
    x: -9999,
    y: -9999,
    activeCard: null,
  })

  const resetTilt = useCallback(() => {
    const grid = gridRef.current
    if (!grid) return
    delete grid.dataset.spotlight
    grid.querySelectorAll<HTMLElement>('.mt-room-card').forEach((card) => {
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
    grid.querySelectorAll<HTMLElement>('.mt-room-card').forEach((card) => {
      const rect = card.getBoundingClientRect()
      const localX = clientX - rect.left
      const localY = clientY - rect.top
      card.style.setProperty('--mt-card-glow-x', `${localX.toFixed(1)}px`)
      card.style.setProperty('--mt-card-glow-y', `${localY.toFixed(1)}px`)

      if (card === activeCard && rect.width > 0 && rect.height > 0) {
        const nx = localX / rect.width - 0.5
        const ny = localY / rect.height - 0.5
        card.dataset.tilting = 'true'
        card.style.setProperty('--mt-tilt-rx', `${(-ny * 6).toFixed(2)}deg`)
        card.style.setProperty('--mt-tilt-ry', `${(nx * 7).toFixed(2)}deg`)
        card.style.setProperty('--mt-glare-x', `${((localX / rect.width) * 100).toFixed(1)}%`)
        card.style.setProperty('--mt-glare-y', `${((localY / rect.height) * 100).toFixed(1)}%`)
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
      const activeCard = event.target instanceof Element ? event.target.closest<HTMLElement>('.mt-room-card') : null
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
    resetTilt()
  }, [resetTilt])

  useEffect(() => {
    return () => {
      if (rafRef.current !== null) {
        cancelAnimationFrame(rafRef.current)
        rafRef.current = null
      }
    }
  }, [])

  return (
    <>
      <div className="mb-4">
        <h2 className="inline-flex items-center gap-2 text-lg font-semibold text-foreground/85">
          <span
            aria-hidden="true"
            className="mt-live-dot"
            data-active={!isLoading && rooms.length > 0 ? 'true' : undefined}
          />
          <span>活跃房间</span>
          {!isLoading && rooms.length > 0 && (
            <span className="inline-flex items-center text-sm font-normal tabular-nums text-muted-foreground">
              (<OdometerNumber value={rooms.length} reducedMotion={prefersReducedMotion} />)
            </span>
          )}
        </h2>
      </div>

      {isLoading ? (
        <div className="grid gap-3.5 sm:grid-cols-2 lg:grid-cols-3">
          {Array.from({ length: 3 }).map((_, i) => (
            <div
              key={i}
              style={{ animationDelay: `${i * 180}ms` }}
              className="mt-card mt-skel-wave flex min-h-[126px] flex-col justify-between overflow-hidden rounded-2xl p-4 sm:p-5"
            >
              <div className="flex items-start gap-3">
                <Skeleton className="h-[52px] w-[52px] shrink-0 rounded-xl sm:h-[60px] sm:w-[60px]" />
                <div className="flex-1 space-y-2 pt-1">
                  <Skeleton className="h-4 w-2/3" />
                  <Skeleton className="h-3 w-1/2" />
                </div>
              </div>
              <div className="mt-3.5 flex items-center justify-between">
                <Skeleton className="h-5 w-14 rounded-full" />
                <Skeleton className="h-3 w-16" />
              </div>
            </div>
          ))}
        </div>
      ) : rooms.length === 0 ? (
        <motion.div
          initial={prefersReducedMotion ? { opacity: 1 } : { opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.4, delay: prefersReducedMotion ? 0 : 0.16, ease: [0.22, 1, 0.36, 1] }}
          className="mt-card flex flex-col items-center gap-4 rounded-2xl border-dashed bg-card/50 px-8 py-16 text-center"
        >
          <div className="mt-empty-orb" aria-hidden="true">
            <Music className="h-7 w-7 text-primary/80" />
          </div>
          <div>
            <p className="text-base font-medium text-foreground/75">还没有活跃的房间</p>
            <p className="mt-1 text-sm text-muted-foreground">创建一个房间，邀请朋友一起听歌</p>
          </div>
        </motion.div>
      ) : (
        <div
          ref={gridRef}
          onPointerMove={handleGridPointerMove}
          onPointerLeave={handleGridPointerLeave}
          className="mt-room-grid grid gap-3.5 sm:grid-cols-2 lg:grid-cols-3"
        >
          <AnimatePresence mode="popLayout" initial={false}>
            {rooms.map((room, i) => (
              <RoomCard key={room.id} room={room} index={i} onClick={onRoomClick} />
            ))}
          </AnimatePresence>
        </div>
      )}
    </>
  )
}
