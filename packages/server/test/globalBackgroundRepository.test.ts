import assert from 'node:assert/strict'
import { mkdtempSync, rmSync } from 'node:fs'
import { tmpdir } from 'node:os'
import path from 'node:path'
import test from 'node:test'
import { DEFAULT_HOME_STUDIO_SETTINGS, globalBackgroundPatchSchema } from '@music-together/shared'

const dir = mkdtempSync(path.join(tmpdir(), 'mt-home-studio-bg-'))
process.env.DATABASE_URL = `file:${path.join(dir, 'test.db')}`

const { db } = await import('../src/repositories/database.js')
const { globalBackgroundRepo } = await import('../src/repositories/globalBackgroundRepository.js')

test('globalBackgroundRepo persists homepage studio style, motif, frame, and focal settings', () => {
  try {
    const initial = globalBackgroundRepo.get()
    assert.equal(initial.homeStyle, DEFAULT_HOME_STUDIO_SETTINGS.homeStyle)
    assert.equal(initial.homeMotif, DEFAULT_HOME_STUDIO_SETTINGS.homeMotif)
    assert.equal(initial.homeFrame, DEFAULT_HOME_STUDIO_SETTINGS.homeFrame)
    assert.equal(initial.homeWallpaperFit, DEFAULT_HOME_STUDIO_SETTINGS.homeWallpaperFit)
    assert.equal(initial.homeTypeFx, DEFAULT_HOME_STUDIO_SETTINGS.homeTypeFx)
    assert.equal(initial.homeFocalX, 50)
    assert.equal(initial.homeFocalY, 22)

    const updated = globalBackgroundRepo.update({
      homeStyle: 's3',
      homeMotif: 't4',
      homeFrame: 'f8',
      homeWallpaperFit: 'contain',
      homeTypeFx: 'duotone',
      homeFocalX: 68,
      homeFocalY: 14,
    })
    assert.equal(updated.homeStyle, 's3')
    assert.equal(updated.homeMotif, 't4')
    assert.equal(updated.homeFrame, 'f8')
    assert.equal(updated.homeWallpaperFit, 'contain')
    assert.equal(updated.homeTypeFx, 'duotone')
    assert.equal(updated.homeFocalX, 68)
    assert.equal(updated.homeFocalY, 14)

    // Re-read from SQLite to confirm persistence
    const reloaded = globalBackgroundRepo.get()
    assert.deepEqual(reloaded, updated)

    // Legacy JSON row without homepage studio fields falls back gracefully
    db.prepare('UPDATE server_settings SET value_json = ? WHERE key = ?').run(
      JSON.stringify({
        backgroundUrl: '/uploads/backgrounds/global-background.webp',
        glassOverlay: true,
        colorPreset: 'rose',
        backgroundBrightness: 85,
        autoTint: true,
        coverAutoTint: false,
      }),
      'global_background',
    )
    const legacy = globalBackgroundRepo.get()
    assert.equal(legacy.backgroundUrl, '/uploads/backgrounds/global-background.webp')
    assert.equal(legacy.homeStyle, DEFAULT_HOME_STUDIO_SETTINGS.homeStyle)
    assert.equal(legacy.homeMotif, DEFAULT_HOME_STUDIO_SETTINGS.homeMotif)
    assert.equal(legacy.homeFrame, DEFAULT_HOME_STUDIO_SETTINGS.homeFrame)
    assert.equal(legacy.homeWallpaperFit, DEFAULT_HOME_STUDIO_SETTINGS.homeWallpaperFit)
    assert.equal(legacy.homeTypeFx, DEFAULT_HOME_STUDIO_SETTINGS.homeTypeFx)
    assert.equal(legacy.homeFocalX, 50)
    assert.equal(legacy.homeFocalY, 22)

    // Shared schema rejects empty patch & out-of-range focal values
    assert.equal(globalBackgroundPatchSchema.safeParse({}).success, false)
    assert.equal(globalBackgroundPatchSchema.safeParse({ homeFocalX: 120 }).success, false)
    assert.equal(
      globalBackgroundPatchSchema.safeParse({
        homeStyle: 's5',
        homeMotif: 't8',
        homeFrame: 'f10',
        homeTypeFx: 'pure',
        homeFocalY: 30,
      }).success,
      true,
    )
  } finally {
    db.close()
    rmSync(dir, { recursive: true, force: true })
  }
})
