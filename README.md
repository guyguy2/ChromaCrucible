# Chroma Crucible

16-bit SNES/Amiga alchemical arcade shooter for Android and iOS (libGDX + Kotlin), a spiritual successor to *Wizball* (1987).

## Highlights

- **8 Realms of Aetheris + Malakor Finale:** Horizontally looping `2880 u` multi-tier sectors linked by Alchemy Conduits (`Ashen Spire`, `Pale Fen`, `Chalk Cavern`, `Soot Clockwork`, `Mist Observatory`, `Cinder Basilica`, `Rust Foundry`, and `Malakor's Zenith` 3-phase boss).
- **Live Per-Channel Color Repainting:** Custom GLES2 `ChromaRevealShader` transitions monochrome 3-tone slate worlds into vibrant 16-bit RGB as Tincta catches falling pigment droplets, culminating in a radial Chromatic Shockwave.
- **Dual Presets:** `Modern Touch` (damped bounce, 3 Orb Integrity pips, Tier-1 Tincta, Auto-Fire ON) and `Classic Bounce` (authentic terrain-contour bounce, 1-hit fragility, unlockable Tincta, `1.5x` score multiplier).
- **Mobile-First Controls (`>= 48 dp`):** Left Analog Stick / Relative Drag, 1-tap `SWOOP` (plus hold-drag manual tether) without freezing Alembic, pulsing `CLAIM` for the 7-slot Upgrade Bar (`THRUST`, `HOVER`, `TWIN`, `FAMILIAR`, `SPRAY`, `BLAST`, `AEGIS`), `FIRE`/`BLAST`, and Left-Handed HUD mirroring.
- **Bonus Waves, Sanctuary Lab & Time-Attack:** `20 s` Chromatic Harvest Bonus Waves, permanent Sanctuary Mastery Seals, Par Medal Time-Attack (single-realm & 3-realm Sprint), and mode-segregated Top-5 High Scores Hall. Zero network calls (`INTERNET` permission omitted).

## Module Layout

- `:core`: JVM 11 pure-Kotlin simulation (`sim/` has zero `android.*`, `androidx.*`, or `com.badlogic.gdx.*` imports), GLES2 shader, renderer, audio controller, multi-touch controls, and Option A dark-first UI.
- `:app`: Thin Android launcher (`minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`, `sensorLandscape`, 16 KB ELF `.so` packaging, minimal JNI-only R8 rules).
- `:ios`: MobiVM/RoboVM `3.0.2` Universal iPhone + iPad launcher (`HdpiMode.Logical`, `IOSSceneDelegate`, 4-edge `safeAreaInsets`).

## Build & Verify

```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease :app:bundleRelease :ios:compileKotlin
```

Run local CI (after committing):

```bash
/Users/guy/dev/android/cicd/scripts/local-ci.sh --app chromacrucible
```

## Privacy & License

- **Privacy Policy:** [https://guyguy2.github.io/ChromaCrucible/privacy.html](https://guyguy2.github.io/ChromaCrucible/privacy.html) (100% offline, zero data collection, zero ads)
- **License:** Licensed under the [MIT](LICENSE) License.
