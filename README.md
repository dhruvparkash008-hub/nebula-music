# Nebula Music

**Nebula Music** is a modern, open-source Android music player built with **Kotlin**, **Jetpack Compose**, and **AndroidX Media3 (ExoPlayer)**. Designed around an atmospheric Liquid Glass interface, hardware-accelerated shaders, word-synchronized lyrics, and a local DSP AutoMix engine, Nebula brings refined visual craft and high-resolution audio playback to Android.

> **Latest Release:** Download [`Nebula-v2-debug.apk`](https://github.com/dhruvparkash008-hub/nebula-music/releases/download/v2.2.0/Nebula-v2-debug.apk) from [GitHub Releases (v2.2.0)](https://github.com/dhruvparkash008-hub/nebula-music/releases/tag/v2.2.0).

---

## Key Features

### Immersive Player & Liquid Glass UI
- **Morphing Liquid Glass Dock:** Translucent 4-tab navigation bar (`Home`, `Explore`, `Library`, `Search`) that smoothly collapses on scroll into a compact orb + mini-player pill with a 1-tap expand control.
- **64dp Mini-Player Capsule:** Concentric artwork thumbnail, `DotMatrixEqualizer` indicator, marquee title, spring-animated transport controls, and an integrated progress hairline.
- **Full-Screen Now Playing Sheet:** Dynamic artwork-derived `MeshGradientBackground`, crossfading hero artwork, interactive `ElasticScrubber`, sleek volume bar, swipe-to-dismiss spring physics, and quick access to Lyrics, Queue, Audio Output, and Stats for Nerds.
- **Dot-Matrix & AGSL Shaders:** Hardware-accelerated AGSL halftone page transitions (`API 33+` with graceful fallback) and `ShaderGradient` backdrops that respect Android's `ANIMATOR_DURATION_SCALE` reduce-motion setting.
- **Design Token System:** Centralized `AuraTheme` color presets (including Light/Dark modes and dynamic album accents), `AuraSpacingTokens`, `AuraRadiusTokens`, `AuraTypographyTokens`, and `NebulaMotion` spring/duration tokens.

### Synchronized Lyrics
- **Word-by-Word & Line-Synced Lyrics:** Supports TTML, enhanced LRC, and standard LRC timestamps with smooth auto-scrolling, tap-to-seek, cubic ease-out word illumination, and subtle depth-of-field styling.
- **Lyrics Utilities:** Translation trigger, provider attribution, and configurable lyrics font size and blur preferences.

### Audio Engine & Local DSP AutoMix
- **Media3 ExoPlayer Core:** Background playback via `MediaSessionService`, gapless playback, skip silence, loudness normalization, and audio output monitoring.
- **10-Band Equalizer & Effects:** Configurable EQ bands, bass boost, virtualizer, and sound presets.
- **Local DSP AutoMix (`core:audio:automix`):** Offline PCM region decoding, BPM/beat/downbeat detection, vocal activity analysis, pitch-preserving tempo matching, transition planning, and 3-phase equal-power crossfading (`Cueing` → `Bass Swap` → `Blending`).

### Browsing, Library & Integrations
- **Home & Explore:** Curated horizontal shelves, mood cards, charts, video highlights, and quick access to Nebula Find and AI Hub.
- **Instant Search:** Real-time search with suggestion chips, clear button, keyboard dismissal, loading indicator, and empty states.
- **Personal Library:** Filterable by Playlists, Songs, Albums, and Artists, with local audio scanning, downloads, liked tracks, and custom folders.
- **AI Hub & Stats for Nerds:** Smart mix prompt generator and live codec/sample-rate/bit-depth/output inspection.

---

## Screenshots

> *Screenshots are not yet committed to the repository. Add captures under `docs/screenshots/` and link them below:*

| Home & Liquid Glass Dock | Now Playing Sheet | Word-Synced Lyrics | Library & Settings |
| :---: | :---: | :---: | :---: |
| *Placeholder: `docs/screenshots/home.png`* | *Placeholder: `docs/screenshots/now-playing.png`* | *Placeholder: `docs/screenshots/lyrics.png`* | *Placeholder: `docs/screenshots/settings.png`* |

---

## Technology Stack

| Layer | Technology | Version |
| :--- | :--- | :--- |
| **Language** | Kotlin | `2.3.20` |
| **UI Toolkit** | Jetpack Compose (BOM) + Material 3 | `2025.03.00` / `1.4.0-alpha10` |
| **Audio Playback** | AndroidX Media3 (ExoPlayer, Session, HLS) | `1.6.0` |
| **Dependency Injection** | Hilt (`ksp`) | `2.58` |
| **Persistence** | Room + DataStore Preferences | `2.7.0` / `1.1.3` |
| **Networking & Extraction** | Ktor, OkHttp, NewPipeExtractor, InnertubeX | `3.1.1` / `4.12.0` / `v0.26.3` |
| **Image Loading & Glass** | Coil 3 (`coil-compose`) + Haze | `3.1.0` / `1.3.1` |
| **Background Work** | WorkManager + Coroutines | `2.10.0` / `1.10.1` |
| **Build System** | Android Gradle Plugin (AGP) | `8.7.3` |

---

## Architecture & Project Structure

Nebula follows a clean, multi-module Android architecture separating UI, audio DSP, networking, models, and local storage:

```text
nebula-music/
├── app/                    # Application entry point, MainActivity, AuraViewModel, screens & widgets
└── core/
    ├── model/              # Domain models (Track, Playlist, LyricsResult, UiCustomizationConfig, etc.)
    ├── ui/                 # Design system (AuraTheme, LiquidGlass, NebulaComponents, Motion, Lyrics)
    ├── audio/              # Media3 playback service, EQ/DSP processors, CrossfadeEngine & AutoMix DSP
    ├── network/            # Stream resolvers, Ktor/OkHttp clients, metadata & lyrics fetchers
    └── database/           # Room database, entities, and DAOs
```

---

## Requirements & Setup

### Requirements
- **Android Studio:** Ladybug or newer
- **JDK:** Java 17 (or JDK 21)
- **Android SDK:** `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26` (Android 8.0+)

### Build from Source
1. Clone the repository:
   ```bash
   git clone https://github.com/dhruvparkash008-hub/nebula-music.git
   cd nebula-music
   ```
2. Build the debug APK and run unit tests:
   ```bash
   ./gradlew assembleDebug testDebugUnitTest
   ```
3. The compiled APK will be output to `app/build/outputs/apk/debug/app-debug.apk`.

---

## Development Status & Roadmap

**Current Status:** Active development (`v2.2.0` pre-release debug builds available via GitHub Releases).

### Planned Roadmap
- [ ] Add real app screenshots and animated previews to `README.md`
- [ ] Choose and publish an open-source `LICENSE` file
- [ ] Expand unit and Compose UI test coverage across `app` and `core:ui`
- [ ] Signed release APK builds and reproducible CI workflow via GitHub Actions
- [ ] Additional curated themes and visual customization presets

---

## Contributing

Contributions, bug reports, and UI/DSP improvements are welcome:
1. Fork the repository and create a feature branch (`git checkout -b feat/your-feature`).
2. Follow existing Kotlin & Jetpack Compose patterns and keep `core/` module boundaries clean.
3. Run `./gradlew assembleDebug testDebugUnitTest` before opening a pull request.

---

## License

No `LICENSE` file is currently present in the repository. Until a license is explicitly added by the repository owner, all standard copyright defaults apply.

---

## Credits & Acknowledgements

- Built with [AndroidX Media3](https://developer.android.com/media/media3), [Jetpack Compose](https://developer.android.com/compose), [Coil](https://coil-kt.github.io/coil/), [Haze](https://github.com/chrisbanes/haze), [Ktor](https://ktor.io/), and [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor).
- Design and interaction inspiration drawn from Apple Music, [BitChord](https://github.com/kushagrasinghx/BitChord), [Obsidian Music](https://github.com/Varun7009/Obsidian-Music), and [Echo Music](https://github.com/EchoMusicApp/Echo-Music).
