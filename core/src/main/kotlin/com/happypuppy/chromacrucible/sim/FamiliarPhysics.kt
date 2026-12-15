package com.happypuppy.chromacrucible.sim

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class FamiliarState {
    var active: Boolean = false
    var tier: Int = 0
    var x: Float = 200f
    var y: Float = 260f
    var vx: Float = 0f
    var vy: Float = 0f
    var orbitAngle: Float = 0f
    var controlMode: FamiliarControlMode = FamiliarControlMode.ORBIT
    var swoopTimer: Float = 0f
    var swoopTargetX: Float = 0f
    var swoopTargetY: Float = 0f
    var tetherOffsetX: Float = -60f
    var tetherOffsetY: Float = 0f
    var astralHaloTimer: Float = 0f
    var fireCooldown: Float = 0f
    val catchRadius: Float = 22f

    fun activate(tier: Int, orbX: Float, orbY: Float) {
        this.active = tier > 0
        this.tier = tier.coerceIn(0, 3)
        if (!active) return
        x = SectorWorld.wrapX(orbX - ORBIT_DIST)
        y = orbY
        vx = 0f
        vy = 0f
        controlMode = FamiliarControlMode.ORBIT
        swoopTimer = 0f
    }

    fun resetForPreset(preset: PresetMode, orbX: Float, orbY: Float) {
        astralHaloTimer = 0f
        fireCooldown = 0f
        tetherOffsetX = -ORBIT_DIST
        tetherOffsetY = 0f
        if (preset == PresetMode.MODERN_TOUCH) {
            activate(1, orbX, orbY)
        } else {
            active = false
            tier = 0
            controlMode = FamiliarControlMode.ORBIT
            swoopTimer = 0f
        }
    }

    fun magnetRadius(sealsMask: Int): Float {
        if (!active) return 0f
        val base = when (tier) {
            1 -> 65f
            2 -> 95f
            else -> 125f
        }
        val sealMul = if ((sealsMask and SanctuarySeal.MAGNET_SURGE.bit) != 0) 1.35f else 1f
        val elixirMul = if (astralHaloTimer > 0f) 1.8f else 1f
        return base * sealMul * elixirMul
    }

    fun cancelSwoopOnWarp(newOrbX: Float, newOrbY: Float) {
        controlMode = FamiliarControlMode.ORBIT
        swoopTimer = 0f
        x = SectorWorld.wrapX(newOrbX - 46f)
        y = newOrbY
        vx = 0f
        vy = 0f
        tetherOffsetX = -46f
        tetherOffsetY = 0f
    }

    companion object {
        const val ORBIT_DIST = 66f
        const val ANGULAR_VEL = 2.4f
        const val SPRING_STIFFNESS = 28f
        const val SPRING_DAMPING = 9f
        const val MAX_SPRING_SPEED = 540f
        const val SWOOP_SPEED = 680f
        const val SWOOP_MAX_DURATION = 0.75f
        const val SWOOP_SCAN_RADIUS = 380f
        const val MAX_TETHER_DIST = 280f
        const val MAGNET_PULL_BIAS = 0.72f
    }
}

object FamiliarPhysics {
    fun triggerSwoop(
        familiar: FamiliarState,
        orb: OrbState,
        droplets: DropletPool,
        pickups: PickupPool,
    ): Boolean {
        if (!familiar.active) return false
        var bestX = Float.NaN
        var bestY = Float.NaN
        var bestAlt = Float.MAX_VALUE

        // Scan droplets in current tier for lowest remaining altitude within 380u
        for (i in 0 until droplets.capacity) {
            val d = droplets.items[i]
            if (!d.active || d.tier != orb.currentTier) continue
            val dx = SectorWorld.wrapDeltaX(familiar.x, d.x)
            val dy = d.y - familiar.y
            val dist = hypot(dx, dy)
            if (dist <= FamiliarState.SWOOP_SCAN_RADIUS && d.y < bestAlt) {
                bestAlt = d.y
                bestX = d.x
                bestY = d.y
            }
        }

        // Fallback to nearest Prism Token / Anomaly Drop
        if (bestX.isNaN()) {
            var bestDist = FamiliarState.SWOOP_SCAN_RADIUS
            for (i in 0 until pickups.capacity) {
                val p = pickups.items[i]
                if (!p.active || p.tier != orb.currentTier) continue
                val dx = SectorWorld.wrapDeltaX(familiar.x, p.x)
                val dy = p.y - familiar.y
                val dist = hypot(dx, dy)
                if (dist < bestDist) {
                    bestDist = dist
                    bestX = p.x
                    bestY = p.y
                }
            }
        }

        if (bestX.isNaN()) {
            // Short forward swoop even if nothing is in scan radius yet
            familiar.swoopTargetX = SectorWorld.wrapX(orb.x + orb.facingDir * 150f)
            familiar.swoopTargetY = orb.y
        } else {
            familiar.swoopTargetX = bestX
            familiar.swoopTargetY = bestY
        }

        familiar.controlMode = FamiliarControlMode.SWOOP_DASH
        familiar.swoopTimer = FamiliarState.SWOOP_MAX_DURATION
        return true
    }

