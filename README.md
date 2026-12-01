# Hark

**Hear a note. Name it. From three notes to all twelve.**

Hark trains your ear to name notes on their own (absolute pitch). It plays a note, you tap its name. Gliding tones clear the last note from your ear, so you name each one on its own; a soft breath or silence can replace them.

## Why trust it

| | |
|---|---|
| No permissions | None at all: no internet, no microphone. Check `AndroidManifest.xml`, or the permissions screen once installed. |
| Almost nothing stored | Your stage, the note names and the instrument, on the phone only. |
| No account, no tracking | No analytics, no ads, no cloud backup. |
| Checkable | About shows the signing certificate of the installed app, to compare with [SECURITY.md](SECURITY.md). Last security review: 1 Dec 2026, internal, no external audit yet ([docs/security](docs/security/), [threat model](docs/THREAT_MODEL.md)). |

## Features

- **Five stages**: E A D, then + G B, the 7 naturals, all 12, all 12 over every octave of the instrument. No sharps before stage four.
- Green and a check, red and a cross, a sound, a haptic: right or wrong at a glance.
- Rounds of 20. A missed note plays three times with its name; 18 of 20 opens the next stage. Any stage can be picked at any time.
- **C D E** or **Do Ré Mi**, with the note on a staff in every button, as written for the instrument.
- **Classical guitar** by default, **piano**, **flute** or **tin whistle**, each note tuned to within 4 cents, and short feedback sounds without a clear pitch ([ASSETS.md](ASSETS.md)).
- Gentian, the same color as the icon, in light and dark, with a themed icon. English.

## Install

Android 12 or newer. Built for GrapheneOS, works on any Android.

- [Obtainium](https://github.com/ImranR98/Obtainium): add this repository's URL; Obtainium installs Hark from the releases and keeps it up to date.
- Or download the APK from [Releases](../../releases) and check its SHA-256 against the `.sha256` file next to it.
- In a browser: [hark.sidali.dev](https://hark.sidali.dev). The page is in [`web/`](web/).

Hark cannot update itself, by design: it has no internet access.

## How it works

`Game.kt` is the round (pure, tested), `Synth.kt` plays the recorded notes, or computes them when a build has none, `MainActivity.kt` is the screen. Equal temperament, A4 = 440 Hz.

## Build

```bash
JAVA_HOME=/path/to/jdk-21 ./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
```

Release signing reads `~/.hark/keystore.properties` if present; otherwise the release APK is unsigned (`-Punsigned` forces it).

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Security issues: [SECURITY.md](SECURITY.md). Privacy: [PRIVACY.md](PRIVACY.md).

## License

[Apache-2.0](LICENSE). Fonts and icon: see [ASSETS.md](ASSETS.md).
