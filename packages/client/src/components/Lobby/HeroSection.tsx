import { motion, useReducedMotion } from 'motion/react'

const BAR_HEIGHTS = [
  [0.35, 1, 0.45, 0.85, 0.35],
  [0.85, 0.4, 1, 0.5, 0.85],
  [0.5, 0.9, 0.35, 0.75, 0.5],
] as const

export function HeroSection() {
  const prefersReducedMotion = Boolean(useReducedMotion())

  return (
    <motion.div
      initial={prefersReducedMotion ? { opacity: 1 } : { opacity: 0, y: -12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.5 }}
      className="mt-hero mb-8 px-6 text-center"
    >
      <div className="mb-4 inline-flex items-center gap-2 rounded-full border border-primary/20 bg-primary/10 px-3 py-1 text-xs font-medium text-primary">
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
      </div>
      <h1 className="text-2xl font-bold tracking-tight text-foreground sm:text-3xl">和朋友一起听歌</h1>
      <p className="mt-2 text-sm text-muted-foreground">创建或加入一个房间，实时同步音乐播放</p>
    </motion.div>
  )
}
