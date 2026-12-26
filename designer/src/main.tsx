import '@mantine/core/styles.css'
import '@mantine/notifications/styles.css'
import '@fontsource/dotgothic16'
import '@fontsource-variable/noto-sans-jp'
import '@fontsource/rocknroll-one'
import { MantineProvider } from '@mantine/core'
import { ModalsProvider } from '@mantine/modals'
import { Notifications } from '@mantine/notifications'
import { createRoot } from 'react-dom/client'
import { App } from './app/App'
import { theme } from './app/theme'
import { language, t } from './i18n'

document.documentElement.lang = language
document.title = t.pageTitle

createRoot(document.getElementById('root')!).render(
  <MantineProvider theme={theme}>
    <ModalsProvider labels={{ confirm: t.run, cancel: t.cancel }}>
      <Notifications position="top-center" />
      <App />
    </ModalsProvider>
  </MantineProvider>,
)
