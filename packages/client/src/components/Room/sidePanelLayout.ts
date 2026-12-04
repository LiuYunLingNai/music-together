export type SidePanelId = 'hotSongs' | 'chat'

export interface SidePanelSize {
  width: number
  /** `null` means auto-fit full available panel height (`top` to `bottom` inset). */
  height: number | null
}

export interface RoomSidePanelSizes {
  hotSongs: SidePanelSize
  chat: SidePanelSize
}

export interface ViewportSize {
  width: number
  height: number
}

export interface ResolvedSidePanelBounds {
  width: number
  height: number | null
  minWidth: number
  maxWidth: number
  minHeight: number
  maxHeight: number
}

export interface ResolvedRoomSidePanelLayout {
  hotSongs: ResolvedSidePanelBounds
  chat: ResolvedSidePanelBounds
}

export const HOT_SONGS_PANEL_WIDTH = 288
export const CHAT_PANEL_WIDTH = 320
export const PANEL_MIN_WIDTH = 240
export const PANEL_MAX_WIDTH = 560
export const PANEL_MIN_HEIGHT = 240
export const PANEL_CONTENT_GAP = 16
export const PANEL_TOP_INSET = 68
export const PANEL_EDGE_INSET = 'clamp(12px, 2vw, 24px)'
export const PANEL_BOTTOM_INSET = 'clamp(16px, 2.5vh, 28px)'
export const PANEL_FULL_HEIGHT_SNAP_PX = 8
export const PLAYER_MIN_STAGE_WIDTH = 420
export const SIDE_PANEL_SIZES_STORAGE_KEY = 'mt-room-side-panel-sizes'

export const DEFAULT_SIDE_PANEL_SIZES: RoomSidePanelSizes = {
  hotSongs: { width: HOT_SONGS_PANEL_WIDTH, height: null },
  chat: { width: CHAT_PANEL_WIDTH, height: null },
}

export function getPlayerSafeInset(panelWidth: number): string {
  return `calc(${PANEL_EDGE_INSET} + ${Math.round(panelWidth) + PANEL_CONTENT_GAP}px)`
}

export function computeEdgeInset(viewportWidth: number): number {
  if (!Number.isFinite(viewportWidth) || viewportWidth <= 0) return 12
  return Math.min(24, Math.max(12, viewportWidth * 0.02))
}

export function computeBottomInset(viewportHeight: number): number {
  if (!Number.isFinite(viewportHeight) || viewportHeight <= 0) return 16
  return Math.min(28, Math.max(16, viewportHeight * 0.025))
}

export function computeMaxPanelHeight(viewportHeight: number): number {
  if (!Number.isFinite(viewportHeight) || viewportHeight <= 0) return PANEL_MIN_HEIGHT
  const available = Math.floor(viewportHeight - PANEL_TOP_INSET - computeBottomInset(viewportHeight))
  return Math.max(PANEL_MIN_HEIGHT, available)
}

export function computePanelMaxWidth(viewportWidth: number, otherVisibleWidth = 0): number {
  if (!Number.isFinite(viewportWidth) || viewportWidth <= 0) return PANEL_MIN_WIDTH
  const edge = computeEdgeInset(viewportWidth)
  const ratioCap = Math.floor(viewportWidth * 0.45)
  const stageBudget =
    otherVisibleWidth > 0
      ? Math.floor(viewportWidth - edge * 2 - PANEL_CONTENT_GAP * 2 - PLAYER_MIN_STAGE_WIDTH - otherVisibleWidth)
      : Math.floor(viewportWidth - edge - PANEL_CONTENT_GAP - PLAYER_MIN_STAGE_WIDTH)
  return Math.max(PANEL_MIN_WIDTH, Math.min(PANEL_MAX_WIDTH, ratioCap, stageBudget))
}

export function clampPanelWidth(desiredWidth: number, viewportWidth: number, otherVisibleWidth = 0): number {
  const maxWidth = computePanelMaxWidth(viewportWidth, otherVisibleWidth)
  const safeDesired = Number.isFinite(desiredWidth) ? desiredWidth : PANEL_MIN_WIDTH
  return Math.round(Math.min(maxWidth, Math.max(PANEL_MIN_WIDTH, safeDesired)))
}

export function clampPanelHeight(
  desiredHeight: number | null,
  viewportHeight: number,
  options?: { snapToFull?: boolean },
): number | null {
  if (desiredHeight === null) return null
  const maxHeight = computeMaxPanelHeight(viewportHeight)
  const safeDesired = Number.isFinite(desiredHeight) ? desiredHeight : maxHeight
  if (options?.snapToFull && safeDesired >= maxHeight - PANEL_FULL_HEIGHT_SNAP_PX) {
    return null
  }
  return Math.round(Math.min(maxHeight, Math.max(PANEL_MIN_HEIGHT, safeDesired)))
}

