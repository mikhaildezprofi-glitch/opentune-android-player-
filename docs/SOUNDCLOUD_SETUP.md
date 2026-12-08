# SoundCloud connector plan

Status: not activated. No SoundCloud credentials have been requested or stored.

Current official developer documentation states:
- A registered SoundCloud application and API credentials are required.
- Public resource access can use Client Credentials; user-scoped resources use Authorization Code with PKCE.
- The Client Secret must remain on a trusted backend and must never be embedded in the APK.
- Access tokens expire and refresh tokens are single-use; token refresh must be cached and handled carefully.
- Custom players must credit the uploader, credit SoundCloud using an approved logo, and link to the original track.
- Some tracks are preview-only or blocked for off-platform playback.

Implementation plan after the owner obtains credentials:
1. Add a Cloudflare Worker endpoint for public search and stream resolution.
2. Store SoundCloud Client ID/Secret only as Worker secrets.
3. Implement cached Client Credentials token acquisition on the Worker.
4. Return only allowed track metadata and stream URLs to Android.
5. Add attribution/logo and original-track links in the UI.
6. Handle 401, 403, 429, preview, and blocked access states.

Do not use private app endpoints, scrape stream URLs from the official app, or bypass track restrictions.