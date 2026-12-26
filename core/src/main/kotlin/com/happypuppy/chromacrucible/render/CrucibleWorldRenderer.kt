package com.happypuppy.chromacrucible.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.chromacrucible.sim.AnomalyKind
import com.happypuppy.chromacrucible.sim.CrucibleEngine
import com.happypuppy.chromacrucible.sim.EnemyKind
import com.happypuppy.chromacrucible.sim.FamiliarControlMode
import com.happypuppy.chromacrucible.sim.GamePhase
import com.happypuppy.chromacrucible.sim.PickupKind
import com.happypuppy.chromacrucible.sim.PigmentColor
import com.happypuppy.chromacrucible.sim.SectorWorld
import com.happypuppy.chromacrucible.ui.CrucibleTypography
import com.happypuppy.chromacrucible.ui.GameUiPalette
import com.happypuppy.chromacrucible.ui.GameUiPrimitives
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

class CrucibleWorldRenderer(
    private val sprites: CrucibleSprites,
    private val revealShader: ChromaRevealShader,
    private val fontScaleFactor: Float,
) {
    private val scratchColor = Color(1f, 1f, 1f, 1f)
    private val monoFloorColor = Color(0.16f, 0.19f, 0.27f, 1f)
    private val monoCeilColor = Color(0.12f, 0.15f, 0.22f, 1f)
    private val realmFloorColor = Color(1f, 1f, 1f, 1f)
    private val realmCeilColor = Color(1f, 1f, 1f, 1f)
    private val lerpedFloor = Color(1f, 1f, 1f, 1f)
    private val lerpedCeil = Color(1f, 1f, 1f, 1f)
    private val landmarkPrimary = Color(1f, 1f, 1f, 1f)
    private val landmarkSecondary = Color(1f, 1f, 1f, 1f)
    private val moteColor = Color(1f, 1f, 1f, 1f)
    private val layout = GlyphLayout()

    private var cameraX: Float = 260f
    private var unwrappedCameraX: Float = 260f
    private var animTime: Float = 0f
    private var lastBonusSec: Int = -1
    private var cachedBonusText: String = ""

    fun resetCamera(orbX: Float) {
        cameraX = orbX
        unwrappedCameraX = orbX
    }

    fun updateCamera(orbX: Float, orbFacing: Float, dt: Float) {
        animTime += dt
        val desiredX = SectorWorld.wrapX(orbX + orbFacing * 95f)
        val delta = SectorWorld.wrapDeltaX(cameraX, desiredX)
        val stepX = delta * (5.5f * dt).coerceAtMost(1f)
        cameraX = SectorWorld.wrapX(cameraX + stepX)
        unwrappedCameraX += stepX
    }

    fun render(
        worldViewport: ExtendViewport,
        worldCamera: OrthographicCamera,
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        engine: CrucibleEngine,
        shakeX: Float,
        shakeY: Float,
        reducedMotion: Boolean,
    ) {
        val worldW = worldViewport.worldWidth
        val worldH = worldViewport.worldHeight
        // Keep vertical play corridor centered for 4:3 iPads while filling top/bottom soil
        worldCamera.position.set(cameraX + shakeX, SectorWorld.SECTOR_HEIGHT * 0.5f + shakeY, 0f)
        worldCamera.update()

        val camLeft = worldCamera.position.x - worldW * 0.5f
        val camBottom = worldCamera.position.y - worldH * 0.5f
        val voidActive = engine.director.voidInkTimer > 0f
        val reveal = max(engine.crucible.overallReveal, engine.crucible.shockwaveProgress)
        val backdropKey = engine.realmSpec.backdropKey
        val accentHex = engine.realmSpec.accentHex
        val ar = ((accentHex ushr 16) and 0xFF) / 255f
        val ag = ((accentHex ushr 8) and 0xFF) / 255f
        val ab = (accentHex and 0xFF) / 255f

        // 1A. Far Sky Backdrop Pass (SpriteBatch + ChromaRevealShader)
        batch.projectionMatrix = worldCamera.combined
        batch.begin()
        revealShader.applyToBatch(batch, engine.crucible, voidActive)
        val bg = sprites.backdropForKey(backdropKey)
        val farScale = max(worldW / bg.width.toFloat(), worldH / bg.height.toFloat())
        val farDrawW = bg.width * farScale
        val farDrawH = bg.height * farScale
        val farParallax = BackdropParallax.computeLayerOffset(
            unwrappedCameraX = unwrappedCameraX,
            tileWidth = farDrawW,
            parallaxFactor = BackdropParallax.FAR_PARALLAX_FACTOR,
            animTime = animTime,
            ambientDriftSpeed = BackdropParallax.FAR_AMBIENT_DRIFT_SPEED,
            reducedMotion = reducedMotion,
        )
        var tileX = camLeft + farParallax
        while (tileX < camLeft + worldW) {
            batch.draw(bg, tileX, camBottom + (worldH - farDrawH) * 0.5f, farDrawW, farDrawH)
            tileX += farDrawW
        }
        batch.end()
        revealShader.clearFromBatch(batch)

        // 1B. Animated Mid-Far Biome Landmarks (ShapeRenderer between far sky & midground)
        renderAnimatedBiomeLandmarks(
            shapes = shapes,
            worldCamera = worldCamera,
            camLeft = camLeft,
            camBottom = camBottom,
            worldW = worldW,
            worldH = worldH,
            backdropKey = backdropKey,
            ar = ar,
            ag = ag,
            ab = ab,
            reveal = reveal,
            voidActive = voidActive,
            reducedMotion = reducedMotion,
        )

        // 1C. Midground Parallax Scenery Pass (RGBA SpriteBatch + ChromaRevealShader)
        val midBg = sprites.midBackdropForKey(backdropKey)
        val tierShiftY = BackdropParallax.computeTierVerticalOffset(
            tierIndex = engine.world.tierIndex(engine.orb.currentTier),
            tierCount = engine.world.layers.size,
            maxShift = 12f,
        )
        val midScale = max(worldW / midBg.width.toFloat(), (worldH + 28f) / midBg.height.toFloat())
        val midDrawW = midBg.width * midScale
        val midDrawH = midBg.height * midScale
        val midParallax = BackdropParallax.computeLayerOffset(
            unwrappedCameraX = unwrappedCameraX,
            tileWidth = midDrawW,
            parallaxFactor = BackdropParallax.MID_PARALLAX_FACTOR,
            animTime = animTime,
            ambientDriftSpeed = BackdropParallax.MID_AMBIENT_DRIFT_SPEED,
            reducedMotion = reducedMotion,
        )
        batch.begin()
        revealShader.applyToBatch(batch, engine.crucible, voidActive)
        var midTileX = camLeft + midParallax
        val midDrawY = camBottom + (worldH - midDrawH) * 0.5f + tierShiftY
        while (midTileX < camLeft + worldW) {
            batch.draw(midBg, midTileX, midDrawY, midDrawW, midDrawH)
            midTileX += midDrawW
        }
        batch.end()
        // Mandatory shader hygiene immediately after backdrop passes
        revealShader.clearFromBatch(batch)

        // 1D. Near-Background Atmospheric Depth Motes (behind terrain & gameplay sprites)
        renderAtmosphericMotes(
            shapes = shapes,
            worldCamera = worldCamera,
            camLeft = camLeft,
            camBottom = camBottom,
            worldW = worldW,
            worldH = worldH,
            ar = ar,
            ag = ag,
            ab = ab,
            reveal = reveal,
            voidActive = voidActive,
            reducedMotion = reducedMotion,
        )

        // 2. Terrain & Conduit Geometry Pass (ShapeRenderer)
        val layer = engine.world.layerFor(engine.orb.currentTier)
        if (voidActive) {
            lerpedFloor.set(0.024f, 0.031f, 0.063f, 1f)
            lerpedCeil.set(0.024f, 0.031f, 0.063f, 1f)
        } else {
            realmFloorColor.set(ar * 0.42f + 0.08f, ag * 0.42f + 0.10f, ab * 0.42f + 0.14f, 1f)
            realmCeilColor.set(ar * 0.32f + 0.06f, ag * 0.32f + 0.08f, ab * 0.32f + 0.12f, 1f)
            lerpedFloor.set(monoFloorColor).lerp(realmFloorColor, reveal)
            lerpedCeil.set(monoCeilColor).lerp(realmCeilColor, reveal)
        }

        GameUiPrimitives.enableAlphaBlend()
        shapes.projectionMatrix = worldCamera.combined
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        val step = 28f
        val startX = camLeft - step
        val endX = camLeft + worldW + step
        var sx = startX
        while (sx < endX) {
            val wx0 = sx
            val wx1 = sx + step
            val fy0 = layer.floorY(wx0)
            val fy1 = layer.floorY(wx1)
            val cy0 = layer.ceilY(wx0)
            val cy1 = layer.ceilY(wx1)

            // Floor fill down to camBottom (covers 4:3 iPad extra vertical band cleanly)
            shapes.color = lerpedFloor
            shapes.triangle(wx0, camBottom, wx1, camBottom, wx1, fy1)
            shapes.triangle(wx0, camBottom, wx1, fy1, wx0, fy0)

            // Recessed inner floor strata band for sculpted terrain depth
            shapes.setColor(lerpedFloor.r * 0.72f, lerpedFloor.g * 0.72f, lerpedFloor.b * 0.76f, 0.92f)
            shapes.triangle(wx0, camBottom, wx1, camBottom, wx1, fy1 - 16f)
            shapes.triangle(wx0, camBottom, wx1, fy1 - 16f, wx0, fy0 - 16f)

            // Crisp glowing terrain rim
            shapes.setColor(lerpedFloor.r * 1.48f, lerpedFloor.g * 1.48f, lerpedFloor.b * 1.48f, 0.92f)
            shapes.rectLine(wx0, fy0, wx1, fy1, 3.5f)

            // Ceiling fill up to camBottom + worldH
            shapes.color = lerpedCeil
            shapes.triangle(wx0, cy0, wx1, cy1, wx1, camBottom + worldH)
            shapes.triangle(wx0, cy0, wx1, camBottom + worldH, wx0, camBottom + worldH)

            // Recessed inner ceiling strata band
            shapes.setColor(lerpedCeil.r * 0.72f, lerpedCeil.g * 0.72f, lerpedCeil.b * 0.76f, 0.92f)
            shapes.triangle(wx0, cy0 + 15f, wx1, cy1 + 15f, wx1, camBottom + worldH)
            shapes.triangle(wx0, cy0 + 15f, wx1, camBottom + worldH, wx0, camBottom + worldH)

            shapes.setColor(lerpedCeil.r * 1.48f, lerpedCeil.g * 1.48f, lerpedCeil.b * 1.48f, 0.92f)
            shapes.rectLine(wx0, cy0, wx1, cy1, 3f)

            sx += step
        }

        // Conduit portal beacons & Familiar elastic tether line
        val portals = layer.portals()
        for (i in portals.indices) {
            val p = portals[i]
            val dx = SectorWorld.wrapDeltaX(cameraX, p.x)
            if (abs(dx) > worldW * 0.65f) continue
            val px = cameraX + dx
            val py = if (p.isCeiling) layer.ceilY(p.x) - 10f else layer.floorY(p.x) + 10f
            shapes.setColor(0.13f, 0.83f, 0.93f, 0.35f)
            shapes.circle(px, py, 30f, 20)
            shapes.setColor(0.96f, 0.72f, 0.16f, 0.85f)
            shapes.circle(px, py, 14f, 16)
        }

        if (engine.familiar.active && engine.orb.warpTimer <= 0f) {
            val ox = cameraX + SectorWorld.wrapDeltaX(cameraX, engine.orb.x)
            val fx = cameraX + SectorWorld.wrapDeltaX(cameraX, engine.familiar.x)
            val tetherAlpha = when (engine.familiar.controlMode) {
                FamiliarControlMode.SWOOP_DASH -> 0.85f
                FamiliarControlMode.MANUAL_TETHER -> 0.95f
                FamiliarControlMode.ORBIT -> 0.28f
            }
            shapes.setColor(0.13f, 0.83f, 0.93f, tetherAlpha)
            shapes.rectLine(ox, engine.orb.y, fx, engine.familiar.y, 2.2f)
        }
        shapes.end()

        // 3. World Sprite Pass (SpriteBatch, batch.shader = null)
        batch.begin()
        batch.setColor(1f, 1f, 1f, 1f)

        // Conduit gate sprites
        for (i in portals.indices) {
            val p = portals[i]
            val dx = SectorWorld.wrapDeltaX(cameraX, p.x)
            if (abs(dx) > worldW * 0.65f) continue
            val px = cameraX + dx
            val py = if (p.isCeiling) layer.ceilY(p.x) - 14f else layer.floorY(p.x) + 14f
            drawCenteredSprite(batch, sprites.conduitGate, px, py, 44f, 44f, animTime * 45f)
        }

        // Pickups (Prism Tokens & Anomaly Drops)
        for (i in 0 until engine.director.pickups.capacity) {
            val p = engine.director.pickups.items[i]
            if (!p.active || p.tier != engine.orb.currentTier) continue
            val dx = SectorWorld.wrapDeltaX(cameraX, p.x)
            if (abs(dx) > worldW * 0.62f) continue
            val px = cameraX + dx
            if (p.kind == PickupKind.PRISM_TOKEN) {
                batch.setColor(1f, 1f, 1f, 1f)
                drawCenteredSprite(batch, sprites.tokenPrism, px, p.y, 28f, 34f, 0f)
            } else {
                applyAnomalyColor(batch, p.anomalyKind)
                drawCenteredSprite(batch, sprites.anomalyOrb, px, p.y, 34f, 34f, animTime * 60f)
                batch.setColor(1f, 1f, 1f, 1f)
            }
        }

        // Enemies & Pigment Spheres
        for (i in 0 until engine.director.enemies.capacity) {
            val e = engine.director.enemies.items[i]
            if (!e.active || e.tier != engine.orb.currentTier) continue
            val dx = SectorWorld.wrapDeltaX(cameraX, e.x)
            if (abs(dx) > worldW * 0.65f) continue
            val ex = cameraX + dx
            if (e.kind == EnemyKind.PIGMENT_SPHERE) {
                applyPigmentColor(batch, e.pigmentColor, if (e.hitFlashTimer > 0f) 1.3f else 1f)
                drawCenteredSprite(batch, sprites.spherePigment, ex, e.y, 46f, 46f, 0f)
                batch.setColor(1f, 1f, 1f, 1f)
            } else {
                if (e.hitFlashTimer > 0f) batch.setColor(1f, 0.65f, 0.65f, 1f) else batch.setColor(1f, 1f, 1f, 1f)
                val tex = when (e.kind) {
                    EnemyKind.GLOOM_MOTE -> sprites.enemyMote
                    EnemyKind.BONE_SKIPPER -> sprites.enemySkipper
                    EnemyKind.VORTEX_SPINNER -> sprites.enemySpinner
                    EnemyKind.SPIRE_TURRET -> sprites.enemyTurret
                    EnemyKind.AETHER_INTERCEPTOR -> sprites.enemyRaider
                    EnemyKind.RIFT_WARDEN -> sprites.enemyWarden
                    else -> sprites.enemyMote
                }
                val size = e.kind.radius * 2.2f
                val rot = if (e.kind == EnemyKind.VORTEX_SPINNER) animTime * 180f else 0f
                val flipX = e.vx > 10f
                drawCenteredSprite(batch, tex, ex, e.y, size, size, rot, flipX = flipX)
                batch.setColor(1f, 1f, 1f, 1f)
            }
        }

        // Malakor Archon Boss
        val boss = engine.director.boss
        if (boss.active && boss.tier == engine.orb.currentTier) {
            val dx = SectorWorld.wrapDeltaX(cameraX, boss.x)
            if (abs(dx) <= worldW * 0.7f) {
                val bx = cameraX + dx
                batch.setColor(1f, 1f, 1f, 1f)
                drawCenteredSprite(batch, sprites.bossMalakor, bx, boss.y, 112f, 118f, 0f)
                for (n in 0..2) {
                    if (boss.nodeHp[n] <= 0) continue
                    val nx = cameraX + SectorWorld.wrapDeltaX(cameraX, boss.nodeX(n))
                    val ny = boss.nodeY(n)
                    applyPigmentColor(batch, boss.nodeColors[n], 1f)
                    drawCenteredSprite(batch, sprites.spherePigment, nx, ny, 32f, 32f, animTime * 90f)
                }
                batch.setColor(1f, 1f, 1f, 1f)
            }
        }

        // Falling RGB Droplets (neon-bright even during Void Ink)
        for (i in 0 until engine.director.droplets.capacity) {
            val d = engine.director.droplets.items[i]
            if (!d.active || d.tier != engine.orb.currentTier) continue
            val dx = SectorWorld.wrapDeltaX(cameraX, d.x)
            if (abs(dx) > worldW * 0.62f) continue
            applyPigmentColor(batch, d.color, 1.1f)
            drawCenteredSprite(batch, sprites.dropletPaint, cameraX + dx, d.y, 20f, 28f, 0f)
        }
        batch.setColor(1f, 1f, 1f, 1f)

        // Tincta Familiar
        if (engine.familiar.active && engine.orb.warpTimer <= 0f) {
            val fx = cameraX + SectorWorld.wrapDeltaX(cameraX, engine.familiar.x)
            if (engine.familiar.astralHaloTimer > 0f) {
                batch.setColor(0.98f, 0.84f, 0.35f, 0.9f)
                drawCenteredSprite(batch, sprites.orbHoverAura, fx, engine.familiar.y, 48f, 48f, -animTime * 110f)
            }
            batch.setColor(1f, 1f, 1f, 1f)
            val flipFam = engine.orb.facingDir < 0f
            drawCenteredSprite(batch, sprites.familiarTincta, fx, engine.familiar.y, 38f, 34f, 0f, flipX = flipFam)
        }

        // Alembic Orb
        if (engine.orb.warpTimer <= 0f) {
            val ox = cameraX + SectorWorld.wrapDeltaX(cameraX, engine.orb.x)
            val blink = engine.orb.invulnTimer > 0f && ((animTime * 16f).toInt() % 2 == 0) && !reducedMotion
            if (engine.orb.hoverActive) {
                batch.setColor(1f, 1f, 1f, 0.9f)
                drawCenteredSprite(batch, sprites.orbHoverAura, ox, engine.orb.y, 58f, 58f, animTime * 75f)
            }
            batch.setColor(1f, 1f, 1f, if (blink) 0.45f else 1f)
            val spin = if (engine.orb.hoverActive) 0f else -engine.orb.x * 0.8f
            drawCenteredSprite(batch, sprites.orbAlembic, ox, engine.orb.y, 40f, 40f, spin)
            batch.setColor(1f, 1f, 1f, 1f)
        }
        batch.end()

        // 4. Vector FX Pass (ShapeRenderer)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Aegis shield & Astral magnet visual rings
        if (engine.orb.warpTimer <= 0f && engine.orb.shieldHits > 0) {
            val ox = cameraX + SectorWorld.wrapDeltaX(cameraX, engine.orb.x)
            shapes.setColor(0.20f, 0.83f, 0.60f, 0.25f)
            shapes.circle(ox, engine.orb.y, 28f, 24)
        }

        // Projectiles
        for (i in 0 until engine.director.projectiles.capacity) {
            val p = engine.director.projectiles.items[i]
            if (!p.active || p.tier != engine.orb.currentTier) continue
            val dx = SectorWorld.wrapDeltaX(cameraX, p.x)
            if (abs(dx) > worldW * 0.65f) continue
            val px = cameraX + dx
            shapes.setColor(p.r, p.g, p.b, 0.95f)
            if (p.fromPlayer) {
                if (p.isVerticalSupa) {
                    shapes.rect(px - 2.5f, p.y - 8f, 5f, 16f)
                } else {
                    shapes.rect(px - 8f, p.y - 2.5f, 16f, 5f)
                }
            } else {
                shapes.circle(px, p.y, p.radius, 12)
            }
        }

        // Particles
        for (i in 0 until engine.particles.capacity) {
            val pt = engine.particles.items[i]
            if (!pt.active || pt.tierIndex != engine.orb.currentTier.index) continue
            val dx = SectorWorld.wrapDeltaX(cameraX, pt.x)
            if (abs(dx) > worldW * 0.65f) continue
            val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            shapes.setColor(pt.r, pt.g, pt.b, alpha)
            shapes.circle(cameraX + dx, pt.y, pt.size * alpha, 8)
        }
        shapes.end()

        // Smart Blast expanding ring & Crucible shockwave ring
        if (engine.smartBlastWaveTimer > 0f || (engine.crucible.shockwaveActive && engine.crucible.shockwaveProgress < 0.98f)) {
            shapes.begin(ShapeRenderer.ShapeType.Line)
            if (engine.smartBlastWaveTimer > 0f) {
                val t = 1f - (engine.smartBlastWaveTimer / 0.65f)
                val bx = cameraX + SectorWorld.wrapDeltaX(cameraX, engine.smartBlastOriginX)
                shapes.setColor(0.13f, 0.83f, 0.93f, (1f - t).coerceIn(0f, 1f))
                shapes.circle(bx, engine.smartBlastOriginY, 24f + t * 480f, 40)
            }
            if (engine.crucible.shockwaveActive && engine.crucible.shockwaveProgress < 0.98f) {
                val t = engine.crucible.shockwaveProgress
                val ox = cameraX + SectorWorld.wrapDeltaX(cameraX, engine.orb.x)
                shapes.setColor(0.96f, 0.78f, 0.24f, (1f - t).coerceIn(0f, 1f))
                shapes.circle(ox, engine.orb.y, 20f + t * 560f, 44)
            }
            shapes.end()
        }

        // Floating Score & Event Popups
        batch.begin()
        for (i in 0 until engine.floatingTexts.capacity) {
            val ft = engine.floatingTexts.items[i]
            if (!ft.active || ft.tierIndex != engine.orb.currentTier.index) continue
            val dx = SectorWorld.wrapDeltaX(cameraX, ft.x)
            if (abs(dx) > worldW * 0.6f) continue
            val alpha = (ft.life / ft.maxLife).coerceIn(0f, 1f)
            scratchColor.set(ft.r, ft.g, ft.b, alpha)
            GameUiPrimitives.drawCenteredText(
                batch,
                font,
                layout,
                ft.text,
                cameraX + dx,
                ft.y,
                scale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.WORLD_FLOATING),
                color = scratchColor,
            )
        }
        batch.end()

        // Bonus Wave banner reminder inside world
        if (engine.phase == GamePhase.BONUS_WAVE) {
            val bonusSec = engine.bonusWaveTimer.toInt() + 1
            if (bonusSec != lastBonusSec) {
                lastBonusSec = bonusSec
                cachedBonusText = "CHROMATIC HARVEST BONUS! ${bonusSec}s"
            }
            batch.begin()
            GameUiPrimitives.drawCenteredText(
                batch,
                font,
                layout,
                cachedBonusText,
                worldCamera.position.x,
                SectorWorld.SECTOR_HEIGHT - 100f,
                scale = CrucibleTypography.totalScale(fontScaleFactor, CrucibleTypography.WORLD_BANNER),
                color = GameUiPalette.ACCENT_WARN,
            )
            batch.end()
        }
    }

    private fun drawCenteredSprite(
        batch: SpriteBatch,
        tex: com.badlogic.gdx.graphics.Texture,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        rotationDeg: Float,
        flipX: Boolean = false,
    ) {
        batch.draw(
            tex,
            cx - w * 0.5f,
            cy - h * 0.5f,
            w * 0.5f,
            h * 0.5f,
            w,
            h,
            1f,
            1f,
            rotationDeg,
            0,
            0,
            tex.width,
            tex.height,
            flipX,
            false,
        )
    }

    private fun applyPigmentColor(batch: SpriteBatch, color: PigmentColor, gain: Float) {
        when (color) {
            PigmentColor.RED -> batch.setColor(minOf(1f, 0.96f * gain), 0.24f, 0.34f, 1f)
            PigmentColor.GREEN -> batch.setColor(0.20f, minOf(1f, 0.92f * gain), 0.56f, 1f)
            PigmentColor.BLUE -> batch.setColor(0.24f, 0.68f, minOf(1f, 0.99f * gain), 1f)
        }
    }

    private fun applyAnomalyColor(batch: SpriteBatch, kind: AnomalyKind) {
        when (kind) {
            AnomalyKind.PURE_PEARL -> batch.setColor(0.98f, 0.99f, 1f, 1f)
            AnomalyKind.VOID_INK -> batch.setColor(0.35f, 0.38f, 0.52f, 1f)
            AnomalyKind.PRISM_MIRAGE -> batch.setColor(0.75f, 0.52f, 0.99f, 1f)
            AnomalyKind.RIFT_SURGE -> batch.setColor(0.13f, 0.85f, 0.95f, 1f)
            AnomalyKind.STARLIGHT_ELIXIR -> batch.setColor(0.98f, 0.82f, 0.36f, 1f)
        }
    }

    private fun renderAnimatedBiomeLandmarks(
        shapes: ShapeRenderer,
        worldCamera: OrthographicCamera,
        camLeft: Float,
        camBottom: Float,
        worldW: Float,
        worldH: Float,
        backdropKey: String,
        ar: Float,
        ag: Float,
        ab: Float,
        reveal: Float,
        voidActive: Boolean,
        reducedMotion: Boolean,
    ) {
        landmarkPrimary.set(
            BackdropParallax.blendRevealComponent(0.56f, ar * 0.85f + 0.15f, reveal, voidActive),
            BackdropParallax.blendRevealComponent(0.61f, ag * 0.85f + 0.15f, reveal, voidActive),
            BackdropParallax.blendRevealComponent(0.71f, ab * 0.85f + 0.15f, reveal, voidActive),
            1f,
        )
        landmarkSecondary.set(
            BackdropParallax.blendRevealComponent(0.36f, ar * 0.55f + 0.12f, reveal, voidActive),
            BackdropParallax.blendRevealComponent(0.41f, ag * 0.55f + 0.14f, reveal, voidActive),
            BackdropParallax.blendRevealComponent(0.50f, ab * 0.55f + 0.18f, reveal, voidActive),
            1f,
        )

        val tileSpan = 640f
        val offset = BackdropParallax.computeLayerOffset(
            unwrappedCameraX = unwrappedCameraX,
            tileWidth = tileSpan,
            parallaxFactor = BackdropParallax.LANDMARK_PARALLAX_FACTOR,
            animTime = animTime,
            ambientDriftSpeed = 0f,
            reducedMotion = reducedMotion,
        )

        GameUiPrimitives.enableAlphaBlend()
        shapes.projectionMatrix = worldCamera.combined
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        val midY = camBottom + worldH * 0.5f
        var baseX = camLeft + offset
        while (baseX < camLeft + worldW + tileSpan) {
            when (backdropKey) {
                "bg_realm_clockwork" -> {
                    // Interlocking animated rotating brass cogwheels
                    val phaseCW = BackdropParallax.computeAnimatedPhase(animTime, 0.38f, 0.2f, reducedMotion)
                    val phaseCCW = BackdropParallax.computeAnimatedPhase(animTime, -0.52f, 0.7f, reducedMotion)
                    drawRotatingGear(shapes, baseX + 152f, midY + 92f, 44f, 26f, 10, phaseCW, 0.24f)
                    drawRotatingGear(shapes, baseX + 216f, midY + 56f, 30f, 16f, 8, phaseCCW, 0.22f)
                    drawRotatingGear(shapes, baseX + 468f, midY - 76f, 48f, 28f, 10, -phaseCW * 0.85f, 0.22f)
                    drawRotatingGear(shapes, baseX + 534f, midY - 40f, 28f, 15f, 8, phaseCCW * 1.1f, 0.20f)
                }

                "bg_realm_cavern" -> {
                    // Shimmering diagonal crystalline light shafts + pulsing prism diamonds
                    val pulseA = 0.5f + 0.5f * sin(BackdropParallax.computeAnimatedPhase(animTime, 0.9f, 0.0f, reducedMotion))
                    val pulseB = 0.5f + 0.5f * sin(BackdropParallax.computeAnimatedPhase(animTime, 0.75f, 2.1f, reducedMotion))
                    drawLightShaft(shapes, baseX + 110f, camBottom + worldH, camBottom, 46f, 118f, 0.06f + pulseA * 0.06f)
                    drawLightShaft(shapes, baseX + 365f, camBottom + worldH, camBottom, 58f, 134f, 0.05f + pulseB * 0.06f)
                    drawFloatingCrystalGlyph(shapes, baseX + 245f, midY + 72f + (pulseA - 0.5f) * 10f, 14f, 0.16f + pulseA * 0.12f)
                    drawFloatingCrystalGlyph(shapes, baseX + 512f, midY - 58f + (pulseB - 0.5f) * 10f, 12f, 0.14f + pulseB * 0.12f)
                }

                "bg_realm_fen" -> {
                    // Gently swaying bioluminescent willow wisps & rising marsh mist ribbons
                    val swayA = sin(BackdropParallax.computeAnimatedPhase(animTime, 1.1f, 0.4f, reducedMotion))
                    val swayB = sin(BackdropParallax.computeAnimatedPhase(animTime, 0.85f, 2.3f, reducedMotion))
                    drawGlowWisp(shapes, baseX + 138f + swayA * 14f, midY + 66f + swayB * 10f, 18f, 0.14f + (swayA * 0.5f + 0.5f) * 0.10f)
                    drawGlowWisp(shapes, baseX + 344f + swayB * 16f, midY - 42f + swayA * 12f, 22f, 0.12f + (swayB * 0.5f + 0.5f) * 0.10f)
                    drawGlowWisp(shapes, baseX + 538f - swayA * 12f, midY + 48f - swayB * 9f, 16f, 0.14f + (swayA * 0.5f + 0.5f) * 0.08f)
                    // Soft drifting horizon mist ribbons
                    drawSoftMistRibbon(shapes, baseX + 30f + swayA * 18f, camBottom + 86f, 220f, 14f, 0.06f)
                    drawSoftMistRibbon(shapes, baseX + 330f - swayB * 16f, camBottom + 106f, 240f, 12f, 0.05f)
                }

                else -> {
                    // Ashen Spire / Cinder Basilica: levitating arcane rune monoliths & drifting cloud wisps
                    val bobA = sin(BackdropParallax.computeAnimatedPhase(animTime, 1.0f, 0.0f, reducedMotion))
                    val bobB = sin(BackdropParallax.computeAnimatedPhase(animTime, 0.8f, 1.8f, reducedMotion))
                    val ringAngle = BackdropParallax.computeAnimatedPhase(animTime, 0.45f, 0.3f, reducedMotion)
                    drawLevitatingMonolith(shapes, baseX + 168f, midY + 64f + bobA * 9f, 16f, 34f, ringAngle, 0.22f)
                    drawLevitatingMonolith(shapes, baseX + 474f, midY - 48f + bobB * 8f, 14f, 28f, -ringAngle, 0.20f)
                    drawSoftMistRibbon(shapes, baseX + 60f + bobA * 12f, midY + 114f, 190f, 12f, 0.055f)
                    drawSoftMistRibbon(shapes, baseX + 350f - bobB * 14f, midY + 84f, 210f, 10f, 0.05f)
                }
            }
            baseX += tileSpan
        }
        shapes.end()
    }

    private fun renderAtmosphericMotes(
        shapes: ShapeRenderer,
        worldCamera: OrthographicCamera,
        camLeft: Float,
        camBottom: Float,
        worldW: Float,
        worldH: Float,
        ar: Float,
        ag: Float,
        ab: Float,
        reveal: Float,
        voidActive: Boolean,
        reducedMotion: Boolean,
    ) {
        moteColor.set(
            BackdropParallax.blendRevealComponent(0.66f, ar * 0.72f + 0.28f, reveal, voidActive),
            BackdropParallax.blendRevealComponent(0.72f, ag * 0.72f + 0.28f, reveal, voidActive),
            BackdropParallax.blendRevealComponent(0.82f, ab * 0.72f + 0.28f, reveal, voidActive),
            1f,
        )
        val spanW = worldW + 80f
        val minY = camBottom + 56f
        val maxY = camBottom + worldH - 56f

        GameUiPrimitives.enableAlphaBlend()
        shapes.projectionMatrix = worldCamera.combined
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in 0 until BackdropParallax.MOTE_COUNT) {
            val mx = camLeft - 40f + BackdropParallax.computeMoteLocalX(
                index = i,
                spanWidth = spanW,
                unwrappedCameraX = unwrappedCameraX,
                animTime = animTime,
                reducedMotion = reducedMotion,
            )
            val my = BackdropParallax.computeMoteY(i, minY, maxY, animTime, reducedMotion)
            val r = BackdropParallax.moteRadius(i)
            val alpha = BackdropParallax.moteAlpha(i, animTime, reducedMotion)
            shapes.setColor(moteColor.r, moteColor.g, moteColor.b, alpha * 0.45f)
            shapes.circle(mx, my, r * 2.1f, 8)
            shapes.setColor(moteColor.r, moteColor.g, moteColor.b, alpha)
            shapes.circle(mx, my, r, 8)
        }
        shapes.end()
    }

    private fun drawRotatingGear(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        outerR: Float,
        innerR: Float,
        teeth: Int,
        angleRad: Float,
        alpha: Float,
    ) {
        val step = (2.0 * PI / teeth).toFloat()
        val toothHalf = 4.2f
        val rimThick = 5.5f
        shapes.setColor(landmarkPrimary.r, landmarkPrimary.g, landmarkPrimary.b, alpha)
        for (i in 0 until teeth) {
            val a = angleRad + i * step
            val c = cos(a)
            val s = sin(a)
            val nx = -s * toothHalf
            val ny = c * toothHalf
            val x1 = cx + c * (outerR - 2f)
            val y1 = cy + s * (outerR - 2f)
            val x2 = cx + c * (outerR + 8f)
            val y2 = cy + s * (outerR + 8f)
            shapes.triangle(x1 - nx, y1 - ny, x1 + nx, y1 + ny, x2 + nx * 0.72f, y2 + ny * 0.72f)
            shapes.triangle(x1 - nx, y1 - ny, x2 + nx * 0.72f, y2 + ny * 0.72f, x2 - nx * 0.72f, y2 - ny * 0.72f)
        }
        // Segmented ring & 4 spokes (preserves transparent center)
        val ringSteps = 20
        val ringDelta = (2.0 * PI / ringSteps).toFloat()
        val rIn = (outerR - rimThick).coerceAtLeast(innerR)
        for (i in 0 until ringSteps) {
            val a0 = angleRad + i * ringDelta
            val a1 = a0 + ringDelta
            val c0 = cos(a0)
            val s0 = sin(a0)
            val c1 = cos(a1)
            val s1 = sin(a1)
            shapes.triangle(
                cx + c0 * rIn, cy + s0 * rIn,
                cx + c0 * outerR, cy + s0 * outerR,
                cx + c1 * outerR, cy + s1 * outerR,
            )
            shapes.triangle(
                cx + c0 * rIn, cy + s0 * rIn,
                cx + c1 * outerR, cy + s1 * outerR,
                cx + c1 * rIn, cy + s1 * rIn,
            )
        }
        shapes.setColor(landmarkSecondary.r, landmarkSecondary.g, landmarkSecondary.b, alpha * 0.9f)
        for (k in 0 until 4) {
            val a = angleRad + k * (PI.toFloat() * 0.5f)
            val c = cos(a)
            val s = sin(a)
            shapes.rectLine(cx - c * rIn, cy - s * rIn, cx + c * rIn, cy + s * rIn, 3.2f)
        }
        shapes.circle(cx, cy, innerR * 0.38f, 12)
    }

    private fun drawLightShaft(
        shapes: ShapeRenderer,
        topX: Float,
        topY: Float,
        botY: Float,
        widthTop: Float,
        skewX: Float,
        alpha: Float,
    ) {
        val widthBot = widthTop * 1.65f
        shapes.setColor(landmarkPrimary.r, landmarkPrimary.g, landmarkPrimary.b, alpha)
        shapes.triangle(topX, topY, topX + widthTop, topY, topX + skewX + widthBot, botY)
        shapes.triangle(topX, topY, topX + skewX + widthBot, botY, topX + skewX, botY)
    }

    private fun drawFloatingCrystalGlyph(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        r: Float,
        alpha: Float,
    ) {
        shapes.setColor(landmarkPrimary.r, landmarkPrimary.g, landmarkPrimary.b, alpha * 0.45f)
        shapes.circle(cx, cy, r * 1.75f, 14)
        shapes.setColor(landmarkPrimary.r, landmarkPrimary.g, landmarkPrimary.b, alpha)
        shapes.triangle(cx, cy + r * 1.3f, cx + r * 0.75f, cy, cx, cy - r * 1.3f)
        shapes.triangle(cx, cy + r * 1.3f, cx - r * 0.75f, cy, cx, cy - r * 1.3f)
    }

    private fun drawGlowWisp(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        r: Float,
        alpha: Float,
    ) {
        shapes.setColor(landmarkPrimary.r, landmarkPrimary.g, landmarkPrimary.b, alpha * 0.35f)
        shapes.circle(cx, cy, r, 14)
        shapes.setColor(landmarkPrimary.r, landmarkPrimary.g, landmarkPrimary.b, alpha * 0.7f)
        shapes.circle(cx, cy, r * 0.45f, 12)
        shapes.setColor(landmarkPrimary.r, landmarkPrimary.g, landmarkPrimary.b, (alpha * 1.35f).coerceAtMost(0.55f))
        shapes.circle(cx, cy, r * 0.18f, 8)
    }

    private fun drawSoftMistRibbon(
        shapes: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        alpha: Float,
    ) {
        scratchColor.set(landmarkPrimary.r, landmarkPrimary.g, landmarkPrimary.b, alpha * 0.55f)
        GameUiPrimitives.drawRoundedRectFilled(shapes, x, y, w, h, h * 0.5f, scratchColor)
        scratchColor.set(landmarkPrimary.r, landmarkPrimary.g, landmarkPrimary.b, alpha)
        GameUiPrimitives.drawRoundedRectFilled(shapes, x + w * 0.16f, y + h * 0.20f, w * 0.68f, h * 0.60f, h * 0.30f, scratchColor)
    }

    private fun drawLevitatingMonolith(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        ringAngle: Float,
        alpha: Float,
    ) {
        shapes.setColor(landmarkSecondary.r, landmarkSecondary.g, landmarkSecondary.b, alpha)
        shapes.triangle(cx, cy + halfH, cx + halfW, cy, cx, cy - halfH)
        shapes.setColor(landmarkPrimary.r, landmarkPrimary.g, landmarkPrimary.b, alpha * 0.85f)
        shapes.triangle(cx, cy + halfH, cx - halfW, cy, cx, cy - halfH)
        // Two orbiting rune pips around monolith
        val orbitR = halfH * 0.85f
        val ox = cos(ringAngle) * orbitR
        val oy = sin(ringAngle) * (orbitR * 0.36f)
        shapes.setColor(landmarkPrimary.r, landmarkPrimary.g, landmarkPrimary.b, alpha * 1.15f)
        shapes.circle(cx + ox, cy + oy, 3.0f, 8)
        shapes.circle(cx - ox, cy - oy, 3.0f, 8)
    }

    companion object {
        fun computeParallaxOffset(
            unwrappedCameraX: Float,
            drawW: Float,
            factor: Float = 0.25f,
        ): Float = BackdropParallax.computeLayerOffset(
            unwrappedCameraX = unwrappedCameraX,
            tileWidth = drawW,
            parallaxFactor = factor,
        )
    }
}
