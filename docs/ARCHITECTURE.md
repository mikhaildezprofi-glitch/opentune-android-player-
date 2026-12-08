# OpenTune architecture
- UI: Jetpack Compose
- Playback: Media3 ExoPlayer hosted in MediaSessionService
- Audius: read-only REST search + /tracks/{id}/stream
- Local library: Android MediaStore with runtime audio permission
- Unified search: Audius and local-library adapters return a common Track model
No Spotify, Russian services, SoundCloud integration, ad SDKs, ad identifiers, or ad analytics are included.
