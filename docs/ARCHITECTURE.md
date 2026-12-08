# OpenTune architecture
- UI: Jetpack Compose
- Playback: Media3 ExoPlayer hosted in MediaSessionService
- Audius: read-only REST search + /tracks/{id}/stream
- Local library: Android MediaStore with runtime audio permission
- SoundCloud: future backend-mediated OAuth 2.1 PKCE connector
- Unified search: source adapters return a common Track model
No Spotify, Russian services, ad SDKs, ad identifiers, or ad analytics are included.