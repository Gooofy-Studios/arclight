'use strict'

const $ = (id) => document.getElementById(id)
const fromBase64 = (text) => Uint8Array.from(atob(text), (c) => c.charCodeAt(0))
const toBase64 = (bytes) => btoa(String.fromCharCode(...bytes))

const tvKey = fromBase64(document.body.dataset.key)
const phoneKeys = nacl.box.keyPair()
const pages = [...document.querySelectorAll('section')]
const kinds = ['Jellyfin', 'Emby', 'Plex']
let code = location.hash.slice(1)
let server = {}
let isBusy = false

const show = (page) => {
  pages.forEach((section) => { section.hidden = section.id !== page })
  say('')
  scrollTo(0, 0)
}

const say = (text) => { $('message').textContent = text }

const seal = (value) => {
  const nonce = nacl.randomBytes(nacl.box.nonceLength)
  const box = nacl.box(new TextEncoder().encode(JSON.stringify(value)), nonce, tvKey, phoneKeys.secretKey)
  return JSON.stringify({ key: toBase64(phoneKeys.publicKey), nonce: toBase64(nonce), box: toBase64(box) })
}

const open = ({ nonce, box }) => {
  const plain = nacl.box.open(fromBase64(box), fromBase64(nonce), tvKey, phoneKeys.secretKey)
  if (!plain) throw new Error('unreadable reply')
  return JSON.parse(new TextDecoder().decode(plain))
}

const ask = async (action, fields = {}) => {
  if (isBusy) return null
  isBusy = true
  document.querySelector('main').classList.add('busy')
  say('Waiting for your TV')
  try {
    const response = await fetch('/api', { method: 'POST', body: seal({ code, action, ...fields }) })
    if (!response.ok) throw new Error(`status ${response.status}`)
    const reply = open(await response.json())
    if (reply.status === 'wrongCode') {
      show('codePage')
      say("That code doesn't match the one on your TV.")
      return null
    }
    say(reply.error || '')
    return reply.error ? null : reply
  } catch {
    say("Your TV isn't answering. Keep its setup page open, then scan the code again.")
    return null
  } finally {
    isBusy = false
    document.querySelector('main').classList.remove('busy')
  }
}

const listButton = (title, detail, onClick) => {
  const button = document.createElement('button')
  button.type = 'button'
  button.textContent = title
  if (detail) button.append(Object.assign(document.createElement('small'), { textContent: detail }))
  button.addEventListener('click', onClick)
  return button
}

const start = async () => {
  const reply = await ask('start')
  if (!reply) return
  show('pickPage')
  const found = (reply.found || []).filter(({ kind }) => kinds.includes(kind))
  $('foundGroup').hidden = found.length === 0
  $('found').replaceChildren(...found.map((item) => listButton(item.name, `${item.kind}, ${item.address.replace(/^https?:\/\//, '')}`, () => choose(item))))
  $('accountGroup').hidden = !reply.offersAccount
}

const choose = async (choice) => {
  server = choice
  if (choice.kind === 'Plex') {
    if (await ask('connect', { kind: 'Plex' })) finish('Link your Plex account', 'Your TV now shows a code. Open plex.tv/link here and enter it.', true)
    return
  }
  $('connectForm').reset()
  $('connectTitle').textContent = `Connect to ${choice.name || choice.kind}`
  $('connectNote').textContent = choice.name ? choice.address.replace(/^https?:\/\//, '') : ''
  $('addressField').hidden = Boolean(choice.address)
  show('connectPage')
}

const connect = async () => {
  const form = new FormData($('connectForm'))
  const reply = await ask('connect', {
    kind: server.kind,
    address: server.address || form.get('address'),
    username: form.get('username'),
    password: form.get('password'),
  })
  if (!reply) return
  if (reply.added) return finish(`${reply.added} is on your TV`, 'You can put your phone down, or add another server.')
  show('usersPage')
  $('users').replaceChildren(...(reply.users || []).map((name) => listButton(name, '', () => pickUser(name))))
}

const pickUser = (name) => {
  show('connectPage')
  const form = $('connectForm').elements
  form.username.value = name
  form.password.focus()
}

const finish = (title, note, opensPlex = false) => {
  $('connectForm').reset()
  $('accountForm').reset()
  $('doneTitle').textContent = title
  $('doneNote').textContent = note
  $('doneLink').hidden = !opensPlex
  show('donePage')
}

const onSubmit = (form, action) => $(form).addEventListener('submit', (event) => {
  event.preventDefault()
  action(new FormData($(form)))
})

onSubmit('codeForm', (form) => {
  code = form.get('code').trim()
  start()
})
onSubmit('connectForm', connect)
onSubmit('accountForm', async (form) => {
  if (await ask('account', { number: form.get('number') })) finish("You're signed in", 'Your TV is getting your servers and settings.')
})
document.querySelectorAll('[data-kind]').forEach((button) => button.addEventListener('click', () => choose({ kind: button.dataset.kind })))
document.querySelectorAll('[data-back]').forEach((button) => button.addEventListener('click', start))
$('openAccount').addEventListener('click', () => show('accountPage'))
addEventListener('hashchange', () => location.reload())

if (code) start()
else show('codePage')
