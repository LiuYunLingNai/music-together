import { Button } from '@/components/ui/button'
import { OdometerNumber } from '@/components/ui/odometer-number'
import { getVoteActionLabel, type VoteOutcome } from '@/hooks/useVote'
import { storage } from '@/lib/storage'
import { cn } from '@/lib/utils'
import { TIMING } from '@music-together/shared'
import type { VoteState } from '@music-together/shared'
import { Check, X } from 'lucide-react'
import { useEffect, useState } from 'react'
import { motion, useReducedMotion } from 'motion/react'

interface VoteBannerProps {
  vote: VoteState
  outcome?: VoteOutcome
  onCastVote: (approve: boolean) => void
}

export function VoteBanner({ vote, outcome = null, onCastVote }: VoteBannerProps) {
  const prefersReducedMotion = Boolean(useReducedMotion())
  const [remainingMs, setRemainingMs] = useState(() => Math.max(0, vote.expiresAt - Date.now()))

  const myUserId = storage.getUserId()
  const hasVoted = myUserId in vote.votes
  const approveCount = Object.values(vote.votes).filter(Boolean).length
  const rejectCount = Object.values(vote.votes).filter((v) => !v).length
  const progressRatio = Math.max(0, Math.min(1, remainingMs / TIMING.VOTE_TIMEOUT_MS))

  useEffect(() => {
    const interval = setInterval(() => {
      const ms = Math.max(0, vote.expiresAt - Date.now())
      setRemainingMs(ms)
      if (ms <= 0) clearInterval(interval)
    }, 100)
    return () => clearInterval(interval)
  }, [vote.expiresAt])

  return (
    <motion.div
      key={vote.id}
      initial={prefersReducedMotion ? { opacity: 0 } : { opacity: 0, y: 12, scale: 0.96 }}
      animate={{ opacity: 1, y: 0, scale: 1 }}
      exit={prefersReducedMotion ? { opacity: 0 } : { opacity: 0, y: 10, scale: 0.96 }}
      transition={{ duration: 0.28, ease: [0.22, 1, 0.36, 1] }}
      data-outcome={outcome ?? undefined}
      className={cn(
        'mt-vote-banner w-full rounded-xl border border-white/12 bg-white/10 px-4 py-3 backdrop-blur-md transition-[border-color,box-shadow] duration-200',
        outcome === 'approved' && 'mt-vote-banner--approved',
        outcome === 'rejected' && 'mt-vote-banner--rejected',
      )}
    >
      {/* Title */}
      <div className="mb-2 text-center text-sm font-medium text-white/90">
        <span className="text-white/60">{vote.initiatorNickname}</span> 发起投票：
        {getVoteActionLabel(vote.action, vote.payload)}
      </div>

      {/* Progress bar (GPU scaleX countdown) */}
      <div className="mb-2 h-1 w-full overflow-hidden rounded-full bg-white/10">
        <div
          className="h-full w-full origin-left rounded-full bg-primary/70 transition-transform duration-100 ease-linear will-change-transform"
          style={{ transform: `scaleX(${progressRatio.toFixed(4)})` }}
        />
      </div>

      {/* Votes count + buttons */}
      <div className="flex items-center justify-between">
        <div className="inline-flex items-center gap-1 text-xs text-white/60">
          <OdometerNumber value={approveCount} reducedMotion={prefersReducedMotion} />
          <span>/{vote.requiredVotes} 赞成</span>
          {rejectCount > 0 && (
            <span className="ml-2 inline-flex items-center gap-0.5">
              <OdometerNumber value={rejectCount} reducedMotion={prefersReducedMotion} />
              <span>反对</span>
            </span>
          )}
        </div>

        {outcome ? (
          <span className={cn('text-xs font-medium', outcome === 'approved' ? 'text-emerald-300' : 'text-rose-300')}>
            {outcome === 'approved' ? '已通过' : '未通过'}
          </span>
        ) : !hasVoted ? (
          <div className="flex gap-2">
            <Button
              size="sm"
              variant="ghost"
              className="h-7 min-h-11 gap-1 bg-green-500/20 px-3 text-xs text-green-300 hover:bg-green-500/30 hover:text-green-200 sm:min-h-0"
              onClick={() => onCastVote(true)}
            >
              <Check className="h-3.5 w-3.5" />
              赞成
            </Button>
            <Button
              size="sm"
              variant="ghost"
              className="h-7 min-h-11 gap-1 bg-red-500/20 px-3 text-xs text-red-300 hover:bg-red-500/30 hover:text-red-200 sm:min-h-0"
              onClick={() => onCastVote(false)}
            >
              <X className="h-3.5 w-3.5" />
              反对
            </Button>
          </div>
        ) : (
          <span className="text-xs text-white/40">已投票</span>
        )}
      </div>
    </motion.div>
  )
}
