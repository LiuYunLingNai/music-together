import { create } from 'zustand'
import {
  DEFAULT_HOME_STUDIO_SETTINGS,
  type ColorPreset,
  type GlobalBackgroundSettings,
  type HomeFramePreset,
  type HomeMusicMotif,
  type HomeStylePreset,
  type HomeTypeFxMode,
  type HomeWallpaperFitMode,
} from '@music-together/shared'

interface GlobalBackgroundStore {
  backgroundUrl: string | null
  glassOverlay: boolean
  colorPreset: ColorPreset
  backgroundBrightness: number
  autoTint: boolean
  coverAutoTint: boolean
  homeStyle: HomeStylePreset
  homeMotif: HomeMusicMotif
  homeFrame: HomeFramePreset
  homeWallpaperFit: HomeWallpaperFitMode
  homeTypeFx: HomeTypeFxMode
  homeFocalX: number
  homeFocalY: number
  setBackgroundUrl: (backgroundUrl: string | null) => void
  setGlassOverlay: (glassOverlay: boolean) => void
  setColorPreset: (colorPreset: ColorPreset) => void
  setBackgroundBrightness: (backgroundBrightness: number) => void
  setAutoTint: (autoTint: boolean) => void
  setCoverAutoTint: (coverAutoTint: boolean) => void
  applySettings: (settings: GlobalBackgroundSettings) => void
}

export const useGlobalBackgroundStore = create<GlobalBackgroundStore>((set) => ({
  backgroundUrl: null,
  glassOverlay: false,
  colorPreset: 'gold',
  backgroundBrightness: 60,
  autoTint: false,
  coverAutoTint: false,
  ...DEFAULT_HOME_STUDIO_SETTINGS,
  setBackgroundUrl: (backgroundUrl) => set({ backgroundUrl }),
  setGlassOverlay: (glassOverlay) => set({ glassOverlay }),
  setColorPreset: (colorPreset) => set({ colorPreset }),
  setBackgroundBrightness: (backgroundBrightness) => set({ backgroundBrightness }),
  setAutoTint: (autoTint) => set({ autoTint }),
  setCoverAutoTint: (coverAutoTint) => set({ coverAutoTint }),
  applySettings: (settings) =>
    set({
      backgroundUrl: settings.backgroundUrl,
      glassOverlay: settings.glassOverlay,
      colorPreset: settings.colorPreset,
      backgroundBrightness: settings.backgroundBrightness,
      autoTint: settings.autoTint === true,
      coverAutoTint: settings.coverAutoTint === true,
      homeStyle: settings.homeStyle ?? DEFAULT_HOME_STUDIO_SETTINGS.homeStyle,
      homeMotif: settings.homeMotif ?? DEFAULT_HOME_STUDIO_SETTINGS.homeMotif,
      homeFrame: settings.homeFrame ?? DEFAULT_HOME_STUDIO_SETTINGS.homeFrame,
      homeWallpaperFit: settings.homeWallpaperFit ?? DEFAULT_HOME_STUDIO_SETTINGS.homeWallpaperFit,
      homeTypeFx: settings.homeTypeFx ?? DEFAULT_HOME_STUDIO_SETTINGS.homeTypeFx,
      homeFocalX: settings.homeFocalX ?? DEFAULT_HOME_STUDIO_SETTINGS.homeFocalX,
      homeFocalY: settings.homeFocalY ?? DEFAULT_HOME_STUDIO_SETTINGS.homeFocalY,
    }),
}))
