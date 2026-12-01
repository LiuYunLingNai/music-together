import type { MusicSource } from '@music-together/shared'
import { SERVER_URL } from '@/lib/config'

export interface LobbyLyricLine {
  time: number
  text: string
}

interface RawLyricPayload {
  lyric?: string
  yrc?: string
  wordLyric?: string
}

interface CacheEntry {
  lines: LobbyLyricLine[]
  expiresAt: number
}

const LYRIC_CACHE_MAX = 40
const POSITIVE_TTL_MS = 10 * 60 * 1000
const NEGATIVE_TTL_MS = 60 * 1000
const lyricCache = new Map<string, CacheEntry>()

const LRC_TAG_RE = /\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]/g
const YRC_LINE_RE = /^\[(\d+),(\d+)\](.*)$/
const INLINE_WORD_TAG_RE = /\(\d+,\d+(?:,\d+)?\)|<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>|<[^>]+>/g
const META_LINE_RE = /^\s*\[[a-z][^\]]*:.*]\s*$/i

function cleanLyricText(raw: string): string {
  return raw
    .replace(INLINE_WORD_TAG_RE, '')
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .replace(/&amp;/g, '&')
    .replace(/\s+/g, ' ')
    .trim()
}

function isSkippableLine(text: string): boolean {
  if (!text) return true
  if (META_LINE_RE.test(text)) return true
  if (/^[/.\-—·~\s]+$/.test(text)) return true
  if (text.startsWith('{') && text.endsWith('}')) return true
  return false
}

export function parseLobbyLyrics(payload: RawLyricPayload | null | undefined): LobbyLyricLine[] {
  if (!payload) return []

  const results: LobbyLyricLine[] = []
  const lrcSource = payload.lyric ?? ''

  if (lrcSource) {
    for (const rawLine of lrcSource.split(/\r?\n/)) {
      const trimmed = rawLine.trim()
      if (!trimmed || (trimmed.startsWith('{') && trimmed.endsWith('}'))) continue

      const timestamps: number[] = []
      LRC_TAG_RE.lastIndex = 0
      let match: RegExpExecArray | null
      while ((match = LRC_TAG_RE.exec(trimmed)) !== null) {
        const mins = Number(match[1])
        const secs = Number(match[2])
        const fracRaw = match[3] ?? '0'
        const frac =
          fracRaw.length === 3
            ? Number(fracRaw) / 1000
            : fracRaw.length === 2
              ? Number(fracRaw) / 100
              : Number(fracRaw) / 10
        if (Number.isFinite(mins) && Number.isFinite(secs) && Number.isFinite(frac)) {
          timestamps.push(mins * 60 + secs + frac)
        }
      }

      if (timestamps.length === 0) continue
      const text = cleanLyricText(trimmed.replace(LRC_TAG_RE, ''))
      if (isSkippableLine(text)) continue
      for (const time of timestamps) {
        results.push({ time, text })
      }
    }
  }

  if (results.length === 0) {
    const wordSource = payload.yrc || payload.wordLyric || ''
    const qrcBody = wordSource.match(/LyricContent="([\s\S]*?)"/)?.[1]
    const normalized = (qrcBody ?? wordSource).replace(/&#10;/g, '\n')
    for (const rawLine of normalized.split(/\r?\n/)) {
      const match = YRC_LINE_RE.exec(rawLine.trim())
      if (!match) continue
      const startMs = Number(match[1])
      const text = cleanLyricText(match[3] ?? '')
      if (!Number.isFinite(startMs) || isSkippableLine(text)) continue
      results.push({ time: startMs / 1000, text })
    }
  }

  results.sort((a, b) => a.time - b.time)
  return results
}

export function findActiveLyricIndex(lines: readonly LobbyLyricLine[], currentTimeSec: number): number {
  if (lines.length === 0) return 0
  const target = currentTimeSec + 0.15
  let lo = 0
  let hi = lines.length - 1
  let best = 0
  while (lo <= hi) {
    const mid = (lo + hi) >> 1
    if (lines[mid]!.time <= target) {
      best = mid
      lo = mid + 1
    } else {
      hi = mid - 1
    }
  }
  return best
}

function setCachedLyrics(key: string, lines: LobbyLyricLine[], ttlMs: number): void {
  if (lyricCache.size >= LYRIC_CACHE_MAX) {
    const firstKey = lyricCache.keys().next().value
    if (firstKey !== undefined) lyricCache.delete(firstKey)
  }
  lyricCache.set(key, { lines, expiresAt: Date.now() + ttlMs })
}

export async function fetchLobbyLyrics(
  source: MusicSource,
  lyricId: string,
  signal?: AbortSignal,
): Promise<LobbyLyricLine[]> {
  if (source === 'bilibili' || !lyricId.trim()) return []

  const key = `${source}:${lyricId}`
  const cached = lyricCache.get(key)
  if (cached && cached.expiresAt > Date.now()) {
    return cached.lines
  }

  const params = new URLSearchParams({ source, lyricId })
  try {
    const response = await fetch(`${SERVER_URL}/api/music/lyric?${params}`, {
      signal,
      credentials: 'include',
    })
    if (!response.ok) {
      setCachedLyrics(key, [], NEGATIVE_TTL_MS)
      return []
    }
    const payload = (await response.json()) as RawLyricPayload
    const lines = parseLobbyLyrics(payload)
    setCachedLyrics(key, lines, lines.length > 0 ? POSITIVE_TTL_MS : NEGATIVE_TTL_MS)
    return lines
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      return []
    }
    setCachedLyrics(key, [], NEGATIVE_TTL_MS)
    return []
  }
}
