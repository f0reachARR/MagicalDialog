import shader from '../../../core/src/main/resources/shaders/figure.glsl?raw'
import { TURN_TICKS } from '../model/figure'
import { arrange, sampleSkin, type Skin } from './skins'

const VERTEX = `#version 300 es
in vec2 corner;
out vec2 point;
void main() {
    point = corner * 0.5;
    gl_Position = vec4(corner, 0.0, 1.0);
}`

/** ゲームのシェーダーをそのまま使い、見え方を揃える。 */
const FRAGMENT = `#version 300 es
precision highp float;
precision highp int;
precision highp sampler2D;
${shader}
uniform sampler2D skin;
uniform float gameTime;
uniform float flags;
in vec2 point;
out vec4 result;
void main() {
    vec2 at = point * MAGICALDIALOG_FIGURE_VIEW;
    vec4 color = magicaldialog_figure(skin, vec3(at, 1.0 + flags), dFdx(at), dFdy(at), gameTime);
    result = vec4(color.rgb * color.a, color.a);
}`

interface Uploaded {
  texture: WebGLTexture
  slim: boolean
}

function create() {
  const canvas = document.createElement('canvas')
  const gl = canvas.getContext('webgl2', { antialias: false })
  if (!gl) return null
  const program = gl.createProgram()
  for (const [type, source] of [[gl.VERTEX_SHADER, VERTEX], [gl.FRAGMENT_SHADER, FRAGMENT]] as const) {
    const stage = gl.createShader(type)!
    gl.shaderSource(stage, source)
    gl.compileShader(stage)
    gl.attachShader(program, stage)
    if (!gl.getShaderParameter(stage, gl.COMPILE_STATUS) && !gl.isContextLost()) {
      throw new Error(gl.getShaderInfoLog(stage) ?? 'shader')
    }
  }
  gl.linkProgram(program)
  gl.useProgram(program)
  gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer())
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 1, -1, -1, 1, 1, 1]), gl.STATIC_DRAW)
  const corner = gl.getAttribLocation(program, 'corner')
  gl.enableVertexAttribArray(corner)
  gl.vertexAttribPointer(corner, 2, gl.FLOAT, false, 0, 0)
  return {
    canvas, gl,
    /** 画像ごとのテクスチャ。見本は null に対応する。 */
    skins: new WeakMap<HTMLImageElement, Uploaded>(),
    sample: undefined as Uploaded | undefined,
    gameTime: gl.getUniformLocation(program, 'gameTime'),
    flags: gl.getUniformLocation(program, 'flags'),
  }
}

let renderer: ReturnType<typeof create> | undefined

interface Box {
  x: number
  y: number
  w: number
  h: number
}

/** 透明な画素の色も含めて読む。2D のキャンバスを通すと、その色が失われる。 */
function readPixels(gl: WebGL2RenderingContext, image: HTMLImageElement) {
  const texture = gl.createTexture()
  const buffer = gl.createFramebuffer()
  const pixels = new Uint8Array(image.width * image.height * 4)
  gl.bindTexture(gl.TEXTURE_2D, texture)
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, image)
  gl.bindFramebuffer(gl.FRAMEBUFFER, buffer)
  gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, texture, 0)
  gl.readPixels(0, 0, image.width, image.height, gl.RGBA, gl.UNSIGNED_BYTE, pixels)
  gl.deleteFramebuffer(buffer)
  gl.deleteTexture(texture)
  return pixels
}

function upload(gl: WebGL2RenderingContext, { pixels, slim }: Skin): Uploaded {
  const texture = gl.createTexture()
  gl.bindTexture(gl.TEXTURE_2D, texture)
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST)
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST)
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, 64, 64, 0, gl.RGBA, gl.UNSIGNED_BYTE, pixels)
  return { texture, slim }
}

function skinOf(r: NonNullable<typeof renderer>, image: HTMLImageElement | null) {
  if (!image) return (r.sample ??= upload(r.gl, sampleSkin()))
  let skin = r.skins.get(image)
  if (!skin) {
    skin = upload(r.gl, arrange(readPixels(r.gl, image), image.height))
    r.skins.set(image, skin)
  }
  return skin
}

/** スキンの全身を立体で描く。画像がなければ見本を使う。WebGL を使えない環境では何も描かない。 */
export function drawFigure(ctx: CanvasRenderingContext2D, box: Box, image: HTMLImageElement | null, spin: boolean, tick: number) {
  // 端末の都合で描画環境が失われることがある
  if (renderer === undefined || renderer?.gl.isContextLost()) renderer = create()
  if (!renderer) return
  const { canvas, gl } = renderer
  const skin = skinOf(renderer, image)
  const scale = ctx.getTransform().a
  const [w, h] = [Math.max(1, Math.round(box.w * scale)), Math.max(1, Math.round(box.h * scale))]
  // 大きさの違う立体を交互に描いても作り直さずに済むよう、広げるだけにする
  if (canvas.width < w) canvas.width = w
  if (canvas.height < h) canvas.height = h
  gl.viewport(0, 0, w, h)
  gl.bindTexture(gl.TEXTURE_2D, skin.texture)
  gl.uniform1f(renderer.gameTime, (tick % TURN_TICKS) / 24000)
  gl.uniform1f(renderer.flags, (skin.slim ? 1 : 0) + (spin ? 2 : 0))
  gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4)
  ctx.imageSmoothingEnabled = false
  ctx.drawImage(canvas, 0, canvas.height - h, w, h, box.x, box.y, box.w, box.h)
}
