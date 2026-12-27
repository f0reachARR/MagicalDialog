export interface Skin {
  /** 64x64 の配置に揃えた RGBA。透明な画素の色も残っている。 */
  pixels: Uint8Array
  slim: boolean
}

export const isSkinSize = ({ width, height }: { width: number; height: number }) =>
  width === 64 && (height === 64 || height === 32)

/** 元の横位置、反転後の横位置、縦位置、幅、高さ */
const LIMB_FACES = [[4, 4, 0, 4, 4], [8, 8, 0, 4, 4], [0, 8, 4, 4, 12], [4, 4, 4, 4, 12], [8, 0, 4, 4, 12], [12, 12, 4, 4, 12]]

/** 画像の画素をゲームが使う配置に直す。SkinImage.java と揃える。 */
export function arrange(source: Uint8Array, height: number): Skin {
  const pixels = new Uint8Array(64 * 64 * 4)
  pixels.set(source)
  const at = (x: number, y: number) => (y * 64 + x) * 4
  const every = (x0: number, y0: number, x1: number, y1: number, test: (alpha: number) => boolean) => {
    for (let y = y0; y < y1; y++) for (let x = x0; x < x1; x++) if (!test(pixels[at(x, y) + 3])) return false
    return true
  }
  // 腕が細いスキンは、腕の展開図の右端 2 列を使わない
  if (height === 64) return { pixels, slim: every(54, 20, 56, 32, (a) => a === 0) }
  // 古い配置には左の手足がないので、右の手足を左右反転して使う
  for (const [sx, sy, tx, ty] of [[0, 16, 16, 48], [40, 16, 32, 48]]) {
    for (const [from, to, top, w, h] of LIMB_FACES) {
      for (let y = 0; y < h; y++) {
        for (let x = 0; x < w; x++) {
          const i = at(sx + from + x, sy + top + y)
          pixels.copyWithin(at(tx + to + w - 1 - x, ty + top + y), i, i + 4)
        }
      }
    }
  }
  // 右半分に透けた画素がなければ、帽子はないものとして扱われる
  if (every(32, 0, 64, 32, (a) => a >= 128)) {
    for (let y = 0; y < 16; y++) pixels.fill(0, at(32, y), at(64, y))
  }
  return { pixels, slim: false }
}

/** 誰のスキンになるか決まっていないときの見本。独自に描いたもの。 */
export function sampleSkin(): Skin {
  const pixels = new Uint8Array(64 * 64 * 4)
  const fill = (color: number, ...boxes: [number, number, number, number][]) => {
    for (const [left, top, w, h] of boxes) {
      for (let y = top; y < top + h; y++) {
        for (let x = left; x < left + w; x++) {
          pixels.set([color >> 16, (color >> 8) & 255, color & 255, 255], (y * 64 + x) * 4)
        }
      }
    }
  }
  fill(0xc3c8d1, [0, 0, 32, 16], [40, 16, 16, 16], [32, 48, 16, 16])
  fill(0x8791a3, [16, 16, 24, 16])
  fill(0x5d6678, [0, 16, 16, 16], [16, 48, 16, 16])
  fill(0xa9b0bd, [8, 0, 8, 8], [40, 20, 16, 4], [32, 52, 16, 4])
  fill(0x2f3542, [9, 12, 2, 1], [13, 12, 2, 1])
  return { pixels, slim: false }
}
