import { useCallback, useEffect, useRef, useState } from 'react'
import { useReducedMotion } from 'motion/react'
import { getAudioTapRevision, getLowFreqAnalyser } from '@/lib/audioTap'
import { usePlayerStore } from '@/stores/playerStore'

interface UseFloatingIslandFxOptions {
  /** Mounted room stage DOM node (passed via callback ref state so effects bind after gate opens). */
  container: HTMLElement | null
  /** Disable auto-submerge when any modal, drawer, or search dialog is open. */
  blocked: boolean
  /** Current track ID to trigger cross-island chroma waves on song changes. */
  trackId: string | null
  /** Skip pointer/beat loops on touch or coarse pointers. */
  coarsePointer: boolean
}

const SUBMERGE_IDLE_MS = 6000
const TOP_WAKE_ZONE_PX = 112
const RIM_PROXIMITY_PX = 42

/**
 * Coordinates desktop floating-island micro-physics inside the room stage:
 * - VisionOS 1px specular bevel rim glint following the pointer
 * - Subtle ±2.5px magnetic attraction while hovering floating pills
 * - Cross-island chroma sheen wave on track changes (left -> center -> right -> bottom)
 * - Low-frequency beat energy CSS var for bottom capsule underglow across all stages
 * - Auto-submerge for the top header islands during uninterrupted playback
 */
