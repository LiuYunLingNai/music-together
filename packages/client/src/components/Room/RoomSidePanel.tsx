import {
  useCallback,
  useEffect,
  useRef,
  useState,
  type CSSProperties,
  type KeyboardEvent,
  type PointerEvent as ReactPointerEvent,
  type ReactNode,
} from 'react'
import { motion, useReducedMotion } from 'motion/react'
import { cn } from '@/lib/utils'
import {
  PANEL_BOTTOM_INSET,
  PANEL_FULL_HEIGHT_SNAP_PX,
  PANEL_TOP_INSET,
  type SidePanelSize,
} from './sidePanelLayout'

type ResizeAxis = 'width' | 'height' | 'both'

export interface RoomSidePanelProps {
  side: 'left' | 'right'
  label: string
  width: number
  height: number | null
  minWidth: number
  maxWidth: number
  minHeight: number
  maxHeight: number
  onResize: (next: SidePanelSize, commit: boolean) => void
  onResetWidth: () => void
  onResetHeight: () => void
  onResetBoth: () => void
  onResizingChange?: (resizing: boolean) => void
  children: ReactNode
}

interface DragSession {
  pointerId: number
  axis: ResizeAxis
  startX: number
  startY: number
  startWidth: number
  startHeight: number
  latestWidth: number
  latestHeight: number | null
  previousBodyCursor: string
  previousBodyUserSelect: string
}

function getCursorForAxis(side: 'left' | 'right', axis: ResizeAxis): string {
  if (axis === 'width') return 'ew-resize'
  if (axis === 'height') return 'ns-resize'
  return side === 'left' ? 'nwse-resize' : 'nesw-resize'
}

