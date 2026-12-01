import assert from 'node:assert/strict'
import { mkdtemp, rm, writeFile } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'
import test from 'node:test'
import sharp from 'sharp'
import {
  deleteBackgroundLibraryItem,
  importBackgroundToLibrary,
  isMatchingBackgroundUrl,
  listBackgroundLibrary,
  resolveBackgroundLibraryItem,
} from '../src/services/backgroundLibraryService.js'

async function makeTinyPngDataUrl(): Promise<string> {
  const buf = await sharp({
    create: { width: 16, height: 16, channels: 4, background: { r: 224, g: 140, b: 170, alpha: 1 } },
  })
    .png()
    .toBuffer()
  return `data:image/png;base64,${buf.toString('base64')}`
}

test('backgroundLibraryService imports, discovers local folder files, blocks traversal, and deletes cleanly', async () => {
  const tempRoot = await mkdtemp(path.join(os.tmpdir(), 'mt-bg-lib-'))
  try {
    const pngDataUrl = await makeTinyPngDataUrl()

    // 1. Import via browser folder flow
    const imported = await importBackgroundToLibrary(tempRoot, {
      image: pngDataUrl,
      name: '少女立绘.png',
    })
    assert.equal(imported.source, 'library')
    assert.ok(imported.id.startsWith('lib:'))
    assert.ok(imported.url.startsWith('/uploads/backgrounds/library/'))

    // 2. Drop a file directly into the server's local backgrounds/ folder + ignored internal & non-image files
    const directPng = await sharp({
      create: { width: 24, height: 12, channels: 3, background: { r: 60, g: 120, b: 200 } },
    })
      .png()
      .toBuffer()
    await writeFile(path.join(tempRoot, '夜景横屏.png'), directPng)
    await writeFile(path.join(tempRoot, 'global-background.webp'), directPng)
    await writeFile(path.join(tempRoot, 'notes.txt'), 'ignore me')
    await writeFile(path.join(tempRoot, '.hidden.png'), directPng)

    const listed = await listBackgroundLibrary(tempRoot)
    assert.equal(listed.localDirHint, 'backgrounds/')
    assert.equal(listed.items.length, 2)
    assert.ok(listed.items.some((item) => item.id === imported.id && item.source === 'library'))
    assert.ok(listed.items.some((item) => item.id === 'dir:夜景横屏.png' && item.source === 'folder'))

    // 3. Path traversal & internal file IDs must be rejected
    assert.equal(await resolveBackgroundLibraryItem(tempRoot, 'dir:../secret.png'), null)
    assert.equal(await resolveBackgroundLibraryItem(tempRoot, 'lib:../../etc/passwd.png'), null)
    assert.equal(await resolveBackgroundLibraryItem(tempRoot, 'dir:global-background.webp'), null)
    assert.equal(await resolveBackgroundLibraryItem(tempRoot, 'dir:notes.txt'), null)

    // 4. Valid resolve & matching active URL check
    const resolved = await resolveBackgroundLibraryItem(tempRoot, 'dir:夜景横屏.png')
    assert.ok(resolved)
    assert.equal(isMatchingBackgroundUrl(`${resolved.item.url}&extra=1`, resolved.item.url), true)

    // 5. Delete removes file cleanly
    const deleted = await deleteBackgroundLibraryItem(tempRoot, imported.id)
    assert.equal(deleted?.id, imported.id)
    const afterDelete = await listBackgroundLibrary(tempRoot)
    assert.equal(afterDelete.items.length, 1)
    assert.equal(afterDelete.items[0]?.id, 'dir:夜景横屏.png')

    // 6. Invalid data URL rejected
    await assert.rejects(() => importBackgroundToLibrary(tempRoot, { image: 'data:text/plain;base64,aGk=' }))
  } finally {
    await rm(tempRoot, { recursive: true, force: true })
  }
})
