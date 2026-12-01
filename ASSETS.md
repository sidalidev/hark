# Assets

| Asset | Where | License |
|---|---|---|
| Bricolage Grotesque (variable), titles | `app/src/main/res/font/bricolage_grotesque.ttf`, from [google/fonts](https://github.com/google/fonts/tree/main/ofl/bricolagegrotesque) | SIL Open Font License 1.1, [`app/src/main/assets/licenses/BricolageGrotesque-OFL.txt`](app/src/main/assets/licenses/BricolageGrotesque-OFL.txt) |
| Figtree (variable), text | `app/src/main/res/font/figtree.ttf`, from [google/fonts](https://github.com/google/fonts/tree/main/ofl/figtree) | SIL Open Font License 1.1, [`app/src/main/assets/licenses/Figtree-OFL.txt`](app/src/main/assets/licenses/Figtree-OFL.txt) |
| App icon | `app/src/main/res/drawable/` | Drawn for Hark, Apache-2.0 like the code |

The fonts are unmodified. Their licenses ship inside the APK, in `assets/licenses/`.

Colors: the sidali.dev palette. Hark is Gentian `#3F4FA3`, with cream `#FBF7EF` on it; the page is `#FBF7EF` (light) or `#12201A` (dark). All values live in `Palette` in `Tokens.kt`.

## Sounds

The notes are computed in `Synth.kt`. The short feedback sounds (right, wrong, the breath between notes, stage passed) are **not in this repository**: they are made with ElevenLabs Sound Effects, whose terms govern them, so each person makes their own:

```bash
ELEVENLABS_API_KEY=your-key node scripts/gen-sounds.mjs
```

The released APK and hark.sidali.dev include them. Without them the app works the same, with a computed breath and no feedback sound. Right and wrong have no clear pitch, so they do not give the next note away.
