import { usePlayerStore } from '@/stores/playerStore'

const HEAT_BIN_COUNT = 48
const MAX_CACHED_TRACKS = 20
const RESONANCE_WINDOW_MS = 3000
const RESONANCE_COOLDOWN_MS = 4500

export interface ResonanceTriggerEvent {
  id: number
  participants: number
}

type HeatListener = () => void
type ResonanceListener = (event: ResonanceTriggerEvent) => void

const heatByTrack = new Map<string, number[]>()
const heatListeners = new Set<HeatListener>()
const resonanceListeners = new Set<ResonanceListener>()
const recentReactions: Array<{ userId: string; ts: number }> = []
let lastResonanceAt = 0
let resonanceSeq = 0
let heatRevision = 0

function notifyHeat() {
  heatRevision += 1
  for (const listener of heatListeners) listener()
}

function getOrCreateBins(trackId: string): number[] {
  let bins = heatByTrack.get(trackId)
  if (bins) return bins
  bins = new Array<number>(HEAT_BIN_COUNT).fill(0)
  heatByTrack.set(trackId, bins)
  if (heatByTrack.size > MAX_CACHED_TRACKS) {
    const oldestKey = heatByTrack.keys().next().value
    if (oldestKey !== undefined) heatByTrack.delete(oldestKey)
  }
  return bins
}

/**
 * Adds a smooth Gaussian excitement bump at the current playback progress of `trackId`.
 * Safe to call from any reaction/chat handler without forcing unrelated renders.
 */
export function recordCurrentTrackHeat(strength: number): void {
  const { currentTrack, currentTime, duration } = usePlayerStore.getState()
  if (!currentTrack?.id || !Number.isFinite(duration) || duration <= 1) return
  const ratio = Math.max(0, Math.min(1, currentTime / duration))
  const bins = getOrCreateBins(currentTrack.id)
  const center = ratio * (HEAT_BIN_COUNT - 1)
  for (let i = 0; i < HEAT_BIN_COUNT; i++) {
    const dist = (i - center) / 2.2
    bins[i] = Math.min(1, bins[i]! + strength * Math.exp(-dist * dist))
  }
  notifyHeat()
}

export function getTrackHeatBins(trackId: string | null | undefined): readonly number[] | null {
  if (!trackId) return null
  return heatByTrack.get(trackId) ?? null
}

export function getHeatRevision(): number {
  return heatRevision
}

export function subscribeTrackHeat(listener: HeatListener): () => void {
  heatListeners.add(listener)
  return () => heatListeners.delete(listener)
}

export function subscribeResonance(listener: ResonanceListener): () => void {
  resonanceListeners.add(listener)
  return () => resonanceListeners.delete(listener)
}

export function fireChorusResonance(participants = 2): void {
  const now = Date.now()
  if (now - lastResonanceAt < RESONANCE_COOLDOWN_MS) return
  lastResonanceAt = now
  resonanceSeq += 1
  recordCurrentTrackHeat(0.42)
  const payload: ResonanceTriggerEvent = { id: resonanceSeq, participants: Math.max(1, participants) }
  for (const listener of resonanceListeners) listener(payload)
}

/**
 * Tracks incoming reactions in a 3s sliding window and fires Chorus Resonance when
 * >= 2 distinct listeners react together OR a burst of >= 3 reactions lands rapidly.
 */
export function recordReactionActivity(userId: string): void {
  const now = Date.now()
  recordCurrentTrackHeat(0.22)
  recentReactions.push({ userId, ts: now })
  while (recentReactions.length > 0 && now - recentReactions[0]!.ts > RESONANCE_WINDOW_MS) {
    recentReactions.shift()
  }

  const distinctUsers = new Set(recentReactions.map((r) => r.userId))
  if (distinctUsers.size >= 2 || recentReactions.length >= 3) {
    fireChorusResonance(distinctUsers.size)
  }
}
