export interface Skin {
  /** 64x64 の新しい配置に揃えたもの */
  canvas: HTMLCanvasElement
  slim: boolean
}

export const isSkinSize = ({ width, height }: { width: number; height: number }) =>
  width === 64 && (height === 64 || height === 32)

function blank() {
  const canvas = document.createElement('canvas')
  canvas.width = canvas.height = 64
  return { canvas, ctx: canvas.getContext('2d', { willReadFrequently: true })! }
}

const alpha = (ctx: CanvasRenderingContext2D, x: number, y: number, w: number, h: number) =>
  ctx.getImageData(x, y, w, h).data.filter((_, i) => i % 4 === 3)

/** 高さ 32 の古い配置には左の手足がないので、ゲームと同じく右の手足を左右反転して使う。 */
function expand(ctx: CanvasRenderingContext2D) {
  // 帽子の部分がすべて不透明なら、帽子はないものとして扱われる
  if (alpha(ctx, 32, 0, 32, 16).every((a) => a === 255)) ctx.clearRect(32, 0, 32, 16)
  const faces = [[4, 4, 0, 4, 4], [8, 8, 0, 4, 4], [0, 8, 4, 4, 12], [4, 4, 4, 4, 12], [8, 0, 4, 4, 12], [12, 12, 4, 4, 12]]
  for (const [sx, sy, tx, ty] of [[0, 16, 16, 48], [40, 16, 32, 48]]) {
    for (const [from, to, y, w, h] of faces) {
      ctx.save()
      ctx.translate(tx + to + w, ty + y)
      ctx.scale(-1, 1)
      ctx.drawImage(ctx.canvas, sx + from, sy + y, w, h, 0, 0, w, h)
      ctx.restore()
    }
  }
}

const cache = new WeakMap<HTMLImageElement, Skin>()

/** スキンの画像を、サーバーに渡せる形にする。大きさが違えば null。 */
export function toSkin(image: HTMLImageElement | undefined): Skin | null {
  if (!image || !isSkinSize(image)) return null
  let skin = cache.get(image)
  if (!skin) {
    const { canvas, ctx } = blank()
    ctx.imageSmoothingEnabled = false
    ctx.drawImage(image, 0, 0)
    // 腕が細いスキンは、腕の展開図の右端 2 列を使わない。SkinImage.java と揃える
    const slim = image.height === 64 && alpha(ctx, 54, 20, 2, 12).every((a) => a === 0)
    if (image.height === 32) expand(ctx)
    skin = { canvas, slim }
    cache.set(image, skin)
  }
  return skin
}

let sample: Skin | undefined

/** 誰のスキンになるか決まっていないときの見本。独自に描いたもの。 */
export function sampleSkin(): Skin {
  if (sample) return sample
  const { canvas, ctx } = blank()
  const fill = (color: string, ...boxes: [number, number, number, number][]) => {
    ctx.fillStyle = color
    for (const box of boxes) ctx.fillRect(...box)
  }
  fill('#c3c8d1', [0, 0, 32, 16], [40, 16, 16, 16], [32, 48, 16, 16])
  fill('#8791a3', [16, 16, 24, 16])
  fill('#5d6678', [0, 16, 16, 16], [16, 48, 16, 16])
  fill('#a9b0bd', [8, 0, 8, 8], [40, 20, 16, 4], [32, 52, 16, 4])
  fill('#2f3542', [9, 12, 2, 1], [13, 12, 2, 1])
  return (sample = { canvas, slim: false })
}
