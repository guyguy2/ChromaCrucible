package com.happypuppy.chromacrucible.sim

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

class OrbState {
    var x: Float = 240f
    var y: Float = 260f
    var vx: Float = 0f
    var vy: Float = 0f
    val radius: Float = 18f
    var facingDir: Float = 1f
    var currentTier: SectorTier = SectorTier.UPPER

    var integrity: Int = 3
    var maxIntegrity: Int = 3
    var invulnTimer: Float = 0f
    var hitFlashTimer: Float = 0f

    var warpTimer: Float = 0f
    var warpTargetTier: SectorTier = SectorTier.UPPER
    var warpTargetX: Float = 0f
    var warpTargetY: Float = 0f

    var bouncePhase: Float = 0f
    var hoverPhase: Float = 0f
    var thrustersActive: Boolean = false
    var hoverActive: Boolean = false
    var speedBoostTimer: Float = 0f
    var twinLevel: Int = 0 // 0=single, 1=twin parallel, 2=twin + vertical supa-beams
    var familiarTier: Int = 1 // 0=locked (classic start), 1..3 active
    var sprayOwner: SprayOwner = SprayOwner.NONE
    var shieldHits: Int = 0
    var shieldTimer: Float = 0f
    var smartBlastCharges: Int = 1
    var maxBlastCharges: Int = 3
    var blastFractionProgress: Float = 0f
    var fireCooldown: Float = 0f

    fun resetForPreset(preset: PresetMode, sealsMask: Int) {
        x = 260f
        y = 260f
        vx = 0f
        vy = 0f
        facingDir = 1f
        currentTier = SectorTier.UPPER
        invulnTimer = 1.0f
        hitFlashTimer = 0f
        warpTimer = 0f
        bouncePhase = 0f
        hoverPhase = 0f

        maxIntegrity = if (preset == PresetMode.MODERN_TOUCH) 3 else 1
        if ((sealsMask and SanctuarySeal.EXTRA_INTEGRITY.bit) != 0) {
            maxIntegrity += 1
        }
        integrity = maxIntegrity

        thrustersActive = (sealsMask and SanctuarySeal.RETAIN_THRUST.bit) != 0
        hoverActive = false
        speedBoostTimer = 0f
        twinLevel = if ((sealsMask and SanctuarySeal.TWIN_INITIATE.bit) != 0) 1 else 0
        familiarTier = if (preset == PresetMode.MODERN_TOUCH) 1 else 0
        sprayOwner = SprayOwner.NONE
        shieldHits = 0
        shieldTimer = 0f
        maxBlastCharges = 3 + if ((sealsMask and SanctuarySeal.BLAST_RESERVOIR.bit) != 0) 1 else 0
        smartBlastCharges = if (preset == PresetMode.MODERN_TOUCH) 1 else 0
        if ((sealsMask and SanctuarySeal.BLAST_RESERVOIR.bit) != 0) {
            smartBlastCharges = (smartBlastCharges + 1).coerceAtMost(maxBlastCharges)
        }
        blastFractionProgress = 0f
        fireCooldown = 0f
    }

    fun resetAfterHit(preset: PresetMode, sealsMask: Int) {
        invulnTimer = 1.4f
        hitFlashTimer = 0.4f
        vx = 0f
        vy = 120f
        if (preset == PresetMode.CLASSIC_BOUNCE) {
            thrustersActive = (sealsMask and SanctuarySeal.RETAIN_THRUST.bit) != 0
            hoverActive = false
            twinLevel = if ((sealsMask and SanctuarySeal.TWIN_INITIATE.bit) != 0) 1 else 0
            familiarTier = 0
            sprayOwner = SprayOwner.NONE
        }
    }

    fun addBlastFraction(fraction: Float) {
        if (smartBlastCharges >= maxBlastCharges) return
        blastFractionProgress += fraction
        while (blastFractionProgress >= 1f && smartBlastCharges < maxBlastCharges) {
            blastFractionProgress -= 1f
            smartBlastCharges++
        }
        if (smartBlastCharges >= maxBlastCharges) {
            blastFractionProgress = 0f
        }
    }
}

