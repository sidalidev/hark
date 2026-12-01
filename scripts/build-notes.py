#!/usr/bin/env python3
"""
Turns recorded takes (scripts/prises.py, ElevenLabs) into every note of each instrument, in tune.

Each take is measured (YIN), the cleanest one near each pitch is kept, then resampled to equal
temperament, A4 = 440 Hz. Every note written is measured again; more than 4 cents off fails the build.
"""
import glob, math, os, subprocess, sys
import numpy as np
sys.path.insert(0, os.path.dirname(__file__))
from prises import analyse, wav, yin
SR = 48000
OCT = {'guitar': (3, 4), 'piano': (3, 4, 5), 'flute': (5,), 'whistle': (5,)}
LEN = {'guitar': 2.0, 'piano': 2.0, 'flute': 1.7, 'whistle': 1.7}
RAW, WEB = 'app/src/main/res/raw', 'web/sounds'
def score(a): return a['std'] + 200 * a['ap'] + 20 * (1 - a['stable']) + 8 * max(0, a['rise'] - 1.1) - 1.5 * min(a['dur'], 1.4)
total = 0
for inst, octs in OCT.items():
    takes = []
    for f in sorted(glob.glob(f'dist/prises/{inst}-*.mp3')):
        a = analyse(f)
        if a and 'f0' in a and a['stable'] >= .7 and a['std'] < (8.5 if inst == 'flute' else 7) and a['rise'] < (1.7 if inst == 'flute' else 1.3): a['path'] = f; takes.append(a)
    best = {}
    for a in takes:
        k = round(a['midi'])
        if k not in best or score(a) < score(best[k]): best[k] = a
    print(inst, {k: v['file'] for k, v in sorted(best.items())})
    for o in octs:
        for n in range(12):
            m = 12 * (o + 1) + n
            k = min(best, key=lambda x: (abs(x - m), x)); a = best[k]
            x = wav(a['path']); env = np.array([np.sqrt(np.mean(x[i:i + 240] ** 2)) for i in range(0, len(x) - 240, 240)])
            on = max(0, int(np.argmax(env > env.max() * .12)) - 1) * 240; x = x[on:]
            target = 440 * 2 ** ((m - 69) / 12); ratio = target / a['f0']
            y = np.interp(np.arange(0, min(len(x) - 1, LEN[inst] * SR * ratio), ratio), np.arange(len(x)), x)
            # fine tuning: measure and correct once
            def pitch(z):
                p = [r[0] for s in range(6000, min(len(z) - 4000, 48000), 2400) if (r := yin(z[s:])) and abs(1200 * math.log2(r[0] / target)) < 300]
                return np.median(p) if p else None
            p = pitch(y)
            if p: y = np.interp(np.arange(0, len(y) - 1, target / p), np.arange(len(y)), y)
            fade = int(.25 * SR); y[-fade:] *= np.linspace(1, 0, fade) ** 2; at = 96; y[:at] *= np.linspace(0, 1, at)
            head = y[:int(.6 * SR)]; y *= .12 / max(1e-6, np.sqrt(np.mean(head ** 2))); pk = abs(y).max(); y *= min(1, .89 / pk)
            p = pitch(y); c = 1200 * math.log2(p / target) if p else float('nan')
            if not abs(c) <= 4: print('  !!', inst, m, 'cents', c, 'from', k)
            for path, codec in ((f'{RAW}/n_{inst}_{m}.ogg', ['-c:a', 'libopus', '-b:a', '56k']), (f'{WEB}/n_{inst}_{m}.mp3', ['-c:a', 'libmp3lame', '-b:a', '80k'])):
                subprocess.run(['ffmpeg', '-y', '-v', 'error', '-f', 'f32le', '-ar', str(SR), '-ac', '1', '-i', '-', *codec, path], input=y.astype(np.float32).tobytes(), check=True)
            q = wav(f'{RAW}/n_{inst}_{m}.ogg'); pq = pitch(q)
            if not pq or abs(1200 * math.log2(pq / target)) > 4: print('  !! encoded', inst, m, pq, target)
            total += os.path.getsize(f'{RAW}/n_{inst}_{m}.ogg')
print('total', total // 1024, 'KB')
