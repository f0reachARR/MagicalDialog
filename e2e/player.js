import bedrock from 'bedrock-protocol'
import { BEDROCK_PORT, until } from './server.js'

/** 統合版のクライアントとして Geyser 経由で参加する。画面は描かず、届いたフォームの内容だけを扱う。 */
export async function join(server, name) {
  const client = bedrock.createClient({
    host: '127.0.0.1', port: BEDROCK_PORT, username: name, offline: true, conLog: null,
    raknetBackend: 'raknet-native', skipPing: true,
  })
  const forms = []
  const packs = []
  let failure
  client.on('error', (error) => { failure = error })
  client.on('disconnect', (packet) => { failure = new Error(`切断されました: ${packet.message}`) })
  client.on('resource_packs_info', (packet) => packs.push(...packet.texture_packs))
  // 開きかけの画面に次の画面や「閉じる」が届くと、本物のクライアントでは前の画面が下に残る
  const OPENING = 900
  let opened
  const checkOverlap = (what) => {
    if (opened && Date.now() - opened.at < OPENING) failure = new Error(`開きかけの画面に${what}が届きました`)
  }
  client.on('modal_form_request', (packet) => {
    if (opened?.id !== packet.form_id) checkOverlap('次の画面')
    opened = { id: packet.form_id, at: Date.now() }
    const { title, buttons } = JSON.parse(packet.data)
    forms.push({ id: packet.form_id, title, texts: buttons.map((button) => button.text), images: buttons.flatMap((button) => button.image?.data ?? []) })
  })
  const next = () => until('次の画面', () => {
    if (failure) throw failure
    return forms.shift()
  })
  client.on('clientbound_close_form', () => {
    checkOverlap('「閉じる」')
    opened = undefined
  })
  const messages = []
  client.on('text', (packet) => messages.push(JSON.stringify(packet)))
  let current
  await until(`${name} の参加`, () => {
    if (failure) throw failure
    return server.log().includes(`${name} joined the game`)
  }, 30_000)
  return {
    packs,
    /** @returns 開いた画面 */
    async open(dialog, args = '') {
      server.run(`magicaldialog open ${dialog} ${name} ${args}`.trim())
      return (current = await next())
    },
    /** index 番目を押す。別の画面が開くなら show() で受け取る。 */
    press(index, form = current) {
      if (opened?.id === form.id) opened = undefined
      client.queue('modal_form_response', {
        form_id: form.id, has_response_data: true, data: `${index}\n`, has_cancel_reason: false,
      })
    },
    /** チャット欄に出るのを待つ。 */
    async told(pattern) {
      await until(`${pattern} の通知`, () => messages.some((message) => pattern.test(message)))
    },
    /** 続けて画面が届かないことを確かめる。 */
    async nothingMore() {
      await new Promise((resolve) => setTimeout(resolve, 1500))
      if (failure) throw failure
      if (forms.length > 0) throw new Error(`余分な画面が届きました: ${forms[0].texts.join()}`)
    },
    async show() {
      return (current = await next())
    },
    leave: () => client.close(),
  }
}
