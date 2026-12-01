import { useCallback, useMemo, type FormEvent, type MouseEvent as ReactMouseEvent } from 'react'
import { Plus } from 'lucide-react'
import { motion, useReducedMotion } from 'motion/react'
import type { HomeMusicMotif, RoomListItem } from '@music-together/shared'
import { OdometerNumber } from '@/components/ui/odometer-number'
import { triggerMicroSparks } from '@/lib/microSparks'
import { HomeMusicDeck } from './HomeMusicDeck'

export interface ClickOrigin {
  x: number
  y: number
}

interface HeroSectionProps {
  rooms: RoomListItem[]
  isLoading: boolean
  directRoomId: string
  onDirectRoomIdChange: (value: string) => void
  onCreateClick: () => void
  onDirectJoin: (origin?: ClickOrigin) => void
  onRoomClick: (room: RoomListItem, origin?: ClickOrigin) => void
  actionLoading: boolean
  wallpaperUrl?: string
  motif: HomeMusicMotif
  selectedRoomId: string | null
  onSelectRoomId: (roomId: string) => void
  tintHexLabel?: string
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
  wallpaperUrl,
  motif,
  selectedRoomId,
  onSelectRoomId,
  tintHexLabel,
}: HeroSectionProps) {
  const prefersReducedMotion = Boolean(useReducedMotion())

  const stats = useMemo(() => {
    const playingRooms = rooms.filter((r) => Boolean(r.currentTrackTitle)).length
    const totalListeners = rooms.reduce((acc, r) => acc + r.userCount, 0)
    return {
      roomCount: rooms.length,
      playingRooms,
      totalListeners,
    }
  }, [rooms])

  const handleCreate = useCallback(
    (event: ReactMouseEvent<HTMLButtonElement>) => {
      triggerMicroSparks(event.clientX, event.clientY, event.currentTarget)
      onCreateClick()
    },
    [onCreateClick],
  )

  const handleFormSubmit = useCallback(
    (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault()
      const rect = event.currentTarget.getBoundingClientRect()
      onDirectJoin({ x: rect.left + rect.width * 0.7, y: rect.top + rect.height * 0.5 })
    },
    [onDirectJoin],
  )

  const joinReady = directRoomId.trim().length > 0
  const enterEase = [0.22, 1, 0.36, 1] as const

  return (
    <section aria-label="首页欢迎与精选音乐房间" className="hs-wall-host">
      {wallpaperUrl && (
        <div className="hs-spill-outer" aria-hidden="true">
          <img src={wallpaperUrl} alt="" decoding="async" />
        </div>
      )}

      <div className="hs-container">
        <motion.div
          className="hs-outer"
          initial={prefersReducedMotion ? { opacity: 0 } : { opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: prefersReducedMotion ? 0.16 : 0.42, ease: enterEase }}
        >
          <div className="hs-frame">
            <span className="hs-frame-rim" aria-hidden="true" />
            {wallpaperUrl && (
              <div className="hs-frame-art-wrap" aria-hidden="true">
                <img src={wallpaperUrl} alt="" decoding="async" className="hs-frame-art-blur" />
                <img src={wallpaperUrl} alt="" fetchPriority="high" decoding="async" className="hs-frame-art" />
                <div className="hs-frame-scrim" />
              </div>
            )}

            <div className="hs-hero-grid">
              <div className="hs-hero-left">
                <motion.h1
                  className="hs-hero-h1"
                  initial={prefersReducedMotion ? false : { opacity: 0, y: 12 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ duration: 0.38, delay: 0.04, ease: enterEase }}
                >
                  和朋友同步<span className="hs-hero-em">听一首歌</span>
                </motion.h1>
                <motion.p
                  className="hs-hero-p"
                  initial={prefersReducedMotion ? false : { opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ duration: 0.36, delay: 0.09, ease: enterEase }}
                >
                  开一间房邀好友同听，或点进正在播放的房间直接加入。
                </motion.p>

                <motion.div
                  className="hs-actions"
                  initial={prefersReducedMotion ? false : { opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ duration: 0.36, delay: 0.14, ease: enterEase }}
                >
                  <button
                    type="button"
                    onClick={handleCreate}
                    disabled={actionLoading}
                    className="hs-btn-create !h-[48px] !px-6 !text-[14.5px] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white/80 disabled:pointer-events-none disabled:opacity-50"
                  >
                    <Plus className="hs-btn-create__plus h-4 w-4 shrink-0" aria-hidden="true" />
                    <span>创建听歌房</span>
                  </button>

                  <form className="hs-join-form" onSubmit={handleFormSubmit} noValidate>
                    <div className="hs-join-trough !h-[48px]">
                      <span aria-hidden="true" className="select-none font-mono text-sm font-bold text-white/50">
                        #
                      </span>
                      <input
                        type="text"
                        value={directRoomId}
                        onChange={(e) => onDirectRoomIdChange(e.target.value)}
                        placeholder="输入房间号加入..."
                        aria-label="输入房间号"
                        autoComplete="off"
                      />
                      <button
                        type="submit"
                        disabled={actionLoading}
                        data-ready={joinReady ? 'true' : 'false'}
                        className="hs-join-go !h-[36px] !px-4 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white/80 disabled:pointer-events-none disabled:opacity-50"
                      >
                        <span>加入</span>
                      </button>
                    </div>
                  </form>
                </motion.div>

                {stats.roomCount > 0 && (
                  <motion.div
                    className="hs-stats"
                    initial={prefersReducedMotion ? false : { opacity: 0, y: 8 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ duration: 0.34, delay: 0.19, ease: enterEase }}
                  >
                    <span>
                      <span className="hs-live-dot" aria-hidden="true" />
                      <strong>
                        <OdometerNumber
                          value={stats.playingRooms > 0 ? stats.playingRooms : stats.roomCount}
                          reducedMotion={prefersReducedMotion}
                        />
                      </strong>{' '}
                      {stats.playingRooms > 0 ? '个房间热播中' : '个房间已就绪'}
                    </span>
                    {stats.totalListeners > 0 && (
                      <span>
                        <strong>
                          <OdometerNumber value={stats.totalListeners} reducedMotion={prefersReducedMotion} />
                        </strong>{' '}
                        人正在同听，点任意房间即可加入
                      </span>
                    )}
                  </motion.div>
                )}
              </div>

              <motion.div
                className="hs-hero-right"
                initial={prefersReducedMotion ? false : { opacity: 0, y: 14, scale: 0.985 }}
                animate={{ opacity: 1, y: 0, scale: 1 }}
                transition={{ duration: 0.44, delay: 0.1, ease: enterEase }}
              >
                <HomeMusicDeck
                  rooms={rooms}
                  isLoading={isLoading}
                  motif={motif}
                  selectedRoomId={selectedRoomId}
                  onSelectRoomId={onSelectRoomId}
                  onRoomClick={onRoomClick}
                  onCreateClick={onCreateClick}
                />
              </motion.div>
            </div>
          </div>

          <div className="hs-passepartout-foot" aria-hidden="true">
            <span>Music Together · 同步听歌客厅</span>
            <span className="font-mono">LISTENING ROOM · TINT {(tintHexLabel ?? '#131117').toUpperCase()}</span>
          </div>
        </motion.div>
        <div className="hs-below-spacer" aria-hidden="true" />
      </div>
    </section>
  )
}
