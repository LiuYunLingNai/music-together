import { getDirectCoverUrl } from '@/lib/cover'

const FLY_DURATION_MS = 520

function isVisibleElement(el: HTMLElement): boolean {
  const rect = el.getBoundingClientRect()
  if (rect.width <= 0 || rect.height <= 0) return false
  const style = window.getComputedStyle(el)
  return style.visibility !== 'hidden' && style.display !== 'none' && Number(style.opacity) > 0.05
}

/**
 * Launches a lightweight parabolic ghost thumbnail from the clicked "add track"
 * control toward the currently visible queue button, then pops the queue badge.
 * Automatically skipped on coarse pointers, reduced motion, or when no target is visible.
 */
export function launchFlyToQueue(sourceEl: HTMLElement | null, coverUrl?: string | null): void {
  if (typeof window === 'undefined' || !sourceEl) return
  if (window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) return
  if (window.matchMedia?.('(hover: none) and (pointer: coarse)').matches) return

  const candidates = Array.from(document.querySelectorAll<HTMLElement>('[data-queue-target="true"]'))
  const targetEl = candidates.find(isVisibleElement)
  if (!targetEl) return

  const from = sourceEl.getBoundingClientRect()
  const to = targetEl.getBoundingClientRect()
  if (from.width <= 0 || from.height <= 0) return

  const sx = from.left + from.width / 2
  const sy = from.top + from.height / 2
  const ex = to.left + to.width / 2
  const ey = to.top + to.height / 2
  const cx = (sx + ex) / 2
  const cy = Math.min(sy, ey) - Math.min(140, Math.max(70, Math.hypot(ex - sx, ey - sy) * 0.25))

  const ghost = document.createElement('div')
  ghost.className = 'mt-fly-queue-ghost'
  ghost.setAttribute('aria-hidden', 'true')

  const safeUrl = coverUrl?.trim() ? getDirectCoverUrl(coverUrl.trim()) : null
  if (safeUrl) {
    const img = document.createElement('img')
    img.src = safeUrl
    img.alt = ''
    img.referrerPolicy = 'no-referrer'
    img.className = 'h-full w-full object-cover'
    ghost.appendChild(img)
  } else {
    ghost.classList.add('mt-fly-queue-ghost--dot')
  }

  document.body.appendChild(ghost)

  const start = performance.now()
  const step = (now: number) => {
    const raw = Math.min(1, (now - start) / FLY_DURATION_MS)
    const t = 1 - Math.pow(1 - raw, 2.35)
    const u = 1 - t
    const x = u * u * sx + 2 * u * t * cx + t * t * ex
    const y = u * u * sy + 2 * u * t * cy + t * t * ey
    const scale = 1 - raw * 0.52
    const rotate = raw * 20
    const opacity = raw > 0.84 ? Math.max(0, (1 - raw) / 0.16) : 1

    ghost.style.transform = `translate3d(${(x - 16).toFixed(1)}px, ${(y - 16).toFixed(1)}px, 0) scale(${scale.toFixed(2)}) rotate(${rotate.toFixed(1)}deg)`
    ghost.style.opacity = opacity.toFixed(2)

    if (raw < 1) {
      requestAnimationFrame(step)
    } else {
      ghost.remove()
      targetEl.classList.remove('mt-queue-pop')
      // Force reflow so rapid consecutive additions retrigger the pop cleanly.
      void targetEl.offsetWidth
      targetEl.classList.add('mt-queue-pop')
      window.setTimeout(() => targetEl.classList.remove('mt-queue-pop'), 480)
    }
  }

  requestAnimationFrame(step)
}