sealed interface ClaimOutcome {
    data object Empty : ClaimOutcome
    data class Activated(val slot: UpgradeSlot, val bonusScore: Int) : ClaimOutcome
}

class UpgradeBarState {
    var cursorSlot: Int = 0
        private set

    fun reset() {
        cursorSlot = 0
    }

    fun stepCursor() {
        cursorSlot = if (cursorSlot >= 7) 1 else cursorSlot + 1
    }

    fun currentUpgrade(): UpgradeSlot = UpgradeSlot.fromSlot(cursorSlot)

    fun claim(orb: OrbState, familiar: FamiliarState, preset: PresetMode): ClaimOutcome {
        val slot = UpgradeSlot.fromSlot(cursorSlot)
        if (slot == UpgradeSlot.NONE) return ClaimOutcome.Empty
        cursorSlot = 0

        var bonus = 0
        when (slot) {
            UpgradeSlot.THRUST -> {
                if (orb.thrustersActive) {
                    bonus = 500
                    orb.speedBoostTimer = max(orb.speedBoostTimer, 1.5f)
                } else {
                    orb.thrustersActive = true
                }
            }
            UpgradeSlot.HOVER -> {
                if (orb.hoverActive) {
                    bonus = 750
                } else {
                    orb.hoverActive = true
                    orb.thrustersActive = true
                }
            }
            UpgradeSlot.TWIN -> {
                if (orb.twinLevel < 2) {
                    orb.twinLevel += 1
                } else {
                    bonus = 500
                }
            }
            UpgradeSlot.FAMILIAR -> {
                if (orb.familiarTier < 3) {
                    orb.familiarTier += 1
                    familiar.activate(orb.familiarTier, orb.x, orb.y)
                } else {
                    bonus = 500
                }
            }
            UpgradeSlot.SPRAY -> {
                orb.sprayOwner = when (orb.sprayOwner) {
                    SprayOwner.NONE -> SprayOwner.ORB
                    SprayOwner.ORB -> if (familiar.active) SprayOwner.FAMILIAR else SprayOwner.ORB
                    SprayOwner.FAMILIAR -> SprayOwner.ORB
                }
            }
            UpgradeSlot.BLAST -> {
                if (orb.smartBlastCharges < orb.maxBlastCharges) {
                    orb.smartBlastCharges += 1
                } else {
                    bonus = 500
                }
            }
            UpgradeSlot.AEGIS -> {
                if (preset == PresetMode.MODERN_TOUCH) {
                    orb.shieldHits = 3
                    orb.shieldTimer = 10f
                } else {
                    orb.shieldHits = 2
                    orb.shieldTimer = 6f
                }
            }
            UpgradeSlot.NONE -> Unit
        }
        return ClaimOutcome.Activated(slot, bonus)
    }
}

