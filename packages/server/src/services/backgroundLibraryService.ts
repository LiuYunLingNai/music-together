import { lstat, mkdir, readdir, realpath, rm, stat, writeFile } from 'node:fs/promises'
import path from 'node:path'
import { nanoid } from 'nanoid'
import sharp from 'sharp'
import type { BackgroundLibraryItem, BackgroundLibraryResponse } from '@music-together/shared'

export const MAX_BACKGROUND_BYTES = 6 * 1024 * 1024
export const MAX_BACKGROUND_LIBRARY_ITEMS = 200

const ALLOWED_EXTENSIONS = new Set(['.png', '.jpg', '.jpeg', '.webp'])
const INTERNAL_ACTIVE_FILE = 'global-background.webp'
const LIBRARY_SUBDIR = 'library'
const DATA_URL_RE = /^data:image\/(png|jpeg|jpg|webp);base64,([a-z0-9+/=]+)$/i

function isAllowedImageFilename(filename: string): boolean {
  if (!filename || filename.startsWith('.')) return false
  if (filename.includes('/') || filename.includes('\\') || filename.includes('\0')) return false
  if (filename === '..' || filename === '.') return false
  const ext = path.extname(filename).toLowerCase()
  return ALLOWED_EXTENSIONS.has(ext)
}

function sanitizeBaseName(rawName?: string): string {
  const withoutExt = (rawName ?? 'wallpaper').replace(/\.[^/.]+$/, '')
  const cleaned = withoutExt
    .normalize('NFKC')
    .replace(/[^a-zA-Z0-9\u4e00-\u9fa5_-]+/g, '-')
    .replace(/-+/g, '-')
    .replace(/^-|-$/g, '')
    .slice(0, 42)
  return cleaned || 'wallpaper'
}

function isInsideDir(rootRealPath: string, candidateRealPath: string): boolean {
  const rel = path.relative(rootRealPath, candidateRealPath)
  return rel !== '' && !rel.startsWith('..') && !path.isAbsolute(rel)
}

function buildPublicUrl(source: 'library' | 'folder', filename: string, mtimeMs: number): string {
  const encoded = encodeURIComponent(filename)
  const base =
    source === 'library'
      ? `/uploads/backgrounds/${LIBRARY_SUBDIR}/${encoded}`
      : `/uploads/backgrounds/${encoded}`
  return `${base}?v=${Math.floor(mtimeMs)}`
}

function parseLibraryId(id: string): { source: 'library' | 'folder'; filename: string } | null {
  if (id.startsWith('lib:')) {
    const filename = id.slice(4)
    return isAllowedImageFilename(filename) ? { source: 'library', filename } : null
  }
  if (id.startsWith('dir:')) {
    const filename = id.slice(4)
    if (filename === INTERNAL_ACTIVE_FILE) return null
    return isAllowedImageFilename(filename) ? { source: 'folder', filename } : null
  }
  return null
}

async function scanDirectory(
  rootRealPath: string,
  dirPath: string,
  source: 'library' | 'folder',
): Promise<BackgroundLibraryItem[]> {
  let entries
  try {
    entries = await readdir(dirPath, { withFileTypes: true })
  } catch {
    return []
  }

  const items: BackgroundLibraryItem[] = []
  for (const entry of entries) {
    if (!entry.isFile()) continue
    const filename = entry.name
    if (source === 'folder' && filename === INTERNAL_ACTIVE_FILE) continue
    if (!isAllowedImageFilename(filename)) continue

    const fullPath = path.join(dirPath, filename)
    try {
      const linkInfo = await lstat(fullPath)
      if (linkInfo.isSymbolicLink() || !linkInfo.isFile()) continue
      const fileReal = await realpath(fullPath)
      if (!isInsideDir(rootRealPath, fileReal)) continue
      const fileStat = await stat(fileReal)
      if (fileStat.size <= 0) continue

      items.push({
        id: `${source === 'library' ? 'lib' : 'dir'}:${filename}`,
        name: filename,
        url: buildPublicUrl(source, filename, fileStat.mtimeMs),
        source,
        size: fileStat.size,
        updatedAt: Math.floor(fileStat.mtimeMs),
      })
    } catch {
      // Skip unreadable entries without failing the entire listing
    }
  }
  return items
}

