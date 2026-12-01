# Threat model

Hark plays notes and counts right answers. It has no permission, no account and no server.

**What is protected**

- Nothing can leave the phone through Hark: without the INTERNET permission, the app cannot open a connection. CI fails if a permission ever appears.
- Hark cannot listen: it has no microphone permission.
- Updates must be signed with the same key (fingerprint in SECURITY.md and in About).

**What is not protected**

- A compromise of the developer's GitHub account or signing key. The key is kept outside the repository; moving it to hardware is planned.
- The web page is served by a server: whoever controls it controls the page. It holds no data.
- No external audit has been done. Internal reviews are in `docs/security/`.
