// Hark in a browser: the same game as the Android app. No dependency, no storage but three preferences.
const LETTERS = ['C', 'C♯', 'D', 'D♯', 'E', 'F', 'F♯', 'G', 'G♯', 'A', 'A♯', 'B']
const SOLFEGE = ['Do', 'Do♯', 'Ré', 'Ré♯', 'Mi', 'Fa', 'Fa♯', 'Sol', 'Sol♯', 'La', 'La♯', 'Si']
const ALL = LETTERS.map((_, i) => i)
const STAGES = [[2, 4, 9], [2, 4, 7, 9, 11], [0, 2, 4, 5, 7, 9, 11], ALL, ALL].map((notes) => ({ notes }))
// Home octave, and every octave the instrument has.
const INSTRUMENTS = { guitar: [3, [3, 4]], piano: [4, [3, 4, 5]], flute: [5, [5]], whistle: [5, [5]] }
const octaves = () => { const [home, all] = INSTRUMENTS[$('sound').value]; return Number($('stage').value) === 4 ? all : [home] }
const LENGTH = 20, PASS = 18
const $ = (id) => document.getElementById(id)
const load = (k, d) => { try { return localStorage.getItem('hark-' + k) ?? d } catch { return d } }
const save = (k, v) => { try { localStorage.setItem('hark-' + k, v) } catch { /* private window */ } }
const any = (l) => l[Math.floor(Math.random() * l.length)]

let ctx, bus, run = 0, question = null, answered = false, right = 0, asked = 0, last = []
const names = () => ($('names').value === 'solfege' ? SOLFEGE : LETTERS)
const stage = () => STAGES[Number($('stage').value)]
const wait = (ms) => new Promise((r) => setTimeout(r, ms))

function audio() {
  if (!ctx) { ctx = new AudioContext(); loadFx(); preload() }
  if (ctx.state !== 'running') ctx.resume()
  bus?.disconnect()
  bus = ctx.createGain()
  bus.connect(ctx.destination)
  return ctx.currentTime + 0.03
}
const recorded = new Map()
/** The recorded note, or null when this build has none. */
function recording(q) {
  const name = `n_${$('sound').value}_${12 * (q.octave + 1) + q.note}`
  if (!recorded.has(name)) recorded.set(name, fetch(`sounds/${name}.mp3`).then((r) => (r.ok ? r.arrayBuffer() : null)).then((b) => b && ctx.decodeAudioData(b)).catch(() => null))
  return recorded.get(name)
}
function preload() { for (const o of octaves()) for (const n of stage().notes) recording({ note: n, octave: o }) }
async function play(q) {
  audio()
  const me = run, buffer = await recording(q)
  if (me !== run) return
  const t = audio()
  if (buffer) {
    const s = ctx.createBufferSource()
    s.buffer = buffer; s.connect(bus); s.start()
    return
  }
  const blown = !['guitar', 'piano'].includes($('sound').value), hz = 440 * 2 ** ((q.note - 9) / 12 + q.octave - 4)
  ;(blown ? [1, 0.22, 0.1, 0.03] : [1, 0.6, 0.35, 0.2, 0.1]).forEach((gain, i) => {
    const o = ctx.createOscillator(), g = ctx.createGain(), a = blown ? 0.06 : 0.005
    o.frequency.value = hz * (i + 1)
    g.gain.setValueAtTime(0, t)
    g.gain.linearRampToValueAtTime(0.28 * gain, t + a)
    if (blown) { g.gain.setValueAtTime(0.28 * gain, t + 1.4); g.gain.linearRampToValueAtTime(0, t + 1.6) }
    else g.gain.exponentialRampToValueAtTime(0.0003, t + 1.6 / (1 + 0.25 * i))
    o.connect(g).connect(bus); o.start(t); o.stop(t + 1.65)
  })
}
const fx = {}
async function loadFx() {
  for (const n of ['right', 'wrong', 'wash', 'passed']) {
    try {
      const r = await fetch(`sounds/fx_${n}.mp3`)
      if (r.ok) fx[n] = await ctx.decodeAudioData(await r.arrayBuffer())
    } catch { /* this build has no feedback sounds */ }
  }
}
function effect(n) {
  if (!ctx || !fx[n]) return
  const s = ctx.createBufferSource(), g = ctx.createGain()
  s.buffer = fx[n]; g.gain.value = 0.7
  s.connect(g).connect(ctx.destination); s.start()
}
function glides() {
  const t = audio()
  for (let v = 0; v < 3; v++) {
    const o = ctx.createOscillator(), g = ctx.createGain()
    o.frequency.setValueAtTime(160 + Math.random() * 600, t)
    for (let k = 1; k <= 8; k++) o.frequency.linearRampToValueAtTime(160 + Math.random() * 600, t + k * 0.25)
    g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(0.05, t + 0.3); g.gain.setValueAtTime(0.05, t + 1.6); g.gain.linearRampToValueAtTime(0, t + 2)
    o.connect(g).connect(bus); o.start(t); o.stop(t + 2.05)
  }
}