export function RoomSidePanel({
  side,
  label,
  width,
  height,
  minWidth,
  maxWidth,
  minHeight,
  maxHeight,
  onResize,
  onResetWidth,
  onResetHeight,
  onResetBoth,
  onResizingChange,
  children,
}: RoomSidePanelProps) {
  const reduceMotion = useReducedMotion()
  const panelRef = useRef<HTMLElement>(null)
  const boundsRef = useRef<DOMRect | null>(null)
  const pointerRef = useRef({ x: 0, y: 0 })
  const glowFrameRef = useRef<number | null>(null)
  const resizeFrameRef = useRef<number | null>(null)
  const dragRef = useRef<DragSession | null>(null)
  const onResizingChangeRef = useRef(onResizingChange)

  const [activeAxis, setActiveAxis] = useState<ResizeAxis | null>(null)
  const offset = reduceMotion ? 0 : side === 'left' ? -24 : 24

  useEffect(() => {
    onResizingChangeRef.current = onResizingChange
  }, [onResizingChange])

  const flushPointerGlow = useCallback(() => {
    glowFrameRef.current = null
    const panel = panelRef.current
    if (!panel) return
    panel.style.setProperty('--mt-panel-glow-x', `${pointerRef.current.x}px`)
    panel.style.setProperty('--mt-panel-glow-y', `${pointerRef.current.y}px`)
  }, [])

  const queuePointerGlow = useCallback(
    (clientX: number, clientY: number, bounds: DOMRect) => {
      pointerRef.current = {
        x: Math.min(bounds.width / 2, Math.max(-bounds.width / 2, clientX - bounds.left - bounds.width / 2)),
        y: Math.min(bounds.height / 2, Math.max(-bounds.height / 2, clientY - bounds.top - bounds.height / 2)),
      }
      if (glowFrameRef.current === null) glowFrameRef.current = requestAnimationFrame(flushPointerGlow)
    },
    [flushPointerGlow],
  )

  const handlePointerEnter = useCallback(
    (event: ReactPointerEvent<HTMLElement>) => {
      if (reduceMotion || event.pointerType !== 'mouse' || dragRef.current) return
      const bounds = event.currentTarget.getBoundingClientRect()
      boundsRef.current = bounds
      queuePointerGlow(event.clientX, event.clientY, bounds)
    },
    [queuePointerGlow, reduceMotion],
  )

  const handlePointerMove = useCallback(
    (event: ReactPointerEvent<HTMLElement>) => {
      if (reduceMotion || event.pointerType !== 'mouse' || dragRef.current) return
      const bounds = boundsRef.current ?? event.currentTarget.getBoundingClientRect()
      boundsRef.current = bounds
      queuePointerGlow(event.clientX, event.clientY, bounds)
    },
    [queuePointerGlow, reduceMotion],
  )

  const handlePointerLeave = useCallback(() => {
    boundsRef.current = null
  }, [])

  const restoreBodyDragStyles = useCallback((session: DragSession) => {
    document.body.style.cursor = session.previousBodyCursor
    document.body.style.userSelect = session.previousBodyUserSelect
  }, [])

  useEffect(() => {
    const panel = panelRef.current
    const observer = panel ? new ResizeObserver(() => (boundsRef.current = null)) : null
    if (panel && observer) observer.observe(panel)
    return () => {
      observer?.disconnect()
      if (glowFrameRef.current !== null) cancelAnimationFrame(glowFrameRef.current)
      if (resizeFrameRef.current !== null) cancelAnimationFrame(resizeFrameRef.current)
      if (dragRef.current) {
        restoreBodyDragStyles(dragRef.current)
        dragRef.current = null
        onResizingChangeRef.current?.(false)
      }
    }
  }, [restoreBodyDragStyles])

  const clampNextWidth = useCallback(
    (rawWidth: number) => Math.round(Math.min(maxWidth, Math.max(minWidth, rawWidth))),
    [maxWidth, minWidth],
  )

  const clampNextHeight = useCallback(
    (rawHeight: number): number | null => {
      if (rawHeight >= maxHeight - PANEL_FULL_HEIGHT_SNAP_PX) return null
      return Math.round(Math.min(maxHeight, Math.max(minHeight, rawHeight)))
    },
    [maxHeight, minHeight],
  )

  const startResize = useCallback(
    (axis: ResizeAxis, event: ReactPointerEvent<HTMLDivElement>) => {
      if (event.pointerType === 'mouse' && event.button !== 0) return
      event.preventDefault()
      event.stopPropagation()

      const measuredHeight = panelRef.current?.getBoundingClientRect().height
      const startHeight =
        height ?? (typeof measuredHeight === 'number' && measuredHeight > 0 ? Math.round(measuredHeight) : maxHeight)

      const session: DragSession = {
        pointerId: event.pointerId,
        axis,
        startX: event.clientX,
        startY: event.clientY,
        startWidth: width,
        startHeight,
        latestWidth: width,
        latestHeight: height,
        previousBodyCursor: document.body.style.cursor,
        previousBodyUserSelect: document.body.style.userSelect,
      }
      dragRef.current = session
      document.body.style.cursor = getCursorForAxis(side, axis)
      document.body.style.userSelect = 'none'
      try {
        event.currentTarget.setPointerCapture(event.pointerId)
      } catch {
        // Ignore if pointer capture is unsupported in the current environment
      }
      setActiveAxis(axis)
      onResizingChange?.(true)
    },
    [height, maxHeight, onResizingChange, side, width],
  )

  const moveResize = useCallback(
    (event: ReactPointerEvent<HTMLDivElement>) => {
      const session = dragRef.current
      if (!session || session.pointerId !== event.pointerId) return
      event.preventDefault()
      event.stopPropagation()

      const nextWidth =
        session.axis === 'width' || session.axis === 'both'
          ? clampNextWidth(
              side === 'left'
                ? session.startWidth + (event.clientX - session.startX)
                : session.startWidth - (event.clientX - session.startX),
            )
          : session.latestWidth

      const nextHeight =
        session.axis === 'height' || session.axis === 'both'
          ? clampNextHeight(session.startHeight + (event.clientY - session.startY))
          : session.latestHeight

      if (nextWidth === session.latestWidth && nextHeight === session.latestHeight) return
      session.latestWidth = nextWidth
      session.latestHeight = nextHeight

      if (resizeFrameRef.current === null) {
        resizeFrameRef.current = requestAnimationFrame(() => {
          resizeFrameRef.current = null
          const current = dragRef.current
          if (!current) return
          onResize({ width: current.latestWidth, height: current.latestHeight }, false)
        })
      }
    },
    [clampNextHeight, clampNextWidth, onResize, side],
  )

  const finishResize = useCallback(
    (event: ReactPointerEvent<HTMLDivElement>) => {
      const session = dragRef.current
      if (!session || session.pointerId !== event.pointerId) return
      event.stopPropagation()

      if (resizeFrameRef.current !== null) {
        cancelAnimationFrame(resizeFrameRef.current)
        resizeFrameRef.current = null
      }
      try {
        if (event.currentTarget.hasPointerCapture(event.pointerId)) {
          event.currentTarget.releasePointerCapture(event.pointerId)
        }
      } catch {
        // Ignore pointer capture release errors
      }
      dragRef.current = null
      restoreBodyDragStyles(session)
      setActiveAxis(null)
      onResizingChange?.(false)
      onResize({ width: session.latestWidth, height: session.latestHeight }, true)
    },
    [onResize, onResizingChange, restoreBodyDragStyles],
  )

  const handleResizeKeyDown = useCallback(
    (axis: ResizeAxis, event: KeyboardEvent<HTMLDivElement>) => {
      const step = event.shiftKey ? 40 : 16
      if (event.key === 'Home' || event.key === '0') {
        event.preventDefault()
        if (axis === 'width') onResetWidth()
        else if (axis === 'height') onResetHeight()
        else onResetBoth()
        return
      }

      const canWidth = axis === 'width' || axis === 'both'
      const canHeight = axis === 'height' || axis === 'both'

      if (canWidth && (event.key === 'ArrowLeft' || event.key === 'ArrowRight')) {
        event.preventDefault()
        const delta = event.key === 'ArrowRight' ? step : -step
        const nextWidth = clampNextWidth(side === 'left' ? width + delta : width - delta)
        onResize({ width: nextWidth, height }, true)
        return
      }

      if (canHeight && (event.key === 'ArrowUp' || event.key === 'ArrowDown')) {
        event.preventDefault()
        const baseHeight = height ?? maxHeight
        const delta = event.key === 'ArrowDown' ? step : -step
        const nextHeight = clampNextHeight(baseHeight + delta)
        onResize({ width, height: nextHeight }, true)
      }
    },
    [clampNextHeight, clampNextWidth, height, maxHeight, onResetBoth, onResetHeight, onResetWidth, onResize, side, width],
  )

  const panelStyle: CSSProperties = {
    width,
    ...(height !== null
      ? {
          height,
          maxHeight: `calc(100% - ${PANEL_TOP_INSET}px - ${PANEL_BOTTOM_INSET})`,
        }
      : {}),
  }

  return (
    <motion.aside
      ref={panelRef}
      data-floating-island=""
      data-resizing={activeAxis ? 'true' : undefined}
      aria-label={label}
      initial={{ opacity: 0, x: offset }}
      animate={{ opacity: 1, x: 0 }}
      exit={{ opacity: 0, x: offset }}
      transition={reduceMotion ? { duration: 0 } : { duration: 0.2, ease: 'easeOut' }}
      className={cn(
        'mt-room-side-panel group/side-panel absolute top-[68px] z-30',
        height === null && 'bottom-[clamp(16px,2.5vh,28px)]',
        side === 'left' && 'left-[clamp(12px,2vw,24px)]',
        side === 'right' && 'right-[clamp(12px,2vw,24px)]',
      )}
      style={panelStyle}
      onPointerEnter={handlePointerEnter}
      onPointerMove={handlePointerMove}
      onPointerLeave={handlePointerLeave}
    >
      {children}

      {/* Width resize handle (inner vertical edge) */}
      <div
        role="separator"
        tabIndex={0}
        aria-orientation="vertical"
        aria-label={`调整${label}宽度，双击恢复默认`}
        aria-valuemin={minWidth}
        aria-valuemax={maxWidth}
        aria-valuenow={width}
        title={`拖动调整${label}宽度（双击恢复默认）`}
        data-active={activeAxis === 'width' ? 'true' : undefined}
        className={cn(
          'mt-panel-resize-handle mt-panel-resize-handle--vertical absolute top-3 bottom-3 z-20 w-[10px] touch-none select-none cursor-ew-resize',
          side === 'left' ? '-right-[5px]' : '-left-[5px]',
        )}
        onPointerDown={(e) => startResize('width', e)}
        onPointerMove={moveResize}
        onPointerUp={finishResize}
        onPointerCancel={finishResize}
        onDoubleClick={onResetWidth}
        onKeyDown={(e) => handleResizeKeyDown('width', e)}
      >
        <span aria-hidden="true" className="mt-panel-resize-bar mt-panel-resize-bar--vertical" />
      </div>

      {/* Height resize handle (bottom horizontal edge) */}
      <div
        role="separator"
        tabIndex={0}
        aria-orientation="horizontal"
        aria-label={`调整${label}高度，双击恢复满高`}
        aria-valuemin={minHeight}
        aria-valuemax={maxHeight}
        aria-valuenow={height ?? maxHeight}
        title={`拖动调整${label}高度（双击恢复满高）`}
        data-active={activeAxis === 'height' ? 'true' : undefined}
        className="mt-panel-resize-handle mt-panel-resize-handle--horizontal absolute -bottom-[5px] left-3 right-3 z-20 h-[10px] touch-none select-none cursor-ns-resize"
        onPointerDown={(e) => startResize('height', e)}
        onPointerMove={moveResize}
        onPointerUp={finishResize}
        onPointerCancel={finishResize}
        onDoubleClick={onResetHeight}
        onKeyDown={(e) => handleResizeKeyDown('height', e)}
      >
        <span aria-hidden="true" className="mt-panel-resize-bar mt-panel-resize-bar--horizontal" />
      </div>

      {/* Corner resize handle (width + height together) */}
      <div
        role="separator"
        tabIndex={0}
        aria-label={`同时调整${label}宽度和高度，双击恢复默认`}
        title={`拖动同时调整${label}宽高（双击恢复默认）`}
        data-active={activeAxis === 'both' ? 'true' : undefined}
        className={cn(
          'mt-panel-resize-handle mt-panel-resize-handle--corner absolute -bottom-[6px] z-30 h-5 w-5 touch-none select-none',
          side === 'left' ? '-right-[6px] cursor-nwse-resize' : '-left-[6px] cursor-nesw-resize',
        )}
        onPointerDown={(e) => startResize('both', e)}
        onPointerMove={moveResize}
        onPointerUp={finishResize}
        onPointerCancel={finishResize}
        onDoubleClick={onResetBoth}
        onKeyDown={(e) => handleResizeKeyDown('both', e)}
      >
        <span
          aria-hidden="true"
          className={cn(
            'mt-panel-resize-corner',
            side === 'left' ? 'mt-panel-resize-corner--br' : 'mt-panel-resize-corner--bl',
          )}
        />
      </div>

      {activeAxis ? (
        <div
          aria-live="off"
          className={cn(
            'pointer-events-none absolute bottom-2.5 z-30 rounded-full border border-white/15 bg-black/70 px-2 py-0.5 text-[11px] font-medium tabular-nums text-white/90 shadow-md backdrop-blur-md',
            side === 'left' ? 'right-2.5' : 'left-2.5',
          )}
        >
          {width} × {height === null ? '满高' : height}
        </div>
      ) : null}
    </motion.aside>
  )
}
