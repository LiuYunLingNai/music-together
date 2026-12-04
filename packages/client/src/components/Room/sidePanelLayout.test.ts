import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  CHAT_PANEL_WIDTH,
  DEFAULT_SIDE_PANEL_SIZES,
  HOT_SONGS_PANEL_WIDTH,
  PANEL_CONTENT_GAP,
  PANEL_FULL_HEIGHT_SNAP_PX,
  PANEL_MAX_WIDTH,
  PANEL_MIN_HEIGHT,
  PANEL_MIN_WIDTH,
  PLAYER_MIN_STAGE_WIDTH,
  SIDE_PANEL_SIZES_STORAGE_KEY,
  clampPanelHeight,
  clampPanelWidth,
  computeEdgeInset,
  computeMaxPanelHeight,
  getPlayerSafeInset,
  readStoredSidePanelSizes,
  resolveSidePanelDimensions,
  writeStoredSidePanelSizes,
} from './sidePanelLayout'

function createMemoryStorage() {
  const store = new Map<string, string>()
  return {
    getItem: (key: string) => store.get(key) ?? null,
    setItem: (key: string, value: string) => {
      store.set(key, value)
    },
    removeItem: (key: string) => {
      store.delete(key)
    },
    clear: () => {
      store.clear()
    },
  }
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('sidePanelLayout', () => {
  it('formats player safe inset consistently with CSS edge clamp', () => {
    expect(getPlayerSafeInset(HOT_SONGS_PANEL_WIDTH)).toBe('calc(clamp(12px, 2vw, 24px) + 304px)')
    expect(getPlayerSafeInset(CHAT_PANEL_WIDTH)).toBe('calc(clamp(12px, 2vw, 24px) + 336px)')
    expect(getPlayerSafeInset(355.6)).toBe('calc(clamp(12px, 2vw, 24px) + 372px)')
  })

  it('clamps width within bounds and preserves center stage space', () => {
    expect(clampPanelWidth(120, 1440)).toBe(PANEL_MIN_WIDTH)
    expect(clampPanelWidth(900, 1920)).toBe(PANEL_MAX_WIDTH)
    // 1024px viewport -> 45% ratio cap = 460px
    expect(clampPanelWidth(540, 1024)).toBe(460)
    // 768px viewport -> stage budget = floor(768 - 15.36 - 16 - 420) = 316px
    expect(clampPanelWidth(420, 768)).toBe(316)
  })

  it('clamps height and snaps to full height near the bottom margin', () => {
    const maxH = computeMaxPanelHeight(900)
    expect(maxH).toBe(900 - 68 - 23) // 2.5% of 900 = 22.5 -> floor(809.5) = 809
    expect(clampPanelHeight(null, 900)).toBeNull()
    expect(clampPanelHeight(100, 900)).toBe(PANEL_MIN_HEIGHT)
    expect(clampPanelHeight(500, 900)).toBe(500)
    expect(clampPanelHeight(maxH - PANEL_FULL_HEIGHT_SNAP_PX, 900, { snapToFull: true })).toBeNull()
    expect(clampPanelHeight(maxH - PANEL_FULL_HEIGHT_SNAP_PX - 1, 900, { snapToFull: true })).toBe(
      maxH - PANEL_FULL_HEIGHT_SNAP_PX - 1,
    )
  })

  it('balances both open side panels to protect minimum center stage width', () => {
    const viewport = { width: 1600, height: 900 }
    const resolved = resolveSidePanelDimensions(
      {
        hotSongs: { width: PANEL_MAX_WIDTH, height: 600 },
        chat: { width: PANEL_MAX_WIDTH, height: 1200 },
      },
      viewport,
      { hotSongs: true, chat: true },
    )

    const edge = computeEdgeInset(viewport.width)
    const stageRemaining =
      viewport.width - edge * 2 - PANEL_CONTENT_GAP * 2 - resolved.hotSongs.width - resolved.chat.width
    expect(stageRemaining).toBeGreaterThanOrEqual(PLAYER_MIN_STAGE_WIDTH)
    expect(resolved.hotSongs.width).toBeGreaterThanOrEqual(PANEL_MIN_WIDTH)
    expect(resolved.chat.width).toBeGreaterThanOrEqual(PANEL_MIN_WIDTH)
    expect(resolved.hotSongs.height).toBe(600)
    expect(resolved.chat.height).toBe(computeMaxPanelHeight(viewport.height))
  })

  it('persists and sanitizes side panel sizes in localStorage', () => {
    const storage = createMemoryStorage()
    vi.stubGlobal('localStorage', storage)

    expect(readStoredSidePanelSizes()).toEqual(DEFAULT_SIDE_PANEL_SIZES)

    writeStoredSidePanelSizes({
      hotSongs: { width: 344, height: 480 },
      chat: { width: 410, height: null },
    })
    expect(readStoredSidePanelSizes()).toEqual({
      hotSongs: { width: 344, height: 480 },
      chat: { width: 410, height: null },
    })

    storage.setItem(SIDE_PANEL_SIZES_STORAGE_KEY, '{broken json')
    expect(readStoredSidePanelSizes()).toEqual(DEFAULT_SIDE_PANEL_SIZES)

    storage.setItem(
      SIDE_PANEL_SIZES_STORAGE_KEY,
      JSON.stringify({
        hotSongs: { width: 9999, height: 50 },
        chat: { width: -20, height: 512.4 },
      }),
    )
    expect(readStoredSidePanelSizes()).toEqual({
      hotSongs: { width: PANEL_MAX_WIDTH, height: null },
      chat: { width: PANEL_MIN_WIDTH, height: 512 },
    })
  })
})
