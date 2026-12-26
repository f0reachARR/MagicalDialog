import table from '../../../core/src/main/resources/font-widths.txt?raw'

const starts: number[] = []
const ends: number[] = []
const widths: number[] = []
for (const line of table.split('\n')) {
  if (!line) continue
  const [start, end, width] = line.split(' ')
  starts.push(parseInt(start, 16))
  ends.push(parseInt(end, 16))
  widths.push(Number(width) / 2)
}

/** バニラフォントでの送り幅（GUI ピクセル）。 */
export function advance(codepoint: number): number {
  let lo = 0
  let hi = starts.length - 1
  while (lo <= hi) {
    const mid = (lo + hi) >> 1
    if (starts[mid] > codepoint) hi = mid - 1
    else if (ends[mid] < codepoint) lo = mid + 1
    else return widths[mid]
  }
  return 6
}

/** プレビュー用の見本の値。長めの名前にして、幅の不足に気付けるようにする。 */
const SAMPLES: Record<string, string> = {
  player: 'Player_Name_1234', uuid: '00000000-0000-0000-0000-000000000000', world: 'world',
  online: '24', max: '100', level: '30', health: '20', ping: '48', x: '-128', y: '64', z: '512',
}

const withSamples = (template: string) =>
  template.replace(/\{([a-zA-Z_]+)\}/g, (token, name: string) => SAMPLES[name] ?? token)

export interface LiveChar {
  char: string
  width: number
}

/** サーバーの LiveTextLayout と同じ規則で折り返す。書式タグは取り除いて表示する。 */
export function layoutLive(template: string, width: number, maxLines: number): LiveChar[][] {
  const plain = withSamples(template).replace(/<br>|<newline>/g, '\n').replace(/<\/?[a-z_#!][^<>]*>/gi, '')
  const lines: LiveChar[][] = []
  const total = (cs: LiveChar[]) => cs.reduce((sum, c) => sum + c.width, 0)
  for (const paragraph of plain.split('\n')) {
    let rest = Array.from(paragraph, (char) => ({ char, width: advance(char.codePointAt(0)!) }))
    do {
      let end = 0
      let used = 0
      while (end < rest.length && used + rest[end].width <= width) used += rest[end++].width
      if (end === rest.length) {
        lines.push(rest)
        rest = []
      } else {
        const space = rest[end].char === ' ' ? end : rest.slice(0, end).findLastIndex((c) => c.char === ' ')
        const cut = space >= 0 ? space : end
        if (cut === 0 && space < 0) return lines
        if (lines.length === maxLines - 1) {
          const dots = Array.from('...', (char) => ({ char, width: advance(46) }))
          const head = rest.slice(0, end)
          while (head.length && total(head) + total(dots) > width) head.pop()
          lines.push([...head, ...dots])
          return lines
        }
        lines.push(rest.slice(0, cut))
        rest = rest.slice(space >= 0 ? cut + 1 : cut)
      }
      if (lines.length === maxLines) return lines
    } while (rest.length)
  }
  return lines
}
