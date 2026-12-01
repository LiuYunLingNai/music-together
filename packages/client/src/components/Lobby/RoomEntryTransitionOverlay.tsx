import { useMemo, useState, type CSSProperties } from 'react'
import { Disc3 } from 'lucide-react'
import { AnimatePresence, motion, useReducedMotion } from 'motion/react'
import { getDirectCoverUrl, getProxiedCoverUrl } from '@/lib/cover'

export interface EnteringRoomPreview {
  id: string
  name: string
  trackTitle?: string | null
  trackArtist?: string | null
  cover?: string | null
  origin: { x: number; y: number }
}

function PortalCover({ rawCover, title }: { rawCover?: string | null; title: string }) {
  const candidates = useMemo(() => {
    const trimmed = rawCover?.trim()
    if (!trimmed) return []
    const direct = getDirectCoverUrl(trimmed)
    const proxied = getProxiedCoverUrl(direct)
    return direct === proxied ? [direct] : [direct, proxied]
  }, [rawCover])

  const [index, setIndex] = useState(0)
  const activeUrl = candidates[index] ?? null

  if (!activeUrl) {
    return <Disc3 className="h-9 w-9 text-white/70" aria-hidden="true" />
  }

  return (
    <img
      src={activeUrl}
      width={96}
      height={96}
      alt={title}
      decoding="async"
      referrerPolicy="no-referrer"
      onError={() => setIndex((i) => i + 1)}
    />
  )
}

export function RoomEntryTransitionOverlay({ entering }: { entering: EnteringRoomPreview | null }) {
  const prefersReducedMotion = Boolean(useReducedMotion())

  return (
    <AnimatePresence>
      {entering && (
        <motion.div
          key={entering.id}
          role="status"
          aria-live="polite"
          aria-label={`正在进入房间 ${entering.name}`}
          className="hs-entry-portal"
          style={
            {
              '--hs-portal-x': `${Math.round(entering.origin.x)}px`,
              '--hs-portal-y': `${Math.round(entering.origin.y)}px`,
            } as CSSProperties
          }
          initial={
            prefersReducedMotion
              ? { opacity: 0 }
              : {
                  opacity: 0,
                  clipPath: `circle(24px at ${Math.round(entering.origin.x)}px ${Math.round(entering.origin.y)}px)`,
                }
          }
          animate={
            prefersReducedMotion
              ? { opacity: 1 }
              : {
                  opacity: 1,
                  clipPath: `circle(150vmax at ${Math.round(entering.origin.x)}px ${Math.round(entering.origin.y)}px)`,
                }
          }
          exit={prefersReducedMotion ? { opacity: 0 } : { opacity: 0 }}
          transition={
            prefersReducedMotion
              ? { duration: 0.14 }
              : {
                  opacity: { duration: 0.22, ease: [0.22, 1, 0.36, 1] },
                  clipPath: { duration: 0.44, ease: [0.22, 1, 0.36, 1] },
                }
          }
        >
          <motion.div
            className="hs-entry-card"
            initial={prefersReducedMotion ? { opacity: 1 } : { opacity: 0, scale: 0.92, y: 14 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={prefersReducedMotion ? { opacity: 0 } : { opacity: 0, scale: 0.96, y: -6 }}
            transition={{ duration: prefersReducedMotion ? 0.12 : 0.32, ease: [0.22, 1, 0.36, 1] }}
          >
            <div className="hs-entry-cover">
              <PortalCover rawCover={entering.cover} title={entering.trackTitle || entering.name} />
            </div>
            <p className="mt-4 max-w-[260px] truncate text-[21px] font-bold tracking-tight text-white">
              {entering.name}
            </p>
            <p className="mt-1.5 max-w-[260px] truncate text-[13px] text-white/70">
              {entering.trackTitle
                ? `${entering.trackTitle}${entering.trackArtist ? ` · ${entering.trackArtist}` : ''}`
                : '正在同步房间播放时间线...'}
            </p>
            {!prefersReducedMotion && (
              <div className="hs-entry-bar" aria-hidden="true">
                <i />
              </div>
            )}
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  )
}
