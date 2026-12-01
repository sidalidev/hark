// Hark in a browser: the same game as the Android app. No dependency, no storage but three preferences.
const LETTERS = ['C', 'C♯', 'D', 'D♯', 'E', 'F', 'F♯', 'G', 'G♯', 'A', 'A♯', 'B']
const SOLFEGE = ['Do', 'Do♯', 'Ré', 'Ré♯', 'Mi', 'Fa', 'Fa♯', 'Sol', 'Sol♯', 'La', 'La♯', 'Si']
const ALL = LETTERS.map((_, i) => i)
const STAGES = [[2, 4, 9], [2, 4, 7, 9, 11], [0, 2, 4, 5, 7, 9, 11], ALL, ALL].map((notes) => ({ notes }))
// Home octave, and every octave the instrument has.
// Then the octave its home is written in: guitar sounds an octave below, tin whistle an octave above.
const INSTRUMENTS = { guitar: [3, [3, 4], 4], piano: [4, [3, 4, 5], 4], flute: [5, [5], 5], whistle: [5, [5], 4] }
const octaves = () => { const [home, all] = INSTRUMENTS[$('sound').value]; return Number($('stage').value) === 4 ? all : [home] }
const LENGTH = 20, PASS = 18
const $ = (id) => document.getElementById(id)
const load = (k, d) => { try { return localStorage.getItem('hark-' + k) ?? d } catch { return d } }
const save = (k, v) => { try { localStorage.setItem('hark-' + k, v) } catch { /* private window */ } }
const any = (l) => l[Math.floor(Math.random() * l.length)]