export function useFloatingIslandFx({
  container,
  blocked,
  trackId,
  coarsePointer,
}: UseFloatingIslandFxOptions) {
  const prefersReducedMotion = Boolean(useReducedMotion())
  const isPlaying = usePlayerStore((s) => s.isPlaying)
  const [submerged, setSubmerged] = useState(false)
  const submergedRef = useRef(false)
  const lastTrackIdRef = useRef<string | null>(trackId)
  const waveTimersRef = useRef<number[]>([])
  const idleTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null)
  const pointerRafRef = useRef<number | null>(null)
  const pointerRef = useRef({ x: -9999, y: -9999 })
  const wakeRef = useRef<() => void>(() => {})

  const setSubmergedSafe = useCallback((next: boolean) => {
    if (submergedRef.current === next) return
    submergedRef.current = next
    setSubmerged(next)
  }, [])

  const wakeHeader = useCallback(() => {
    wakeRef.current()
  }, [])

  // #2 VisionOS 1px Specular Rim + #4 Magnetic Micro-Levitation (zero React re-renders)
  useEffect(() => {
    if (!container || prefersReducedMotion || coarsePointer) return

    const flushPointer = () => {
      pointerRafRef.current = null
      const { x, y } = pointerRef.current
      const nodes = container.querySelectorAll<HTMLElement>('[data-floating-island]')
      for (const el of nodes) {
        const rect = el.getBoundingClientRect()
        if (rect.width <= 0 || rect.height <= 0) continue
        const lx = x - rect.left
        const ly = y - rect.top
        el.style.setProperty('--mt-island-gx', `${lx.toFixed(1)}px`)
        el.style.setProperty('--mt-island-gy', `${ly.toFixed(1)}px`)

        const near =
          lx > -RIM_PROXIMITY_PX &&
          lx < rect.width + RIM_PROXIMITY_PX &&
          ly > -RIM_PROXIMITY_PX &&
          ly < rect.height + RIM_PROXIMITY_PX
        if (near) el.dataset.rim = 'true'
        else if (el.dataset.rim) delete el.dataset.rim

        if (el.dataset.islandMagnetic === 'true') {
          const inside = lx >= 0 && lx <= rect.width && ly >= 0 && ly <= rect.height
          if (inside) {
            const nx = lx / rect.width - 0.5
            const ny = ly / rect.height - 0.5
            el.dataset.mag = 'true'
            el.style.setProperty('--mt-island-mx', `${(nx * 5).toFixed(1)}px`)
            el.style.setProperty('--mt-island-my', `${(ny * 4).toFixed(1)}px`)
          } else if (el.dataset.mag === 'true') {
            delete el.dataset.mag
            el.style.setProperty('--mt-island-mx', '0px')
            el.style.setProperty('--mt-island-my', '0px')
          }
        }
      }
    }

    const onPointerMove = (event: PointerEvent) => {
      if (event.pointerType !== 'mouse') return
      pointerRef.current = { x: event.clientX, y: event.clientY }
      if (pointerRafRef.current === null) {
        pointerRafRef.current = requestAnimationFrame(flushPointer)
      }
    }

    const onPointerLeave = () => {
      if (pointerRafRef.current !== null) {
        cancelAnimationFrame(pointerRafRef.current)
        pointerRafRef.current = null
      }
      const nodes = container.querySelectorAll<HTMLElement>('[data-floating-island]')
      for (const el of nodes) {
        delete el.dataset.rim
        delete el.dataset.mag
        el.style.setProperty('--mt-island-mx', '0px')
        el.style.setProperty('--mt-island-my', '0px')
      }
    }

    container.addEventListener('pointermove', onPointerMove, { passive: true })
    container.addEventListener('pointerleave', onPointerLeave, { passive: true })
    return () => {
      container.removeEventListener('pointermove', onPointerMove)
      container.removeEventListener('pointerleave', onPointerLeave)
      if (pointerRafRef.current !== null) {
        cancelAnimationFrame(pointerRafRef.current)
        pointerRafRef.current = null
      }
    }
  }, [container, prefersReducedMotion, coarsePointer])

  // #6 Auto-Submerge for top header islands during uninterrupted playback
  const autoSubmergeActive = Boolean(container) && isPlaying && !blocked && !coarsePointer && !prefersReducedMotion
  useEffect(() => {
    const clearIdle = () => {
      if (idleTimerRef.current !== null) {
        clearTimeout(idleTimerRef.current)
        idleTimerRef.current = null
      }
    }

    if (!autoSubmergeActive) {
      clearIdle()
      const frame = requestAnimationFrame(() => setSubmergedSafe(false))
      wakeRef.current = () => setSubmergedSafe(false)
      return () => {
        cancelAnimationFrame(frame)
        clearIdle()
      }
    }

    const schedule = () => {
      clearIdle()
      idleTimerRef.current = setTimeout(() => {
        idleTimerRef.current = null
        const activeEl = document.activeElement
        const headerFocused = Boolean(activeEl && activeEl.closest('header'))
        const openOverlay = Boolean(
          document.querySelector(
            '[data-slot="popover-content"][data-state="open"], [data-slot="dropdown-menu-content"][data-state="open"], [data-slot="dialog-content"][data-state="open"], .st-window',
          ),
        )
        const inTopZone = pointerRef.current.y >= 0 && pointerRef.current.y < TOP_WAKE_ZONE_PX
        if (headerFocused || openOverlay || inTopZone) {
          schedule()
          return
        }
        setSubmergedSafe(true)
      }, SUBMERGE_IDLE_MS)
    }

    const wake = () => {
      setSubmergedSafe(false)
      schedule()
    }
    wakeRef.current = wake

    const onPointerMove = (event: PointerEvent) => {
      if (event.pointerType !== 'mouse') return
      pointerRef.current = { x: event.clientX, y: event.clientY }
      if (event.clientY < TOP_WAKE_ZONE_PX || submergedRef.current) {
        wake()
      } else {
        schedule()
      }
    }

    window.addEventListener('pointermove', onPointerMove, { passive: true })
    window.addEventListener('pointerdown', wake, { passive: true })
    window.addEventListener('keydown', wake, { passive: true })
    schedule()

    return () => {
      clearIdle()
      window.removeEventListener('pointermove', onPointerMove)
      window.removeEventListener('pointerdown', wake)
      window.removeEventListener('keydown', wake)
    }
  }, [autoSubmergeActive, setSubmergedSafe])

  // #3 Cross-Island Chroma Wave on track change (left -> center -> right -> bottom)
  useEffect(() => {
    const previous = lastTrackIdRef.current
    lastTrackIdRef.current = trackId
    if (!container || !trackId || !previous || trackId === previous || prefersReducedMotion) return

    wakeRef.current()

    waveTimersRef.current.forEach((id) => window.clearTimeout(id))
    waveTimersRef.current = []

    const targets = Array.from(container.querySelectorAll<HTMLElement>('[data-chroma-wave-target]')).sort(
      (a, b) => Number(a.dataset.chromaWaveOrder ?? 0) - Number(b.dataset.chromaWaveOrder ?? 0),
    )

    targets.forEach((el, index) => {
      delete el.dataset.chromaWave
      const startId = window.setTimeout(() => {
        void el.offsetWidth
        el.dataset.chromaWave = 'true'
        const endId = window.setTimeout(() => {
          delete el.dataset.chromaWave
        }, 820)
        waveTimersRef.current.push(endId)
      }, index * 95)
      waveTimersRef.current.push(startId)
    })

    return () => {
      waveTimersRef.current.forEach((id) => window.clearTimeout(id))
      waveTimersRef.current = []
    }
  }, [trackId, container, prefersReducedMotion])

  // #4 Beat-reactive CSS variable on stage container for bottom capsule underglow across all stages
  useEffect(() => {
    if (!container) return
    const setEnergy = (value: number) => {
      container.style.setProperty('--mt-island-beat', value.toFixed(3))
    }

    if (!isPlaying || prefersReducedMotion || coarsePointer) {
      setEnergy(0)
      return
    }

    let raf = 0
    let smoothed = 0
    let baseline = 0
    let revision = getAudioTapRevision()
    let freqData: Float32Array<ArrayBuffer> | null = null

    const tick = (now: number) => {
      raf = requestAnimationFrame(tick)
      if (document.visibilityState === 'hidden') return

      const currentRev = getAudioTapRevision()
      if (currentRev !== revision) {
        revision = currentRev
        smoothed = 0
        baseline = 0
      }

      const analyser = getLowFreqAnalyser()
      let impulse = 0
      if (analyser) {
        if (!freqData || freqData.length !== analyser.frequencyBinCount) {
          freqData = new Float32Array(analyser.frequencyBinCount)
        }
        analyser.getFloatFrequencyData(freqData)
        const binHz = analyser.context.sampleRate / analyser.fftSize
        const from = Math.min(freqData.length - 1, Math.max(0, Math.floor(55 / binHz)))
        const to = Math.min(freqData.length - 1, from + 3)
        let sum = 0
        let count = 0
        for (let i = from; i <= to; i++) {
          const db = freqData[i]
          if (Number.isFinite(db)) {
            sum += Math.max(0, Math.min(1, (db + 65) / 55))
            count += 1
          }
        }
        const level = count > 0 ? sum / count : 0
        baseline += (level - baseline) * 0.06
        impulse = Math.max(0, Math.min(1, (level - baseline) * 3.4 + level * 0.25))
      } else {
        // Gentle fallback pulse when Web Audio tap isn't active (e.g., CORS fallback audio)
        impulse = (Math.sin(now / 640) + 1) * 0.3
      }

      smoothed += (impulse - smoothed) * (impulse > smoothed ? 0.38 : 0.14)
      setEnergy(smoothed)
    }

    raf = requestAnimationFrame(tick)
    return () => {
      cancelAnimationFrame(raf)
      setEnergy(0)
    }
  }, [container, isPlaying, prefersReducedMotion, coarsePointer])

  return {
    headerSubmerged: submerged,
    wakeHeader,
  }
}
