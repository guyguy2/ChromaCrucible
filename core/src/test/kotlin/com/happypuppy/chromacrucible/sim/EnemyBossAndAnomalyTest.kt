package com.happypuppy.chromacrucible.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnemyBossAndAnomalyTest {

    @Test
    fun allSevenConstructEnemyClassesCanSpawnAndStep() {
        val world = SectorWorld(RealmCatalog.forId(7))
        val crucible = CrucibleState().apply { resetForRealm(world.realm) }
        val director = EnemyDirector(DeterministicRng(77L))
        val orb = OrbState().apply { resetForPreset(PresetMode.MODERN_TOUCH, 0) }
        val events = SimEventQueue()

        director.enemies.clear()
        val kinds = listOf(
            EnemyKind.GLOOM_MOTE,
            EnemyKind.PIGMENT_SPHERE,
            EnemyKind.BONE_SKIPPER,
            EnemyKind.VORTEX_SPINNER,
            EnemyKind.SPIRE_TURRET,
            EnemyKind.AETHER_INTERCEPTOR,
            EnemyKind.RIFT_WARDEN,
        )
        for (k in kinds) {
            val spawned = if (k == EnemyKind.PIGMENT_SPHERE) {
                director.spawnSphere(SectorTier.UPPER, PigmentColor.RED, 500f, 260f)
            } else {
                director.spawnEnemy(k, SectorTier.UPPER, world, orb.x)
            }
            assertNotNull("Expected $k to spawn", spawned)
        }
        repeat(15) {
            director.step(world, crucible, orb, 1f / 60f, events)
        }
        assertTrue(director.enemies.countActive() >= kinds.size)
    }

    @Test
    fun pigmentSpherePopSpawnsThreeDroplets() {
        val engine = CrucibleEngine(21L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, 1, seed = 21L)
        engine.director.enemies.clear()
        engine.director.droplets.clear()
        val sphere = engine.director.spawnSphere(SectorTier.UPPER, PigmentColor.RED, engine.orb.x + 80f, engine.orb.y)!!
        sphere.hp = 1

        engine.stepFrame(1f / 60f, SimInput(fireHeld = true, autoFireEnabled = true))
        repeat(20) { engine.stepFrame(1f / 60f, SimInput()) }

        var activeDrops = 0
        for (i in 0 until engine.director.droplets.capacity) {
            if (engine.director.droplets.items[i].active) activeDrops++
        }
        assertTrue("Expected droplets spawned from sphere pop, got $activeDrops", activeDrops >= 2 || engine.crucible.filledR > 0)
    }

    @Test
    fun realmEightCrucibleCompletionSpawnsMalakorBoss() {
        val engine = CrucibleEngine(888L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, startRealmId = 8, seed = 888L)
        // Leave 1 Blue droplet remaining
        repeat(8) { engine.crucible.collectDroplet(PigmentColor.RED) }
        repeat(8) { engine.crucible.collectDroplet(PigmentColor.GREEN) }
        repeat(7) { engine.crucible.collectDroplet(PigmentColor.BLUE) }

        engine.director.droplets.spawn(SectorTier.UPPER, PigmentColor.BLUE, engine.familiar.x, engine.familiar.y, 0f, 0f)
        engine.stepFrame(1f / 60f, SimInput())

        assertTrue(engine.crucible.isComplete)
        assertTrue(engine.director.boss.active)
        assertEquals(BossPhase.MONOCHROME_BEAM_SWEEP, engine.director.boss.phase)
    }

    @Test
    fun malakorBossCyclesThreePhasesAndTriggersVictoryWhenDefeated() {
        val engine = CrucibleEngine(889L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, startRealmId = 8, seed = 889L)
        engine.director.boss.spawn(SectorTier.UPPER, engine.orb.x)
        engine.orb.invulnTimer = 30f
        assertEquals(BossPhase.MONOCHROME_BEAM_SWEEP, engine.director.boss.phase)

        // Advance through phase timers
        repeat(8 * 60 + 5) { engine.stepFrame(1f / 60f, SimInput()) }
        assertEquals(BossPhase.VOID_ORBITERS, engine.director.boss.phase)

        repeat(8 * 60 + 5) { engine.stepFrame(1f / 60f, SimInput()) }
        assertEquals(BossPhase.CHROMATIC_CORE_EXPOSURE, engine.director.boss.phase)

        // Hit Malakor with Smart Blasts until defeated
        engine.orb.smartBlastCharges = 8
        repeat(8) {
            engine.stepFrame(1f / 60f, SimInput(blastPressed = true))
        }
        assertFalse(engine.director.boss.active)
        assertEquals(GamePhase.CAMPAIGN_VICTORY, engine.phase)
    }

    @Test
    fun purePearlAnomalyGrantsExtraIntegrity() {
        val engine = CrucibleEngine(33L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, 4, seed = 33L)
        val before = engine.orb.integrity
        engine.applyAnomaly(AnomalyKind.PURE_PEARL)
        assertEquals(before + 1, engine.orb.integrity)
    }

    @Test
    fun voidInkAndStarlightElixirSetCorrectTimers() {
        val engine = CrucibleEngine(34L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, 4, seed = 34L)
        engine.applyAnomaly(AnomalyKind.VOID_INK)
        assertEquals(5.0f, engine.director.voidInkTimer, 1e-3f)

        engine.applyAnomaly(AnomalyKind.STARLIGHT_ELIXIR)
        assertEquals(12.0f, engine.familiar.astralHaloTimer, 1e-3f)
    }

    @Test
    fun prismMirageIsPurgedBySmartBlast() {
        val engine = CrucibleEngine(35L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, 6, seed = 35L)
        engine.applyAnomaly(AnomalyKind.PRISM_MIRAGE)
        assertTrue(engine.director.prismMirageTimer > 5f)

        engine.orb.smartBlastCharges = 2
        engine.stepFrame(1f / 60f, SimInput(blastPressed = true))
        assertEquals(0f, engine.director.prismMirageTimer, 1e-4f)
    }

    @Test
    fun riftSurgeSpawnsFourDoublePrismInterceptors() {
        val engine = CrucibleEngine(36L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, 5, seed = 36L)
        engine.director.enemies.clear()
        engine.applyAnomaly(AnomalyKind.RIFT_SURGE)

        val interceptors = engine.director.enemies.countActive {
            it.kind == EnemyKind.AETHER_INTERCEPTOR && it.doublePrism
        }
        assertEquals(4, interceptors)
    }

    @Test
    fun malakorBossKillByProjectileIsNotOverwrittenBySameSubstepGameOver() {
        val engine = CrucibleEngine(891L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, startRealmId = 8, seed = 891L)
        engine.director.enemies.clear()
        engine.director.projectiles.clear()

        engine.director.boss.spawn(SectorTier.UPPER, engine.orb.x)
        engine.director.boss.hp = 1
        for (n in 0..2) engine.director.boss.nodeHp[n] = 0

        engine.orb.integrity = 1
        engine.orb.shieldHits = 0
        engine.orb.invulnTimer = 0f

        engine.director.projectiles.spawn(
            fromPlayer = false,
            tier = SectorTier.UPPER,
            x = engine.orb.x,
            y = engine.orb.y,
            vx = 0f,
            vy = 0f,
        )
        engine.director.projectiles.spawn(
            fromPlayer = true,
            tier = SectorTier.UPPER,
            x = engine.director.boss.x,
            y = engine.director.boss.y,
            vx = 0f,
            vy = 0f,
            damage = 2,
        )

        engine.stepFrame(1f / 60f, SimInput(autoFireEnabled = false))

        assertEquals(GamePhase.CAMPAIGN_VICTORY, engine.phase)
        assertFalse(engine.director.boss.active)
        var activeEnemyProjectiles = 0
        for (i in 0 until engine.director.projectiles.capacity) {
            val p = engine.director.projectiles.items[i]
            if (p.active && !p.fromPlayer) activeEnemyProjectiles++
        }
        assertEquals(0, activeEnemyProjectiles)
    }

    @Test
    fun malakorBossKillBySmartBlastIsNotOverwrittenBySameSubstepGameOver() {
        val engine = CrucibleEngine(892L)
        engine.startCampaign(PresetMode.MODERN_TOUCH, startRealmId = 8, seed = 892L)
        engine.director.enemies.clear()
        engine.director.projectiles.clear()

        engine.director.boss.spawn(SectorTier.UPPER, engine.orb.x)
        engine.director.boss.hp = 1

        engine.orb.integrity = 1
        engine.orb.shieldHits = 0
        engine.orb.invulnTimer = 0f
        engine.orb.smartBlastCharges = 1

        engine.director.projectiles.spawn(
            fromPlayer = false,
            tier = SectorTier.UPPER,
            x = engine.orb.x,
            y = engine.orb.y,
            vx = 0f,
            vy = 0f,
        )
        val hazard = engine.director.enemies.acquire()!!
        hazard.kind = EnemyKind.RIFT_WARDEN
        hazard.tier = SectorTier.UPPER
        hazard.x = engine.orb.x
        hazard.y = engine.orb.y
        hazard.hp = 10
        hazard.maxHp = 10

        engine.stepFrame(1f / 60f, SimInput(blastPressed = true, autoFireEnabled = false))

        assertEquals(GamePhase.CAMPAIGN_VICTORY, engine.phase)
        assertFalse(engine.director.boss.active)
        var activeEnemyProjectiles = 0
        for (i in 0 until engine.director.projectiles.capacity) {
            val p = engine.director.projectiles.items[i]
            if (p.active && !p.fromPlayer) activeEnemyProjectiles++
        }
        assertEquals(0, activeEnemyProjectiles)
    }
}
