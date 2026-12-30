import { execFileSync, spawn } from 'node:child_process'
import { cpSync, mkdirSync, readdirSync, rmSync, statSync, writeFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

const ROOT = fileURLToPath(new URL('..', import.meta.url))
const RUN = `${ROOT}plugin/build/e2e-server`
const SKILL = `${ROOT}skills/magicaldialog-ui`
const HTTP_PORT = 8741
export const BEDROCK_PORT = 19741

/** 条件を満たすまで待つ。満たした値を返す。 */
export async function until(what, check, timeout = 10_000) {
  const end = Date.now() + timeout
  for (;;) {
    const value = await check()
    if (value) return value
    if (Date.now() > end) throw new Error(`時間切れ: ${what}`)
    await new Promise((resolve) => setTimeout(resolve, 50))
  }
}

/** ダウンロード済みのライブラリは残し、前回の結果だけを消す。 */
function prepare() {
  for (const old of ['world', 'plugins']) rmSync(`${RUN}/${old}`, { recursive: true, force: true })
  const file = (path, lines) => writeFileSync(`${RUN}/${path}`, lines.join('\n') + '\n')
  for (const dir of ['MagicalDialog/dialogs', 'Geyser-Spigot', 'bStats']) mkdirSync(`${RUN}/plugins/${dir}`, { recursive: true })
  file('server.properties', [
    'server-ip=127.0.0.1', 'server-port=25741', 'online-mode=false', 'level-type=minecraft\\:flat',
    'view-distance=3', 'simulation-distance=3', 'enforce-secure-profile=false', 'white-list=false',
  ])
  file('plugins/bStats/config.yml', ['enabled: false'])
  file('plugins/MagicalDialog/config.yml', ['web:', '  bind: 127.0.0.1', `  port: ${HTTP_PORT}`])
  file('plugins/Geyser-Spigot/config.yml', [
    'bedrock:', '  address: 127.0.0.1', `  port: ${BEDROCK_PORT}`, '  transport: raknet',
    'java:', '  auth-type: offline', 'advanced:', '  bedrock:', '    validate-bedrock-login: false',
    'enable-metrics: false', 'config-version: 12',
  ])
  const python = (...args) => execFileSync('python3', args, { stdio: ['ignore', 'ignore', 'inherit'] })
  const art = `${RUN}/art`
  python(`${SKILL}/examples/metro/draw.py`, art)
  cpSync(new URL('dialogs', import.meta.url), art, { recursive: true })
  for (const name of ['metro', 'shop', 'confirm']) {
    python(`${SKILL}/scripts/dialog.py`, 'build', `${art}/${name}.json`, '--out', `${RUN}/plugins/MagicalDialog/dialogs`)
  }
}

/** 本物の Paper に、プラグインと Geyser を入れて動かす。 */
export async function startServer() {
  prepare()
  const process = spawn('./gradlew', [':plugin:e2eServer', '--console=plain'], { cwd: ROOT })
  let log = ''
  let exited = false
  for (const stream of [process.stdout, process.stderr]) stream.on('data', (data) => { log += data })
  const exit = new Promise((resolve) => process.on('exit', () => { exited = true; resolve() }))
  const run = (command) => process.stdin.write(`${command}\n`)
  const server = {
    run,
    log: () => log,
    /** コマンドを実行し、その後のログに出た内容を返す。 */
    async ask(command, pattern) {
      const from = log.length
      run(command)
      return until(`${command} の結果`, () => log.slice(from).match(pattern))
    },
    bedrockPackSize() {
      const dir = `${RUN}/plugins/MagicalDialog/bedrock-pack`
      return statSync(`${dir}/${readdirSync(dir)[0]}`).size
    },
    /** デザイナーの API を、発行したリンクで呼ぶ。 */
    async api(method, path, body) {
      server.token ??= (await server.ask('magicaldialog editor', /token=([\w-]+)/))[1]
      return fetch(`http://127.0.0.1:${HTTP_PORT}/${path}`, {
        method, headers: { Authorization: `Bearer ${server.token}` }, body: body && JSON.stringify(body),
      })
    },
    async stop() {
      run('stop')
      await exit
    },
  }
  try {
    await until('サーバーの起動', () => {
      if (exited) throw new Error('サーバーが起動せずに終了しました')
      // Geyser も「Done (3.2s)! Run /geyser help」と出すので、サーバー本体のものと見分ける
      return /Done \([\d.]+s\)! For help/.test(log)
    }, 300_000)
  } catch (error) {
    console.error(log.slice(-6000))
    process.kill()
    throw error
  }
  return server
}
