import { useCallback, useEffect, useRef, type PointerEvent as ReactPointerEvent } from 'react'
import { motion, useReducedMotion } from 'motion/react'

const BAR_HEIGHTS = [
  [0.35, 1, 0.45, 0.85, 0.35],
  [0.85, 0.4, 1, 0.5, 0.85],
  [0.5, 0.9, 0.35, 0.75, 0.5],
] as const

const REVEAL_EASE = [0.22, 1, 0.36, 1] as const

export function HeroSection() {
  const prefersReducedMotion = Boolean(useReducedMotion())
  const heroRef = useRef<HTMLDivElement | null>(null)
  const rafRef = useRef<number | null>(null)
  const pointerRef = useRef({ x: 0, y: 0, nx: 0, ny: 0 })

  const flushHeroParallax = useCallback(() => {
    rafRef.current = null
    const el = heroRef.current
    if (!el || prefersReducedMotion) return
    const { x, y, nx, ny } = pointerRef.current
    el.style.setProperty('--mt-hero-gx', `${x.toFixed(1)}px`)
    el.style.setProperty('--mt-hero-gy', `${y.toFixed(1)}px`)
    el.style.setProperty('--mt-hero-px', `${(-nx * 22).toFixed(1)}px`)
    el.style.setProperty('--mt-hero-py', `${(-ny * 14).toFixed(1)}px`)
  }, [prefersReducedMotion])

  const handlePointerMove = useCallback(
    (event: ReactPointerEvent<HTMLDivElement>) => {
      if (event.pointerType !== 'mouse' || prefersReducedMotion) return
      const el = heroRef.current
      if (!el) return
      const rect = el.getBoundingClientRect()
      if (rect.width <= 0 || rect.height <= 0) return
      const x = event.clientX - rect.left
      const y = event.clientY - rect.top
      el.dataset.pointer = 'true'
      pointerRef.current = { x, y, nx: x / rect.width - 0.5, ny: y / rect.height - 0.5 }
      if (rafRef.current === null) {
        rafRef.current = requestAnimationFrame(flushHeroParallax)
      }
    },
    [flushHeroParallax, prefersReducedMotion],
  )

  const handlePointerLeave = useCallback(() => {
    if (rafRef.current !== null) {
      cancelAnimationFrame(rafRef.current)
      rafRef.current = null
    }
    const el = heroRef.current
    if (!el) return
    delete el.dataset.pointer
    el.style.setProperty('--mt-hero-px', '0px')
    el.style.setProperty('--mt-hero-py', '0px')
  }, [])

  useEffect(() => {
    return () => {
      if (rafRef.current !== null) {
        cancelAnimationFrame(rafRef.current)
        rafRef.current = null
      }
    }
  }, [])

  return (
    <motion.div
      ref={heroRef}
      initial={prefersReducedMotion ? { opacity: 1 } : { opacity: 0, y: -10 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.45, ease: REVEAL_EASE }}
      onPointerMove={handlePointerMove}
      onPointerLeave={handlePointerLeave}
      className="mt-hero mb-8 px-6 text-center"
    >
      <span aria-hidden="true" className="mt-hero__spotlight" />

      <div className="relative z-10">
        <motion.div
          initial={prefersReducedMotion ? { opacity: 1 } : { opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.45, delay: prefersReducedMotion ? 0 : 0.04, ease: REVEAL_EASE }}
          className="mb-4 inline-flex items-center gap-2 rounded-full border border-primary/20 bg-primary/10 px-3 py-1 text-xs font-medium text-primary"
        >
          <span className="flex h-3 items-end gap-0.5" aria-hidden="true">
            {BAR_HEIGHTS.map((frames, index) => (
              <motion.i
                key={index}
                className="block h-3 w-0.5 origin-bottom rounded-full bg-current"
                animate={prefersReducedMotion ? { scaleY: index === 1 ? 0.85 : 0.55 } : { scaleY: [...frames] }}
                transition={
                  prefersReducedMotion
                    ? undefined
                    : {
                        duration: 1.25 + index * 0.14,
                        repeat: Infinity,
                        delay: index * 0.15,
                        ease: 'easeInOut',
                      }
                }
              />
            ))}
          </span>
          实时同步音乐播放
        </motion.div>

        <motion.h1
          initial={prefersReducedMotion ? { opacity: 1 } : { opacity: 0, y: 12, filter: 'blur(5px)' }}
          animate={{ opacity: 1, y: 0, filter: 'blur(0px)' }}
          transition={{ duration: 0.56, delay: prefersReducedMotion ? 0 : 0.12, ease: REVEAL_EASE }}
          className="mt-hero-title text-2xl font-bold tracking-tight text-foreground sm:text-3xl"
        >
          和朋友一起听歌
        </motion.h1>

        <motion.p
          initial={prefersReducedMotion ? { opacity: 1 } : { opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.48, delay: prefersReducedMotion ? 0 : 0.2, ease: REVEAL_EASE }}
          className="mt-2 text-sm text-muted-foreground"
        >
          创建或加入一个房间，实时同步音乐播放
        </motion.p>
      </div>

      <div className="mt-hero__wave" aria-hidden="true">
        <svg viewBox="0 0 1200 26" preserveAspectRatio="none">
          <path
            className="mt-hero__wave-path-1"
            d="M0 14 Q40 4 80 14 T160 14 T240 14 T320 14 T400 14 T480 14 T560 14 T640 14 T720 14 T800 14 T880 14 T960 14 T1040 14 T1120 14 T1200 14 T1280 14 T1360 14"
          />
          <path
            className="mt-hero__wave-path-2"
            d="M0 16 Q40 24 80 16 T160 16 T240 16 T320 16 T400 16 T480 16 T560 16 T640 16 T720 16 T800 16 T880 16 T960 16 T1040 16 T1120 16 T1200 16 T1280 16 T1360 16"
          />
        </svg>
      </div>
    </motion.div>
  )
}
