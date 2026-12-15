# Chroma Crucible - 16-Bit Wizball Spiritual Successor Design & Implementation Plan

## 1. Research Summary & Mobile Adaptation (*Wizball*, 1987 Sensible Software / Ocean)

### 1.1 Historical Overview & Core Design Pillars
*Wizball* (1987), created by **Jon Hare** and **Chris Yates** at **Sensible Software** and published by **Ocean Software** for the **Commodore 64** (followed by Amiga, Atari ST, ZX Spectrum, and Amstrad CPC ports), fused surreal horizontal arcade shooting with an environmental restoration loop:
- **Monochrome-to-Color Restoration:** The antagonist Zark drained all color from Wizworld's 8 horizontally scrolling levels, leaving every terrain layer in 3 shades of greyscale. Collecting Red, Green, and Blue (RGB) paint droplets to fill the target Cauldron mix gradually restored color to each world.
- **Unruly Bounce-to-Flight Progression:** The player began as a nearly uncontrollable bouncing green sphere (`Wizball`) with minimal directional nudge, fighting early enemies to collect dropped **green pearl tokens** that stepped along a top-border *Nemesis*-style upgrade bar (`Thrust`, `Anti-Grav`, `Beam`, `Double`, `Catellite`, `Blazers`, `Wiz/Cat Spray`, `Smart Bomb`, `Shields`), claiming the flashing slot by wiggling the joystick left and right.
- **Asymmetric Companion (`Catellite` / Nifta):** Only the spherical cat companion could catch falling RGB droplets (while Wizball focused on combat and navigation), and once armed, Catellite mirrored Wizball's upgraded lasers.
- **Linked Multi-Layer Sectors:** Each level spanned multiple horizontally looping terrain tiers linked by **tubes and craters**, forcing players to warp between stacked layers to hunt specific primary pigment bubbles guided by HUD directional arrows.
- **Cauldron Mixing, Bonus Waves & Wiz-Lab:** Early levels demanded pure primary fills; later worlds required secondary and tertiary RGB ratios (Yellow, Violet, Cyan, Orange, Brown). Completing a cauldron triggered a chaotic, death-free Bonus Wave followed by the **Wiz-Lab**, locking in 1 permanent upgrade across lives.
- **Wiztips Anomaly Drops & Martin Galway SID Audio:** Special colored drops triggered unpredictable effects (White extra life, Light Blue aggressive "Filth Raid", Grey 128-life "Indestructacat", Purple "Mutant Cat", Black "Freaky Bits" blackout), backed by Martin Galway's fast 3-channel C64 SID arpeggios and driving synth-prog basslines.

### 1.2 Mobile Touch UX Friction Points & Concrete Solutions

| Mobile UX Friction Point | 1987 Original Failure Mode | Chroma Crucible Mobile Solution |
|---|---|---|
| **Fire + Stick Modal Lock for Companion Control** | In 1-player C64 mode, holding Fire while moving the joystick froze Wizball's movement (leaving the orb bouncing into enemies) in order to steer Catellite toward falling droplets. | **Independent Elastic Tether + 1-Tap `SWOOP`:** Familiar **Tincta** orbits Alembic on a damped spring and auto-magnets nearby droplets (`65-110 u`). Tapping **`SWOOP`** (`>= 48 dp`) commands Tincta to dash directly to the nearest falling droplet while the left thumb retains 100% control of Alembic; holding and dragging from **`SWOOP`** optionally vectors Tincta manually. |
| **Joystick-Wiggle Upgrade Claiming** | Wiggling a virtual thumbstick rapidly left-right causes accidental collisions on glass and fails reliably under touch jitter. | **1-Tap Pulsing `CLAIM` Trigger (`>= 48 dp`):** Prism Tokens advance the 7-slot top-bar cursor cleanly; tapping the dedicated **`CLAIM`** button (or enabling optional Auto-Claim) activates the highlighted slot with zero movement disruption. |
| **Punishing Early Bounce + 1-Hit Death** | Starting with uncontrollable bounce and instant 1-hit shatter feels unfair on touchscreens during short mobile sessions. | **Dual Presets (`Modern Touch` vs. `Classic Bounce`):** `Modern Touch` (default) provides damped early bounce, `3` Orb Integrity pips (`1.2 s` hit invulnerability), starter Tier-1 Tincta, and Auto-Fire `ON`. `Classic Bounce` preserves raw terrain-contour bounce, `1`-hit fragility, locked early Tincta, and `1.5x` score multiplier for purists. |
| **Simultaneous Shooting, Steering & Smart Blast** | Manual rapid-fire button mashing cramps landscape thumbs while dodging bullets and navigating conduit tubes. | **Auto-Fire Toggle + Dedicated `BLAST` / `FIRE` Button:** `Auto-Fire` defaults `ON` in `Modern Touch` (turning the primary right-edge pad into **`BLAST`** when charged, or manual **`FIRE`** when toggled `OFF`), keeping all 3 right-thumb pads spacious and `>= 48 dp`. |
| **Blind Off-Layer Pigment Hunting** | Searching stacked looping sectors without knowing where Red, Green, or Blue spheres remain slows pacing. | **Non-Intrusive Sector Radar Arrows:** Compact color-coded directional pips near the Crucible HUD indicate which vertical Conduit tier holds remaining needed R/G/B Pigment Spheres. |

---

## 2. Project Identity, Original Twists & Cross-Platform Toolchain

### 2.1 Finalized Project Identity
- **Title:** **Chroma Crucible**
- **Repository Directory:** `/Users/guy/dev/android/games/chroma-crucible/`
- **Package ID / Bundle ID:** `com.happypuppy.chromacrucible` (`cicd/apps.json` alias: `chromacrucible`; zero underscores for Apple `CFBundleIdentifier` compliance)
- **Engine & Language:** libGDX `1.14.2` (Kotlin)
- **Cross-Platform Target:** Android (`:app`) + iOS Universal (`:ios`, MobiVM `3.0.2`) sharing `:core` (`libGDX` + pure-Kotlin `sim/`).
- **Orientation:** `sensorLandscape` using dual viewports:
  - `worldViewport = ExtendViewport(960f, 540f, worldCamera)` for horizontally scrolling `2,880 u` gameplay (centering the `540 u` vertical corridor on `4:3` iPads with full-bleed backdrop/soil fill above and below so no empty void appears).
  - `uiViewport = ExtendViewport(960f, 540f, uiCamera)` screen-fixed at `(0..worldW, 0..worldH)` for HUD, touch pads, and modal scrims (using camera-relative `leftX, bottomY, worldW, worldH` so `20:9` phones and `4:3` iPads never suffer off-screen HUD drift or unproject mismatches).
  - *Viewport Scaling Across Form Factors:* On ultra-wide `20:9` phones (`Pixel_10`, `iPhone 18 Pro`), `worldWidth` expands cleanly to `~1200 u` (`worldHeight = 540 u`), giving wider horizontal reaction time while anchoring controls and HUD inside `safeLeft` / `safeRight` / `safeTop` / `safeBottom`. On `4:3` iPads (`iPad Pro`), `worldHeight` expands to `~720 u` (`worldWidth = 960 u`), centering the playfield and pinning controls cleanly to `safeBottom` / `safeTop`.

### 2.2 Original Lore & Spiritual-Successor Twists (Beyond a Clone)
1. **Original Surreal Alchemy World ("Aetheris"):**
   - The Monochrome Archon **Malakor** has petrified the **8 Realms of Aetheris** into 3-tone slate-greyscale. You pilot **Alembic**, a living glass-and-starlight orb, paired with **Tincta**, an astral owl-cat familiar, to harvest RGB pigment from roaming **Pigment Spheres** and restore the world through the **Chroma Crucible**.
