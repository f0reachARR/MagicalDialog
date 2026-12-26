import { en } from './en'
import { ja } from './ja'

const TEXTS = { en, ja }
export type Language = keyof typeof TEXTS
export const LANGUAGES: { value: Language; label: string }[] = [
  { value: 'en', label: 'English' },
  { value: 'ja', label: '日本語' },
]
const STORAGE = 'language'

function detect(): Language {
  // 単体テストは window のない環境で動く
  const chosen = (typeof window === 'undefined' ? null : localStorage.getItem(STORAGE)) ?? navigator.language
  return chosen.startsWith('ja') ? 'ja' : 'en'
}

/** 表示言語はページを開いたときに決まる。 */
export const language = detect()
export const t = TEXTS[language]

export function setLanguage(next: Language) {
  localStorage.setItem(STORAGE, next)
  location.reload()
}
