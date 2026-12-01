export type WallpaperRatioBucket = 'portrait' | 'square' | 'landscape' | 'ultrawide'

export interface WallpaperAnalysis {
  url: string
  ratioBucket: WallpaperRatioBucket
  naturalWidth: number
  naturalHeight: number
  /** Extracted atmosphere & adaptive typography palette (null when external URL blocks canvas readback) */
  palette: {
    tintHex: string
    tintRgb: string
    surfaceRgb: string
    atmRgb: string
    accentRgb: string
    accent2Rgb: string
    paperTint: string
    titleStart: string
    titleMid: string
    titleEnd: string
    inkAccent: string
    fg: string
    fgSub: string
    fgMuted: string
    leftScrim: number
  } | null
}

export function classifyWallpaperRatio(width: number, height: number): WallpaperRatioBucket {
  const aspect = width / Math.max(1, height)
  if (aspect < 0.85) return 'portrait'
  if (aspect < 1.22) return 'square'
  if (aspect < 1.95) return 'landscape'
  return 'ultrawide'
}

function linearizeChannel(channel255: number): number {
  const c = channel255 / 255
  return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4)
}

function relativeLuminance(r: number, g: number, b: number): number {
  return 0.2126 * linearizeChannel(r) + 0.7152 * linearizeChannel(g) + 0.0722 * linearizeChannel(b)
}

function contrastRatio(l1: number, l2: number): number {
  return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05)
}

function clamp255(value: number): number {
  return Math.max(0, Math.min(255, Math.round(value)))
}

function mixRgb(
  a: [number, number, number],
  b: [number, number, number],
  ratio: number,
): [number, number, number] {
  const t = Math.max(0, Math.min(1, ratio))
  return [
    clamp255(a[0] + (b[0] - a[0]) * t),
    clamp255(a[1] + (b[1] - a[1]) * t),
    clamp255(a[2] + (b[2] - a[2]) * t),
  ]
}

function rgbToHex([r, g, b]: [number, number, number]): string {
  return `#${[r, g, b].map((n) => clamp255(n).toString(16).padStart(2, '0')).join('')}`
}

function ensureReadableRgb(
  rgb: [number, number, number],
  bgLum: number,
  minContrast: number,
): [number, number, number] {
  if (contrastRatio(relativeLuminance(rgb[0], rgb[1], rgb[2]), bgLum) >= minContrast) {
    return rgb
  }
  for (let step = 1; step <= 24; step += 1) {
    const candidate = mixRgb(rgb, [255, 255, 255], step / 24)
    if (contrastRatio(relativeLuminance(candidate[0], candidate[1], candidate[2]), bgLum) >= minContrast) {
      return candidate
    }
  }
  return [248, 246, 250]
}

