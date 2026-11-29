import { memo } from 'react'
import { useReducedMotion } from 'motion/react'
import { cn } from '@/lib/utils'

const DIGITS = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9] as const

interface OdometerNumberProps {
  value: number
  /** Optional display cap (e.g. 99 -> renders "99+"). */
  max?: number
  className?: string
  reducedMotion?: boolean
}

/**
 * Per-digit vertical rolling counter. Falls back to static tabular numerals
 * under prefers-reduced-motion or when capped (e.g. "99+").
 */
export const OdometerNumber = memo(function OdometerNumber({
  value,
  max,
  className,
  reducedMotion,
}: OdometerNumberProps) {
  const systemReduced = Boolean(useReducedMotion())
  const shouldReduce = reducedMotion ?? systemReduced
  const safeValue = Number.isFinite(value) ? Math.max(0, Math.round(value)) : 0
  const capped = max !== undefined && safeValue > max
  const text = capped ? `${max}+` : String(safeValue)

  if (shouldReduce || capped) {
    return <span className={cn('tabular-nums', className)}>{text}</span>
  }

  return (
    <span className={cn('mt-odometer', className)} aria-label={text}>
      {text.split('').map((char, index) => {
        const digit = Number(char)
        if (!Number.isInteger(digit)) {
          return <span key={index}>{char}</span>
        }
        return (
          <span
            key={index}
            aria-hidden="true"
            className="mt-odometer__col"
            style={{ transform: `translateY(-${digit * 1}em)` }}
          >
            {DIGITS.map((item) => (
              <span key={item}>{item}</span>
            ))}
          </span>
        )
      })}
    </span>
  )
})
