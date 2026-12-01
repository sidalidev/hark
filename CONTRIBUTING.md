# Contributing to Hark

Thanks for helping. Hark does one thing; contributions that keep it small and private are the most welcome.

## Ground rules

- **No permission, ever.** CI fails if the merged manifest asks for one.
- **No new dependency** without a strong reason. Today the app uses only AndroidX Compose and Activity.
- **Recorded sounds stay optional** and out of the repository ([ASSETS.md](ASSETS.md)): the app must work with the computed ones.

## Getting started

1. JDK 21, Android SDK with platform 36.
2. `./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug`

## Pull requests

- One topic per pull request. Update the tests for any change to `Game.kt` or `Synth.kt`, and the changelog.
- Hark is English only. Strings go in `values/strings.xml`.
- Never write a color in a screen: add a role in `Tokens.kt`. CI fails on a color literal anywhere else.
