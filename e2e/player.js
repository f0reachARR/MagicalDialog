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
  client.on('modal_form_request', (packet) => {
    const { title, buttons } = JSON.parse(packet.data)
    forms.push({ id: packet.form_id, title, texts: buttons.map((button) => button.text), images: buttons.flatMap((button) => button.image?.data ?? []) })
  })
  const next = () => until('次の画面', () => {
    if (failure) throw failure
    return forms.shift()
  })
  let closed = 0
  client.on('clientbound_close_form', () => { closed++ })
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
      client.queue('modal_form_response', {
        form_id: form.id, has_response_data: true, data: `${index}\n`, has_cancel_reason: false,
      })
    },
    /** サーバーが画面を閉じるのを待つ。 */
    async closed() {
      await until('画面が閉じる', () => closed > 0)
    },
    async show() {
      return (current = await next())
    },
    leave: () => client.close(),
  }
}
