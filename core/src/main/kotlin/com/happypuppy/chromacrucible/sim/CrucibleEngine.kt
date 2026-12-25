package com.happypuppy.chromacrucible.sim

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sin

class FixedTimestepDriver(
    private val stepSeconds: Float = 1f / 60f,
    private val maxFrameDelta: Float = 0.05f,
    private val maxSubStepsPerFrame: Int = 4,
) {
    var accumulator: Float = 0f
        private set

    fun advance(rawDeltaSeconds: Float, onFixedStep: (dt: Float) -> Unit) {
        val clamped = min(rawDeltaSeconds.coerceAtLeast(0f), maxFrameDelta)
        accumulator += clamped
        var steps = 0
        while (accumulator >= stepSeconds && steps < maxSubStepsPerFrame) {
            onFixedStep(stepSeconds)
            accumulator -= stepSeconds
            steps++
        }
        if (steps == maxSubStepsPerFrame) {
            accumulator = 0f
        }
    }

    fun reset() {
        accumulator = 0f
    }
}

class CrucibleEngine(
    initialSeed: Long = DeterministicRng.DEFAULT_SEED,
) {
    val rng = DeterministicRng(initialSeed)
    private val driver = FixedTimestepDriver()

    var phase: GamePhase = GamePhase.READY
        private set
    var gameMode: GameMode = GameMode.CAMPAIGN
        private set
    var presetMode: PresetMode = PresetMode.MODERN_TOUCH
        private set

    var currentRealmIndex: Int = 1
        private set
    var sprintEndRealm: Int = 3
        private set
    var realmSpec: RealmSpec = RealmCatalog.forId(1)
        private set
    var world: SectorWorld = SectorWorld(realmSpec)
        private set

    val orb = OrbState()
    val familiar = FamiliarState()
    val upgradeBar = UpgradeBarState()
    val crucible = CrucibleState()
    val director = EnemyDirector(rng)
    val particles = ParticlePool(96)
    val floatingTexts = FloatingTextPool(20)
    val events = SimEventQueue(64)

    var score: Int = 0
        private set
    var highScore: Int = 0
        private set
    var sealsMask: Int = 0
        private set
    var offeredSeals: List<SanctuarySeal> = emptyList()
        private set

    var runElapsedMs: Long = 0L
        private set
    var realmElapsedMs: Long = 0L
        private set
    private var realmElapsedSec: Double = 0.0
    private var runElapsedSec: Double = 0.0
    var lastEarnedMedal: ParMedal = ParMedal.NONE
        private set

    private var pendingClaim: Boolean = false
    private var pendingBlast: Boolean = false
    private var pendingSwoop: Boolean = false
    private var pendingTetherDeltaX: Float = 0f
    private var pendingTetherDeltaY: Float = 0f

    private fun clearPendingInputs() {
        pendingClaim = false
        pendingBlast = false
        pendingSwoop = false
        pendingTetherDeltaX = 0f
        pendingTetherDeltaY = 0f
    }

    var bonusWaveTimer: Float = 0f
        private set
    var bonusSpawnedCount: Int = 0
        private set
    var bonusCaughtCount: Int = 0
        private set
    var bonusExtraLifeAwarded: Boolean = false
        private set
    private var bonusSpawnCooldown: Float = 0f

    var smartBlastWaveTimer: Float = 0f
        private set
    var smartBlastOriginX: Float = 0f
        private set
    var smartBlastOriginY: Float = 0f
        private set

    var worldRepaintDelayTimer: Float = 0f
        private set

    fun setHighScore(best: Int) {
        if (best > highScore) highScore = best
    }

    fun startCampaign(
        preset: PresetMode,
        startRealmId: Int = 1,
        seed: Long = DeterministicRng.DEFAULT_SEED + startRealmId * 997L,
        resumeSnapshot: CampaignResumeSnapshot? = null,
    ) {
        gameMode = GameMode.CAMPAIGN
        if (resumeSnapshot != null) {
            presetMode = resumeSnapshot.presetMode
            score = resumeSnapshot.score
            sealsMask = resumeSnapshot.sealsMask
            runElapsedMs = resumeSnapshot.campaignElapsedMs
            runElapsedSec = resumeSnapshot.campaignElapsedMs / 1000.0
            loadRealm(resumeSnapshot.realmId, seed, resetOrb = true)
            orb.maxIntegrity = max(orb.maxIntegrity, resumeSnapshot.maxIntegrity)
            orb.integrity = resumeSnapshot.integrity.coerceIn(1, orb.maxIntegrity)
            orb.maxBlastCharges = max(orb.maxBlastCharges, resumeSnapshot.maxBlastCharges)
            orb.smartBlastCharges = resumeSnapshot.blastCharges.coerceIn(0, orb.maxBlastCharges)
        } else {
            presetMode = preset
            score = 0
            sealsMask = 0
            runElapsedMs = 0L
            runElapsedSec = 0.0
            loadRealm(startRealmId.coerceIn(1, 8), seed, resetOrb = true)
        }
        phase = GamePhase.PLAYING
    }

    fun startTimeAttackRealm(
        realmId: Int,
        preset: PresetMode = PresetMode.MODERN_TOUCH,
        seed: Long = DeterministicRng.DEFAULT_SEED + realmId * 31337L,
    ) {
        gameMode = GameMode.TIME_ATTACK_REALM
        presetMode = preset
        score = 0
        sealsMask = 0
        runElapsedMs = 0L
        runElapsedSec = 0.0
        loadRealm(realmId.coerceIn(1, 8), seed, resetOrb = true)
        phase = GamePhase.PLAYING
    }

    fun startTimeAttackSprint(
        preset: PresetMode = PresetMode.MODERN_TOUCH,
        seed: Long = DeterministicRng.DEFAULT_SEED + 7777L,
    ) {
        gameMode = GameMode.TIME_ATTACK_SPRINT
        presetMode = preset
        score = 0
        sealsMask = 0
        runElapsedMs = 0L
        runElapsedSec = 0.0
        sprintEndRealm = 3
        loadRealm(1, seed, resetOrb = true)
        phase = GamePhase.PLAYING
    }

    fun pauseIfPlaying() {
        if (phase == GamePhase.PLAYING || phase == GamePhase.BONUS_WAVE) {
            phaseBeforePause = phase
            phase = GamePhase.PAUSED
            driver.reset()
            clearPendingInputs()
        }
    }

    private var phaseBeforePause: GamePhase = GamePhase.PLAYING

    fun resumeFromPause() {
        if (phase == GamePhase.PAUSED) {
            phase = phaseBeforePause
        }
    }

    fun returnToReady() {
        phase = GamePhase.READY
        driver.reset()
        clearPendingInputs()
    }

    fun buildResumeSnapshot(): CampaignResumeSnapshot? {
        if (gameMode != GameMode.CAMPAIGN) return null
        if (phase == GamePhase.GAME_OVER || phase == GamePhase.CAMPAIGN_VICTORY || phase == GamePhase.READY) {
            return null
        }
        val resumeRealmId = if (phase == GamePhase.SANCTUARY_LAB) {
            (currentRealmIndex + 1).coerceAtMost(8)
        } else {
            currentRealmIndex
        }
        return CampaignResumeSnapshot(
            realmId = resumeRealmId,
            presetMode = presetMode,
            score = score,
            integrity = orb.integrity,
            maxIntegrity = orb.maxIntegrity,
            sealsMask = sealsMask,
            blastCharges = orb.smartBlastCharges,
            maxBlastCharges = orb.maxBlastCharges,
            campaignElapsedMs = runElapsedMs,
        )
    }

    fun loadRealm(realmId: Int, seed: Long, resetOrb: Boolean) {
        currentRealmIndex = realmId.coerceIn(1, 8)
        realmSpec = RealmCatalog.forId(currentRealmIndex)
        world = SectorWorld(realmSpec)
        rng.reset(seed)
        realmElapsedMs = 0L
        realmElapsedSec = 0.0
        lastEarnedMedal = ParMedal.NONE
        worldRepaintDelayTimer = 0f
        smartBlastWaveTimer = 0f

        if (resetOrb) {
            orb.resetForPreset(presetMode, sealsMask)
        } else {
            orb.x = 260f
            orb.y = 260f
            orb.vx = 0f
            orb.vy = 0f
            orb.currentTier = SectorTier.UPPER
            orb.invulnTimer = 1.0f
            orb.warpTimer = 0f
            if ((sealsMask and SanctuarySeal.RETAIN_THRUST.bit) != 0) orb.thrustersActive = true
            if ((sealsMask and SanctuarySeal.TWIN_INITIATE.bit) != 0 && orb.twinLevel < 1) orb.twinLevel = 1
        }
        familiar.resetForPreset(presetMode, orb.x, orb.y)
        if (orb.familiarTier > 0) {
            familiar.activate(orb.familiarTier, orb.x, orb.y)
        }
        upgradeBar.reset()
        crucible.resetForRealm(realmSpec)
        director.resetForRealm(world, orb.x)
        particles.clear()
        floatingTexts.clear()
        driver.reset()
        clearPendingInputs()
    }

    fun selectSanctuarySeal(seal: SanctuarySeal) {
        if (phase != GamePhase.SANCTUARY_LAB) return
        sealsMask = sealsMask or seal.bit
        if (seal == SanctuarySeal.EXTRA_INTEGRITY) {
            orb.maxIntegrity += 1
            orb.integrity = (orb.integrity + 1).coerceAtMost(orb.maxIntegrity)
        }
        if (seal == SanctuarySeal.BLAST_RESERVOIR) {
            orb.maxBlastCharges += 1
            orb.smartBlastCharges = (orb.smartBlastCharges + 1).coerceAtMost(orb.maxBlastCharges)
        }
        if (seal == SanctuarySeal.RETAIN_THRUST) {
            orb.thrustersActive = true
        }
        if (seal == SanctuarySeal.TWIN_INITIATE && orb.twinLevel < 1) {
            orb.twinLevel = 1
        }
        advanceAfterSanctuary()
    }

    fun skipSanctuaryToNextRealm() {
        if (phase == GamePhase.SANCTUARY_LAB || phase == GamePhase.LEVEL_COMPLETE) {
            advanceAfterSanctuary()
        }
    }

    private fun advanceAfterSanctuary() {
        val nextId = currentRealmIndex + 1
        if (nextId > 8) {
            phase = GamePhase.CAMPAIGN_VICTORY
        } else {
            loadRealm(nextId, DeterministicRng.DEFAULT_SEED + nextId * 997L + score, resetOrb = false)
            phase = GamePhase.PLAYING
        }
    }

    fun stepFrame(rawDt: Float, input: SimInput) {
        events.clear()
        if (phase != GamePhase.PLAYING && phase != GamePhase.BONUS_WAVE) return
        if (input.claimPressed) pendingClaim = true
        if (input.blastPressed) pendingBlast = true
        if (input.swoopTapped) pendingSwoop = true
        pendingTetherDeltaX += input.tetherDeltaX
        pendingTetherDeltaY += input.tetherDeltaY
        driver.advance(rawDt) { dt ->
            val claim = pendingClaim
            val blast = pendingBlast
            val swoop = pendingSwoop
            val tdx = pendingTetherDeltaX
            val tdy = pendingTetherDeltaY
            clearPendingInputs()
            when (phase) {
                GamePhase.PLAYING -> stepPlaying(dt, input, claim, blast, swoop, tdx, tdy)
                GamePhase.BONUS_WAVE -> stepBonusWave(dt, input, swoop, tdx, tdy)
                else -> Unit
            }
        }
    }

    private fun stepPlaying(
        dt: Float,
        input: SimInput,
        claimPressed: Boolean,
        blastPressed: Boolean,
        swoopTapped: Boolean,
        tetherDeltaX: Float,
        tetherDeltaY: Float,
    ) {
        realmElapsedSec += dt.toDouble()
        runElapsedSec += dt.toDouble()
        realmElapsedMs = (realmElapsedSec * 1000.0).roundToLong()
        runElapsedMs = (runElapsedSec * 1000.0).roundToLong()

        if (smartBlastWaveTimer > 0f) {
            smartBlastWaveTimer = max(0f, smartBlastWaveTimer - dt)
        }

        // Conduit warp in progress
        if (orb.warpTimer > 0f) {
            orb.warpTimer -= dt
            if (orb.warpTimer <= 0f) {
                orb.warpTimer = 0f
                orb.currentTier = orb.warpTargetTier
                orb.x = orb.warpTargetX
                orb.y = orb.warpTargetY
                orb.vx = 0f
                orb.vy = 0f
                orb.invulnTimer = max(orb.invulnTimer, 0.85f)
                familiar.cancelSwoopOnWarp(orb.x, orb.y)
                events.push(SimEventType.CONDUIT_WARP, orb.x, orb.y)
            }
            particles.step(dt)
            floatingTexts.step(dt)
            return
        }

        val currentLayer = world.layerFor(orb.currentTier)

        // Orb physics
        val bounceImpact = OrbPhysics.step(orb, currentLayer, presetMode, input.moveX, input.moveY, dt)
        if (bounceImpact != null) {
            events.push(SimEventType.ORB_BOUNCE, orb.x, orb.y, scalar = (bounceImpact / 360f).coerceIn(0.3f, 1.5f))
        }

        // Check Conduit portal entry
        val enteringPortal = world.findEnteringConduit(orb.currentTier, orb.x, orb.y, orb.radius)
        if (enteringPortal != null) {
            orb.warpTimer = 0.55f
            orb.warpTargetTier = enteringPortal.toTier
            orb.warpTargetX = enteringPortal.targetX
            orb.warpTargetY = world.landingYForConduit(enteringPortal, orb.radius)
            familiar.cancelSwoopOnWarp(orb.warpTargetX, orb.warpTargetY)
            events.push(SimEventType.CONDUIT_WARP, orb.x, orb.y)
            return
        }

        // Upgrade claim (manual or auto)
        if (upgradeBar.cursorSlot > 0 && (claimPressed || input.autoClaimEnabled)) {
            when (val res = upgradeBar.claim(orb, familiar, presetMode)) {
                is ClaimOutcome.Activated -> {
                    if (res.bonusScore > 0) addScaledScore(res.bonusScore)
                    floatingTexts.spawn(orb.currentTier.index, orb.x, orb.y + 26f, res.slot.shortLabel, 0.96f, 0.75f, 0.16f)
                    events.push(SimEventType.UPGRADE_CLAIM, orb.x, orb.y)
                }
                ClaimOutcome.Empty -> Unit
            }
        }

        // Smart Blast trigger
        if (blastPressed && orb.smartBlastCharges > 0) {
            triggerSmartBlast()
            if (phase != GamePhase.PLAYING) return
        }

        // Familiar Swoop & physics (Alembic retains 100% left-stick control)
        if (swoopTapped && familiar.active) {
            if (FamiliarPhysics.triggerSwoop(familiar, orb, director.droplets, director.pickups)) {
                events.push(SimEventType.FAMILIAR_SWOOP, familiar.x, familiar.y)
            }
        }
        FamiliarPhysics.step(
            familiar = familiar,
            orb = orb,
            layer = currentLayer,
            droplets = director.droplets,
            sealsMask = sealsMask,
            tetherActive = input.tetherActive,
            tetherDeltaX = tetherDeltaX,
            tetherDeltaY = tetherDeltaY,
            dt = dt,
        )

        // Shooting
        val wantsFire = input.autoFireEnabled || input.fireHeld
        if (wantsFire && orb.fireCooldown <= 0f) {
            firePlayerWeapons()
        }

        // Step world entities
        director.step(world, crucible, orb, dt, events)
        crucible.stepShockwave(dt)

        // Collisions
        resolveProjectileCollisions()
        if (phase != GamePhase.PLAYING) return
        resolveDropletCatching()
        resolvePickupCollection()
        resolveOrbHazards()

        particles.step(dt)
        floatingTexts.step(dt)

        // Crucible completion / Realm 8 Boss check
        if (worldRepaintDelayTimer > 0f) {
            worldRepaintDelayTimer -= dt
            if (worldRepaintDelayTimer <= 0f) {
                enterPostCrucibleState()
            }
        }
    }

    private fun stepBonusWave(
        dt: Float,
        input: SimInput,
        swoopTapped: Boolean,
        tetherDeltaX: Float,
        tetherDeltaY: Float,
    ) {
        bonusWaveTimer -= dt
        val currentLayer = world.layerFor(orb.currentTier)
        OrbPhysics.step(orb, currentLayer, presetMode, input.moveX, input.moveY, dt)

        if (swoopTapped && familiar.active) {
            if (FamiliarPhysics.triggerSwoop(familiar, orb, director.droplets, director.pickups)) {
                events.push(SimEventType.FAMILIAR_SWOOP, familiar.x, familiar.y)
            }
        }
        FamiliarPhysics.step(
            familiar = familiar,
            orb = orb,
            layer = currentLayer,
            droplets = director.droplets,
            sealsMask = sealsMask,
            tetherActive = input.tetherActive,
            tetherDeltaX = tetherDeltaX,
            tetherDeltaY = tetherDeltaY,
            dt = dt,
        )

        // Spawn rainbow pigment comets cleanly around the arena
        bonusSpawnCooldown -= dt
        if (bonusSpawnCooldown <= 0f && bonusWaveTimer > 1.2f) {
            bonusSpawnCooldown = 0.34f
            val colors = PigmentColor.entries
            val c = colors[bonusSpawnedCount % colors.size]
            val sx = SectorWorld.wrapX(orb.x + rng.nextRange(-260f, 260f))
            val sy = currentLayer.ceilY(sx) - 24f
            if (director.droplets.spawn(orb.currentTier, c, sx, sy, rng.nextRange(-45f, 45f), -30f, isBonusComet = true)) {
                bonusSpawnedCount++
            }
        }

        // Update droplets during bonus wave
        for (i in 0 until director.droplets.capacity) {
            val d = director.droplets.items[i]
            if (!d.active) continue
            d.vy -= 140f * dt
            d.x = SectorWorld.wrapX(d.x + d.vx * dt)
            d.y += d.vy * dt
            if (d.y <= currentLayer.floorY(d.x) + 8f) {
                d.active = false
            }
        }

        // In Bonus Wave, both Tincta and Alembic catch rainbow comets for forgiving fun
        for (i in 0 until director.droplets.capacity) {
            val d = director.droplets.items[i]
            if (!d.active || d.tier != orb.currentTier) continue
            val caughtByFam = familiar.active && hypot(SectorWorld.wrapDeltaX(familiar.x, d.x), d.y - familiar.y) <= familiar.catchRadius + 16f
            val caughtByOrb = hypot(SectorWorld.wrapDeltaX(orb.x, d.x), d.y - orb.y) <= orb.radius + 14f
            if (caughtByFam || caughtByOrb) {
                d.active = false
                bonusCaughtCount++
                val pts = addScaledScore(180)
                spawnSplashParticles(d.tier.index, d.x, d.y, d.color, 6)
                floatingTexts.spawn(d.tier.index, d.x, d.y + 12f, "+$pts", 0.2f, 0.9f, 0.95f)
                events.push(SimEventType.DROPLET_CATCH, d.x, d.y, scalar = 0.9f, color = d.color)
            }
        }

        particles.step(dt)
        floatingTexts.step(dt)

        if (bonusWaveTimer <= 0f) {
            val harvestRatio = if (bonusSpawnedCount > 0) bonusCaughtCount.toFloat() / bonusSpawnedCount.toFloat() else 0f
            if (harvestRatio >= 0.80f && !bonusExtraLifeAwarded) {
                bonusExtraLifeAwarded = true
                orb.maxIntegrity = min(6, orb.maxIntegrity + 1)
                orb.integrity = min(orb.maxIntegrity, orb.integrity + 1)
                events.push(SimEventType.BONUS_LIFE, orb.x, orb.y)
            }
            offeredSeals = RealmCatalog.pickThreeSeals(sealsMask, rng)
            phase = GamePhase.SANCTUARY_LAB
        }
    }

    private fun firePlayerWeapons() {
        val dir = if (orb.facingDir >= 0f) 1f else -1f
        val baseInterval = if (orb.twinLevel >= 1) 0.154f else 0.21f
        orb.fireCooldown = baseInterval

        val speed = 640f
        if (orb.sprayOwner == SprayOwner.ORB) {
            spawnFiveWaySpray(orb.currentTier, orb.x + dir * 16f, orb.y, dir, speed)
            events.push(SimEventType.SPREAD_SPRAY, orb.x, orb.y)
        } else if (orb.twinLevel >= 1) {
            director.projectiles.spawn(true, orb.currentTier, orb.x + dir * 16f, orb.y + 9f, dir * speed, 0f, damage = 1)
            director.projectiles.spawn(true, orb.currentTier, orb.x + dir * 16f, orb.y - 9f, dir * speed, 0f, damage = 1)
            events.push(SimEventType.LASER_PULSE, orb.x, orb.y)
        } else {
            director.projectiles.spawn(true, orb.currentTier, orb.x + dir * 16f, orb.y, dir * speed, 0f, damage = 1)
            events.push(SimEventType.LASER_PULSE, orb.x, orb.y)
        }

        // Level 2 Twin adds Vertical Supa-Beams
        if (orb.twinLevel >= 2) {
            director.projectiles.spawn(true, orb.currentTier, orb.x, orb.y + 14f, 0f, 540f, damage = 1, isVerticalSupa = true, r = 0.96f, g = 0.75f, b = 0.16f)
            director.projectiles.spawn(true, orb.currentTier, orb.x, orb.y - 14f, 0f, -540f, damage = 1, isVerticalSupa = true, r = 0.96f, g = 0.75f, b = 0.16f)
        }

        // Familiar mirrored firing if armed (Twin >= 1 or Familiar Tier >= 3 or Spray on Familiar)
        if (familiar.active && (orb.twinLevel >= 1 || familiar.tier >= 3 || orb.sprayOwner == SprayOwner.FAMILIAR)) {
            if (orb.sprayOwner == SprayOwner.FAMILIAR) {
                spawnFiveWaySpray(orb.currentTier, familiar.x + dir * 12f, familiar.y, dir, speed * 0.92f)
            } else if (familiar.tier >= 3) {
                director.projectiles.spawn(true, orb.currentTier, familiar.x + dir * 12f, familiar.y + 6f, dir * speed, 0f, damage = 1, r = 0.2f, g = 0.9f, b = 0.65f)
                director.projectiles.spawn(true, orb.currentTier, familiar.x + dir * 12f, familiar.y - 6f, dir * speed, 0f, damage = 1, r = 0.2f, g = 0.9f, b = 0.65f)
            } else {
                director.projectiles.spawn(true, orb.currentTier, familiar.x + dir * 12f, familiar.y, dir * speed, 0f, damage = 1, r = 0.2f, g = 0.9f, b = 0.65f)
            }
        }
    }

    private fun spawnFiveWaySpray(tier: SectorTier, x: Float, y: Float, dir: Float, speed: Float) {
        val anglesDeg = floatArrayOf(-24f, -12f, 0f, 12f, 24f)
        for (deg in anglesDeg) {
            val rad = deg * (PI.toFloat() / 180f)
            val vx = cos(rad) * speed * dir
            val vy = sin(rad) * speed
            director.projectiles.spawn(true, tier, x, y, vx, vy, damage = 1, r = 0.98f, g = 0.72f, b = 0.14f)
        }
    }

    private fun triggerSmartBlast() {
        orb.smartBlastCharges = max(0, orb.smartBlastCharges - 1)
        smartBlastWaveTimer = 0.65f
        smartBlastOriginX = orb.x
        smartBlastOriginY = orb.y
        director.prismMirageTimer = 0f // Purges Prism Mirage distortion

        // Clear enemy projectiles in tier & damage all enemies within 480u
        for (i in 0 until director.projectiles.capacity) {
            val p = director.projectiles.items[i]
            if (p.active && !p.fromPlayer && p.tier == orb.currentTier) {
                p.active = false
            }
        }
        for (i in 0 until director.enemies.capacity) {
            val e = director.enemies.items[i]
            if (!e.active || e.tier != orb.currentTier) continue
            val dist = hypot(SectorWorld.wrapDeltaX(orb.x, e.x), e.y - orb.y)
            if (dist <= 520f) {
                damageEnemy(e, 4)
            }
        }
        if (director.boss.active && director.boss.tier == orb.currentTier) {
            damageBossCore(5)
        }
        events.push(SimEventType.SMART_BLAST, orb.x, orb.y)
    }

    private fun resolveProjectileCollisions() {
        for (pi in 0 until director.projectiles.capacity) {
            val p = director.projectiles.items[pi]
            if (!p.active || !p.fromPlayer) continue

            // Check enemy collisions
            var consumed = false
            for (ei in 0 until director.enemies.capacity) {
                val e = director.enemies.items[ei]
                if (!e.active || e.tier != p.tier) continue
                val dx = SectorWorld.wrapDeltaX(p.x, e.x)
                val dy = p.y - e.y
                val hitR = p.radius + e.kind.radius
                if (dx * dx + dy * dy <= hitR * hitR) {
                    p.active = false
                    consumed = true
                    damageEnemy(e, p.damage)
                    break
                }
            }
            if (consumed) continue

            // Check Malakor boss collisions
            val boss = director.boss
            if (boss.active && boss.tier == p.tier) {
                // Orbiting RGB nodes
                for (n in 0..2) {
                    if (boss.nodeHp[n] <= 0) continue
                    val nx = boss.nodeX(n)
                    val ny = boss.nodeY(n)
                    val dx = SectorWorld.wrapDeltaX(p.x, nx)
                    val dy = p.y - ny
                    if (dx * dx + dy * dy <= (p.radius + 18f) * (p.radius + 18f)) {
                        p.active = false
                        boss.nodeHp[n] = max(0, boss.nodeHp[n] - p.damage)
                        spawnSplashParticles(boss.tier.index, nx, ny, boss.nodeColors[n], 5)
                        consumed = true
                        break
                    }
                }
                if (consumed) continue

                val bdx = SectorWorld.wrapDeltaX(p.x, boss.x)
                val bdy = p.y - boss.y
                if (bdx * bdx + bdy * bdy <= (p.radius + EnemyKind.MALAKOR_ARCHON.radius) * (p.radius + EnemyKind.MALAKOR_ARCHON.radius)) {
                    p.active = false
                    val coreDmg = if (boss.activeNodeCount() == 0 || boss.phase == BossPhase.CHROMATIC_CORE_EXPOSURE) p.damage * 2 else 1
                    damageBossCore(coreDmg)
                }
            }
        }
    }

    private fun damageEnemy(e: EnemyEntity, dmg: Int) {
        e.hp -= dmg
        e.hitFlashTimer = 0.14f
        if (e.kind == EnemyKind.PIGMENT_SPHERE) {
            if (e.hp > 0) {
                // Burst 1 droplet on hit too for responsive feedback
                director.droplets.spawn(
                    e.tier,
                    e.pigmentColor,
                    e.x,
                    e.y,
                    rng.nextRange(-65f, 65f),
                    75f,
                )
            } else {
                e.active = false
                val pts = addScaledScore(e.kind.points)
                floatingTexts.spawn(e.tier.index, e.x, e.y + 18f, "+$pts", 1f, 1f, 1f)
                spawnSplashParticles(e.tier.index, e.x, e.y, e.pigmentColor, 10)
                events.push(SimEventType.PAINT_SPLASH, e.x, e.y, color = e.pigmentColor)
                for (k in 0..2) {
                    director.droplets.spawn(
                        e.tier,
                        e.pigmentColor,
                        e.x + (k - 1) * 14f,
                        e.y,
                        (k - 1) * 58f + rng.nextRange(-20f, 20f),
                        85f + k * 14f,
                    )
                }
            }
            return
        }

        if (e.hp <= 0) {
            e.active = false
            val pts = addScaledScore(e.kind.points)
            floatingTexts.spawn(e.tier.index, e.x, e.y + 16f, "+$pts", 0.96f, 0.78f, 0.25f)
            spawnSplashParticles(e.tier.index, e.x, e.y, null, 7)

            if (e.dropsPrismGuaranteed) {
                director.pickups.spawnPrism(e.tier, e.x, e.y, doubleValue = e.doublePrism)
            } else if (world.realm.id >= 4 && rng.nextBoolean(0.16f)) {
                val anomaly = AnomalyKind.entries[rng.nextInt(AnomalyKind.entries.size)]
                director.pickups.spawnAnomaly(e.tier, e.x, e.y, anomaly)
            } else if (e.kind == EnemyKind.RIFT_WARDEN || rng.nextBoolean(0.28f)) {
                director.pickups.spawnPrism(e.tier, e.x, e.y)
            }
        }
    }

    private fun damageBossCore(dmg: Int) {
        val boss = director.boss
        if (!boss.active) return
        boss.hp = max(0, boss.hp - dmg)
        spawnSplashParticles(boss.tier.index, boss.x, boss.y, null, 4)
        if (boss.hp <= 0) {
            boss.active = false
            director.projectiles.clear()
            val pts = addScaledScore(EnemyKind.MALAKOR_ARCHON.points)
            floatingTexts.spawn(boss.tier.index, boss.x, boss.y + 30f, "+$pts", 0.2f, 0.95f, 0.7f, life = 1.4f)
            events.push(SimEventType.BOSS_DEFEATED, boss.x, boss.y)
            events.push(SimEventType.WORLD_REPAINT, boss.x, boss.y)
            if (gameMode == GameMode.TIME_ATTACK_REALM) {
                lastEarnedMedal = RealmCatalog.medalForRealm(currentRealmIndex, realmElapsedMs)
                phase = GamePhase.LEVEL_COMPLETE
            } else {
                phase = GamePhase.CAMPAIGN_VICTORY
            }
        }
    }

    private fun resolveDropletCatching() {
        // Honoring Wizball: ONLY Tincta catches falling RGB droplets during normal gameplay!
        if (!familiar.active) return
        val catchR = familiar.catchRadius
        for (i in 0 until director.droplets.capacity) {
            val d = director.droplets.items[i]
            if (!d.active || d.tier != orb.currentTier) continue
            val dx = SectorWorld.wrapDeltaX(familiar.x, d.x)
            val dy = d.y - familiar.y
            if (dx * dx + dy * dy <= (catchR + 10f) * (catchR + 10f)) {
                d.active = false
                val res = crucible.collectDroplet(d.color)
                val pts = addScaledScore(res.baseScore)
                if (res.blastChargeFraction > 0f) {
                    orb.addBlastFraction(res.blastChargeFraction)
                    floatingTexts.spawn(d.tier.index, d.x, d.y + 14f, "OVERFLOW +$pts", 0.96f, 0.75f, 0.16f)
                } else {
                    floatingTexts.spawn(d.tier.index, d.x, d.y + 14f, "+$pts", 0.2f, 0.88f, 0.96f)
                }
                spawnSplashParticles(d.tier.index, d.x, d.y, d.color, 6)
                events.push(SimEventType.DROPLET_CATCH, d.x, d.y, scalar = crucible.overallReveal, color = d.color)
                events.push(SimEventType.CAULDRON_BUBBLE, d.x, d.y, scalar = crucible.overallReveal)

                if (res.completedCrucibleNow) {
                    onCrucibleCompleted()
                }
            }
        }
    }

    private fun onCrucibleCompleted() {
        events.push(SimEventType.WORLD_REPAINT, orb.x, orb.y)
        if (currentRealmIndex == 8 && !director.boss.active) {
            // Realm 8 spawns Malakor, the Null-Archon!
            director.boss.spawn(orb.currentTier, orb.x)
            floatingTexts.spawn(orb.currentTier.index, orb.x, orb.y + 42f, "MALAKOR DESCENDS!", 0.98f, 0.44f, 0.52f, life = 1.5f)
            events.push(SimEventType.BOSS_PHASE_SHIFT, director.boss.x, director.boss.y)
        } else {
            worldRepaintDelayTimer = 1.15f
        }
    }

    private fun enterPostCrucibleState() {
        when (gameMode) {
            GameMode.TIME_ATTACK_REALM -> {
                lastEarnedMedal = RealmCatalog.medalForRealm(currentRealmIndex, realmElapsedMs)
                phase = GamePhase.LEVEL_COMPLETE
            }
            GameMode.TIME_ATTACK_SPRINT -> {
                if (currentRealmIndex >= sprintEndRealm) {
                    lastEarnedMedal = RealmCatalog.medalForSprint(runElapsedMs)
                    phase = GamePhase.LEVEL_COMPLETE
                } else {
                    val nextId = currentRealmIndex + 1
                    loadRealm(nextId, DeterministicRng.DEFAULT_SEED + nextId * 31337L, resetOrb = false)
                }
            }
            GameMode.CAMPAIGN -> {
                startBonusWave()
            }
        }
    }

    private fun startBonusWave() {
        phase = GamePhase.BONUS_WAVE
        bonusWaveTimer = 20f
        bonusSpawnedCount = 0
        bonusCaughtCount = 0
        bonusExtraLifeAwarded = false
        bonusSpawnCooldown = 0.2f
        director.enemies.clear()
        director.projectiles.clear()
        director.droplets.clear()
        director.pickups.clear()
    }

    private fun resolvePickupCollection() {
        for (i in 0 until director.pickups.capacity) {
            val p = director.pickups.items[i]
            if (!p.active || p.tier != orb.currentTier) continue
            val orbHit = hypot(SectorWorld.wrapDeltaX(orb.x, p.x), p.y - orb.y) <= orb.radius + 18f
            val famHit = familiar.active && hypot(SectorWorld.wrapDeltaX(familiar.x, p.x), p.y - familiar.y) <= familiar.catchRadius + 16f
            if (!orbHit && !famHit) continue

            p.active = false
            when (p.kind) {
                PickupKind.PRISM_TOKEN -> {
                    upgradeBar.stepCursor()
                    if (p.doubleValue) upgradeBar.stepCursor()
                    val pts = addScaledScore(if (p.doubleValue) 300 else 150)
                    floatingTexts.spawn(p.tier.index, p.x, p.y + 14f, "+$pts PRISM", 0.2f, 0.9f, 0.7f)
                    events.push(SimEventType.PRISM_PICKUP, p.x, p.y)
                }
                PickupKind.ANOMALY_DROP -> {
                    applyAnomaly(p.anomalyKind, p.x, p.y)
                }
            }
        }
    }

    fun applyAnomaly(kind: AnomalyKind, x: Float = orb.x, y: Float = orb.y) {
        floatingTexts.spawn(orb.currentTier.index, x, y + 22f, kind.label, 0.9f, 0.7f, 1f, life = 1.2f)
        events.push(SimEventType.ANOMALY_TRIGGER, x, y)
        when (kind) {
            AnomalyKind.PURE_PEARL -> {
                orb.maxIntegrity = min(6, orb.maxIntegrity + 1)
                orb.integrity = min(orb.maxIntegrity, orb.integrity + 1)
                events.push(SimEventType.BONUS_LIFE, x, y)
            }
            AnomalyKind.VOID_INK -> {
                director.voidInkTimer = 5.0f
            }
            AnomalyKind.PRISM_MIRAGE -> {
                director.prismMirageTimer = 6.0f
            }
            AnomalyKind.RIFT_SURGE -> {
                director.spawnRiftSurgeWing(orb.currentTier, orb.x)
            }
            AnomalyKind.STARLIGHT_ELIXIR -> {
                familiar.astralHaloTimer = 12.0f
                if (!familiar.active) {
                    orb.familiarTier = 1
                    familiar.activate(1, orb.x, orb.y)
                }
            }
        }
    }

    private fun resolveOrbHazards() {
        if (orb.invulnTimer > 0f) return

        // Enemy bullets
        for (i in 0 until director.projectiles.capacity) {
            val p = director.projectiles.items[i]
            if (!p.active || p.fromPlayer || p.tier != orb.currentTier) continue
            val dx = SectorWorld.wrapDeltaX(orb.x, p.x)
            val dy = p.y - orb.y
            val r = orb.radius + p.radius
            if (dx * dx + dy * dy <= r * r) {
                p.active = false
                handleOrbDamage()
                return
            }
        }

        // Enemy body collisions (Pigment Spheres are immune to accidental collision damage in Modern Touch)
        for (i in 0 until director.enemies.capacity) {
            val e = director.enemies.items[i]
            if (!e.active || e.tier != orb.currentTier) continue
            if (e.kind == EnemyKind.PIGMENT_SPHERE && presetMode == PresetMode.MODERN_TOUCH) continue
            val dx = SectorWorld.wrapDeltaX(orb.x, e.x)
            val dy = e.y - orb.y
            val r = orb.radius + e.kind.radius - 3f
            if (dx * dx + dy * dy <= r * r) {
                if (e.kind != EnemyKind.PIGMENT_SPHERE) {
                    e.active = false
                }
                handleOrbDamage()
                return
            }
        }
    }

    private fun handleOrbDamage() {
        if (orb.shieldHits > 0) {
            orb.shieldHits -= 1
            orb.invulnTimer = 0.7f
            orb.hitFlashTimer = 0.25f
            events.push(SimEventType.ORB_HIT, orb.x, orb.y, scalar = 0.5f)
            return
        }

        orb.integrity -= 1
        events.push(SimEventType.ORB_HIT, orb.x, orb.y, scalar = 1.0f)
        if (orb.integrity <= 0) {
            orb.integrity = 0
            phase = GamePhase.GAME_OVER
            driver.reset()
        } else {
            orb.resetAfterHit(presetMode, sealsMask)
            if (presetMode == PresetMode.CLASSIC_BOUNCE && orb.familiarTier == 0) {
                familiar.active = false
            }
        }
    }

    private fun addScaledScore(basePoints: Int): Int {
        val scaled = (basePoints * presetMode.scoreMultiplier).toInt()
        score += scaled
        if (score > highScore) highScore = score
        return scaled
    }

    private fun spawnSplashParticles(tierIdx: Int, x: Float, y: Float, color: PigmentColor?, count: Int) {
        val (r, g, b) = when (color) {
            PigmentColor.RED -> Triple(0.96f, 0.28f, 0.34f)
            PigmentColor.GREEN -> Triple(0.22f, 0.88f, 0.56f)
            PigmentColor.BLUE -> Triple(0.25f, 0.65f, 0.98f)
            null -> Triple(0.96f, 0.78f, 0.24f)
        }
        for (i in 0 until count) {
            val angle = rng.nextRange(0f, 2f * PI.toFloat())
            val spd = rng.nextRange(45f, 165f)
            particles.spawn(
                tierIndex = tierIdx,
                x = x,
                y = y,
                vx = cos(angle) * spd,
                vy = sin(angle) * spd + 35f,
                life = rng.nextRange(0.25f, 0.55f),
                size = rng.nextRange(3f, 6f),
                r = r,
                g = g,
                b = b,
            )
        }
    }
}
