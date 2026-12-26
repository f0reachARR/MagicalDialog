/** 見本用のドット絵。バニラの素材は再配布できないため、独自に描いたもの。 */
interface Icon {
  colors: Record<string, string>
  rows: string[]
}

export const ICONS = {
  compass: {
    colors: { k: '#17131f', S: '#c9a44a', w: '#e9e2cf', r: '#d5423f', b: '#3f5a9d' },
    rows: [
      '................', '.....kkkkkk.....', '...kkSSSSSSkk...', '..kSSwwwwwwSSk..',
      '..kSwwwwwrwwSk..', '.kSwwwwwrrwwwSk.', '.kSwwwwrrwwwwSk.', '.kSwwwwkkwwwwSk.',
      '.kSwwwwkkwwwwSk.', '.kSwwwwbbwwwwSk.', '.kSwwwbbwwwwwSk.', '..kSwwbwwwwwSk..',
      '..kSSwwwwwwSSk..', '...kkSSSSSSkk...', '.....kkkkkk.....', '................',
    ],
  },
  house: {
    colors: { k: '#17131f', r: '#8e2f2f', R: '#c8494a', w: '#d9c39a', W: '#b39a6d', b: '#79c7e3', d: '#6e4a2a', y: '#ffd25a' },
    rows: [
      '................', '.......kk.......', '......krrk......', '.....krRRrk.....',
      '....krRRRRrk....', '...krRRRRRRrk...', '..krRRRRRRRRrk..', '.kkkkkkkkkkkkkk.',
      '..kwwwwwwwwwwk..', '..kwbbwwwwddwk..', '..kwbbwwwwddwk..', '..kwwwwwwwydwk..',
      '..kwwwwwwwddwk..', '..kWWWWWWWddWk..', '..kkkkkkkkkkkk..', '................',
    ],
  },
  pickaxe: {
    colors: { k: '#17131f', s: '#8f98a8', S: '#dfe6ee', h: '#8a5a2e', H: '#5e3b1c' },
    rows: [
      '................', '....kkkkkk......', '...ksSSSSskk....', '....kkkssSSsk...',
      '.......kkksSSk..', '.........khsSk..', '........khHksSk.', '.......khHk.kSk.',
      '......khHk..kSk.', '.....khHk...ksk.', '....khHk.....k..', '...khHk.........',
      '..khHk..........', '.khHk...........', '.khk............', '..k.............',
    ],
  },
  flag: {
    colors: { k: '#17131f', p: '#c9b48a', r: '#5fc56b', R: '#3b8f4a', t: '#6fb04a', m: '#7b5636' },
    rows: [
      '................', '....kkk.........', '....kpkkkkk.....', '....kprrrrrkkk..',
      '....kprrrrrrrk..', '....kpRrrrrrrk..', '....kpRRRrrkkk..', '....kpkkkkk.....',
      '....kpk.........', '....kpk.........', '....kpk.........', '....kpk.........',
      '..kkkpkkkkkk....', '.kttttttttttk...', '.kmmmmmmmmmmk...', '.kkkkkkkkkkkk...',
    ],
  },
  gem: {
    colors: { k: '#17131f', W: '#d9ffe4', G: '#7df0a0', g: '#35c768', d: '#1f8f4b', D: '#14663a' },
    rows: [
      '................', '.....kkkkkk.....', '....kGGggggk....', '...kGWGggggdk...',
      '..kGWGGggggddk..', '..kGGGGggggddk..', '..kGGggggggddk..', '..kGGggggggddk..',
      '..kGgggggggddk..', '..kGgggggggddk..', '..kggggggggddk..', '..kgggggggdddk..',
      '...kggggdddDk...', '....kddddDDk....', '.....kkkkkk.....', '................',
    ],
  },
  sword: {
    colors: { k: '#17131f', B: '#e8fbff', b: '#74c9dd', y: '#e0a93a', h: '#7d5230' },
    rows: [
      '.............kkk', '............kBbk', '...........kBbbk', '..........kBbbk.',
      '.........kBbbk..', '........kBbbk...', '.......kBbbk....', '..kk..kBbbk.....',
      '..kykkBbbk......', '...kykbbk.......', '...kyykk........', '..khkyyk........',
      '.khhkkkyk.......', 'khhk...kk.......', 'khk.............', '.k..............',
    ],
  },
  book: {
    colors: { k: '#17131f', b: '#6b2f7a', B: '#9a4bb0', y: '#ffd25a', w: '#efe6cf' },
    rows: [
      '................', '..kkkkkkkkkkk...', '.kbBBBBBBBBBbk..', '.kbByyyyyyyBbk..',
      '.kbByBBBBByBbk..', '.kbByByyyByBbk..', '.kbByBBBBByBbk..', '.kbByyyyyyyBbk..',
      '.kbBBBBBBBBBbk..', '.kbBBBBBBBBBbk..', '.kbBBBBBBBBBbk..', '.kbbbbbbbbbbbk..',
      '.kwwwwwwwwwwwk..', '.kbwwwwwwwwwwk..', '..kkkkkkkkkkk...', '................',
    ],
  },
} satisfies Record<string, Icon>

export type IconName = keyof typeof ICONS

/** どの倍率でもにじまないよう、1 ドットを 1 つの矩形にした SVG で返す。 */
export function iconUrl(name: IconName): string {
  const { colors, rows }: Icon = ICONS[name]
  const dots = rows.flatMap((row, y) =>
    [...row].flatMap((c, x) => (c === '.' ? [] : [`<rect x="${x}" y="${y}" width="1" height="1" fill="${colors[c]}"/>`])),
  )
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="16" height="16" shape-rendering="crispEdges">${dots.join('')}</svg>`
  return `data:image/svg+xml,${encodeURIComponent(svg)}`
}
