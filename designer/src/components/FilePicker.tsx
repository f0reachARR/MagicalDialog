import { FileButton } from '@mantine/core'
import { useRef, type ReactNode } from 'react'
import { attempt } from './notify'

interface FilePickerProps {
  accept: string
  onPick: (file: File) => Promise<void>
  children: (props: { onClick: () => void }) => ReactNode
}

/** ファイルを 1 つ選ぶ。外部で編集し直した同じファイルも、続けて選べる。 */
export function FilePicker({ accept, onPick, children }: FilePickerProps) {
  const reset = useRef<() => void>(null)
  return (
    <FileButton
      accept={accept}
      resetRef={reset}
      onChange={(file) => {
        reset.current?.()
        if (file) void attempt(() => onPick(file))
      }}
    >
      {children}
    </FileButton>
  )
}
