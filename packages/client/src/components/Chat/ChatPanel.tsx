import { useState, useRef, useEffect, useCallback } from 'react'
import { AnimatePresence, motion, useReducedMotion } from 'motion/react'
import { ArrowDown, MessageSquare, Send, X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { OdometerNumber } from '@/components/ui/odometer-number'
import { Tooltip, TooltipContent, TooltipTrigger } from '@/components/ui/tooltip'
import { ChatMessage } from './ChatMessage'
import { useChatStore } from '@/stores/chatStore'
import { usePlayerStore } from '@/stores/playerStore'
import { useRoomStore } from '@/stores/roomStore'
import { useChat } from '@/hooks/useChat'
import { cn } from '@/lib/utils'

/** Threshold (px) to consider the user "at the bottom" of the scroll container */
const SCROLL_BOTTOM_THRESHOLD = 80
/** Consecutive messages by the same user within this window collapse into one bubble group. */
const GROUP_WINDOW_MS = 2 * 60 * 1000

interface ChatPanelProps {
  onCollapse?: () => void
}

export function ChatPanel({ onCollapse }: ChatPanelProps) {
  const reduceMotion = Boolean(useReducedMotion())
  const [input, setInput] = useState('')
  const [unreadBelowCount, setUnreadBelowCount] = useState(0)
  const [planeLaunchKey, setPlaneLaunchKey] = useState(0)
  const scrollContainerRef = useRef<HTMLDivElement>(null)
  const isAtBottomRef = useRef(true)
  const prevMessageCountRef = useRef(0)
  const messages = useChatStore((s) => s.messages)
  const currentUser = useRoomStore((s) => s.currentUser)
  const isPlaying = usePlayerStore((s) => s.isPlaying)
  const { sendMessage } = useChat()

  // Track whether the user has scrolled to the bottom
  const handleScroll = useCallback(() => {
    const el = scrollContainerRef.current
    if (!el) return
    const atBottom = el.scrollHeight - el.scrollTop - el.clientHeight < SCROLL_BOTTOM_THRESHOLD
    isAtBottomRef.current = atBottom
    if (atBottom) setUnreadBelowCount(0)
  }, [])

  const scrollMessagesToBottom = useCallback(
    (behavior: ScrollBehavior) => {
      const container = scrollContainerRef.current
      if (!container) return
      container.scrollTo({ top: container.scrollHeight, behavior: reduceMotion ? 'auto' : behavior })
    },
    [reduceMotion],
  )

  // Smart auto-scroll: only scroll to bottom if user was already at the bottom
  useEffect(() => {
    const prevCount = prevMessageCountRef.current
    prevMessageCountRef.current = messages.length
    const addedCount = Math.max(0, messages.length - prevCount)
    const latest = messages[messages.length - 1]
    const isOwnLatest = Boolean(latest && latest.userId === currentUser?.id)

    const frame = requestAnimationFrame(() => {
      if (isAtBottomRef.current || prevCount === 0 || isOwnLatest) {
        scrollMessagesToBottom(prevCount === 0 ? 'auto' : 'smooth')
        setUnreadBelowCount(0)
      } else if (addedCount > 0) {
        setUnreadBelowCount((count) => count + addedCount)
      }
    })
    return () => cancelAnimationFrame(frame)
  }, [messages, currentUser?.id, scrollMessagesToBottom])

  const scrollToBottom = useCallback(() => {
    scrollMessagesToBottom('smooth')
    setUnreadBelowCount(0)
  }, [scrollMessagesToBottom])

  const hasText = input.trim().length > 0

  const handleSend = () => {
    if (!hasText) return
    sendMessage(input)
    setInput('')
    if (!reduceMotion) setPlaneLaunchKey((key) => key + 1)
  }

  return (
    <div className="flex min-h-0 w-full flex-1 flex-col bg-transparent">
      {/* Header */}
      <div className="relative flex shrink-0 items-center justify-between gap-2 border-b border-white/[0.06] px-4 py-3">
        <div className="flex items-center gap-2">
          <MessageSquare className="h-4 w-4 text-muted-foreground" />
          <span className="text-sm font-semibold">聊天</span>
        </div>

        <div className="flex items-center gap-2">
          <div
            className="inline-flex items-center gap-1.5 rounded-full bg-white/[0.05] px-2 py-0.5 text-[10.5px] text-white/55"
            aria-hidden="true"
          >
            <span className="mt-chat-eq" data-playing={isPlaying && !reduceMotion ? 'true' : 'false'}>
              <i />
              <i />
              <i />
            </span>
            <span>{isPlaying ? '同频听歌' : '待机中'}</span>
          </div>

          {onCollapse && (
            <Tooltip>
              <TooltipTrigger asChild>
                <Button
                  type="button"
                  variant="ghost"
                  size="icon-xs"
                  className="rounded-full"
                  onClick={onCollapse}
                  aria-label="关闭聊天"
                >
                  <X className="h-4 w-4" />
                </Button>
              </TooltipTrigger>
              <TooltipContent>关闭聊天</TooltipContent>
            </Tooltip>
          )}
        </div>
      </div>

      {/* Messages */}
      <div className="relative min-h-0 flex-1">
        <div
          ref={scrollContainerRef}
          onScroll={handleScroll}
          className="mt-scroll-feather absolute inset-0 overflow-y-auto overscroll-contain px-3.5"
          aria-live="polite"
          aria-label="聊天消息"
        >
          <div className="py-4">
            {messages.length === 0 ? (
              <p className="py-10 text-center text-xs text-muted-foreground/35">还没有消息，开始聊天吧~</p>
            ) : (
              messages.map((msg, index) => {
                const prev = messages[index - 1]
                const next = messages[index + 1]
                const groupedWithPrev = Boolean(
                  msg.type !== 'system' &&
                    prev &&
                    prev.type !== 'system' &&
                    prev.userId === msg.userId &&
                    msg.timestamp - prev.timestamp <= GROUP_WINDOW_MS,
                )
                const groupedWithNext = Boolean(
                  msg.type !== 'system' &&
                    next &&
                    next.type !== 'system' &&
                    next.userId === msg.userId &&
                    next.timestamp - msg.timestamp <= GROUP_WINDOW_MS,
                )
                return (
                  <ChatMessage
                    key={msg.id}
                    message={msg}
                    isOwnMessage={msg.userId === currentUser?.id}
                    groupedWithPrev={groupedWithPrev}
                    groupedWithNext={groupedWithNext}
                  />
                )
              })
            )}
          </div>
        </div>

        {/* Breathing glass new message pill */}
        <AnimatePresence>
          {unreadBelowCount > 0 && (
            <motion.button
              type="button"
              initial={reduceMotion ? { opacity: 0 } : { opacity: 0, y: 10, scale: 0.92 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={reduceMotion ? { opacity: 0 } : { opacity: 0, y: 8, scale: 0.92 }}
              transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
              onClick={scrollToBottom}
              className="mt-chat-new-pill absolute bottom-3 left-1/2 z-10 inline-flex -translate-x-1/2 items-center gap-1.5 rounded-full px-3 py-1.5 text-xs font-medium text-white shadow-lg"
            >
              <ArrowDown className="h-3 w-3 text-primary" />
              <OdometerNumber value={unreadBelowCount} max={99} reducedMotion={reduceMotion} />
              <span>条新消息</span>
            </motion.button>
          )}
        </AnimatePresence>
      </div>

      {/* Integrated glowing capsule composer */}
      <div className="shrink-0 border-t border-white/[0.06] p-3">
        <div className="mt-chat-composer">
          <input
            type="text"
            placeholder="说点什么…"
            value={input}
            onChange={(e) => setInput(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && handleSend()}
            className="min-w-0 flex-1 bg-transparent text-[13px] text-foreground placeholder:text-muted-foreground/50 focus:outline-none"
            aria-label="输入聊天消息"
          />
          <Tooltip>
            <TooltipTrigger asChild>
              <button
                type="button"
                onClick={handleSend}
                disabled={!hasText}
                data-ready={hasText ? 'true' : undefined}
                aria-label="发送消息"
                className={cn(
                  'mt-chat-send-btn relative inline-flex h-8 w-8 shrink-0 items-center justify-center overflow-hidden rounded-full',
                  !hasText && 'cursor-default',
                )}
              >
                <span key={planeLaunchKey} className={cn('inline-flex', planeLaunchKey > 0 && 'mt-send-plane--launching')}>
                  <Send className="h-3.5 w-3.5" />
                </span>
              </button>
            </TooltipTrigger>
            <TooltipContent>发送（回车）</TooltipContent>
          </Tooltip>
        </div>
      </div>
    </div>
  )
}
