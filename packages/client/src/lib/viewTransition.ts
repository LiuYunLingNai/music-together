type ViewTransitionDocument = Document & {
  startViewTransition?: (updateCallback: () => void | Promise<void>) => {
    finished: Promise<void>
  }
}

interface ViewTransitionOptions {
  kind?: 'iris' | 'route'
  origin?: { x: number; y: number }
}

/**
 * Safely wraps a state/route update in the native View Transitions API when
 * supported and motion is enabled; otherwise runs the update synchronously.
 */
export function runViewTransition(update: () => void, options: ViewTransitionOptions = {}): void {
  if (typeof document === 'undefined' || typeof window === 'undefined') {
    update()
    return
  }

  const reduced = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
  const doc = document as ViewTransitionDocument
  if (reduced || typeof doc.startViewTransition !== 'function') {
    update()
    return
  }

  const root = document.documentElement
  const kind = options.kind ?? 'route'
  root.dataset.vtKind = kind

  if (options.origin) {
    root.style.setProperty('--mt-vt-x', `${Math.round(options.origin.x)}px`)
    root.style.setProperty('--mt-vt-y', `${Math.round(options.origin.y)}px`)
  } else {
    root.style.setProperty('--mt-vt-x', '88%')
    root.style.setProperty('--mt-vt-y', '8%')
  }

  try {
    const transition = doc.startViewTransition(() => {
      update()
    })
    void transition.finished.finally(() => {
      delete root.dataset.vtKind
    })
  } catch {
    delete root.dataset.vtKind
    update()
  }
}
