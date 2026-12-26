import { t } from '../i18n'
export const readDataUrl = (file: Blob) =>
  new Promise<string>((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve(reader.result as string)
    reader.onerror = () => reject(new Error(t.fileUnreadable))
    reader.readAsDataURL(file)
  })
