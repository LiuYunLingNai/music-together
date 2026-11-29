import { useCallback, useEffect, useRef, useState } from 'react'
import { EVENTS } from '@music-together/shared'
import type { PlayMode, VoteAction, VoteState } from '@music-together/shared'
import { useSocketContext } from '@/providers/socket-context'
import { useSocketEvent } from './useSocketEvent'
import { toast } from 'sonner'

export type VoteOutcome = 'approved' | 'rejected' | null

const ACTION_LABELS: Record<VoteAction, string> = {
  pause: '暂停',
  resume: '播放',
  next: '下一首',
  prev: '上一首',
  'set-mode': '切换播放模式',
  'play-track': '指定播放',
  'remove-track': '投票移除',
}

const PLAY_MODE_LABELS: Record<PlayMode, string> = {
  sequential: '顺序播放',
  'loop-all': '列表循环',
  'loop-one': '单曲循环',
  shuffle: '随机播放',
}

/** Get a human-readable label for a vote action, including payload context */
export function getVoteActionLabel(action: VoteAction, payload?: Record<string, unknown>): string {
  if (action === 'set-mode' && payload?.mode) {
    const modeLabel = PLAY_MODE_LABELS[payload.mode as PlayMode] ?? payload.mode
    return `切换为${modeLabel}`
  }
  if (action === 'play-track' && payload?.trackTitle) {
    return `播放「${payload.trackTitle}」`
  }
  if (action === 'remove-track' && payload?.trackTitle) {
    return `移除「${payload.trackTitle}」`
  }
  return ACTION_LABELS[action]
}

export function useVote() {
  const { socket } = useSocketContext()
  const [activeVote, setActiveVote] = useState<VoteState | null>(null)
  const [voteOutcome, setVoteOutcome] = useState<VoteOutcome>(null)
  const outcomeTimerRef = useRef<number | null>(null)

  const clearOutcomeTimer = useCallback(() => {
    if (outcomeTimerRef.current !== null) {
      window.clearTimeout(outcomeTimerRef.current)
      outcomeTimerRef.current = null
    }
  }, [])

  useSocketEvent(
    EVENTS.VOTE_STARTED,
    useCallback(
      (vote: VoteState) => {
        clearOutcomeTimer()
        setVoteOutcome(null)
        setActiveVote(vote)
      },
      [clearOutcomeTimer],
    ),
  )

  useSocketEvent(
    EVENTS.VOTE_RESULT,
    useCallback(
      (data: { passed: boolean; action: VoteAction; reason?: string }) => {
        clearOutcomeTimer()
        setVoteOutcome(data.passed ? 'approved' : 'rejected')
        const reduced =
          typeof window !== 'undefined' && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
        if (reduced) {
          setActiveVote(null)
          setVoteOutcome(null)
        } else {
          outcomeTimerRef.current = window.setTimeout(() => {
            outcomeTimerRef.current = null
            setActiveVote(null)
            setVoteOutcome(null)
          }, 420)
        }
        const label = ACTION_LABELS[data.action]
        if (data.passed) {
          toast.success(`投票通过：${label}`)
        } else {
          const reasonText = data.reason === 'host_veto' ? '（房主否决）' : data.reason === 'timeout' ? '（超时）' : ''
          toast.error(`投票未通过：${label}${reasonText}`)
        }
      },
      [clearOutcomeTimer],
    ),
  )

  // Clear active vote and timers on disconnect / unmount
  useEffect(() => {
    const onDisconnect = () => {
      clearOutcomeTimer()
      setActiveVote(null)
      setVoteOutcome(null)
    }
    socket.on('disconnect', onDisconnect)
    return () => {
      clearOutcomeTimer()
      socket.off('disconnect', onDisconnect)
    }
  }, [socket, clearOutcomeTimer])

  const startVote = useCallback(
    (action: VoteAction, payload?: Record<string, unknown>) => {
      socket.emit(EVENTS.VOTE_START, { action, payload })
      toast.info(`已发起投票：${getVoteActionLabel(action, payload)}`)
    },
    [socket],
  )

  const castVote = useCallback(
    (approve: boolean) => {
      socket.emit(EVENTS.VOTE_CAST, { approve })
    },
    [socket],
  )

  return { activeVote, voteOutcome, startVote, castVote }
}
