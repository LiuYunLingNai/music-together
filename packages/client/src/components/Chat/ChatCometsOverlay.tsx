import { memo, useCallback, useEffect, useRef, useState } from 'react'
import { EVENTS, type ChatMessage } from '@music-together/shared'
import { AnimatePresence, motion, useReducedMotion } from 'motion/react'
import { useSocketEvent } from '@/hooks/useSocketEvent'
import { resolveAvatarUrl } from '@/lib/profileApi'
import { recordCurrentTrackHeat } from '@/lib/roomAtmosphere'
import { useRoomStore } from '@/stores/roomStore'

interface CometItem {
  id: string
  nickname: string
  content: string
  avatarUrl?: string | null
  initial: string
}

interface ChatCometsOverlayProps {
  /** Only render comets when desktop chat panel is collapsed. */
  enabled: boolean
  onOpenChat: () => void
}

const MAX_COMETS = 3
const COMET_TTL_MS = 4200

/**
 * Ambient frosted-glass chat comet bubbles along the top-right edge while the
 * desktop chat panel is collapsed. Hover pauses dismissal; click opens chat.
 */
export const ChatCometsOverlay = memo(function ChatCometsOverlay({ enabled, onOpenChat }: ChatCometsOverlayProps) {
  const prefersReducedMotion = Boolean(useReducedMotion())
  const [comets, setComets] = useState<CometItem[]>([])
  const hoveredIdRef = useRef<string | null>(null)
  const timersRef = useRef<Map<string, ReturnType<typeof setTimeout>>>(new Map())

  const clearTimer = useCallback((id: string) => {
    const t = timersRef.current.get(id)
    if (t) {
      clearTimeout(t)
      timersRef.current.delete(id)
    }
  }, [])

  const scheduleDismiss = useCallback(
    (id: string, delay = COMET_TTL_MS) => {
      const arm = (targetId: string, ms: number) => {
        clearTimer(targetId)
        const timer = setTimeout(() => {
          timersRef.current.delete(targetId)
          if (hoveredIdRef.current === targetId) {
            arm(targetId, 1200)
            return
          }
          setComets((prev) => prev.filter((item) => item.id !== targetId))
        }, ms)
        timersRef.current.set(targetId, timer)
      }
      arm(id, delay)
    },
    [clearTimer],
  )

  useEffect(() => {
    const timers = timersRef.current
    if (!enabled) {
      timers.forEach((t) => clearTimeout(t))
      timers.clear()
      const frame = requestAnimationFrame(() => setComets([]))
      return () => cancelAnimationFrame(frame)
    }
    return () => {
      timers.forEach((t) => clearTimeout(t))
      timers.clear()
    }
  }, [enabled])

  useSocketEvent(EVENTS.CHAT_MESSAGE, (message: ChatMessage) => {
    if (message.type === 'system') return
    // Always feed subtle heat into the song emotion curve whenever listeners chat.
    recordCurrentTrackHeat(0.14)
    if (!enabled) return

    const roomState = useRoomStore.getState()
    if (roomState.currentUser?.id && message.userId === roomState.currentUser.id) return

    const sender = roomState.room?.users.find((u) => u.id === message.userId)
    const item: CometItem = {
      id: message.id,
      nickname: message.nickname,
      content: message.content,
      avatarUrl: sender?.avatarUrl,
      initial: message.nickname.trim().charAt(0).toUpperCase() || '?',
    }

    setComets((prev) => {
      const next = [...prev.filter((c) => c.id !== item.id), item]
      while (next.length > MAX_COMETS) {
        const dropped = next.shift()
        if (dropped) clearTimer(dropped.id)
      }
      return next
    })
    scheduleDismiss(item.id)
  })

  if (!enabled || comets.length === 0) return null

  return (
    <div
      aria-live="polite"
      className="pointer-events-none absolute right-5 top-[72px] z-25 hidden flex-col items-end gap-2 sm:flex"
    >
      <AnimatePresence initial={false}>
        {comets.map((comet) => (
          <motion.button
            key={comet.id}
            type="button"
            layout={!prefersReducedMotion}
            initial={prefersReducedMotion ? { opacity: 0 } : { opacity: 0, x: 40, scale: 0.92 }}
            animate={{ opacity: 1, x: 0, scale: 1 }}
            exit={prefersReducedMotion ? { opacity: 0 } : { opacity: 0, x: 24, scale: 0.94 }}
            transition={prefersReducedMotion ? { duration: 0.1 } : { duration: 0.34, ease: [0.22, 1.15, 0.36, 1] }}
            onPointerEnter={() => {
              hoveredIdRef.current = comet.id
            }}
            onPointerLeave={() => {
              if (hoveredIdRef.current === comet.id) hoveredIdRef.current = null
            }}
            onClick={() => {
              clearTimer(comet.id)
              setComets([])
              onOpenChat()
            }}
            className="mt-chat-comet pointer-events-auto flex max-w-[300px] items-center gap-2.5 rounded-full py-1.5 pl-2 pr-3.5 text-left"
          >
            {comet.avatarUrl ? (
              <img
                src={resolveAvatarUrl(comet.avatarUrl)}
                alt=""
                className="h-6 w-6 shrink-0 rounded-full object-cover"
              />
            ) : (
              <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-primary/25 text-[11px] font-semibold text-primary">
                {comet.initial}
              </span>
            )}
            <span className="min-w-0 flex-1">
              <span className="block truncate text-[10.5px] font-semibold leading-tight text-primary/90">
                {comet.nickname}
              </span>
              <span className="block truncate text-xs leading-snug text-white/92">{comet.content}</span>
            </span>
          </motion.button>
        ))}
      </AnimatePresence>
    </div>
  )
})