object OrbPhysics {
    fun step(
        orb: OrbState,
        layer: SectorLayer,
        preset: PresetMode,
        moveX: Float,
        moveY: Float,
        dt: Float,
    ): Float? {
        if (orb.invulnTimer > 0f) orb.invulnTimer = max(0f, orb.invulnTimer - dt)
        if (orb.hitFlashTimer > 0f) orb.hitFlashTimer = max(0f, orb.hitFlashTimer - dt)
        if (orb.speedBoostTimer > 0f) orb.speedBoostTimer = max(0f, orb.speedBoostTimer - dt)
        if (orb.fireCooldown > 0f) orb.fireCooldown = max(0f, orb.fireCooldown - dt)

        if (orb.shieldTimer > 0f) {
            orb.shieldTimer = max(0f, orb.shieldTimer - dt)
            if (orb.shieldTimer <= 0f) orb.shieldHits = 0
        }

        val clampedX = moveX.coerceIn(-1f, 1f)
        val clampedY = moveY.coerceIn(-1f, 1f)
        if (abs(clampedX) > 0.14f) {
            orb.facingDir = if (clampedX > 0f) 1f else -1f
        }

        val boostScale = if (orb.speedBoostTimer > 0f) 1.25f else 1f
        var bounceImpactSpeed: Float? = null

        if (orb.hoverActive) {
            val accel = 1850f * boostScale
            val maxSpeed = 380f * boostScale
            val len = hypot(clampedX, clampedY)
            if (len > 0.08f) {
                orb.vx += clampedX * accel * dt
                orb.vy += clampedY * accel * dt
                val spd = hypot(orb.vx, orb.vy)
                if (spd > maxSpeed) {
                    val s = maxSpeed / spd
                    orb.vx *= s
                    orb.vy *= s
                }
            } else {
                val damp = 0.06f.pow(dt)
                orb.vx *= damp
                orb.vy *= damp
            }
            orb.hoverPhase = (orb.hoverPhase + dt * 4.2f) % (2f * PI.toFloat())
            val bobOffset = sin(orb.hoverPhase) * 18f * dt
            orb.x = SectorWorld.wrapX(orb.x + orb.vx * dt)
            orb.y += orb.vy * dt + bobOffset
        } else {
            val gravity: Float
            val restitution: Float
            val accelX: Float
            val maxVx: Float
            val minBounceVy: Float

            if (orb.thrustersActive) {
                gravity = if (preset == PresetMode.MODERN_TOUCH) -320f else -460f
                restitution = 0.78f
                accelX = 1480f * boostScale
                maxVx = 390f * boostScale
                minBounceVy = 230f
            } else if (preset == PresetMode.MODERN_TOUCH) {
                gravity = -340f
                restitution = 0.72f
                accelX = 760f
                maxVx = 240f
                minBounceVy = 215f
            } else {
                gravity = -560f
                restitution = 0.86f
                accelX = 320f
                maxVx = 175f
                minBounceVy = 240f
            }

            if (abs(clampedX) > 0.08f) {
                // Quick-turn braking with THRUST
                if (orb.thrustersActive && sign(clampedX) != 0f && sign(orb.vx) != 0f && sign(clampedX) != sign(orb.vx)) {
                    orb.vx *= 0.03f.pow(dt)
                }
                orb.vx = (orb.vx + clampedX * accelX * dt).coerceIn(-maxVx, maxVx)
            } else {
                val damp = if (orb.thrustersActive) 0.08f.pow(dt) else 0.35f.pow(dt)
                orb.vx *= damp
            }

            // Slight vertical steering / down-damping while bouncing
            if (clampedY < -0.25f && orb.vy > 0f) {
                orb.vy -= 140f * dt
            } else if (orb.thrustersActive && clampedY > 0.25f) {
                orb.vy += 120f * dt
            }

            orb.vy += gravity * dt
            orb.x = SectorWorld.wrapX(orb.x + orb.vx * dt)
            orb.y += orb.vy * dt
            orb.bouncePhase += dt * 3f

            val floor = layer.floorY(orb.x) + orb.radius
            if (orb.y <= floor) {
                orb.y = floor
                if (orb.vy < 0f) {
                    val nx = layer.floorNormalX(orb.x)
                    val ny = layer.floorNormalY(orb.x)
                    val dot = orb.vx * nx + orb.vy * ny
                    val impact = abs(orb.vy)
                    if (dot < 0f) {
                        orb.vx -= (1f + restitution) * dot * nx
                        orb.vy -= (1f + restitution) * dot * ny
                    }
                    // Holding down reduces peak height by ~15%
                    val minImpulse = if (clampedY < -0.3f) minBounceVy * 0.85f else minBounceVy
                    if (orb.vy < minImpulse) {
                        orb.vy = minImpulse
                    }
                    if (orb.thrustersActive) {
                        orb.vy = orb.vy.coerceAtMost(320f)
                    }
                    orb.vx = orb.vx.coerceIn(-maxVx * 1.15f, maxVx * 1.15f)
                    if (impact > 90f) {
                        bounceImpactSpeed = impact
                    }
                }
            }
        }

        // Clamp against floor (for hover) and ceiling for both modes
        val minFloor = layer.floorY(orb.x) + orb.radius
        if (orb.y < minFloor) {
            orb.y = minFloor
            if (orb.vy < 0f) orb.vy = 0f
        }
        val maxCeil = layer.ceilY(orb.x) - orb.radius
        if (orb.y > maxCeil) {
            orb.y = maxCeil
            if (orb.vy > 0f) orb.vy = -abs(orb.vy) * 0.45f
        }

        return bounceImpactSpeed
    }
}
