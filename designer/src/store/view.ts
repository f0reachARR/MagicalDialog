import { create } from 'zustand'

interface ViewState {
  /** SCREENS の添字 */
  screen: number
  zoom: number
  showHits: boolean
}

/** 保存されない、編集画面だけの設定。 */
export const useView = create<ViewState>()(() => ({ screen: 2, zoom: 2, showHits: false }))
export const setView = useView.setState
