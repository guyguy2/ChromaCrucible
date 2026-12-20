# Chroma Crucible - AGENTS.md

Repo-specific contract for **Chroma Crucible**. Workspace rules in [../AGENTS.md](../AGENTS.md) and [../common_ui/STANDARDS.md](../common_ui/STANDARDS.md) also apply.

## Identity
- **Package ID / Bundle ID:** `com.happypuppy.chromacrucible` (`cicd/apps.json` alias: `chromacrucible`)
- **Stack:** Multi-module libGDX `1.14.2` (Kotlin `2.2.10`):
  - `:core` (`java-library` + `kotlin.jvm`, JVM 11 bytecode target for RoboVM AOT safety)
  - `:app` (Android launcher, JVM 17, `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`, `sensorLandscape`, zero `INTERNET` permission)
  - `:ios` (MobiVM/RoboVM `3.0.2`, JVM 11, Universal iPhone + iPad `UIDeviceFamily [1, 2]`, `HdpiMode.Logical`)

## Architecture & Invariants
- `core/src/main/kotlin/com/happypuppy/chromacrucible/sim/` MUST contain **zero `android.*`, zero `androidx.*`, and zero `com.badlogic.gdx.*` imports** so `:core:test` runs deterministically on the JVM.
- `core/` MUST contain zero `android.*`, `androidx.*`, or `BuildConfig` references; receive safe insets, `gdxUnitsPerDp`, haptics, system reduced motion, version metadata, and store URLs via `PlatformBridge`.
- Dual viewports in `sensorLandscape`: `worldViewport` (`ExtendViewport(960f, 540f)` scrolling `2880 u` looping sectors) and `uiViewport` (`ExtendViewport(960f, 540f)` screen-fixed for HUD, touch controls, and modal scrims).
- Enforce `>= 48 dp` physical touch targets (`dpToWorld(48f)`), 4-edge safe-area insets, `ApplicationAdapter.pause()` auto-pause, `Input.Keys.BACK` handling, `batch.shader = null` hygiene after `ChromaRevealShader`, `GL_BLEND` restoration before translucent `ShapeRenderer` passes, zero per-frame allocations in `render()`, and explicit asset disposal.
- Keep `app/proguard-rules.pro` minimal (JNI-only, zero blanket `com.badlogic.gdx.**` `-keep` wildcards) and maintain `values-v28`, `values-v31`, `values-v35` edge-to-edge + splash contracts.

## Build & Verify
- Build/test with `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease :app:bundleRelease`
- Verify `:ios:compileKotlin` compiles cleanly after `:core` changes.
- Target `Pixel_10` explicitly with `-s emulator-5564` (never bare `adb`, never physical devices).

## Workflow & Agent Execution
Follow [../AGENTS.md](../AGENTS.md) for feature/bug workflows, icons-over-text controls, agent execution, and prompting; local CI/CD: `/Users/guy/dev/android/cicd/scripts/local-ci.sh`.