2. **Real-Time Per-Channel Monochrome-to-Color Repainting:**
   - Unlike 1987 *Wizball*'s end-of-level binary switch, every Realm backdrop and terrain layer renders through a custom GLES2 **`ChromaRevealShader`** (plus synchronized terrain `Color.lerp` in `CrucibleWorldRenderer`) driven by live Crucible progress:
     - Active target channels `(rFill, gFill, bFill)` saturate their matching color bands in real time as droplets enter the Crucible, while `u_targetReveal` + `u_shockwaveProgress` smoothly bridge unused channels on single/dual-channel Realms (`World 1 Crimson` `12/0/0`, `World 2 Emerald` `0/14/0`, etc.) so hitting `100%` Crucible mix unleashes a radial **Chromatic Shockwave** that snaps **all RGB channels** across the entire viewport into full 16-bit SNES/Amiga vibrancy.
3. **Dual Difficulty Presets (`Modern Touch` vs. `Classic Bounce`):**
   - **Modern Touch (Default):** Gentle early bounce (`e = 0.72`, `g = -340 u/s^2`), responsive baseline drift (`220 u/s`), `3` Orb Integrity pips (`1.2 s` post-hit shimmer), Tincta unlocked at Tier 1 (`65 u` droplet magnet), Auto-Fire `ON`, and `1.0x` score scale.
   - **Classic Bounce:** Authentic 1987 feel - lively terrain-contour bounce (`e = 0.86`, `g = -560 u/s^2`), subtle nudge until `THRUST` / `HOVER` is claimed, `1`-hit fragility (unless `AEGIS` shield active), Tincta locked until claiming `FAMILIAR` (with 3 guaranteed early Prism drone waves), and **`1.5x` Score Multiplier**.
4. **Cauldron Bonus Rounds & Sanctuary Lab Permanent Seals:**
   - Completing a Realm launches a `20 s` invulnerable **Chromatic Harvest Bonus Wave** (dense rainbow pigment comets and golden prisms granting `+1` Extra Orb Integrity at `>= 80%` harvest).
   - Afterward, the **Sanctuary Lab** lets players bind **1 Permanent Mastery Seal** for the rest of the campaign run (selecting 1 of 3 offered seals: e.g., *Retain Thrusters*, *Start Next Realm with Twin Blasters*, *Familiar Magnet +35%*, *+1 Max Orb Integrity*, or *+1 Smart Blast Cap*).
5. **Palette-Shift Hazards & Alchemical Anomaly Drops:**
   - Special shimmering anomaly orbs dropped by elite constructs alter battlefield physics/palettes temporarily:
     - **Pure Pearl (White):** `+1` Orb Integrity / Extra Life.
     - **Void Ink (Black):** `5.0 s` silhouette blackout hazard - darkens backdrop layers to `#060810` while hostile projectiles, hazards, and droplets glow neon-bright.
     - **Prism Mirage (Violet-Indigo):** `6.0 s` chromatic distortion hazard - reverses horizontal droplet wind drift and accelerates spinner orbits unless purged by `Smart Blast`.
     - **Rift Surge (Electric Cyan):** Summons an aggressive elite drone wing that drops double Prism Tokens.
     - **Starlight Elixir (Silver):** Grants Tincta an invulnerable **Astral Halo (`12 s`)** with `1.8x` droplet magnet radius.
6. **Offline-First Progression & Modes (Zero `INTERNET` Permission):**
   - **Alchemist's Campaign:** 8 sequential Realms with atomic auto-save between realms.
   - **Chroma Time-Attack:** Replay any unlocked Realm (or the **3-Realm Alchemist Sprint**) against **Gold / Silver / Bronze Par Clocks** with live PB split delta (`-1.42 s` emerald / `+0.95 s` rose).
   - **High-Score Hall:** Local Top 5 boards segmented cleanly by preset (`Modern Touch` vs. `Classic Bounce`) plus Time-Attack Par Medals.

### 2.3 Cross-Platform Toolchain & Workspace Contracts (`:core`, `:app`, `:ios`)
Follow `/Users/guy/dev/android/games/AGENTS.md`, `/Users/guy/dev/android/games/common_ui/STANDARDS.md`, `/Users/guy/dev/android/games/common_ui/libgdx/LIBGDX_GUIDE.md`, and `/Users/guy/dev/android/android-hub/docs/IOS_STRATEGY.md` (Section 3.2):
- **`:core` (`java-library` + `org.jetbrains.kotlin.jvm`, Kotlin `2.2.10`, JVM 11 bytecode target for RoboVM AOT safety):**
  - `sim/` package contains **zero `android.*`, zero `androidx.*`, and zero `com.badlogic.gdx.*` imports** so `./gradlew :core:test` runs deterministically in `< 1 s`.
  - Rendering, input, audio, and Option A UI layers in `:core` contain zero `android.*` or `BuildConfig` references and receive platform capabilities (4-edge safe-area insets in Gdx viewport pixels/points, `gdxUnitsPerDp` matching `Gdx.graphics` density space, haptics, system reduced-motion check, version metadata, store review/privacy hooks) through `PlatformBridge` injected into `ChromaCrucibleGdxGame`.
  - **Lifecycle & Auto-Pause Contract (`STANDARDS.md` 1.4):** `ApplicationAdapter.pause()` MUST immediately transition `PLAYING` or `BONUS_WAVE` -> `PAUSED`, reset active touch pointers, and silence looping SFX/music. `Gdx.input.setCatchKey(Input.Keys.BACK, true)` (plus Android 13+ `OnBackInvokedCallback`) pauses during active play, closes modals or resumes/returns cleanly from `PAUSED`, and never exits mid-run.
- **`:app` (`com.android.application`, JVM 17, Gradle `9.9.2`, AGP `9.5.2`, GPP `4.1.2`):**
  - `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`, `abiFilters += listOf("arm64-v8a", "x86_64")`, `androidx.core:core-splashscreen:1.2.0` (`installSplashScreen()` held until `onFirstFrameRendered` with `1,200 ms` safety timeout), `:app:copyAndroidNatives` + `useLegacyPackaging = false` for 16 KB ELF page alignment.
  - Minimal JNI-only `proguard-rules.pro` (`isMinifyEnabled = true`, `isShrinkResources = true`, `ndk.debugSymbolLevel = "SYMBOL_TABLE"`, R8 `noOptimizationPercentage < 15%` and `noShrinkingPercentage < 15%`), `values/styles.xml` (`Theme.ChromaCrucible` + `Theme.ChromaCrucible.Starting` with `Theme.SplashScreen` for `minSdk = 26`), `values-v28/styles.xml` (`shortEdges`), `values-v31/styles.xml` (adds `android:windowSplashScreenBrandingImage` referencing `drawable-night-xxxhdpi/splash_branding_happy_puppy.webp`), `values-v35/styles.xml` (edge-to-edge without deprecated bar attrs, `windowLayoutInDisplayCutoutMode="always"`), **zero `INTERNET` permission**, and `:app:testDebugUnitTest` wired to depend on `:core:test`.
