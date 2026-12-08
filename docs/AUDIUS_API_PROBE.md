# Audius API probe — 2026-12-08

Executed from the user's Termux environment against the public Audius API.

- Search request: GET /v1/tracks/search?query=russian%20music&limit=2
- Result: HTTP 200; JSON data array returned.
- Sample result: BULLY IN THE ALLEY ( cover Russian version ), artist galudy / Accordion music, track ID oGBO5.
- is_streamable was true.
- Stream probe: GET /v1/tracks/oGBO5/stream with HTTP Range bytes=0-0, following redirects.
- Result: HTTP 206, content type audio/mpeg, exactly 1 byte returned.

The range probe verifies the API stream endpoint and redirect path at HTTP level. It does not verify playback inside the Android app; that still requires an Android SDK build and device test.
No signed stream URL, token, or credential was saved.