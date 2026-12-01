# Security policy

## Reporting a vulnerability

Please do not open a public issue. Use GitHub's private vulnerability reporting: [report a vulnerability](https://github.com/sidalidev/hark/security/advisories/new) (also in the app: About, "Report a security issue"). If you cannot use GitHub, write to contact@sidali.dev. You will get an answer within a week.

Include what an attacker can do, the steps to reproduce, and the version or commit.

## Design notes

- No permission. CI checks the merged manifest against [docs/permissions.txt](docs/permissions.txt).
- One exported component, the launcher activity. It reads nothing from the intent.
- Backups and device-to-device transfers of app data are disabled.

What is protected and what is not: [docs/THREAT_MODEL.md](docs/THREAT_MODEL.md). Reviews: [docs/security/](docs/security/) (internal, no external audit yet).

## Release signing

APKs are signed with a single key. Its certificate SHA-256 is:

`f6fc43642920b01879766fd7b56800df91fbe99cf8ff6abe6316baa6a681a8e2`

The app shows the certificate of the installed APK in About, "Signing certificate" (first 8 and last 4 characters: `f6fc4364…a8e2`), read from Android at run time. If it differs, the app was not built by us. Obtainium and Android refuse an update signed with any other key.
