import {
  DEFAULT_HOME_STUDIO_SETTINGS,
  HOME_FRAME_PRESETS,
  HOME_MUSIC_MOTIFS,
  HOME_STYLE_PRESETS,
  HOME_TYPE_FX_MODES,
  HOME_WALLPAPER_FIT_MODES,
  type GlobalBackgroundSettings,
  type HomeFramePreset,
  type HomeMusicMotif,
  type HomeStylePreset,
  type HomeTypeFxMode,
  type HomeWallpaperFitMode,
} from '@music-together/shared'
import { db } from './database.js'

const BACKGROUND_KEY = 'global_background'
const DEFAULT_SETTINGS: GlobalBackgroundSettings = {
  backgroundUrl: null,
  glassOverlay: false,
  colorPreset: 'gold',
  backgroundBrightness: 60,
  autoTint: false,
  coverAutoTint: false,
  ...DEFAULT_HOME_STUDIO_SETTINGS,
}

interface ServerSettingRow {
  value_json: string
}

const selectBackground = db.prepare<[string], ServerSettingRow>('SELECT value_json FROM server_settings WHERE key = ?')
const upsertBackground = db.prepare(`
  INSERT INTO server_settings (key, value_json, updated_at)
  VALUES (?, ?, ?)
  ON CONFLICT(key) DO UPDATE SET value_json = excluded.value_json, updated_at = excluded.updated_at
`)

function clampPercent(value: unknown, fallback: number, min = 0, max = 100): number {
  return typeof value === 'number' && Number.isFinite(value)
    ? Math.min(max, Math.max(min, Math.round(value)))
    : fallback
}

function normalizeEnum<T extends string>(value: unknown, allowed: readonly T[], fallback: T): T {
  return typeof value === 'string' && (allowed as readonly string[]).includes(value) ? (value as T) : fallback
}

function parseSettings(value: string | undefined): GlobalBackgroundSettings {
  if (!value) return { ...DEFAULT_SETTINGS }
  try {
    const parsed = JSON.parse(value) as Partial<GlobalBackgroundSettings>
    return {
      backgroundUrl: typeof parsed.backgroundUrl === 'string' ? parsed.backgroundUrl : null,
      glassOverlay: parsed.glassOverlay === true,
      colorPreset:
        parsed.colorPreset === 'ocean' ||
        parsed.colorPreset === 'rose' ||
        parsed.colorPreset === 'violet' ||
        parsed.colorPreset === 'sunset' ||
        parsed.colorPreset === 'mint' ||
        parsed.colorPreset === 'mono'
          ? parsed.colorPreset
          : DEFAULT_SETTINGS.colorPreset,
      backgroundBrightness: clampPercent(parsed.backgroundBrightness, DEFAULT_SETTINGS.backgroundBrightness, 20, 100),
      autoTint: parsed.autoTint === true && parsed.coverAutoTint !== true,
      coverAutoTint: parsed.coverAutoTint === true,
      homeStyle: normalizeEnum<HomeStylePreset>(
        parsed.homeStyle,
        HOME_STYLE_PRESETS,
        DEFAULT_HOME_STUDIO_SETTINGS.homeStyle,
      ),
      homeMotif: normalizeEnum<HomeMusicMotif>(
        parsed.homeMotif,
        HOME_MUSIC_MOTIFS,
        DEFAULT_HOME_STUDIO_SETTINGS.homeMotif,
      ),
      homeFrame: normalizeEnum<HomeFramePreset>(
        parsed.homeFrame,
        HOME_FRAME_PRESETS,
        DEFAULT_HOME_STUDIO_SETTINGS.homeFrame,
      ),
      homeWallpaperFit: normalizeEnum<HomeWallpaperFitMode>(
        parsed.homeWallpaperFit,
        HOME_WALLPAPER_FIT_MODES,
        DEFAULT_HOME_STUDIO_SETTINGS.homeWallpaperFit,
      ),
      homeTypeFx: normalizeEnum<HomeTypeFxMode>(
        parsed.homeTypeFx,
        HOME_TYPE_FX_MODES,
        DEFAULT_HOME_STUDIO_SETTINGS.homeTypeFx,
      ),
      homeFocalX: clampPercent(parsed.homeFocalX, DEFAULT_HOME_STUDIO_SETTINGS.homeFocalX),
      homeFocalY: clampPercent(parsed.homeFocalY, DEFAULT_HOME_STUDIO_SETTINGS.homeFocalY),
    }
  } catch {
    return { ...DEFAULT_SETTINGS }
  }
}

export const globalBackgroundRepo = {
  get(): GlobalBackgroundSettings {
    return parseSettings(selectBackground.get(BACKGROUND_KEY)?.value_json)
  },

  update(patch: Partial<GlobalBackgroundSettings>): GlobalBackgroundSettings {
    const current = this.get()
    const merged: GlobalBackgroundSettings = {
      ...current,
      ...patch,
      backgroundBrightness: clampPercent(
        patch.backgroundBrightness ?? current.backgroundBrightness,
        DEFAULT_SETTINGS.backgroundBrightness,
        20,
        100,
      ),
      homeStyle: normalizeEnum<HomeStylePreset>(
        patch.homeStyle ?? current.homeStyle,
        HOME_STYLE_PRESETS,
        DEFAULT_HOME_STUDIO_SETTINGS.homeStyle,
      ),
      homeMotif: normalizeEnum<HomeMusicMotif>(
        patch.homeMotif ?? current.homeMotif,
        HOME_MUSIC_MOTIFS,
        DEFAULT_HOME_STUDIO_SETTINGS.homeMotif,
      ),
      homeFrame: normalizeEnum<HomeFramePreset>(
        patch.homeFrame ?? current.homeFrame,
        HOME_FRAME_PRESETS,
        DEFAULT_HOME_STUDIO_SETTINGS.homeFrame,
      ),
      homeWallpaperFit: normalizeEnum<HomeWallpaperFitMode>(
        patch.homeWallpaperFit ?? current.homeWallpaperFit,
        HOME_WALLPAPER_FIT_MODES,
        DEFAULT_HOME_STUDIO_SETTINGS.homeWallpaperFit,
      ),
      homeTypeFx: normalizeEnum<HomeTypeFxMode>(
        patch.homeTypeFx ?? current.homeTypeFx,
        HOME_TYPE_FX_MODES,
        DEFAULT_HOME_STUDIO_SETTINGS.homeTypeFx,
      ),
      homeFocalX: clampPercent(patch.homeFocalX ?? current.homeFocalX, DEFAULT_HOME_STUDIO_SETTINGS.homeFocalX),
      homeFocalY: clampPercent(patch.homeFocalY ?? current.homeFocalY, DEFAULT_HOME_STUDIO_SETTINGS.homeFocalY),
    }
    if (patch.autoTint === true) merged.coverAutoTint = false
    if (patch.coverAutoTint === true) merged.autoTint = false
    upsertBackground.run(BACKGROUND_KEY, JSON.stringify(merged), Date.now())
    return merged
  },
}
