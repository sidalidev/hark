#!/usr/bin/env python3
import json, math, os, subprocess, sys, urllib.request
import numpy as np
P = {
 'guitar': 'one single plucked note {n} on a nylon string classical guitar, fingertip, warm round mellow tone, close microphone in a dry studio, rings and decays naturally, one note only, no melody, no chord, no reverb, no noise',
 'piano': 'one single note {n} on a warm felt grand piano, soft strike, close microphone, dry studio, rings and decays naturally, one note only, no melody, no chord',
 'flute': 'one single sustained note {n} on a concert flute, steady pitch, no vibrato, close microphone, dry studio, one note only, no melody',
 'whistle': 'one single sustained note {n} on an Irish tin whistle in D, steady pitch, no ornament, close microphone, dry studio, one note only, no melody',
}
N = {'guitar': ['E2', 'E3', 'A3', 'D4', 'G4', 'C5', 'E5', 'A5'], 'piano': ['D2', 'D3', 'A3', 'E4', 'C5', 'G5', 'A5'], 'flute': ['D4', 'A4', 'E5', 'A5'], 'whistle': ['D5', 'G5', 'A5', 'D6']}
OUT = 'dist/prises'
def wav(f):
    return np.frombuffer(subprocess.run(['ffmpeg', '-v', 'error', '-i', f, '-f', 'f32le', '-ac', '1', '-ar', '48000', '-'], capture_output=True, check=True).stdout, np.float32).astype(float)
def yin(x, sr=48000, lo=70, hi=2200):
    w = 2048; tmax = sr // lo; tmin = sr // hi
    x = x[:w + tmax]
    if len(x) < w + tmax: return None
    n = 1 << 13
    d = np.array([np.sum((x[:w] - x[t:t + w]) ** 2) for t in range(tmax)])
    c = np.ones(tmax); c[1:] = d[1:] * np.arange(1, tmax) / np.maximum(np.cumsum(d[1:]), 1e-12)
    k = np.where(c[tmin:] < 0.15)[0]
    if not len(k): return None
    t = k[0] + tmin
    while t + 1 < tmax - 1 and c[t + 1] < c[t]: t += 1
    a, b, e = c[t - 1], c[t], c[t + 1]; t2 = t + (a - e) / (2 * (a - 2 * b + e) + 1e-12)
    return sr / t2, c[t]
def analyse(f):
    x = wav(f); env = np.array([np.sqrt(np.mean(x[i:i + 480] ** 2)) for i in range(0, len(x) - 480, 480)])
    if env.max() < 1e-3: return None
    on = int(np.argmax(env > env.max() * 0.25)); start = max(0, on - 1) * 480
    pts = []
    for s in range(start + 4800, min(len(x) - 4000, start + 72000), 2400):
        r = yin(x[s:])
        if r and env[min(s // 480, len(env) - 1)] > env.max() * 0.03: pts.append(r)
    if len(pts) < 5: return {'file': f, 'n': len(pts)}
    f0 = np.median([p[0] for p in pts]); cents = [1200 * math.log2(p[0] / f0) for p in pts]
    # second attack: energy rising again after the first decay
    e2 = env[on + 12:on + 160]; rise = max((e2[i + 4] / max(e2[i], 1e-4) for i in range(len(e2) - 4) if e2[i + 4] > env.max() * 0.2), default=1)
    good = np.mean([abs(c) < 25 for c in cents])
    m = 69 + 12 * math.log2(f0 / 440)
    return {'file': os.path.basename(f), 'f0': round(f0, 1), 'midi': round(m, 2), 'stable': round(float(good), 2), 'std': round(float(np.std([c for c in cents if abs(c) < 60] or [0])), 1), 'ap': round(float(np.median([p[1] for p in pts])), 3), 'dur': len(pts) * .05, 'rise': round(float(rise), 2)}
if __name__ == '__main__':
    key = os.environ['ELEVENLABS_API_KEY']; inst = sys.argv[1]; takes = int(sys.argv[2]) if len(sys.argv) > 2 else 3
    for n in N[inst]:
        for k in range(takes):
            f = f'{OUT}/{inst}-{n}-{k}.mp3'
            if not os.path.exists(f):
                body = json.dumps({'text': P[inst].format(n=n), 'duration_seconds': 3.0, 'prompt_influence': 0.8}).encode()
                q = urllib.request.Request('https://api.elevenlabs.io/v1/sound-generation?output_format=mp3_44100_192', body, {'xi-api-key': key, 'content-type': 'application/json'})
                try: open(f, 'wb').write(urllib.request.urlopen(q, timeout=90).read())
                except urllib.error.HTTPError as e: print(f, e.code, e.read()[:200]); continue
            print(analyse(f))