- **`:ios` (`org.jetbrains.kotlin.jvm` + `com.mobidevelop.robovm:robovm-gradle-plugin:3.0.2`, JVM 11):**
  - Mapped via `pluginManagement.resolutionStrategy` in `settings.gradle.kts`, keeping MobiVM tasks lazy and decoupled from `:app:*` and `:core:test`.
  - Applies all verified `games/simple-snake` pilot contracts: `IOSSceneDelegate` + `ObjCClass.getByType(IOSSceneDelegate::class.java)` before `UIApplication.main`, `IOSApplicationConfiguration` with `orientationLandscape = true`, `orientationPortrait = false`, `hdpiMode = HdpiMode.Logical` (`Gdx.graphics` and `UIWindow.safeAreaInsets` both operate in UIKit points so `gdxUnitsPerDp = 1.0f`, avoiding 3x button inflation vs Android's `DisplayMetrics.density`), **4-edge `safeInsetsProvider`** reading `UIWindow.safeAreaInsets` (`left, top, right, bottom` for landscape Dynamic Island / notch and home indicator clearance), `IosPlatformBridge` (`UIImpactFeedbackGenerator`, `UIAccessibilityGlobals.isReduceMotionEnabled()`, `SKStoreReviewController.requestReview()` fallback when `APPLE_APP_ID` is empty), `robovm.properties`, `data/Assets.xcassets`, `ITSAppUsesNonExemptEncryption = false` + `MinimumOSVersion = 16.0` + `UIRequiresFullScreen = true` + both `UISupportedInterfaceOrientations` and `UISupportedInterfaceOrientations~ipad` (`LandscapeRight`, `LandscapeLeft`) in `Info.plist.xml`, trimmed `forceLinkClasses` (`com.happypuppy.chromacrucible.ios.IOSSceneDelegate`), `../app/src/main/assets` single asset root in `robovm.xml`, and Universal iPhone + iPad (`UIDeviceFamily [1, 2]`).
- **Workspace Compliance:** MIT `LICENSE` (`Copyright (c) 2026 guyguy2`), `AGENTS.md` + `CLAUDE.md -> AGENTS.md` symlink, synced shared skills, `gradle/gradle-daemon-jvm.properties` pinned to JDK 21, and `Pixel_10` verification (`-s emulator-5564`).

---

## 3. Pure-Kotlin Simulation Architecture (`core/src/main/kotlin/.../sim/`)

All files in `sim/` MUST contain **zero `android.*`, zero `androidx.*`, and zero `com.badlogic.gdx.*` imports**.

### 3.1 Fixed-Timestep Driver & Deterministic PRNG (`CrucibleEngine.kt`)
- **Fixed Step:** `STEP = 1f / 60f` (`60 Hz`), raw `dt` clamped to `<= 0.05f`, max `4` substeps per frame via `FixedTimestepDriver` (aligned with `PureSimLoopContract.kt`).
- **Deterministic PRNG:** Pure-Kotlin `SplitMix64` seeded per Realm ID / Time-Attack seed so enemy wave choreography, Pigment Sphere spawns, and droplet drops replay identically in JVM tests.
- **Zero-Allocation Hot Path:** Pre-allocated fixed-capacity object pools (`EnemyPool` max 28, `SpherePool` max 12, `DropletPool` max 36, `ProjectilePool` max 72, `PickupPool` max 16, `ParticleEventQueue` ring buffer) so `stepFrame()` produces zero GC churn.

### 3.2 Looping Multi-Sector World & Terrain Physics (`SectorWorld.kt`)
- **Sector Dimensions & Seamless Wraparound:**
  - Each sector spans `SECTOR_WIDTH = 2880f` world units horizontally and `SECTOR_HEIGHT = 540f` vertically (`floorY(x) in 44f..130f`, `ceilY(x) in 456f..504f` evaluated via smooth deterministic Fourier/cosine height profiles with flat Conduit pads).
  - Wrapping helper `wrapDeltaX(a, b)` computes shortest signed distance in `[-1440f, +1440f)` so camera tracking, projectile range, Familiar tether springs, and enemy AI never glitch across the `2880 <-> 0` seam.
- **Linked Layers & Alchemy Conduits (`ConduitPortal`):**
  - Each Realm defines `2` or `3` stacked sectors (`SectorTier`: `UPPER`, `MIDDLE`, `LOWER`), each seeded with `1` or `2` primary Pigment colors (`RED`, `GREEN`, `BLUE`) so players must explore sectors via **Alchemy Conduits** (glowing floor craters and ceiling vortex tubes).
  - Entering a Conduit aperture (`abs(wrapDeltaX(orb.x, conduit.x)) < 26f`) triggers a `0.55 s` warp transition into the target tier's paired Conduit with `0.85 s` post-warp invulnerability, cancels any active `SWOOP_DASH` / `MANUAL_TETHER` (resetting `swoopPointerId`), and relocates Tincta beside Alembic in the destination tier so spring forces never pull across sectors.

### 3.3 Orb Physics, Bounce Modes & Weapon/Control Upgrades (`OrbPhysics.kt`)
- **Orb State (`OrbState`):**
  - Position `(x, y)` (wrapped `x`), velocity `(vx, vy)`, `radius = 18f`, `facingDir` (`+1` right / `-1` left), `integrity` (`1` in Classic, `3` in Modern, increased by Pure Pearls / Sanctuary Seals), `invulnTimer`, `bouncePhase`, `hoverActive`, `thrustersActive`, `twinLevel`, `sprayOwner`, `shieldHits`, `shieldTimer`, `smartBlastCharges`.
- **Movement Modes:**
  1. **Base Bounce (Classic Wave 1):** Vertical gravity `g = -560 u/s^2`; colliding with `floorY(x)` reflects `(vx, vy)` against terrain normal `(nx, ny)` with restitution `0.86` and minimum bounce impulse `vy >= 240 u/s`. Horizontal stick input applies gentle nudge (`accelX = 320 u/s^2`, `maxVx = 175 u/s`) and slight air-hop damping when holding Down (`-15%` peak height).
  2. **Modern Baseline:** Damped bounce (`g = -340 u/s^2`, restitution `0.72`) with responsive air control (`accelX = 760 u/s^2`, `maxVx = 240 u/s`) from second 0.
  3. **Upgrade 1 - `THRUST` (Horizontal Thrusters):** Boosts horizontal propulsion (`accelX = 1480 u/s^2`, `maxVx = 390 u/s`), stabilizes vertical bounce variance, and adds responsive quick-turn braking.
  4. **Upgrade 2 - `HOVER` (Anti-Grav Hover):** Disables forced bouncing completely; full 360-degree flight (`accel = 1850 u/s^2`, `maxSpeed = 380 u/s`, crisp velocity damping `pow(0.06f, dt)` when stick released) with subtle `3 u` sinusoidal levitation bob.
- **7-Slot Upgrade Bar State Machine (`UpgradeBarState`):**
  - Collecting a **Prism Token** increments `cursorSlot` (`1..7`, wrapping cleanly past already-maxed slots if desired or cycling sequentially).
  - Triggering `CLAIM` activates `cursorSlot` and resets `cursorSlot = 0`:

| Slot | Icon / Label | Effect on Alembic & Tincta | Max Stack / Re-Claim Rule |
|---|---|---|---|
| `1` | `THRUST` | Unlocks Horizontal Thrusters (stable horizontal acceleration + turn brake) | Permanent for life; re-claim grants `+500` score & `+1.5 s` speed boost |
| `2` | `HOVER` | Unlocks Anti-Grav 360-degree free flight (disables gravity bounce) | Permanent for life; re-claim grants `+750` score |
| `3` | `TWIN` | Upgrades single blaster to Twin Parallel Lasers (`6.5 shots/s`, +arms Tincta) | Second claim adds **Vertical Supa-Beams** (`+` top/bottom defensive bolts) |
| `4` | `FAMILIAR` | Summons **Tincta** (or upgrades Tier 1 -> Tier 2 `95 u` magnet -> Tier 3 `125 u` magnet + synced twin shots) | Up to Tier 3; further claims heal Tincta shield + `+500` score |
| `5` | `SPRAY` | Grants 5-way Spread Spray (`-24/-12/0/+12/+24 deg`) to Alembic; re-claiming swaps Spray onto Tincta (or back) | Alternates Mega-Spread between Orb & Familiar (honoring *Wizball*) |
| `6` | `BLAST` | Grants `+1` **Smart Blast** charge (screen-clearing chromatic shockwave) | Max `3` charges (`4` with Sanctuary Seal) |
| `7` | `AEGIS` | Grants **Aegis Shield** (`3` hits / `10 s` Modern; `2` hits / `6 s` Classic) around Orb & Familiar | Refreshes shield hits & timer immediately |

### 3.4 Companion Familiar (`Tincta`) & Swoop/Tether Math (`FamiliarPhysics.kt`)
- **Droplet Exclusivity Rule (Honoring *Wizball*):** **Only Tincta catches falling RGB Paint Droplets**; Alembic focuses on dodging, bouncing/hovering, and blasting enemies/spheres. Uncaught droplets shatter harmlessly on terrain (including in `Classic Bounce` prior to claiming `FAMILIAR`, motivating claiming Slot 4 early from the 3 guaranteed initial Prism drone waves).
- **Elastic Orbit State (`FamiliarState`):**
  - Summoned automatically at Tier 1 in `Modern Touch` (or via Slot 4 in `Classic Bounce`).
  - Target rest anchor orbits Alembic at `(orb.x + cos(angle) * orbitDist, orb.y + sin(angle) * orbitDist)` (`orbitDist = 66 u`, `angularVel = 2.4 rad/s`).
  - Critically damped spring pulls Tincta toward its target (`stiffness = 28f`, `damping = 9f`, max spring speed `540 u/s`).
- **Auto-Magnet Assist (Passive):**
  - If an uncaught falling RGB Droplet enters `magnetRadius` (`65 u` Tier 1, `95 u` Tier 2, `125 u` Tier 3, `1.8x` during Starlight Elixir) and no manual tether is active, Tincta steers toward the droplet (`pullBias = 0.72f`) to intercept it smoothly.
- **1-Tap `SWOOP` Command & Manual Tether Drag:**
  - **Tap `SWOOP`:** Scans active `DropletPool` for the lowest-remaining-altitude droplet within `380 u` (falling back to nearest Prism Token / Anomaly Drop), entering `SWOOP_DASH` (`speed = 680 u/s`, max `0.75 s` lunge) while **Alembic remains 100% controlled by the left stick**. On catch (or timer end), Tincta springs swiftly back to orbit.
  - **Hold + Drag `SWOOP`:** Enters `MANUAL_TETHER`, projecting the right-thumb drag delta onto Tincta's offset relative to Alembic (clamped to `maxTether = 280 u`), giving expert players pinpoint droplet-catching control without ever freezing Alembic!

### 3.5 RGB Pigment Droplets, Crucible Mixing & 8-Realm Progression (`CrucibleAlchemy.kt`)
- **Pigment Spheres & Droplets:**
  - Floating **Pigment Spheres** (`HP = 3`, immune to accidental collision damage in Modern Touch) drift through designated sector tiers. Each hit/pop bursts `2-3` gravity-affected **RGB Droplets** (`vy = +70 u/s` pop, `g = -190 u/s^2` gentle fall, `5.5 s` air time before floor shatter).
  - **Crucible Mix Model (`CrucibleState`):**
    - Stores `targetR`, `targetG`, `targetB` (integer droplet counts, e.g., `12` total droplets in World 1, scaling to `24` droplets across 3 channels in World 8) and current `filledR`, `filledG`, `filledB`.
    - **Overflow Protection (Anti-Frustration Rule):** Once a primary channel reaches `100%` of its target count, excess droplets of that color convert cleanly into **+150 Bonus Alchemy Score & +3% Smart Blast charge** instead of ruining or "polluting" the mix ratio!
    - Normalized shader uniforms `(rProgress, gProgress, bProgress)` map to `(filledR / max(1, targetR), filledG / max(1, targetG), filledB / max(1, targetB))`, paired with `overallReveal = (filledR + filledG + filledB) / max(1, targetR + targetG + targetB)` and `shockwaveProgress` so single/dual-channel Realms never lock unused RGB bands into permanent monochrome on completion.
- **8 Realms of Aetheris (`RealmCatalog.kt`):**

| Realm | Name & Surreal Biome | Tiers | Target Color & Recipe (`R / G / B`) | Signature Enemies & Environmental Twist |
|---|---|---|---|---|
| `1` | **Ashen Spire** *(Floating Monoliths)* | `2` | **Crimson** (`12 / 0 / 0`) | Fuzz-Motes, Pigment Spheres, slow Bouncing Skulls; teaches Conduit warping & `SWOOP`. |
| `2` | **Pale Fen** *(Petrified Marsh & Bridges)* | `2` | **Emerald** (`0 / 14 / 0`) | Spore-Spinners, Darting Wisps, undulating moss terrain waves. |
| `3` | **Chalk Cavern** *(Crystal Subterrane)* | `2` | **Cobalt** (`0 / 0 / 14`) | Stalactite Turrets, Ricochet Shards, tight ceiling arches favoring `HOVER`. |
| `4` | **Soot Clockwork** *(Steampunk Gearworks)* | `3` | **Solar Gold** (`8 / 8 / 0`) | Rotating Brass Cogs, Piston Drones, first Anomaly Drops (`Pure Pearl` / `Void Ink`). |
| `5` | **Mist Observatory** *(Astral Orrery)* | `3` | **Astral Cyan** (`0 / 9 / 9`) | Orbital Mirrors (deflect un-upgraded straight bolts unless flanked), Comet Swoopers. |
| `6` | **Cinder Basilica** *(Shattered Glass Arches)* | `3` | **Amethyst Violet** (`10 / 0 / 10`) | Mirror Phantoms, `Prism Mirage` anomaly storms, armored Rift Guardians. |
| `7` | **Rust Foundry** *(Crucible Furnaces)* | `3` | **Alchemical Amber** (`14 / 7 / 0`) | Magma Geysers (telegraphed `0.9 s` vent flares), Heavy Shielded Constructs. |
| `8` | **Malakor's Zenith** *(Monochrome Sanctum)* | `3` | **Prismatic White** (`8 / 8 / 8`) + **Archon Boss** | Once Crucible hits `100%`, **Malakor, the Null-Archon** descends (`3`-phase monochromatic shield-break fight using RGB orbs & blasts) to restore all Aetheris! |

### 3.6 Enemy AI Roster, Malakor Boss & Combat Scoring (`EnemyDirector.kt`)
- **7 Distinct Surreal Construct & Alien Classes:**
  1. **Gloom Mote (`Fuzz-Drone`):** Slow sinusoidal bobber; drops first Prism Tokens reliably in early waves (`100 pts`).
  2. **Pigment Sphere (`R / G / B` Vessel):** Durable floating prism-bubble (`3` HP); pops into `3` falling primary droplets (`200 pts`).
  3. **Bone Skipper (`Bouncing Skull`):** Fast terrain-contour bouncer shadowing player altitude (`180 pts`).
  4. **Vortex Spinner (`Gyro-Disc`):** Sweeps horizontal figure-eight arcs and fires aimed slow amber sparks (`250 pts`).
  5. **Spire Turret (`Crystalline Emitter`):** Anchored on terrain/ceilings; telegraphs `0.6 s` glow before firing dual spread bolts (`300 pts`).
  6. **Aether Interceptor (`Filth-Raider`):** Fast diagonal sweeper spawned in coordinated `4`-ship formations (`350 pts`).
  7. **Rift Warden (`Armored Sentinel`):** Mid-tier armored construct shielding Pigment Spheres; shatters cleanly to `Twin/Spray` flanking or `Smart Blast` (`500 pts`).
- **Realm 8 Finale Boss - `Malakor, the Null-Archon`:**
  - Enters after Realm 8 Crucible hits `100%`: cycles 3 telegraphed phases (**Monochrome Beam Sweep**, **Void Orbiters**, **Chromatic Core Exposure**) where shooting orbiting RGB Nodes weakens his core shield before a triumphant **Full-Spectrum Shatter**.

### 3.7 Atomic Persistence (`CrucibleSaveCodec.kt`)
- Pure-Kotlin delimiter/key-value serializer with strict fallback defaults (never crashes on truncated/corrupt data):
  - Persists `modern_high_scores[0..4]`, `classic_high_scores[0..4]`, `time_attack_pb_ms[0..8]`, `time_attack_medals[0..8]`, `unlocked_time_attack_world` (default `1` so Realm 1 Time-Attack is immediately playable), `campaign_resume_snapshot` (Realm, Sanctuary Seals, Integrity, Score, Preset), `sound_enabled`, `music_enabled`, `haptics_enabled`, `reduced_motion`, `auto_fire_enabled`, `auto_claim_enabled`, `control_scheme` (`STICK` / `RELATIVE_DRAG`), `left_handed_hud`, and `default_preset` (`MODERN_TOUCH` / `CLASSIC_BOUNCE`).

---

## 4. Custom 16-Bit Art, Dynamic Repaint Shader & Audio Manifest

All visual and audio assets follow `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md` strictly.

### 4.1 Sprite & Backdrop Asset Manifest (`app/src/main/assets/`)
Generated via parallel `image-generator` subagents using one unified style prefix:
> **Shared Style Prefix:**
> `1990s 16-bit SNES and Amiga pixel art, crisp dark outlines, luminous surreal alchemy shading, rich saturated colors, strictly NO text, NO letters, NO numbers, NO watermarks, NO UI chrome.`

1. **Widescreen `16:9` Backdrops (`1024 x 576 px`, processed via `process_backdrop()` + fed into `ChromaRevealShader`):**
   - `sprites/bg_title_sanctum.png`: Surreal alchemist observatory floating over nebulae with glowing crucible arch (clear middle for Title UI).
   - `sprites/bg_realm_spire.png`: Floating geometric monoliths & crystal arches (Worlds 1 & 6 palette-shifted).
   - `sprites/bg_realm_fen.png`: Surreal bioluminescent marsh, twisted alchemy flora & stone causeways (Worlds 2 & 5).
   - `sprites/bg_realm_cavern.png`: Subterranean amethyst/cobalt crystal vaults & suspended bridges (Worlds 3 & 7).
   - `sprites/bg_realm_clockwork.png`: Esoteric brass gearworks, celestial astrolabes & arcane furnaces (Worlds 4 & 8).
2. **Isolated `#FF00FF` Magenta Sprites (`1:1`, processed via BFS flood-fill + interior cutout + 2px despill + dark-checkerboard contact-sheet QA; strictly NO pink/magenta on subjects):**
   - `sprites/orb_alembic.png` (`64 px` h): Luminous emerald-gold glass alchemy sphere with brass equatorial ring.
   - `sprites/orb_hover_aura.png` (`76 px` h): Cyan-gold anti-grav halo ring around Alembic.
   - `sprites/familiar_tincta.png` (`52 px` h): Cute mystical astral owl-cat spherical familiar with sapphire/amber eyes and stubby wings, facing RIGHT.
   - `sprites/sphere_pigment.png` (`56 px` h): Translucent faceted pigment vessel (neutral white/silver core tinted dynamically by R/G/B channel!).
   - `sprites/droplet_paint.png` (`28 px` h): Glossy teardrop paint droplet (neutral specular base tinted R/G/B).
   - `sprites/token_prism.png` (`34 px` h): Faceted emerald-gold alchemy prism crystal.
   - `sprites/anomaly_orb.png` (`36 px` h): Neutral silver-white alchemical anomaly crystal tinted dynamically by `AnomalyKind` (`Pure Pearl`, `Void Ink`, `Prism Mirage`, `Rift Surge`, `Starlight Elixir`).
   - `sprites/enemy_mote.png` (`48 px` h): Surreal brass-and-slate floating eye-mote construct, facing LEFT.
   - `sprites/enemy_skipper.png` (`52 px` h): Winged clockwork bone-skull construct, facing LEFT.
   - `sprites/enemy_spinner.png` (`56 px` h): Bladed arcane gyroscope disc.
   - `sprites/enemy_turret.png` (`54 px` h): Crystalline tripod emitter turret.
   - `sprites/enemy_raider.png` (`58 px` h): Sleek obsidian-and-teal darting void craft, facing LEFT.
   - `sprites/enemy_warden.png` (`72 px` h): Heavy armored bronze rune-sentinel, facing LEFT.
   - `sprites/boss_malakor.png` (`128 px` h): Surreal hooded geometric monochrome Archon core with orbiting runes, facing LEFT.
   - `sprites/conduit_gate.png` (`72 px` h): Swirling alchemy brass vortex conduit ring.
   - `sprites/crucible_vessel.png` (`56 px` h): Ornate bubbling alchemy cauldron icon for HUD & Bonus screen.
3. **Studio Branding & Fonts:**
   - `images/happy_puppy_logo.png` (copied from `/Users/guy/dev/android/common/puppy_logo_no_words.png`).
   - `fonts/arcade_ui.fnt` + `fonts/arcade_ui.png` (generated offline via Pillow with crisp monospace numerals `0-9` for zero-jitter HUD counters).

### 4.2 Monochrome-to-Color Repainting (`ChromaRevealShader`) & Strict Painter's Order
- **Dynamic Repainting (`ChromaRevealShader`):**
  - Custom GLES2 vertex + fragment shader applied to backdrop passes (`ChromaRevealShader.kt`, explicitly disposed in `dispose()`). Computes luminance `luma = dot(tex.rgb, vec3(0.299, 0.587, 0.114))` mapped onto the crisp 3-tone slate ramp (`#1E2433`..`#B8C4D9`), then blends toward full RGB using `max(u_channelMix, vec3(u_overallReveal * 0.45))` plus an expanding radial `u_shockwaveProgress` sweep to `1.0` across all 3 channels on Crucible completion!
  - Includes automatic fallback to sprite vertex tinting if `shader.isCompiled == false`.
- **Zero-Alloc Painter's Order (`CrucibleWorldRenderer.kt`):**
  1. **Backdrop Pass (`SpriteBatch` + `ChromaRevealShader`):** Parallax cover-aspect realm backdrop (`u_channelMix` / `u_overallReveal` active). Immediately resets `batch.shader = null` at end of Pass 1 so sprites and UI never inherit the monochrome shader.
  2. **Terrain & Conduit Geometry Pass (`ShapeRenderer` + `GameUiPrimitives.enableAlphaBlend()`):** Smooth floor/ceiling terrain silhouettes tinted via pure-Kotlin `Color.lerp(monochromeSlate, realmColor, overallReveal)` matching the shader sweep, glowing Conduit portals, and Tincta elastic tether arc.
  3. **World Sprite Pass (`SpriteBatch`, `batch.shader = null`):** Conduit gates, Pigment Spheres (tinted R/G/B), Prism Tokens, Anomaly Drops (`anomaly_orb.png`), Enemy Constructs, Tincta Familiar, Alembic Orb (with Thruster/Hover/Aegis overlays), and falling RGB Droplets.
  4. **Vector FX Pass (`ShapeRenderer`):** Twin/Spray laser bolts, Smart Blast expanding chromatic ring, pooled splash particles, and floating score popups.
  5. **UI & Controls Pass (`SpriteBatch` + `ShapeRenderer`):** Left virtual stick / drag indicator, right `>= 48 dp` action arc (`SWOOP`, `CLAIM`, `FIRE`/`BLAST`), Option A Top HUD Bar (Integrity pips, Crucible target/bars, 7-slot Upgrade Bar, tabular Score/Realm, Pause), and modal cards.

### 4.3 Synthesized 16-Bit WAV Audio Manifest (`scripts/generate_audio.py`)
Synthesized offline as **peak-normalized 16-bit mono PCM `.wav` (`22050 Hz`)** (`-6.0 dB` peak music, `-0.7 dB` peak SFX, verified via `ffmpeg -af volumedetect`):
- **Music (`assets/music/`):**
  - `chroma_overture.wav` (~48 s seamless loop): Martin Galway-inspired driving prog-synth minor arpeggio cascade (fast 16th-note pulse-wave chords, slap-synth bassline, expressive vibrato lead).
  - `cauldron_harvest.wav` (~22 s seamless loop): High-energy triumphant major-key synth arpeggio for Bonus Waves & Sanctuary Lab.
- **SFX (`assets/sfx/`):**
  - `orb_bounce.wav` (warm resonant rubber-crystal thump, pitch-modulated by impact speed)
  - `laser_pulse.wav` (crisp 16-bit square/saw pew, throttled >= 50 ms)
  - `spread_spray.wav` (rich chordal 5-bolt burst)
  - `droplet_chime.wav` (ascending bell arpeggio scaled by Crucible fill %)
  - `droplet_shatter.wav` (soft glass splat on missed ground hit)
  - `cauldron_bubble.wav` (warm resonant filter sweep when filling Crucible)
  - `paint_splash.wav` (sparkling liquid burst on Pigment Sphere pop)
  - `prism_pickup.wav` (crystalline chime stepping Upgrade Bar)
  - `upgrade_claim.wav` (heroic 3-note ascending synth fanfare)
  - `smart_blast.wav` (deep bass drop + shimmering sweep)
  - `familiar_swoop.wav` (whoosh-bell tether dash)
  - `conduit_warp.wav` (sci-fi alchemy phase sweep)
  - `world_repaint.wav` (lush full-chord chromatic wash)
  - `orb_hit.wav` (crunchy shield/hull impact)
  - `ui_tap.wav` (clean tactile glass click)

---

## 5. Landscape Touch Ergonomics & Option A UI Standard

### 5.1 Touch Zones & `>= 48 dp` Physical Floor (`CrucibleControls.kt`)
- **Multi-Touch Pointer Isolation:** Tracks `movePointerId`, `swoopPointerId`, `claimPointerId`, and `fireBlastPointerId` independently.
- **Left Thumb Zone (`x < worldWidth * 0.44f`, `y < 360 u`, inset `>= 20 u` from `safeLeft` / `safeBottom`):**
  - **Virtual Analog Stick (Default):** Dynamic or anchored `66 u` base ring, `28 u` knob, `12%` deadzone, smoothly clamped vector `(-1..+1)`.
  - **Relative Drag Pad (Optional in Settings):** Dragging anywhere in the left zone converts thumb delta into steering/hover vector (`3 u` jitter floor), resetting on lift.
- **Right Thumb Action Arc (anchored dynamically inside `worldWidth - safeRight - 24 u`, `>= 48 dp` physical floor, `>= 12 u` gap between buttons):**
  - **`SWOOP` (`92 x 92 u` circle, bottom-inner):** Tap to command Tincta to dash to the nearest falling droplet; hold + drag to manually vector Tincta on tether!
  - **`FIRE` / `BLAST` (`92 x 92 u` circle, bottom-outer):** When `Auto-Fire = ON`, triggers **Smart Blast** (shows charge count badge `0..3`); when `Auto-Fire = OFF`, fires primary blasters while held and places a dedicated **`BLAST` (`72 x 72 u`)** button above it.
  - **`CLAIM` (`84 x 84 u` circle, upper-inner above `SWOOP`):** Displays the currently highlighted Upgrade Bar icon (`THRUST`..`AEGIS`) and pulses bright `#F59E0B` / `#22D3EE` whenever a Prism Token advances the cursor.
- **Left-Handed HUD Mode:** Mirrors both the Right Action Arc <-> Left Stick coordinates AND the left-thumb steering zone predicate (`x < worldWidth * 0.44f` becomes `x > worldWidth * 0.56f` relative to `uiViewport`'s `leftX`).
- **Keyboard / Controller Parity (Testing & Chromebooks/iPad):** `WASD` / Arrows steer Alembic, `Space` fires, `Shift` / `E` claims Upgrade, `J` / `Enter` commands Familiar Swoop, `K` / `B` triggers Smart Blast, `Esc` / `P` / `BACK` pauses.

### 5.2 HappyPuppyApps Option A Palette & HUD/Overlay Specs
- Uses canonical `GameUiPalette` tokens (`#0B1020` canvas, `#11182C` 95% HUD/cards, `#18223D` elevated tiles, `#2B3A5C` subtle borders, `#070B16` 72% modal scrim drawn from `(leftX, bottomY, worldW, worldH)`, `#F8FAFC` / `#94A3B8` text, `#22D3EE` cyan primary, `#F59E0B` amber upgrade/combo, `#FB7185` danger/damage, `#34D399` success/new-best).
- **Top HUD Bar (height = `max(64f, dpToWorld(48f))`, inset inside `safeTop`, `safeLeft`, and `safeRight`):**
  - **Left Cluster:** Orb Integrity pips + **Crucible Target Swatch** (target color pill + compact `R`, `G`, `B` fill bars + `%` + vertical Sector Radar pips).
  - **Center Cluster:** **7-Slot Upgrade Bar** (`THRUST`, `HOVER`, `TWIN`, `FAM`, `SPRAY`, `BLAST`, `AEGIS`) with distinct state tints (inactive slate, flashing amber cursor, active cyan).
  - **Right Cluster:** Tabular monospace `SCORE` (`setFixedWidthGlyphs("0123456789")`), `REALM 1/8` (or Time-Attack stopwatch), and `PAUSE` (`>= dpToWorld(48f)` hit rect centered vertically inside the HUD bar).
- **Complete Screen & Modal Inventory (All Modal Cards Clamped to `card_max_w = 420 u`, `card_max_h <= 460 u` to clear `540 u` height cleanly; `SETTINGS` <= `840 u`):**
  1. **System Splash -> In-Game Happy Puppy Intro (`1.1 s`, tap-to-skip):** `StartupSplashController` displays `happy_puppy_logo.png`, `"HAPPY PUPPY APPS PRESENTS"`, and the **Chroma Crucible** emblem over `#0B1020`, honoring Reduced Motion and blocking underlying clicks until dismissed.
  2. **Title Screen (`TITLE`):** Full-bleed `bg_title_sanctum.png`, **CHROMA CRUCIBLE** emblem, best score badge, **`RESUME CAMPAIGN`** (if save exists), **`CAMPAIGN`**, **`TIME ATTACK`**, **`HIGH SCORES`**, and **`SETTINGS`**.
  3. **Preset & Mode Picker (`PLAY_SETUP`):** Choose **`MODERN TOUCH`** vs. **`CLASSIC BOUNCE`** (`1.5x` score) with clear 2-line rules summary, or pick any unlocked Realm / 3-Realm Sprint in **`TIME ATTACK`**.
  4. **Sanctuary Lab Modal (`SANCTUARY_LAB`):** Between-realm card presenting **3 Permanent Mastery Seals** (`>= 48 dp` selection cards) + `NEXT REALM` CTA.
  5. **Pause Modal (`PAUSED`):** `72%` dark scrim blocking all gameplay touch passthrough; **`RESUME`**, **`RESTART`** (confirmation defaulting safely to **`STAY`**), **`SETTINGS`**, **`MAIN MENU`** (confirmation defaulting safely to **`STAY`**).
  6. **Realm Complete / Victory / Game Over Modal (`LEVEL_COMPLETE` / `GAME_OVER`):** Displays Final Score, `"NEW BEST!"` badge if beaten, Crucible Mix %, Par Time & Medal (Time-Attack), **`CONTINUE` / `PLAY AGAIN`**, and **`MAIN MENU`**.
  7. **High Scores Hall (`HIGH_SCORES`):** Tabs for `Modern Touch`, `Classic Bounce`, and `Time-Attack Medals`, plus **`RESET SCORES`** guarded by a confirmation modal defaulting to **`CANCEL`**.
  8. **Grouped Settings & Dedicated About Modal (`SETTINGS` / `ABOUT`):**
     - **Audio & Feedback:** `Sound Effects`, `Synth Music`, `Haptics` (every toggle live-wired to `CrucibleAudioController` & `PlatformBridge`).
     - **Controls & Gameplay:** `Default Preset` (`Modern Touch` / `Classic Bounce`), `Left Control` (`Virtual Stick` / `Relative Drag`), `Auto-Fire` (`ON` / `OFF`), `Auto-Claim` (`OFF` / `ON`), `Left-Handed HUD` (`OFF` / `ON`).
     - **Accessibility:** `Reduced Motion` (OR'd with OS `ANIMATOR_DURATION_SCALE == 0` / iOS `isReduceMotionEnabled`, disabling camera shake, chromatic strobe flashes, and pulsing animations).
     - **Support & About:** App title, dynamic `versionName (versionCode)`, 1-line tagline (`"Distill lost light across monochrome worlds."`), `"Offline-first - No data collected"` trust pill, Privacy Policy link (`PlatformBridge.privacyPolicyUrl`), Rate on Store link (`market://` / Play URL on Android; `SKStoreReviewController.requestReview()` fallback on iOS), and `"HappyPuppyApps"`.

---

## 6. Cross-Platform Module Architecture & Exact File Layout

```text
/Users/guy/dev/android/games/chroma-crucible/
├── AGENTS.md                                  # Repo instructions (links games/AGENTS.md & STANDARDS.md)
├── CLAUDE.md -> AGENTS.md                     # Symlink for Claude/agent auto-discovery
├── LICENSE                                    # MIT License (Copyright (c) 2026 guyguy2)
├── README.md                                  # Project overview, architecture, controls, [MIT](LICENSE)
├── build.gradle.kts                           # AGP 9.5.2, Kotlin 2.2.10, GPP 4.1.2, RoboVM 3.0.2 (apply false)
├── settings.gradle.kts                        # pluginManagement RoboVM mapping; include(":core", ":app", ":ios")
├── gradle.properties                          # JVM args, AndroidX, nonTransitiveRClass
├── gradle/
│   ├── gradle-daemon-jvm.properties           # Pinned JDK 21 toolchain
│   └── wrapper/gradle-wrapper.properties      # Gradle 9.9.2
├── scripts/
│   ├── process_sprites.py                     # #FF00FF BFS alpha-cut, interior cutout, despill, contact sheet
│   ├── generate_font.py                       # Offline Pillow BMFont generator for arcade_ui.fnt/.png
│   └── generate_audio.py                      # 22050 Hz 16-bit PCM WAV Galway-style synth music & SFX generator
├── core/
│   ├── build.gradle.kts                       # java-library + kotlin.jvm (JVM 11), gdx:1.14.2, junit:4.13.2
│   └── src/
│       ├── main/kotlin/com/happypuppy/chromacrucible/
│       │   ├── ChromaCrucibleGdxGame.kt       # Dual-viewport ApplicationAdapter (world + UI 960x540, BACK catch, dispose)
│       │   ├── platform/
│       │   │   ├── PlatformBridge.kt          # SafeAreaInsets(L,T,R,B), gdxUnitsPerDp, haptics, reducedMotion, version, URLs
│       │   │   └── PreferencesStore.kt        # Pure-Kotlin persistence interface (+ GdxPreferencesStore adapter)
│       │   ├── sim/                           # 100% PURE KOTLIN (ZERO android.* / androidx.* / com.badlogic.gdx.* IMPORTS)
│       │   │   ├── CrucibleModels.kt          # GamePhase, PresetMode, UpgradeSlot, AnomalyKind, RealmSpec, SanctuarySeal
│       │   │   ├── DeterministicRng.kt        # Pure SplitMix64 PRNG
│       │   │   ├── SectorWorld.kt             # 2880u looping terrain heightmaps, Conduit warps, sector radar queries
│       │   │   ├── OrbPhysics.kt              # Classic/Modern bounce, Thrusters, Hover, 7-slot UpgradeBarState
│       │   │   ├── FamiliarPhysics.kt         # Tincta elastic orbit, auto-magnet, 1-tap Swoop dash & manual tether
│       │   │   ├── CrucibleAlchemy.kt         # RGB droplet collection, anti-pollution overflow bonus, 8-realm recipes
│       │   │   ├── EnemyDirector.kt           # Pooled AI (7 construct types + Malakor Archon 3-phase boss + Anomalies)
│       │   │   ├── RealmCatalog.kt            # 8 Realms of Aetheris + Time-Attack Par Clocks + Sanctuary Seals
│       │   │   ├── CrucibleEngine.kt          # FixedTimestepDriver (60 Hz), collisions, Bonus Waves, scoring
│       │   │   └── CrucibleSaveCodec.kt       # Corruption-safe high scores, medals, resume snapshot & settings codec
│       │   ├── input/
│       │   │   └── CrucibleControls.kt        # Multi-touch stick/drag deck, >= 48dp SWOOP/CLAIM/BLAST pads & keyboard
│       │   ├── render/
│       │   │   ├── CrucibleSprites.kt         # Texture loader & unified Disposable holder
│       │   │   ├── ChromaRevealShader.kt      # GLES2 monochrome-to-RGB per-channel shader + safe tint fallback
│       │   │   └── CrucibleWorldRenderer.kt   # Zero-alloc painter's order backdrops, terrain, entities & FX
│       │   ├── audio/
│       │   │   └── CrucibleAudioController.kt # Throttled SFX, pitch-modulated bounce/bubble, music & trauma shake
│       │   └── ui/
│       │       ├── ScreenRoute.kt             # UI screen/modal state machine (separate from sim GamePhase)
│       │       ├── GameUiPrimitives.kt        # Option A dark palette, GL_BLEND restore, card_max_w=420u helpers
│       │       ├── StartupSplashController.kt # 1.1 s tap-to-skip Happy Puppy intro controller
│       │       └── CrucibleUiOverlay.kt       # Top HUD + Crucible/Upgrade bars, Title, Setup, Lab, Pause, Settings, About
│       └── test/kotlin/com/happypuppy/chromacrucible/
│           ├── sim/
│           │   ├── FixedTimestepAndRngTest.kt     # Determinism, dt clamp, SplitMix64 reproducibility
│           │   ├── SectorWorldAndConduitTest.kt   # Seamless 2880u seam wrap, heightmap, Conduit warp & radar arrows
│           │   ├── OrbPhysicsAndUpgradesTest.kt   # Classic vs Modern bounce, Thrusters, Hover, 7-slot Upgrade Bar
│           │   ├── FamiliarSwoopAndMagnetTest.kt  # Orbit spring, auto-magnet, 1-tap Swoop dash, manual tether, non-freeze
│           │   ├── CrucibleAlchemyAndRealmsTest.kt# RGB fill, channel overflow bonus, 8 realm recipes, Bonus Wave & Seals
│           │   ├── EnemyBossAndAnomalyTest.kt     # 7 enemy classes, Malakor 3-phase boss, Void Ink / Mirage / Rift Surge
│           │   └── CrucibleSaveCodecTest.kt       # Round-trip, high score sorting, medal persistence & corrupt fallback
│           └── ui/
│               └── UiLayoutAndTouchTargetTest.kt  # >= 48dp targets, <= 420u modal & <= 840u Settings bounds on Pixel_10 & iPad 4:3
├── app/
│   ├── build.gradle.kts                       # Android app (JVM 17, compileSdk/targetSdk 36, minSdk 26, copyAndroidNatives)
│   ├── proguard-rules.pro                     # Minimal JNI-only R8 rules + SourceFile/LineNumberTable
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml            # sensorLandscape, zero INTERNET permission, Android 12 splash theme
│       │   ├── assets/                        # Shared asset root (sprites/, images/, fonts/, music/, sfx/)
│       │   ├── jniLibs/                       # Extracted 16 KB aligned arm64-v8a & x86_64 libgdx.so (git-ignored)
│       │   ├── java/com/happypuppy/chromacrucible/
│       │   │   ├── AndroidLauncher.kt         # installSplashScreen() + 1200ms safety hold, edge-to-edge, bridge
│       │   │   └── AndroidPlatformBridge.kt   # 4-edge WindowInsets, Vibrator, AnimatorScale, Play Store/Prefs
│       │   └── res/
│       │       ├── drawable/ic_splash.xml     # Splash center emblem within 2/3 safe circle
│       │       ├── drawable-xxxhdpi/splash_branding_happy_puppy.webp
│       │       ├── drawable-night-xxxhdpi/splash_branding_happy_puppy.webp
│       │       ├── mipmap-anydpi-v26/ic_launcher*.xml
│       │       ├── values/colors.xml          # game_bg = #0B1020
│       │       ├── values/strings.xml         # Externalized app name & metadata
│       │       ├── values/styles.xml          # Theme.ChromaCrucible + Theme.ChromaCrucible.Starting (minSdk 26 splash)
│       │       ├── values-v28/styles.xml      # windowLayoutInDisplayCutoutMode = shortEdges (API 28-34)
│       │       ├── values-v31/styles.xml      # Adds Android 12+ splash branding image (drawable-night-xxxhdpi)
│       │       └── values-v35/styles.xml      # Edge-to-edge without deprecated bar attrs, cutout=always
│       └── test/java/com/happypuppy/chromacrucible/
│           ├── R8AndEdgeToEdgeGuardTest.kt    # Manifest zero-INTERNET, ProGuard, values-v28/v35 & bridge checks
│           └── AndroidSplashContractTest.kt   # Splash theme, 1200ms safety cap & happy_puppy_logo asset checks
├── ios/
│   ├── build.gradle.kts                       # robovm 3.0.2, JVM 11, arm64
│   ├── robovm.properties                      # app.version, app.id, app.mainclass, app.executable, app.name
│   ├── robovm.xml                             # ../app/src/main/assets root, IOSSceneDelegate forceLinkClasses, frameworks
│   ├── Info.plist.xml                         # UIDeviceFamily [1, 2], Landscape orientations (+ ~ipad, UIRequiresFullScreen), MinOS 16.0
│   ├── data/Assets.xcassets/                  # AppIcon + LaunchBackground (#0B1020)
│   └── src/main/kotlin/com/happypuppy/chromacrucible/ios/
│       ├── IOSLauncher.kt                     # ObjCClass.getByType(IOSSceneDelegate), HdpiMode.Logical, 4-edge safeInsets
│       ├── IOSSceneDelegate.kt                # Mandatory iOS 27 UIScene lifecycle delegate
│       └── IosPlatformBridge.kt               # UIImpactFeedbackGenerator, ReduceMotion, SKStoreReviewController
├── docs/
│   └── store-assets/                          # Active gameplay + monochrome-vs-color + Title + Lab screenshots
└── screenshots/                               # Emulator verification captures
```

---

## 7. Phased Implementation & Deterministic Verification Plan

### Phase 1: Multi-Module Scaffold & Pure-Kotlin Simulation (`:core:test`)
1. Initialize `/Users/guy/dev/android/games/chroma-crucible/` with `LICENSE`, `AGENTS.md`, `CLAUDE.md`, Gradle `9.9.2` wrapper, `settings.gradle.kts`, root `build.gradle.kts`, `:core`, `:app`, and `:ios` skeletons.
2. Implement the pure-Kotlin `sim/` package (`CrucibleModels.kt`, `DeterministicRng.kt`, `SectorWorld.kt`, `OrbPhysics.kt`, `FamiliarPhysics.kt`, `CrucibleAlchemy.kt`, `EnemyDirector.kt`, `RealmCatalog.kt`, `CrucibleEngine.kt`, `CrucibleSaveCodec.kt`) plus `ScreenRoute` layout math.
3. Author **`>= 65` deterministic JVM unit tests** across 8 test classes verifying:
   - Fixed-timestep accumulation (`<= 0.05f` clamping) and `SplitMix64` seed determinism (`8` tests).
   - Looping `2880 u` wraparound delta math, terrain heightmap contours, Conduit aperture warps, and Sector Radar directional queries (`10` tests).
   - `Classic Bounce` vs. `Modern Touch` bounce physics, `THRUST` acceleration, `HOVER` gravity cancellation, and all 7 Upgrade Bar slots + Spray swap + Sanctuary Seal retention (`12` tests).
   - Tincta spring orbit, passive droplet magnet, 1-tap `SWOOP` targeting without freezing Alembic, and manual tether clamping (`10` tests).
   - RGB droplet collection, channel overflow bonus conversion, all 8 Realm recipes, real-time `(r, g, b)` shader mix fractions, and Bonus Wave extra life (`10` tests).
   - 7 enemy construct behaviors, Malakor 3-phase boss transitions, and Void Ink / Prism Mirage / Rift Surge / Starlight Elixir anomalies (`8` tests).
   - Save codec round-trips, mode-segregated high scores, Time-Attack medal persistence, and corrupt-payload fallback defaults (`5` tests).
   - Landscape UI layout bounds (`>= 48 dp` physical touch targets, `<= 420 u` standard modal cards, `<= 840 u` Settings, `<= 460 u` modal heights, and 4-edge safe insets) across `Pixel_10` (20:9) and `iPad` (4:3) viewports (`4` tests).
4. Gate: `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew :core:test :ios:compileKotlin` passes `100%` in `< 3 s`.

### Phase 2: Custom 16-Bit Art & Synthesized Audio Pipeline
1. Launch parallel `image-generator` subagents using the unified 16-bit style prefix to generate `16:9` surreal backdrops (4 realm biomes + title) and all `#FF00FF` isolated sprites (Alembic, `orb_hover_aura`, Tincta, Pigment Sphere, Droplet, Prism, Anomaly Orb, 6 enemy constructs, Malakor boss, Conduit gate, Crucible).
2. Run `uv run --no-project --with pillow --with numpy python3 scripts/process_sprites.py` and visually inspect the dark-checkerboard contact sheet to verify zero magenta pockets or pink fringes.
3. Copy `images/happy_puppy_logo.png` and `splash_branding_happy_puppy.webp`, generate `arcade_ui.fnt/.png` bitmap font via `scripts/generate_font.py`, and create adaptive vector `ic_launcher` + `ic_splash`.
4. Run `scripts/generate_audio.py` to synthesize `chroma_overture.wav`, `cauldron_harvest.wav`, and all 15 SFX `.wav` files; verify `-6.0 dB` music and `-0.7 dB` SFX peak levels with `ffmpeg -af volumedetect`.

### Phase 3: libGDX Renderer, Shader Repainting, Touch Controls & Option A UI
1. Implement `CrucibleSprites`, `ChromaRevealShader` (with GLES2 compilation fallback), `CrucibleWorldRenderer` (strict painter's order, zero per-frame allocations, `GL_BLEND` restoration), and `CrucibleAudioController` (throttled SFX, pitch-modulated bounce/droplet chimes, `reducedMotion` shake gating).
2. Implement `CrucibleControls` (multi-touch pointer-isolated stick/drag + density-floored `>= 48 dp` `SWOOP` / `CLAIM` / `FIRE` / `BLAST` pads + Left-Handed HUD mirror + keyboard parity) and `CrucibleUiOverlay` (safe-area HUD, Crucible + 7-slot Upgrade Bar, Title, Preset/Time-Attack Setup, Sanctuary Lab, High Scores, Pause with confirmation modals, Realm Complete/Game Over, grouped Settings, About).
3. Wire `:app` (`AndroidLauncher.kt`, `AndroidPlatformBridge.kt`, `AndroidManifest.xml` with zero `INTERNET` permission, `values-v28`, `values-v31`, `values-v35`, minimal R8 rules) alongside `R8AndEdgeToEdgeGuardTest.kt` and `AndroidSplashContractTest.kt`.

### Phase 4: Release Gate, 16 KB Check, CI/CD Onboarding & `Pixel_10` Verification
1. Run full Gradle suite:
   `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease :app:bundleRelease`
2. Verify `16 KB` ELF alignment (`llvm-objdump -p` showing `align 2**14` or `2**16`) on `arm64-v8a` and `x86_64` `.so` libraries inside the built APK/AAB.
3. Verify `BUNDLE-METADATA/com.android.tools/r8.json` reports `noOptimizationPercentage < 15%` and `noShrinkingPercentage < 15%`.
4. Install `app-release.apk` explicitly on `-s emulator-5564` (`Pixel_10`, `emu64a16k`) and test cold launch, Title, Modern Touch & Classic Bounce gameplay, Conduit warping, Tincta `SWOOP`, Upgrade `CLAIM`, real-time monochrome-to-color shader reveal, Bonus Wave, Sanctuary Lab, Pause/Resume on `HOME` + `BACK`, Time-Attack, High Scores + Settings persistence, and clean `logcat` (zero crashes/ANRs).
5. Capture active gameplay (monochrome start, partial RGB awakening, full color wave) + menu screenshots into `docs/store-assets/` and `screenshots/`, author `README.md` with `[MIT](LICENSE)`, register `chromacrucible` (`app_type: "game"`, `default_emulator_port: 5564`, iOS keys) in `/Users/guy/dev/android/cicd/apps.json`, provision its upload keystore, verify `cicd/scripts/local-ci.sh`, and commit verified changes locally on `main` (ready for `play-console-onboard.py --app chromacrucible` and iOS port ticket `#161`).
