# Nebula

A high-res Android music player blending **Cosmic Lossless Audio**, **Echo Liquid Glass**, **Obsidian Pill Dock**, **BitChord Player & Settings**, and **Apple-Style DJ Automix**.

## Features
- **Audio Engine:** Bit-Perfect USB DAC & Hi-Res float output, 10-band EQ, Bass Boost, Virtualizer, Loudness Normalization, Skip Silence, and 3-phase **DJ Automix** (`Cueing` → `Bass Swap` → `Blending`).
- **Lossless Addons:** Extensible HTTPS addon resolver with multi-format JSON & template support.
- **UI & Motion:** Echo Backdrop Liquid Glass (configurable blur, lens refraction, chromatic aberration, 3D depth), ShaderGradient + Mandala/Paisley backdrops, Obsidian Pill Dock with collapse-to-orb, and BitChord-style Now Playing sheet with Queue, Synced Lyrics, Hardware Volume Bar, and Nerd Stats.
- **Security:** `allowBackup="false"`, hardened Google Auth `WebView`, HTTPS + anti-SSRF addon validation, and `usesCleartextTraffic="false"`.

## Download
- **[Nebula-v2-debug.apk](https://github.com/dhruvparkash008-hub/nebula-music/raw/main/Nebula-v2-debug.apk)** — Latest Android build (Liquid Glass dock, redesigned MiniPlayer, word-synced lyrics, local DSP AutoMix).

## Build
```bash
./gradlew assembleDebug testDebugUnitTest
```