function draw() {
  $('score').textContent = `${right} / ${asked}`
  for (const b of $('notes').children) b.disabled = !question || answered
  const over = asked === LENGTH && !question
  $('main').textContent = question ? 'Hear it again' : over ? (right >= PASS && Number($('stage').value) < 4 ? 'Next stage' : 'Try again') : 'Start'
  $('main').disabled = !!question && answered
}
function build() {
  $('notes').className = stage().notes.length > 7 ? 'many' : ''
  $('notes').replaceChildren(...stage().notes.map((n) => {
    const b = document.createElement('button')
    b.type = 'button'; b.id = 'n' + n; b.textContent = names()[n]; b.onclick = () => answer(n)
    return b
  }))
  draw()
}
function reset() {
  run++; bus?.disconnect()
  question = null; answered = false; right = asked = 0; last = []
  $('line').className = ''
  $('dots').replaceChildren(...Array.from({ length: LENGTH }, () => document.createElement('i')))
  $('line').textContent = 'Hear a note. Name it. From three notes to all twelve.'
  save('stage', $('stage').value)
  build()
}
function ask() {
  const s = stage(), stuck = last.length === 2 && last[0] === last[1]
  question = { note: any(stuck ? s.notes.filter((n) => n !== last[0]) : s.notes), octave: any(octaves()) }
  last = [...last, question.note].slice(-2)
  answered = false
  for (const b of $('notes').children) b.className = ''
  $('line').textContent = 'Which note is it?'
  play(question); draw()
}
async function answer(n) {
  if (!question || answered) return
  const me = run, q = question
  answered = true; asked++
  if (n === q.note) right++
  effect(n === q.note ? 'right' : 'wrong')
  $('line').className = n === q.note ? 'good' : 'bad'
  $('dots').children[asked - 1].className = n === q.note ? 'yes' : 'no'
  $('n' + q.note).className = 'right'
  if (n !== q.note) $('n' + n).className = 'wrong'
  draw()
  for (let i = 1; i <= (n === q.note ? 1 : 3); i++) {
    $('line').textContent = n === q.note ? `Yes, ${names()[n]}.` : `It was ${names()[q.note]}. Listen, and say its name (${i} of 3).`
    if (i === 1) { await wait(450); if (me !== run) return }
    play(q); await wait(1600)
    if (me !== run) return
  }
  if (asked === LENGTH) {
    question = null
    $('line').className = ''
    $('line').textContent = right >= PASS ? `🎉 ${right} of 20. Ready for the next stage.` : `💪 ${right} of 20. One more round.`
    if (right >= PASS) effect('passed')
    draw(); return
  }
  $('line').className = ''
  $('line').textContent = 'Clearing your ear…'
  const kind = $('between').value
  if (kind === 'glides') { glides(); await wait(2300) } else if (kind === 'breath') { effect('wash'); await wait(1600) } else await wait(900)
  if (me === run) ask()
}
$('main').onclick = () => {
  if (question) { if (!answered) play(question); return }
  if (asked === LENGTH) {
    if (right >= PASS && Number($('stage').value) < 4) $('stage').value = String(Number($('stage').value) + 1)
    reset()
  }
  ask()
}
function stages() {
  const n = names(), v = $('stage').value || load('stage', '0')
  $('stage').replaceChildren(...[`${n[4]} ${n[9]} ${n[2]}`, `+ ${n[7]} ${n[11]}`, 'All 7, no sharps', 'All 12', 'All 12, every octave'].map((x, i) => new Option(x, String(i))))
  $('stage').value = STAGES[Number(v)] ? v : '0'
}
$('names').value = load('names', /^(fr|it|es|pt|ro)/.test(navigator.language) ? 'solfege' : 'letters')
$('sound').value = load('sound', 'guitar')
$('stage').onchange = reset
$('names').onchange = () => { save('names', $('names').value); stages(); reset() }
$('sound').onchange = () => { save('sound', $('sound').value); reset() }
if (!INSTRUMENTS[$('sound').value]) $('sound').value = 'guitar'
$('between').value = load('between', 'glides')
$('between').onchange = () => save('between', $('between').value)
stages(); reset()