export async function listBackgroundLibrary(backgroundsDir: string): Promise<BackgroundLibraryResponse> {
  await mkdir(backgroundsDir, { recursive: true })
  const rootRealPath = await realpath(backgroundsDir)
  const libraryDir = path.join(backgroundsDir, LIBRARY_SUBDIR)

  const [libraryItems, folderItems] = await Promise.all([
    scanDirectory(rootRealPath, libraryDir, 'library'),
    scanDirectory(rootRealPath, backgroundsDir, 'folder'),
  ])

  const items = [...libraryItems, ...folderItems]
    .sort((a, b) => b.updatedAt - a.updatedAt || a.name.localeCompare(b.name))
    .slice(0, MAX_BACKGROUND_LIBRARY_ITEMS)

  return {
    items,
    localDirHint: 'backgrounds/',
  }
}

export async function importBackgroundToLibrary(
  backgroundsDir: string,
  inputData: { image: string; name?: string },
): Promise<BackgroundLibraryItem> {
  const match = DATA_URL_RE.exec(inputData.image)
  if (!match) {
    throw new Error('仅支持 PNG、JPEG 和 WebP 格式图片')
  }
  const inputBuffer = Buffer.from(match[2]!, 'base64')
  if (inputBuffer.length > MAX_BACKGROUND_BYTES) {
    throw new Error('单张背景图片不能超过 6MB')
  }

  const existing = await listBackgroundLibrary(backgroundsDir)
  if (existing.items.length >= MAX_BACKGROUND_LIBRARY_ITEMS) {
    throw new Error(`壁纸库已达上限（最多 ${MAX_BACKGROUND_LIBRARY_ITEMS} 张），请先删除部分图片`)
  }

  const output = await sharp(inputBuffer, { failOn: 'error' })
    .rotate()
    .resize(2560, 1440, { fit: 'inside', withoutEnlargement: true })
    .webp({ quality: 84 })
    .toBuffer()

  const libraryDir = path.join(backgroundsDir, LIBRARY_SUBDIR)
  await mkdir(libraryDir, { recursive: true })

  const slug = sanitizeBaseName(inputData.name)
  const filename = `${slug}-${nanoid(8)}.webp`
  const targetPath = path.join(libraryDir, filename)
  await writeFile(targetPath, output)

  const fileStat = await stat(targetPath)
  return {
    id: `lib:${filename}`,
    name: filename,
    url: buildPublicUrl('library', filename, fileStat.mtimeMs),
    source: 'library',
    size: fileStat.size,
    updatedAt: Math.floor(fileStat.mtimeMs),
  }
}

export async function resolveBackgroundLibraryItem(
  backgroundsDir: string,
  id: string,
): Promise<{ item: BackgroundLibraryItem; filePath: string } | null> {
  const parsed = parseLibraryId(id)
  if (!parsed) return null

  await mkdir(backgroundsDir, { recursive: true })
  const rootRealPath = await realpath(backgroundsDir)
  const candidatePath =
    parsed.source === 'library'
      ? path.join(backgroundsDir, LIBRARY_SUBDIR, parsed.filename)
      : path.join(backgroundsDir, parsed.filename)

  try {
    const linkInfo = await lstat(candidatePath)
    if (linkInfo.isSymbolicLink() || !linkInfo.isFile()) return null
    const fileReal = await realpath(candidatePath)
    if (!isInsideDir(rootRealPath, fileReal)) return null
    const fileStat = await stat(fileReal)
    return {
      filePath: fileReal,
      item: {
        id,
        name: parsed.filename,
        url: buildPublicUrl(parsed.source, parsed.filename, fileStat.mtimeMs),
        source: parsed.source,
        size: fileStat.size,
        updatedAt: Math.floor(fileStat.mtimeMs),
      },
    }
  } catch {
    return null
  }
}

export async function deleteBackgroundLibraryItem(
  backgroundsDir: string,
  id: string,
): Promise<BackgroundLibraryItem | null> {
  const resolved = await resolveBackgroundLibraryItem(backgroundsDir, id)
  if (!resolved) return null
  await rm(resolved.filePath, { force: true })
  return resolved.item
}

export function isMatchingBackgroundUrl(activeUrl: string | null | undefined, itemUrl: string): boolean {
  if (!activeUrl) return false
  const stripQuery = (url: string) => url.split('?')[0] ?? url
  return stripQuery(activeUrl) === stripQuery(itemUrl)
}
