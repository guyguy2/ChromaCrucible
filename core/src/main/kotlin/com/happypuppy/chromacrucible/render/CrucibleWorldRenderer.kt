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

        // 1. Backdrop Pass (SpriteBatch + ChromaRevealShader)
        batch.projectionMatrix = worldCamera.combined
        batch.begin()
        revealShader.applyToBatch(batch, engine.crucible, voidActive)
        val bg = sprites.backdropForKey(engine.realmSpec.backdropKey)
        val scale = max(worldW / bg.width.toFloat(), worldH / bg.height.toFloat())
        val drawW = bg.width * scale
        val drawH = bg.height * scale
        val parallax = computeParallaxOffset(unwrappedCameraX, drawW)
        var tileX = camLeft + parallax - drawW
        while (tileX < camLeft + worldW + drawW) {
            batch.draw(bg, tileX, camBottom + (worldH - drawH) * 0.5f, drawW, drawH)
            tileX += drawW
        }
        batch.end()
        // Mandatory shader hygiene immediately after backdrop pass
        revealShader.clearFromBatch(batch)

        // 2. Terrain & Conduit Geometry Pass (ShapeRenderer)
        val layer = engine.world.layerFor(engine.orb.currentTier)
        val reveal = max(engine.crucible.overallReveal, engine.crucible.shockwaveProgress)
        if (voidActive) {
            lerpedFloor.set(0.024f, 0.031f, 0.063f, 1f)
            lerpedCeil.set(0.024f, 0.031f, 0.063f, 1f)
        } else {
            val hex = engine.realmSpec.accentHex
            val ar = ((hex ushr 16) and 0xFF) / 255f
            val ag = ((hex ushr 8) and 0xFF) / 255f
            val ab = (hex and 0xFF) / 255f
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

            // Crisp glowing terrain rim
            shapes.setColor(lerpedFloor.r * 1.45f, lerpedFloor.g * 1.45f, lerpedFloor.b * 1.45f, 0.9f)
            shapes.rectLine(wx0, fy0, wx1, fy1, 3.5f)

            // Ceiling fill up to camBottom + worldH
            shapes.color = lerpedCeil
            shapes.triangle(wx0, cy0, wx1, cy1, wx1, camBottom + worldH)
            shapes.triangle(wx0, cy0, wx1, camBottom + worldH, wx0, camBottom + worldH)

            shapes.setColor(lerpedCeil.r * 1.45f, lerpedCeil.g * 1.45f, lerpedCeil.b * 1.45f, 0.9f)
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

    companion object {
        fun computeParallaxOffset(
            unwrappedCameraX: Float,
            drawW: Float,
            factor: Float = 0.25f,
        ): Float {
            if (drawW <= 0f) return 0f
            val raw = -((unwrappedCameraX * factor) % drawW)
            return if (raw > 0f) raw - drawW else raw
        }
    }
}