export function resolveSidePanelDimensions(
  prefs: RoomSidePanelSizes,
  viewport: ViewportSize,
  visibility: { hotSongs: boolean; chat: boolean },
): ResolvedRoomSidePanelLayout {
  const maxHeight = computeMaxPanelHeight(viewport.height)
  const singleMaxWidth = computePanelMaxWidth(viewport.width, 0)

  let hotSongsWidth = Math.round(Math.min(singleMaxWidth, Math.max(PANEL_MIN_WIDTH, prefs.hotSongs.width)))
  let chatWidth = Math.round(Math.min(singleMaxWidth, Math.max(PANEL_MIN_WIDTH, prefs.chat.width)))

  if (visibility.hotSongs && visibility.chat) {
    const edge = computeEdgeInset(viewport.width)
    const combinedBudget = Math.max(
      PANEL_MIN_WIDTH * 2,
      Math.floor(viewport.width - edge * 2 - PANEL_CONTENT_GAP * 2 - PLAYER_MIN_STAGE_WIDTH),
    )
    const total = hotSongsWidth + chatWidth
    if (total > combinedBudget) {
      const excess = total - combinedBudget
      const hotFlex = Math.max(0, hotSongsWidth - PANEL_MIN_WIDTH)
      const chatFlex = Math.max(0, chatWidth - PANEL_MIN_WIDTH)
      const totalFlex = hotFlex + chatFlex
      if (totalFlex > 0) {
        const hotCut = Math.round((excess * hotFlex) / totalFlex)
        const chatCut = excess - hotCut
        hotSongsWidth = Math.max(PANEL_MIN_WIDTH, hotSongsWidth - hotCut)
        chatWidth = Math.max(PANEL_MIN_WIDTH, chatWidth - chatCut)
      } else {
        hotSongsWidth = PANEL_MIN_WIDTH
        chatWidth = PANEL_MIN_WIDTH
      }
    }
  }

  const hotSongsMaxWidth = computePanelMaxWidth(viewport.width, visibility.chat ? chatWidth : 0)
  const chatMaxWidth = computePanelMaxWidth(viewport.width, visibility.hotSongs ? hotSongsWidth : 0)

  return {
    hotSongs: {
      width: Math.min(hotSongsWidth, hotSongsMaxWidth),
      height: clampPanelHeight(prefs.hotSongs.height, viewport.height),
      minWidth: PANEL_MIN_WIDTH,
      maxWidth: hotSongsMaxWidth,
      minHeight: PANEL_MIN_HEIGHT,
      maxHeight,
    },
    chat: {
      width: Math.min(chatWidth, chatMaxWidth),
      height: clampPanelHeight(prefs.chat.height, viewport.height),
      minWidth: PANEL_MIN_WIDTH,
      maxWidth: chatMaxWidth,
      minHeight: PANEL_MIN_HEIGHT,
      maxHeight,
    },
  }
}

function normalizeStoredSize(raw: unknown, defaultWidth: number): SidePanelSize {
  if (typeof raw !== 'object' || raw === null) {
    return { width: defaultWidth, height: null }
  }
  const record = raw as Partial<Record<'width' | 'height', unknown>>
  const width =
    typeof record.width === 'number' && Number.isFinite(record.width)
      ? Math.round(Math.min(PANEL_MAX_WIDTH, Math.max(PANEL_MIN_WIDTH, record.width)))
      : defaultWidth
  const height =
    typeof record.height === 'number' && Number.isFinite(record.height) && record.height >= PANEL_MIN_HEIGHT
      ? Math.round(record.height)
      : null
  return { width, height }
}

export function readStoredSidePanelSizes(): RoomSidePanelSizes {
  try {
    const raw = localStorage.getItem(SIDE_PANEL_SIZES_STORAGE_KEY)
    if (!raw) return DEFAULT_SIDE_PANEL_SIZES
    const parsed = JSON.parse(raw) as Partial<Record<SidePanelId, unknown>> | null
    if (!parsed || typeof parsed !== 'object') return DEFAULT_SIDE_PANEL_SIZES
    return {
      hotSongs: normalizeStoredSize(parsed.hotSongs, HOT_SONGS_PANEL_WIDTH),
      chat: normalizeStoredSize(parsed.chat, CHAT_PANEL_WIDTH),
    }
  } catch {
    return DEFAULT_SIDE_PANEL_SIZES
  }
}

export function writeStoredSidePanelSizes(sizes: RoomSidePanelSizes): void {
  try {
    localStorage.setItem(SIDE_PANEL_SIZES_STORAGE_KEY, JSON.stringify(sizes))
  } catch {
    // localStorage may be unavailable or full
  }
}