let ctx, bus, run = 0, question = null, answered = false, right = 0, asked = 0, last = []
const names = () => ($('names').value === 'solfege' ? SOLFEGE : LETTERS)
const stage = () => STAGES[Number($('stage').value)]
/** Changes a text and replays its little entrance. */
function swap(id, text) {
  const e = $(id)
  if (e.textContent === text) return
  e.textContent = text
  e.classList.remove('swap'); void e.offsetWidth; e.classList.add('swap')
}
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
  swap('score', `${right} / ${asked}`)
  for (const b of $('notes').children) b.disabled = !question || answered
  const over = asked === LENGTH && !question
  $('main').textContent = question ? 'Hear it again' : over ? (right >= PASS && Number($('stage').value) < 4 ? 'Next stage' : 'Try again') : 'Start'
  $('main').disabled = !!question && answered
}
// Treble clef: outline from Noto Music (SIL Open Font License, see ASSETS.md).
const CLEF = 'M10.7 21.5Q10.1 19.4 9.7 17.3Q9.4 15.2 9.4 13Q9.4 11.1 9.6 9.4Q9.9 7.8 10.4 6.3Q10.9 4.7 11.8 3.3Q12.6 1.9 13.6 0.9Q14.5 0 15.2 0Q16.2 0 17.9 3.4Q18.8 5.2 19.2 7.2Q19.6 9.2 19.6 11.5Q19.6 14.4 18.8 17.2Q18 20.1 16.6 22.6Q15.1 25.1 13 27L14.4 33.8Q15 33.7 15.4 33.7Q15.8 33.6 16 33.6Q18.5 33.6 20.5 35Q22.4 36.4 23.5 38.7Q24.7 40.9 24.7 43.6Q24.7 46.8 23.1 49.2Q21.5 51.7 18.3 52.9Q18.5 53.6 19.5 58.6Q19.7 59.9 19.8 60.6Q20 61.3 20 61.8Q20 62.3 20 63Q20 65 19.1 66.6Q18.1 68.2 16.4 69.1Q14.7 70 12.7 70Q10.5 70 8.9 69.2Q7.3 68.4 6.4 67Q5.5 65.6 5.5 63.8Q5.5 61.9 6.5 60.6Q7.6 59.3 9.6 59.3Q11.3 59.3 12.3 60.5Q13.4 61.8 13.4 63.5Q13.4 64.9 12.4 66Q11.4 67.1 9.8 67.1H9.4Q10.4 68.7 12.7 68.7Q15.5 68.7 17.1 66.8Q18.6 65 18.6 62.2Q18.6 61.5 18.5 60.4Q18.3 59.2 17.9 57.6Q17.5 56 17.3 54.9Q17.1 53.9 17 53.4Q15.6 53.8 13.7 53.8Q10.3 53.8 7 51.8Q3.7 49.8 1.9 46.5Q0 43.2 0 39.3Q0 35.7 1.7 32.5Q3.3 29.3 5.8 26.6Q8.2 24 10.7 21.5ZM11.8 20.5Q12.7 20 13.7 18.7Q14.8 17.4 15.8 15.7Q16.7 14 17.3 12.3Q17.9 10.6 17.9 9.2Q17.9 7.8 17.5 6.9Q17.1 6.1 16 6.1Q15 6.1 14.1 7Q13.2 7.8 12.5 9.3Q11.8 10.8 11.4 12.6Q11 14.4 11 16.3Q11 17.6 11.2 18.7Q11.5 19.7 11.8 20.5ZM18 51.7Q21.9 50 21.9 44.7Q21.9 43 21.1 41.6Q20.2 40.1 18.7 39.3Q17.2 38.4 15.3 38.4ZM14.1 38.6Q13 38.8 12 39.6Q11 40.4 10.4 41.5Q9.9 42.6 9.9 43.9Q9.9 44.9 10.4 46Q10.9 47 11.7 47.7Q12.2 48.2 12.7 48.4Q13.3 48.7 13.3 48.9Q13.3 49.1 12.9 49.2Q11.4 48.8 10.2 47.8Q8.9 46.8 8.2 45.4Q7.5 43.9 7.5 42.3Q7.5 40.6 8.2 39Q8.9 37.3 10.2 36.1Q11.5 34.8 13.1 34.1L11.9 28Q7.2 31.8 5 35.5Q2.8 39.1 2.8 42.7Q2.8 45.3 4.2 47.6Q5.6 49.9 8 51.3Q10.3 52.7 13.3 52.7Q14.1 52.7 15 52.5Q15.8 52.3 16.7 52.1Z'
function staff(note) {
  const ns = 'http://www.w3.org/2000/svg', svg = document.createElementNS(ns, 'svg')
  svg.setAttribute('viewBox', '0 0 94 86'); svg.setAttribute('aria-hidden', 'true')
  const hopping = document.createElementNS(ns, 'g')
  hopping.setAttribute('class', 'hop')
  const add = (tag, o) => { const e = document.createElementNS(ns, tag); for (const k in o) e.setAttribute(k, o[k]); (o.class ? hopping : svg).append(e) }
  const step = (INSTRUMENTS[$('sound').value][2] - 4) * 7 + [0, 0, 1, 1, 2, 3, 3, 4, 4, 5, 5, 6][note], y = (s) => 64 - (s - 2) * 5
  const line = (x1, y1, x2, y2, w, o = 1, hop = '') => add('line', { x1, y1, x2, y2, 'stroke-width': w, stroke: 'currentColor', 'stroke-linecap': 'round', opacity: o, class: hop })
  for (let s = 2; s <= 10; s += 2) line(0, y(s), 94, y(s), 1.2, 0.55)
  add('path', { d: CLEF, fill: 'currentColor', transform: 'translate(2 9.3) scale(1.031)' })
  for (let s = 0; s >= step; s -= 2) line(55, y(s), 77, y(s), 1.6)
  for (let s = 12; s <= step; s += 2) line(55, y(s), 77, y(s), 1.6)
  add('ellipse', { cx: 66, cy: y(step), rx: 6.6, ry: 4.8, fill: 'currentColor', transform: `rotate(-20 66 ${y(step)})`, class: 'n' })
  const up = step < 6 ? 1 : -1
  line(66 + up * 5.7, y(step) - up * 1.5, 66 + up * 5.7, y(step) - up * 32, 1.5, 1, 'n')
  if ([1, 3, 6, 8, 10].includes(note)) {
    for (const d of [-2.2, 2.2]) line(50 + d, y(step) + 10.5 - d * 0.3, 50 + d, y(step) - 10.5 - d * 0.3, 1.2, 1, 'n')
    for (const d of [-3.6, 3.6]) line(45, y(step) + d + 1.4, 55, y(step) + d - 1.4, 2.6, 1, 'n')
  }
  svg.append(hopping)
  return svg
}
function build() {
  $('notes').className = stage().notes.length > 7 ? 'many' : ''
  $('notes').replaceChildren(...stage().notes.map((n) => {
    const b = document.createElement('button')
    b.type = 'button'; b.id = 'n' + n; b.style.setProperty('--i', stage().notes.indexOf(n)); b.append(staff(n), names()[n]); b.onclick = () => answer(n)
    return b
  }))
  draw()
}
function reset() {
  run++; bus?.disconnect()
  question = null; answered = false; right = asked = 0; last = []
  $('line').className = ''
  $('dots').replaceChildren(...Array.from({ length: LENGTH }, () => document.createElement('i')))
  swap('line', 'Hear a note. Name it. From three notes to all twelve.')
  save('stage', $('stage').value)
  build()
}
function ask() {
  const s = stage(), stuck = last.length === 2 && last[0] === last[1]
  question = { note: any(stuck ? s.notes.filter((n) => n !== last[0]) : s.notes), octave: any(octaves()) }
  last = [...last, question.note].slice(-2)
  answered = false
  for (const b of $('notes').children) b.className = ''
  swap('line', `Which note is it? You hear octave ${question.octave}.`)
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
    swap('line', n === q.note ? `Yes, ${names()[q.note]} ${q.octave}.` : `It was ${names()[q.note]} ${q.octave}. Listen, and say its name (${i} of 3).`)
    if (i === 1) { await wait(450); if (me !== run) return }
    play(q); await wait(1600)
    if (me !== run) return
  }
  if (asked === LENGTH) {
    question = null
    $('line').className = ''
    swap('line', right >= PASS ? `🎉 ${right} of 20. Ready for the next stage.` : `💪 ${right} of 20. One more round.`)
    if (right >= PASS) effect('passed')
    draw(); return
  }
  $('line').className = ''
  swap('line', 'Clearing your ear…')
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
