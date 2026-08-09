# MediaMash Android

Kotlin client for [MediaMash](https://github.com/Mediamash-org) — phone (Jetpack Compose) + Android TV (Leanback), talking only to the [backend](https://github.com/Mediamash-org/backend) OMSS API.

## Features (v1)

- Netflix-style dark phone UI: splash, onboarding, profiles, home rails, movies/series, search, settings, movie details
- Android TV Leanback browse + details
- Media3 ExoPlayer HLS playback from `/v1/*` sources
- Configurable server URL (DataStore), same catalog contract as the [webOS app](https://github.com/Mediamash-org/webos)

## Setup

1. Run the backend (`Mediamash-org/backend`) on port 3000.
2. Open this folder in **Android Studio** (Ladybug+ / AGP 8.7).
3. Sync Gradle, run on a phone emulator or TV emulator.

**Emulator → host machine backend:** set server URL to `http://10.0.2.2:3000`  
**Physical device:** use your PC LAN IP or public `PUBLIC_URL`.

```bash
./gradlew :app:installDebug
# Windows
gradlew.bat :app:installDebug
```

## Modules

Single `:app` module:

| Package | Role |
|---------|------|
| `data/` | Retrofit `OmssApi`, DTOs, repositories |
| `session/` | DataStore session / profiles / prefs |
| `player/` | Shared `PlayerActivity` (ExoPlayer) |
| `ui/phone/` | Compose phone shell |
| `ui/tv/` | Leanback fragments |
| `ui/theme/` | MediaMash colors |

## Related

- Backend: https://github.com/Mediamash-org/backend  
- webOS: https://github.com/Mediamash-org/webos  
- Org: https://github.com/Mediamash-org  

## License

MIT — same terms as the backend.
