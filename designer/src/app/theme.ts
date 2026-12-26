import { Button, createTheme, Select, Textarea, TextInput } from '@mantine/core'

export const theme = createTheme({
  primaryColor: 'lapis',
  primaryShade: 7,
  defaultRadius: 'sm',
  fontFamily: "'Noto Sans JP Variable', system-ui, sans-serif",
  headings: { fontFamily: "'DotGothic16', monospace", fontWeight: '400' },
  colors: {
    lapis: [
      '#eef2ff', '#dde4fa', '#b7c5f2', '#8ea4ea', '#6b87e3', '#5574df', '#486adc', '#2447b5', '#1f3fa3', '#163491',
    ],
  },
  components: {
    Button: Button.extend({ defaultProps: { size: 'xs' } }),
    Select: Select.extend({ defaultProps: { size: 'xs', allowDeselect: false } }),
    TextInput: TextInput.extend({ defaultProps: { size: 'xs' } }),
    Textarea: Textarea.extend({ defaultProps: { size: 'xs' } }),
  },
})
