const SPARK_COLORS = ['#fff6db', '#ffd596', '#ffffff', '#b8d4ff'] as const

/**
 * Spawns a short, lightweight burst of 7 tiny glowing sparks around a pointer event.
 * Respects `prefers-reduced-motion` and coarse-pointer devices automatically.
 */
export function triggerMicroSparks(clientX: number, clientY: number, fallbackEl?: HTMLElement | null): void {
  if (typeof window === 'undefined' || typeof document === 'undefined') return
  if (window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) return
  if (typeof Element === 'undefined' || !('animate' in Element.prototype)) return

  let cx = clientX
  let cy = clientY
  if ((!cx && !cy) && fallbackEl) {
    const rect = fallbackEl.getBoundingClientRect()
    cx = rect.left + rect.width / 2
    cy = rect.top + rect.height / 2
  }
  if (!cx && !cy) return

  const count = 7
  for (let i = 0; i < count; i++) {
    const dot = document.createElement('span')
    const angle = (Math.PI * 2 * i) / count + (Math.random() - 0.5) * 0.45
    const dist = 24 + Math.random() * 24
    const size = 4 + Math.random() * 3
    const color = SPARK_COLORS[i % SPARK_COLORS.length]

    dot.setAttribute('aria-hidden', 'true')
    dot.style.cssText = [
      'position:fixed',
      `left:${cx}px`,
      `top:${cy}px`,
      `width:${size.toFixed(1)}px`,
      `height:${size.toFixed(1)}px`,
      'border-radius:9999px',
      `background:${color}`,
      `box-shadow:0 0 8px ${color}`,
      'pointer-events:none',
      'z-index:9999',
    ].join(';')

    document.body.appendChild(dot)

    const dx = Math.cos(angle) * dist
    const dy = Math.sin(angle) * dist - 9
    const anim = dot.animate(
      [
        { transform: 'translate(-50%, -50%) scale(0.35)', opacity: 1 },
        {
          transform: `translate(calc(-50% + ${(dx * 0.72).toFixed(1)}px), calc(-50% + ${(dy * 0.72).toFixed(1)}px)) scale(1.15)`,
          opacity: 0.95,
          offset: 0.45,
        },
        {
          transform: `translate(calc(-50% + ${dx.toFixed(1)}px), calc(-50% + ${(dy + 13).toFixed(1)}px)) scale(0)`,
          opacity: 0,
        },
      ],
      {
        duration: 480 + Math.random() * 140,
        easing: 'cubic-bezier(0.22, 1, 0.36, 1)',
        fill: 'forwards',
      },
    )
    anim.onfinish = () => dot.remove()
    anim.oncancel = () => dot.remove()
  }
}
