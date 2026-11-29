import { memo } from 'react'
import dayjs from 'dayjs'
import { motion, useReducedMotion } from 'motion/react'
import type { ChatMessage as ChatMessageType } from '@music-together/shared'
import { cn } from '@/lib/utils'

interface ChatMessageProps {
  message: ChatMessageType
  isOwnMessage: boolean
  groupedWithPrev?: boolean
  groupedWithNext?: boolean
}

export const ChatMessage = memo(function ChatMessage({
  message,
  isOwnMessage,
  groupedWithPrev = false,
  groupedWithNext = false,
}: ChatMessageProps) {
  const prefersReducedMotion = Boolean(useReducedMotion())

  if (message.type === 'system') {
    return (
      <motion.div
        initial={prefersReducedMotion ? false : { opacity: 0 }}
        animate={{ opacity: 1 }}
        className="py-2 text-center text-[11px] text-muted-foreground/45"
      >
        {message.content}
      </motion.div>
    )
  }

  let radiusClass = 'rounded-2xl'
  if (isOwnMessage) {
    if (groupedWithPrev && groupedWithNext) radiusClass = 'rounded-2xl rounded-r-md'
    else if (groupedWithPrev) radiusClass = 'rounded-2xl rounded-tr-md'
    else if (groupedWithNext) radiusClass = 'rounded-2xl rounded-br-md'
    else radiusClass = 'rounded-2xl rounded-br-sm'
  } else {
    if (groupedWithPrev && groupedWithNext) radiusClass = 'rounded-2xl rounded-l-md'
    else if (groupedWithPrev) radiusClass = 'rounded-2xl rounded-tl-md'
    else if (groupedWithNext) radiusClass = 'rounded-2xl rounded-bl-md'
    else radiusClass = 'rounded-2xl rounded-bl-sm'
  }

  return (
    <motion.div
      initial={
        prefersReducedMotion
          ? false
          : { opacity: 0, x: isOwnMessage ? 10 : -10, y: 8, scale: 0.92 }
      }
      animate={{ opacity: 1, x: 0, y: 0, scale: 1 }}
      transition={
        prefersReducedMotion
          ? { duration: 0 }
          : { type: 'spring', stiffness: 420, damping: 30, mass: 0.8 }
      }
      style={{ transformOrigin: isOwnMessage ? 'bottom right' : 'bottom left' }}
      className={cn(
        'flex flex-col',
        isOwnMessage ? 'items-end' : 'items-start',
        groupedWithPrev ? 'mt-0.5' : 'mt-2.5',
      )}
    >
      {!groupedWithPrev && (
        <div className="mb-1 flex items-center gap-1.5 px-1">
          <span className="text-[11px] font-medium text-muted-foreground/85">{message.nickname}</span>
          <span className="text-[10px] tabular-nums text-muted-foreground/40">
            {dayjs(message.timestamp).format('HH:mm')}
          </span>
        </div>
      )}
      <div
        className={cn(
          'max-w-[82%] px-3 py-2 text-[13px] leading-relaxed break-words',
          radiusClass,
          isOwnMessage ? 'mt-chat-bubble-own font-medium' : 'mt-chat-bubble-other',
        )}
      >
        {message.content}
      </div>
    </motion.div>
  )
})
