import { useCallback, useMemo, useRef, type MouseEvent as ReactMouseEvent } from 'react'
import { ArrowRight, Plus } from 'lucide-react'
import { motion, useReducedMotion } from 'motion/react'
import type { RoomListItem } from '@music-together/shared'
import { OdometerNumber } from '@/components/ui/odometer-number'
import { triggerMicroSparks } from '@/lib/microSparks'
import { LiveTurntableShowcase } from './LiveTurntableShowcase'

interface HeroSectionProps {
  rooms: RoomListItem[]
  isLoading: boolean
  directRoomId: string
  onDirectRoomIdChange: (value: string) => void
  onCreateClick: () => void
  onDirectJoin: () => void
  onRoomClick: (room: RoomListItem) => void
  actionLoading: boolean
}

const SPRING_REVEAL = {
  type: 'spring' as const,
  stiffness: 320,
  damping: 26,
  mass: 0.85,
}

export function HeroSection({
  rooms,
  isLoading,
  directRoomId,
  onDirectRoomIdChange,
  onCreateClick,
  onDirectJoin,
  onRoomClick,
  actionLoading,
}: HeroSectionProps) {
  const prefersReducedMotion = Boolean(useReducedMotion())
  const createBtnRef = useRef<HTMLButtonElement | null>(null)

  const stats = useMemo(() => {
    const playingRooms = rooms.filter((r) => Boolean(r.currentTrackTitle)).length
    const totalListeners = rooms.reduce((acc, r) => acc + r.userCount, 0)
    return {
      roomCount: rooms.length,
      playingRooms,
      totalListeners,
    }
  }, [rooms])

  const triggerJellyBoing = useCallback(
    (el: HTMLElement | null) => {
      if (!el || prefersReducedMotion) return
      el.classList.remove('mt-jelly-boing')
      void el.offsetWidth
      el.classList.add('mt-jelly-boing')
    },
    [prefersReducedMotion],
  )

  const handleCreate = useCallback(
    (event: ReactMouseEvent<HTMLButtonElement>) => {
      triggerJellyBoing(createBtnRef.current)
      triggerMicroSparks(event.clientX, event.clientY, event.currentTarget)
      onCreateClick()
    },
    [onCreateClick, triggerJellyBoing],
  )

  const handleJoinClick = useCallback(
    (event: ReactMouseEvent<HTMLButtonElement>) => {
      triggerJellyBoing(event.currentTarget)
      if (directRoomId.trim()) {
        triggerMicroSparks(event.clientX, event.clientY, event.currentTarget)
      }
      onDirectJoin()
    },
    [directRoomId, onDirectJoin, triggerJellyBoing],
  )

  const joinReady = directRoomId.trim().length > 0

  return (
    <section
      aria-label="大厅操作与热门唱片"
      className="relative mb-9 pt-2 sm:mb-11 sm:pt-4"
    >
      <div className="grid grid-cols-1 items-center gap-8 lg:grid-cols-12 lg:gap-10">
        {/* Left: Clean human typography + Q-bouncy tactile actions */}
        <div className="flex flex-col items-start lg:col-span-6">
          <motion.h1
            initial={prefersReducedMotion ? { opacity: 1 } : { opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={prefersReducedMotion ? { duration: 0.01 } : SPRING_REVEAL}
            className="text-[30px] font-bold leading-[1.16] tracking-tight text-foreground sm:text-[38px]"
          >
            和朋友一起听歌
          </motion.h1>

          <motion.p
            initial={prefersReducedMotion ? { opacity: 1 } : { opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            transition={prefersReducedMotion ? { duration: 0.01 } : { ...SPRING_REVEAL, delay: 0.05 }}
            className="mt-2.5 text-sm leading-relaxed text-muted-foreground"
          >
            建一个房间，或者输入房间号直接进去。
          </motion.p>

          {/* Q-Bouncy Action Row: Liquid Island Bloom Create + Elastic Expanding Join Pill */}
          <motion.div
            initial={prefersReducedMotion ? { opacity: 1 } : { opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={prefersReducedMotion ? { duration: 0.01 } : { ...SPRING_REVEAL, delay: 0.1 }}
            className="mt-6 flex w-full flex-col gap-3 sm:flex-row sm:items-center"
          >
            <button
              ref={createBtnRef}
              type="button"
              onClick={handleCreate}
              disabled={actionLoading}
              onAnimationEnd={(e) => e.currentTarget.classList.remove('mt-jelly-boing')}
              className="mt-jelly-island-btn inline-flex h-[46px] shrink-0 items-center justify-center rounded-full px-5 text-sm font-semibold focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/70 focus-visible:ring-offset-2 focus-visible:ring-offset-background disabled:pointer-events-none disabled:opacity-50"
            >
              <Plus className="mt-jelly-island-btn__plus mr-2 h-4 w-4 shrink-0" aria-hidden="true" />
              <span>创建房间</span>
              <span aria-hidden="true" className="mt-jelly-island-btn__extra">
                <span className="mt-jelly-island-btn__badge">
                  <ArrowRight className="h-3 w-3" />
                </span>
              </span>
            </button>

            <div
              data-has-value={joinReady ? 'true' : undefined}
              className="mt-elastic-join flex h-[46px] w-full items-center gap-1.5 rounded-full pl-4 pr-1.5"
            >
              <span
                aria-hidden="true"
                className="mt-elastic-join__hash select-none font-mono text-sm font-bold text-muted-foreground/55"
              >
                #
              </span>
              <input
                type="text"
                value={directRoomId}
                onChange={(e) => onDirectRoomIdChange(e.target.value)}
                onKeyDown={(e) => e.key === 'Enter' && onDirectJoin()}
                placeholder="输入房间号..."
                aria-label="输入房间号"
                className="h-full min-w-0 flex-1 bg-transparent text-sm text-foreground placeholder:text-muted-foreground/55 focus:outline-none"
              />
              <button
                type="button"
                onClick={handleJoinClick}
                disabled={actionLoading}
                data-ready={joinReady ? 'true' : undefined}
                onAnimationEnd={(e) => e.currentTarget.classList.remove('mt-jelly-boing')}
                className="mt-elastic-join__go inline-flex h-[34px] shrink-0 items-center gap-1 rounded-full px-3.5 text-xs font-semibold focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/70 disabled:pointer-events-none disabled:opacity-50"
              >
                <span>加入</span>
                <ArrowRight className="mt-elastic-join__arrow h-3.5 w-3.5" aria-hidden="true" />
              </button>
            </div>
          </motion.div>

          {/* Subtle factual stats — omit "0 人在线" so quiet lobbies stay graceful */}
          {stats.roomCount > 0 && (
            <motion.div
              initial={prefersReducedMotion ? { opacity: 1 } : { opacity: 0 }}
              animate={{ opacity: 1 }}
              transition={{ duration: 0.35, delay: prefersReducedMotion ? 0 : 0.16 }}
              className="mt-5 flex items-center gap-4 text-xs text-muted-foreground/75"
            >
              <span className="inline-flex items-center gap-1.5 tabular-nums">
                <span
                  aria-hidden="true"
                  className="mt-live-dot !h-1.5 !w-1.5"
                  data-active={stats.playingRooms > 0 ? 'true' : undefined}
                />
                <strong className="font-semibold text-foreground/90">
                  <OdometerNumber
                    value={stats.playingRooms > 0 ? stats.playingRooms : stats.roomCount}
                    reducedMotion={prefersReducedMotion}
                  />
                </strong>
                <span>{stats.playingRooms > 0 ? '个房间播放中' : '个房间就绪'}</span>
              </span>
              {stats.totalListeners > 0 && (
                <span className="inline-flex items-center gap-1 tabular-nums">
                  <strong className="font-semibold text-foreground/90">
                    <OdometerNumber value={stats.totalListeners} reducedMotion={prefersReducedMotion} />
                  </strong>
                  <span>人在线</span>
                </span>
              )}
            </motion.div>
          )}
        </div>

        {/* Right: Stacked Physical Vinyl Crate */}
        <div className="lg:col-span-6">
          <LiveTurntableShowcase
            rooms={rooms}
            isLoading={isLoading}
            onRoomClick={onRoomClick}
            onCreateClick={onCreateClick}
          />
        </div>
      </div>
    </section>
  )
}