export function analyzeWallpaperArtwork(url: string, brightness = 0.85): Promise<WallpaperAnalysis | null> {
  return new Promise((resolve) => {
    let settled = false
    const finish = (result: WallpaperAnalysis | null) => {
      if (settled) return
      settled = true
      resolve(result)
    }

    const extractFromImage = (img: HTMLImageElement, canReadPixels: boolean) => {
      const naturalWidth = img.naturalWidth || 1600
      const naturalHeight = img.naturalHeight || 900
      const ratioBucket = classifyWallpaperRatio(naturalWidth, naturalHeight)

      if (!canReadPixels) {
        finish({ url, ratioBucket, naturalWidth, naturalHeight, palette: null })
        return
      }

      try {
        const tw = 64
        const th = 28
        const tAsp = tw / th
        const sAsp = naturalWidth / Math.max(1, naturalHeight)
        let sx = 0
        let sy = 0
        let sw = naturalWidth
        let sh = naturalHeight
        if (sAsp > tAsp) {
          sw = naturalHeight * tAsp
          sx = (naturalWidth - sw) * 0.5
        } else {
          sh = naturalWidth / tAsp
          sy = (naturalHeight - sh) * 0.22
        }

        const canvas = document.createElement('canvas')
        canvas.width = tw
        canvas.height = th
        const ctx = canvas.getContext('2d', { willReadFrequently: true })
        if (!ctx) {
          finish({ url, ratioBucket, naturalWidth, naturalHeight, palette: null })
          return
        }
        ctx.drawImage(img, sx, sy, sw, sh, 0, 0, tw, th)
        const data = ctx.getImageData(0, 0, tw, th).data

        const leftLums: Array<{ lum: number; r: number; g: number; b: number }> = []
        const vividSamples: Array<{ score: number; r: number; g: number; b: number }> = []
        let rSum = 0
        let gSum = 0
        let bSum = 0
        let botCount = 0
        let bestSat = -1
        let accR = 230
        let accG = 172
        let accB = 192

        for (let y = 0; y < th; y++) {
          for (let x = 0; x < tw; x++) {
            const idx = (y * tw + x) * 4
            const r = data[idx]!
            const g = data[idx + 1]!
            const b = data[idx + 2]!
            const lum = relativeLuminance(r, g, b)
            if (x < tw * 0.5 && y >= th * 0.08 && y <= th * 0.9) {
              leftLums.push({ lum, r, g, b })
            }
            if (y >= th * 0.42) {
              rSum += r
              gSum += g
              bSum += b
              botCount += 1
            }
            const mx = Math.max(r, g, b)
            const mn = Math.min(r, g, b)
            const sat = mx === 0 ? 0 : (mx - mn) / mx
            const score = sat * (1 - Math.abs(lum - 0.45))
            if (score > 0.14) {
              vividSamples.push({ score, r, g, b })
            }
            if (score > bestSat) {
              bestSat = score
              accR = r
              accG = g
              accB = b
            }
          }
        }

        // Pick a second distinct vibrant accent from the wallpaper for smooth editorial gradient typography
        vividSamples.sort((a, b) => b.score - a.score)
        let acc2: [number, number, number] | null = null
        for (const sample of vividSamples) {
          const dist = Math.hypot(sample.r - accR, sample.g - accG, sample.b - accB)
          if (dist >= 68) {
            acc2 = [sample.r, sample.g, sample.b]
            break
          }
        }
        if (!acc2) {
          // Graceful warm-ivory shift for monochromatic wallpapers
          acc2 = [clamp255(accR * 0.72 + 72), clamp255(accG * 0.78 + 56), clamp255(accB * 0.84 + 44)]
        }

        leftLums.sort((a, b) => a.lum - b.lum)
        const p90 = leftLums[Math.floor(leftLums.length * 0.9)] ?? { lum: 0.5, r: 180, g: 180, b: 180 }

        const avgR = rSum / Math.max(1, botCount)
        const avgG = gSum / Math.max(1, botCount)
        const avgB = bSum / Math.max(1, botCount)
        const tintR = Math.round(11 + (avgR / 255) * 20)
        const tintG = Math.round(10 + (avgG / 255) * 18)
        const tintB = Math.round(14 + (avgB / 255) * 22)
        const bgLum = relativeLuminance(tintR, tintG, tintB)
        const atmR = Math.round(accR * 0.62 + avgR * 0.38)
        const atmG = Math.round(accG * 0.62 + avgG * 0.38)
        const atmB = Math.round(accB * 0.62 + avgB * 0.38)
        const lift = (v: number) => Math.min(248, Math.round(v * 0.65 + 90))
        const paperR = Math.min(255, Math.round(248 + (accR / 255) * 7))
        const paperG = Math.min(255, Math.round(246 + (accG / 255) * 7))
        const paperB = Math.min(255, Math.round(247 + (accB / 255) * 7))

        const acc1Rgb: [number, number, number] = [accR, accG, accB]
        const avgRgb: [number, number, number] = [avgR, avgG, avgB]
        const titleStartRgb = mixRgb([255, 255, 255], acc1Rgb, 0.08)
        const titleMidRgb = ensureReadableRgb(mixRgb(acc1Rgb, [255, 255, 255], 0.36), bgLum, 9.2)
        const titleEndRgb = ensureReadableRgb(mixRgb(acc2, [255, 255, 255], 0.32), bgLum, 8.2)
        const inkAccentRgb = ensureReadableRgb(acc1Rgb, bgLum, 6.4)
        const fgRgb = mixRgb([255, 255, 255], acc1Rgb, 0.06)
        const fgSubRgb = ensureReadableRgb(mixRgb([218, 215, 222], avgRgb, 0.22), bgLum, 7.2)
        const fgMutedRgb = ensureReadableRgb(mixRgb([160, 156, 168], avgRgb, 0.24), bgLum, 4.8)

        const subLum = relativeLuminance(fgSubRgb[0], fgSubRgb[1], fgSubRgb[2])
        let leftScrim = 0.42
        for (let a = 0.36; a <= 0.92; a += 0.02) {
          const blendedLum = relativeLuminance(
            p90.r * brightness * (1 - a) + tintR * a,
            p90.g * brightness * (1 - a) + tintG * a,
            p90.b * brightness * (1 - a) + tintB * a,
          )
          leftScrim = a
          if (contrastRatio(subLum, blendedLum) >= 6.0) break
        }

        const tintHex = rgbToHex([tintR, tintG, tintB])
        finish({
          url,
          ratioBucket,
          naturalWidth,
          naturalHeight,
          palette: {
            tintHex,
            tintRgb: `${tintR} ${tintG} ${tintB}`,
            surfaceRgb: `${Math.min(48, tintR + 12)} ${Math.min(46, tintG + 11)} ${Math.min(56, tintB + 13)}`,
            atmRgb: `${atmR} ${atmG} ${atmB}`,
            accentRgb: `${lift(accR)} ${lift(accG)} ${lift(accB)}`,
            accent2Rgb: `${lift(acc2[0])} ${lift(acc2[1])} ${lift(acc2[2])}`,
            paperTint: `rgb(${paperR} ${paperG} ${paperB})`,
            titleStart: rgbToHex(titleStartRgb),
            titleMid: rgbToHex(titleMidRgb),
            titleEnd: rgbToHex(titleEndRgb),
            inkAccent: rgbToHex(inkAccentRgb),
            fg: rgbToHex(fgRgb),
            fgSub: rgbToHex(fgSubRgb),
            fgMuted: rgbToHex(fgMutedRgb),
            leftScrim: Number(leftScrim.toFixed(2)),
          },
        })
      } catch {
        finish({ url, ratioBucket, naturalWidth, naturalHeight, palette: null })
      }
    }

    const corsImg = new Image()
    corsImg.crossOrigin = 'anonymous'
    corsImg.onload = () => extractFromImage(corsImg, true)
    corsImg.onerror = () => {
      // Retry without crossOrigin so external URLs without CORS headers still detect aspect ratio cleanly
      const fallbackImg = new Image()
      fallbackImg.onload = () => extractFromImage(fallbackImg, false)
      fallbackImg.onerror = () => finish(null)
      fallbackImg.src = url
    }
    corsImg.src = url
  })
}
