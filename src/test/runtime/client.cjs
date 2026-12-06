const mc = require('minecraft-protocol')
const nbt = require('prismarine-nbt')
const readline = require('node:readline')
const [port, name, version] = process.argv.slice(2)
const client = mc.createClient({ host: '127.0.0.1', port: Number(port), username: name, auth: 'offline', version })
function text(value) {
  if (typeof value === 'string') return value
  if (Array.isArray(value)) return value.map(text).join('')
  if (!value) return ''
  return (value.text || value.translate || value[''] || '') + text(value.extra || []) + text(value.with || [])
}
function component(value) {
  if (typeof value === 'string') { try { return text(JSON.parse(value)) } catch { return value } }
  return text(value?.type ? nbt.simplify(value) : value)
}
client.on('packet', (packet, meta) => {
  if (meta.name === 'login') console.log('READY')
  if (meta.name === 'set_title_subtitle') console.log('SUBTITLE ' + component(packet.text))
  if (meta.name === 'set_title_text') console.log('TITLE ' + component(packet.text))
  if (meta.name === 'system_chat') console.log('CHAT ' + component(packet.content))
  if (meta.name === 'kick_disconnect') console.log('KICK ' + component(packet.reason))
})
client.on('error', error => { console.error(error); process.exitCode = 1 })
client.on('end', () => process.exit(process.exitCode || 0))
readline.createInterface({ input: process.stdin }).on('line', line => {
  if (line === ':quit') return client.end('Acceptance complete')
  client.chat(line)
})
