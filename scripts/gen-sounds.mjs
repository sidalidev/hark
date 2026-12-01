#!/usr/bin/env node
// Makes the feedback sounds with the ElevenLabs Sound Effects API, then shapes them with ffmpeg:
// mono, silence trimmed, short fades, gentle level. They are not in the repository (see ASSETS.md): without
// them the app computes its own. Written to app/src/main/res/raw/ and web/sounds/.
//
//   ELEVENLABS_API_KEY=... node scripts/gen-sounds.mjs [name...]
//
// Right and wrong have no clear pitch, on purpose: a pitched sound would give the next note away.
import { execFileSync } from 'node:child_process'
import { mkdirSync, mkdtempSync, rmSync, statSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const SOUNDS = [
  { name: 'fx_right', seconds: 0.7, keep: 0.45, text: 'a bright crisp satisfying wooden pop with a tiny sparkle of shaker, unpitched, dry, user interface success, no melody, no bell' },
  { name: 'fx_wrong', seconds: 0.7, keep: 0.45, text: 'a quick soft paper swish, dry noise only, like a page brushed away, no tone, no thump, no melody' },
  { name: 'fx_wash', seconds: 2, keep: 1.4, text: 'a single soft sea wave of air, gentle breath of wind rising and fading, unpitched soft noise, no music' },
  { name: 'fx_passed', seconds: 2.5, keep: 2.2, text: 'a short warm joyful marimba and kalimba flourish, level complete, gentle, no voice' },
]
const key = process.env.ELEVENLABS_API_KEY
if (!key) { console.error('ELEVENLABS_API_KEY is not set.'); process.exit(1) }
const only = process.argv.slice(2)
const raw = join(ROOT, 'app/src/main/res/raw'), web = join(ROOT, 'web/sounds')
mkdirSync(raw, { recursive: true }); mkdirSync(web, { recursive: true })
for (const s of SOUNDS.filter((x) => !only.length || only.includes(x.name))) {
  const res = await fetch('https://api.elevenlabs.io/v1/sound-generation?output_format=mp3_44100_128', {
    method: 'POST',
    headers: { 'xi-api-key': key, 'content-type': 'application/json' },
    body: JSON.stringify({ text: s.text, duration_seconds: s.seconds, prompt_influence: 0.6 }),
  })
  if (!res.ok) throw new Error(`${s.name}: HTTP ${res.status} ${(await res.text()).slice(0, 300)}`)
  const tmp = mkdtempSync(join(tmpdir(), 'hark-'))
  const src = join(tmp, 'in.mp3')
  writeFileSync(src, Buffer.from(await res.arrayBuffer()))
  const filter = `silenceremove=start_periods=1:start_threshold=-45dB,atrim=0:${s.keep},afade=t=out:st=${Math.max(0, s.keep - 0.15)}:d=0.15,loudnorm=I=-20:TP=-3`
  execFileSync('ffmpeg', ['-y', '-v', 'error', '-i', src, '-af', filter, '-ac', '1', '-ar', '48000', '-c:a', 'libopus', '-b:a', '64k', join(raw, s.name + '.ogg')])
  execFileSync('ffmpeg', ['-y', '-v', 'error', '-i', src, '-af', filter, '-ac', '1', '-ar', '44100', '-c:a', 'libmp3lame', '-b:a', '96k', join(web, s.name + '.mp3')])
  rmSync(tmp, { recursive: true })
  console.log(s.name, statSync(join(raw, s.name + '.ogg')).size, 'bytes')
}