    fun step(
        familiar: FamiliarState,
        orb: OrbState,
        layer: SectorLayer,
        droplets: DropletPool,
        sealsMask: Int,
        tetherActive: Boolean,
        tetherDeltaX: Float,
        tetherDeltaY: Float,
        dt: Float,
    ) {
        if (!familiar.active) return

        if (familiar.astralHaloTimer > 0f) {
            familiar.astralHaloTimer = max(0f, familiar.astralHaloTimer - dt)
        }
        if (familiar.fireCooldown > 0f) {
            familiar.fireCooldown = max(0f, familiar.fireCooldown - dt)
        }

        familiar.orbitAngle = (familiar.orbitAngle + FamiliarState.ANGULAR_VEL * dt) % (2f * PI.toFloat())

        if (tetherActive) {
            if (familiar.controlMode != FamiliarControlMode.MANUAL_TETHER) {
                familiar.controlMode = FamiliarControlMode.MANUAL_TETHER
                familiar.tetherOffsetX = SectorWorld.wrapDeltaX(orb.x, familiar.x)
                familiar.tetherOffsetY = familiar.y - orb.y
            }
            familiar.tetherOffsetX += tetherDeltaX
            familiar.tetherOffsetY += tetherDeltaY
            val tLen = hypot(familiar.tetherOffsetX, familiar.tetherOffsetY)
            if (tLen > FamiliarState.MAX_TETHER_DIST && tLen > 0f) {
                val s = FamiliarState.MAX_TETHER_DIST / tLen
                familiar.tetherOffsetX *= s
                familiar.tetherOffsetY *= s
            }
            val targetX = SectorWorld.wrapX(orb.x + familiar.tetherOffsetX)
            val targetY = (orb.y + familiar.tetherOffsetY).coerceIn(
                layer.floorY(targetX) + 14f,
                layer.ceilY(targetX) - 14f,
            )
            stepSpringToward(familiar, targetX, targetY, dt, FamiliarState.MAX_SPRING_SPEED * 1.25f)
            return
        } else if (familiar.controlMode == FamiliarControlMode.MANUAL_TETHER) {
            familiar.controlMode = FamiliarControlMode.ORBIT
        }

        if (familiar.controlMode == FamiliarControlMode.SWOOP_DASH) {
            familiar.swoopTimer -= dt
            // Track closest droplet near swoop target if still active
            var tx = familiar.swoopTargetX
            var ty = familiar.swoopTargetY
            var bestDist = 110f
            for (i in 0 until droplets.capacity) {
                val d = droplets.items[i]
                if (!d.active || d.tier != orb.currentTier) continue
                val dist = hypot(SectorWorld.wrapDeltaX(familiar.x, d.x), d.y - familiar.y)
                if (dist < bestDist) {
                    bestDist = dist
                    tx = d.x
                    ty = d.y
                }
            }
            val dx = SectorWorld.wrapDeltaX(familiar.x, tx)
            val dy = ty - familiar.y
            val dist = hypot(dx, dy)
            if (dist < 12f || familiar.swoopTimer <= 0f) {
                familiar.controlMode = FamiliarControlMode.ORBIT
                familiar.swoopTimer = 0f
            } else {
                val inv = 1f / dist
                familiar.vx = dx * inv * FamiliarState.SWOOP_SPEED
                familiar.vy = dy * inv * FamiliarState.SWOOP_SPEED
                familiar.x = SectorWorld.wrapX(familiar.x + familiar.vx * dt)
                familiar.y = (familiar.y + familiar.vy * dt).coerceIn(
                    layer.floorY(familiar.x) + 12f,
                    layer.ceilY(familiar.x) - 12f,
                )
                return
            }
        }

        // Default ORBIT mode + passive Auto-Magnet assist
        var targetX = SectorWorld.wrapX(orb.x + cos(familiar.orbitAngle) * FamiliarState.ORBIT_DIST)
        var targetY = orb.y + sin(familiar.orbitAngle) * FamiliarState.ORBIT_DIST

        val magnetR = familiar.magnetRadius(sealsMask)
        var nearestDroplet: DropletEntity? = null
        var bestDist = magnetR
        for (i in 0 until droplets.capacity) {
            val d = droplets.items[i]
            if (!d.active || d.tier != orb.currentTier) continue
            val dist = hypot(SectorWorld.wrapDeltaX(familiar.x, d.x), d.y - familiar.y)
            if (dist <= bestDist) {
                bestDist = dist
                nearestDroplet = d
            }
        }
        if (nearestDroplet != null) {
            val dxDrop = SectorWorld.wrapDeltaX(targetX, nearestDroplet.x)
            val dyDrop = nearestDroplet.y - targetY
            targetX = SectorWorld.wrapX(targetX + dxDrop * FamiliarState.MAGNET_PULL_BIAS)
            targetY += dyDrop * FamiliarState.MAGNET_PULL_BIAS
        }

        targetY = targetY.coerceIn(layer.floorY(targetX) + 14f, layer.ceilY(targetX) - 14f)
        stepSpringToward(familiar, targetX, targetY, dt, FamiliarState.MAX_SPRING_SPEED)
    }

    private fun stepSpringToward(
        familiar: FamiliarState,
        targetX: Float,
        targetY: Float,
        dt: Float,
        maxSpeed: Float,
    ) {
        val dx = SectorWorld.wrapDeltaX(familiar.x, targetX)
        val dy = targetY - familiar.y
        val ax = dx * FamiliarState.SPRING_STIFFNESS - familiar.vx * FamiliarState.SPRING_DAMPING
        val ay = dy * FamiliarState.SPRING_STIFFNESS - familiar.vy * FamiliarState.SPRING_DAMPING
        familiar.vx += ax * dt
        familiar.vy += ay * dt
        val spd = hypot(familiar.vx, familiar.vy)
        if (spd > maxSpeed && spd > 0f) {
            val s = maxSpeed / spd
            familiar.vx *= s
            familiar.vy *= s
        }
        familiar.x = SectorWorld.wrapX(familiar.x + familiar.vx * dt)
        familiar.y += familiar.vy * dt
    }
}
