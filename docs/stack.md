# PART 5: Stack decisions

Versions are floors as verified in December 2026. Resolve to the newest stable on the day of P01.02 and record them in ADR-0001.

| Area | Decision | Why |
| Language, build | Kotlin 2.4.21 or newer stable; Android Gradle Plugin 9.2 or newer with built-in Kotlin; Gradle 9.1 or newer; JDK 17 | AGP 9 requires built-in Kotlin and Gradle 9.1; AGP 9.2 supports API 37 |
| SDK levels | compileSdk 37, targetSdk 37, minSdk 26 | Play requires new apps to target API 36 from 31 Aug 2026; targeting 37 avoids an immediate re-target. minSdk 26 keeps almost every working phone in India |
| UI | Jetpack Compose: runtime, ui, foundation, animation only. BOM 2025.12.00 or newer | Compose 1.10 made pausable composition in lazy prefetch the default; Google's scroll benchmarks now match Views |
| No Material | Own components on foundation | Size, and the phone must not look like a stock app |
| State | Kotlin coroutines and Flow; kotlinx immutable collections | Single-writer session; structural sharing keeps recomposition narrow |
| Wiring | Manual constructor injection in one `AppGraph` | No annotation processing, faster builds, smaller app |
| Serialisation | kotlinx-serialization JSON, canonical form | One schema for packs, saves and goldens |
| Storage | Plain files with atomic replace; no SQL database | A save is a journal; search runs in memory over a season |
| Images | Coil 3 with a pack fetcher; WebP | Reliable decode and cache for local assets |
| Audio | Media3 ExoPlayer for long audio, SoundPool for short cues; Opus in Ogg | Small, dependable across manufacturers |
| 3D | Google Filament 1.80 or newer with gltfio and utils; OpenGL ES backend | Physically based rendering from Kotlin at a few megabytes; no game engine |
| Effects | AGSL shaders on API 33+, RenderEffect on 31+, plain fallback below | Quality where available, never a crash |
| UI tests | Robolectric native graphics with Roborazzi | Screenshot tests run on the JVM, where the builder works; Google's own preview screenshot tool is still alpha |
| Quality | detekt, ktlint, Kover, binary-compatibility validation | The laws are checked by machine |
| Native policy | Every native library aligned for 16 KB pages; arm64-v8a and armeabi-v7a only | Play requires 16 KB support; updates are blocked without it from 1 Feb 2027 |
| Not used | Unity, Unreal, Godot, Hilt, Room, Navigation, Material, Firebase (Book 1) | Size, build time, or not needed yet |
