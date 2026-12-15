package com.happypuppy.chromacrucible.sim

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

class EnemyEntity(
    var active: Boolean = false,
    var id: Int = 0,
    var kind: EnemyKind = EnemyKind.GLOOM_MOTE,
    var tier: SectorTier = SectorTier.UPPER,
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var hp: Int = 1,
    var maxHp: Int = 1,
    var pigmentColor: PigmentColor = PigmentColor.RED,
    var phaseTimer: Float = 0f,
    var fireTimer: Float = 0f,
    var dropsPrismGuaranteed: Boolean = false,
    var doublePrism: Boolean = false,
    var hitFlashTimer: Float = 0f,
)

class DropletEntity(
    var active: Boolean = false,
    var tier: SectorTier = SectorTier.UPPER,
    var color: PigmentColor = PigmentColor.RED,
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var lifeTimer: Float = 5.5f,
    var isBonusComet: Boolean = false,
)

class ProjectileEntity(
    var active: Boolean = false,
    var fromPlayer: Boolean = true,
    var tier: SectorTier = SectorTier.UPPER,
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var lifeTimer: Float = 1.6f,
    var damage: Int = 1,
    var radius: Float = 6f,
    var isVerticalSupa: Boolean = false,
    var r: Float = 0.13f,
    var g: Float = 0.83f,
    var b: Float = 0.93f,
)

enum class PickupKind {
    PRISM_TOKEN,
    ANOMALY_DROP,
}

class PickupEntity(
    var active: Boolean = false,
    var kind: PickupKind = PickupKind.PRISM_TOKEN,
    var anomalyKind: AnomalyKind = AnomalyKind.PURE_PEARL,
    var tier: SectorTier = SectorTier.UPPER,
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var lifeTimer: Float = 14f,
    var doubleValue: Boolean = false,
)

class EnemyPool(val capacity: Int = 28) {
    val items = Array(capacity) { EnemyEntity() }
    private var nextId = 1

    fun clear() {
        for (i in 0 until capacity) items[i].active = false
    }

    fun countActive(predicate: (EnemyEntity) -> Boolean = { true }): Int {
        var c = 0
        for (i in 0 until capacity) {
            val e = items[i]
            if (e.active && predicate(e)) c++
        }
        return c
    }

    fun acquire(): EnemyEntity? {
        for (i in 0 until capacity) {
            if (!items[i].active) {
                val e = items[i]
                e.active = true
                e.id = nextId++
                e.hitFlashTimer = 0f
                e.dropsPrismGuaranteed = false
                e.doublePrism = false
                return e
            }
        }
        return null
    }
}

class DropletPool(val capacity: Int = 36) {
    val items = Array(capacity) { DropletEntity() }

    fun clear() {
        for (i in 0 until capacity) items[i].active = false
    }

    fun spawn(
        tier: SectorTier,
        color: PigmentColor,
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        isBonusComet: Boolean = false,
    ): Boolean {
        for (i in 0 until capacity) {
            if (!items[i].active) {
                val d = items[i]
                d.active = true
                d.tier = tier
                d.color = color
                d.x = SectorWorld.wrapX(x)
                d.y = y
                d.vx = vx
                d.vy = vy
                d.lifeTimer = 5.5f
                d.isBonusComet = isBonusComet
                return true
            }
        }
        return false
    }
}

class ProjectilePool(val capacity: Int = 72) {
    val items = Array(capacity) { ProjectileEntity() }

    fun clear() {
        for (i in 0 until capacity) items[i].active = false
    }

    fun spawn(
        fromPlayer: Boolean,
        tier: SectorTier,
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        damage: Int = 1,
        radius: Float = 6f,
        isVerticalSupa: Boolean = false,
        r: Float = 0.13f,
        g: Float = 0.83f,
        b: Float = 0.93f,
        lifeTimer: Float = 1.6f,
    ): Boolean {
        for (i in 0 until capacity) {
            if (!items[i].active) {
                val p = items[i]
                p.active = true
                p.fromPlayer = fromPlayer
                p.tier = tier
                p.x = SectorWorld.wrapX(x)
                p.y = y
                p.vx = vx
                p.vy = vy
                p.damage = damage
                p.radius = radius
                p.isVerticalSupa = isVerticalSupa
                p.r = r
                p.g = g
                p.b = b
                p.lifeTimer = lifeTimer
                return true
            }
        }
        return false
    }
}

class PickupPool(val capacity: Int = 16) {
    val items = Array(capacity) { PickupEntity() }

    fun clear() {
        for (i in 0 until capacity) items[i].active = false
    }

    fun spawnPrism(tier: SectorTier, x: Float, y: Float, doubleValue: Boolean = false): Boolean {
        for (i in 0 until capacity) {
            if (!items[i].active) {
                val p = items[i]
                p.active = true
                p.kind = PickupKind.PRISM_TOKEN
                p.tier = tier
                p.x = SectorWorld.wrapX(x)
                p.y = y
                p.vx = 0f
                p.vy = 32f
                p.lifeTimer = 14f
                p.doubleValue = doubleValue
                return true
            }
        }
        return false
    }

    fun spawnAnomaly(tier: SectorTier, x: Float, y: Float, anomaly: AnomalyKind): Boolean {
        for (i in 0 until capacity) {
            if (!items[i].active) {
                val p = items[i]
                p.active = true
                p.kind = PickupKind.ANOMALY_DROP
                p.anomalyKind = anomaly
                p.tier = tier
                p.x = SectorWorld.wrapX(x)
                p.y = y
                p.vx = 0f
                p.vy = 22f
                p.lifeTimer = 15f
                p.doubleValue = false
                return true
            }
        }
        return false
    }
}

class MalakorBossState {
    var active: Boolean = false
    var tier: SectorTier = SectorTier.UPPER
    var x: Float = 600f
    var y: Float = 280f
    var hp: Int = 36
    var maxHp: Int = 36
    var phase: BossPhase = BossPhase.NONE
    var phaseTimer: Float = 0f
    var fireTimer: Float = 1.2f
    var orbitAngle: Float = 0f
    val nodeHp = IntArray(3) { 3 }
    val nodeColors = arrayOf(PigmentColor.RED, PigmentColor.GREEN, PigmentColor.BLUE)

    fun reset() {
        active = false
        hp = 36
        maxHp = 36
        phase = BossPhase.NONE
        phaseTimer = 0f
        fireTimer = 1.2f
        orbitAngle = 0f
        for (i in 0..2) nodeHp[i] = 3
    }

    fun spawn(tier: SectorTier, orbX: Float) {
        active = true
        this.tier = tier
        x = SectorWorld.wrapX(orbX + 260f)
        y = 280f
        hp = 36
        maxHp = 36
        phase = BossPhase.MONOCHROME_BEAM_SWEEP
        phaseTimer = 8f
        fireTimer = 1.1f
        orbitAngle = 0f
        for (i in 0..2) nodeHp[i] = 3
    }

    fun activeNodeCount(): Int = nodeHp.count { it > 0 }

    fun nodeX(index: Int): Float = SectorWorld.wrapX(x + cos(orbitAngle + index * (2f * PI.toFloat() / 3f)) * 86f)
    fun nodeY(index: Int): Float = y + sin(orbitAngle + index * (2f * PI.toFloat() / 3f)) * 86f
}

class EnemyDirector(private val rng: DeterministicRng) {
    val enemies = EnemyPool(28)
    val droplets = DropletPool(36)
    val projectiles = ProjectilePool(72)
    val pickups = PickupPool(16)
    val boss = MalakorBossState()

    var voidInkTimer: Float = 0f
    var prismMirageTimer: Float = 0f
    var riftSurgeTimer: Float = 0f

    private var waveSpawnCooldown: Float = 0f
    private var sphereRespawnCooldown: Float = 0f
    private var prismDroneWavesRemaining: Int = 3

    fun resetForRealm(world: SectorWorld, orbX: Float) {
        enemies.clear()
        droplets.clear()
        projectiles.clear()
        pickups.clear()
        boss.reset()
        voidInkTimer = 0f
        prismMirageTimer = 0f
        riftSurgeTimer = 0f
        waveSpawnCooldown = 1.4f
        sphereRespawnCooldown = 2.0f
        prismDroneWavesRemaining = 3

        // Seed Pigment Spheres across all tiers according to Realm recipe
        for (layer in world.layers) {
            seedSpheresForLayer(layer, 3)
        }

        // Spawn initial guaranteed Prism drone wave near player so Upgrade Bar begins quickly
        spawnPrismDroneWave(world.layers.first().tier, orbX + 260f)
    }

    fun seedSpheresForLayer(layer: SectorLayer, count: Int) {
        if (layer.allowedColors.isEmpty()) return
        for (i in 0 until count) {
            val color = layer.allowedColors[i % layer.allowedColors.size]
            val sx = SectorWorld.wrapX(420f + i * 760f + rng.nextRange(-120f, 120f))
            val sy = rng.nextRange(190f, 380f)
            spawnSphere(layer.tier, color, sx, sy)
        }
    }

    fun spawnSphere(tier: SectorTier, color: PigmentColor, x: Float, y: Float): EnemyEntity? {
        val e = enemies.acquire() ?: return null
        e.kind = EnemyKind.PIGMENT_SPHERE
        e.tier = tier
        e.x = SectorWorld.wrapX(x)
        e.y = y
        e.vx = if (rng.nextBoolean()) 52f else -52f
        e.vy = rng.nextRange(-24f, 24f)
        e.hp = EnemyKind.PIGMENT_SPHERE.baseHp
        e.maxHp = EnemyKind.PIGMENT_SPHERE.baseHp
        e.pigmentColor = color
        e.phaseTimer = rng.nextRange(0f, 6.28f)
        e.fireTimer = 99f
        return e
    }

    fun spawnPrismDroneWave(tier: SectorTier, startX: Float) {
        for (i in 0..2) {
            val e = enemies.acquire() ?: return
            e.kind = EnemyKind.GLOOM_MOTE
            e.tier = tier
            e.x = SectorWorld.wrapX(startX + i * 54f)
            e.y = 260f + (i - 1) * 44f
            e.vx = -95f
            e.vy = 0f
            e.hp = 1
            e.maxHp = 1
            e.phaseTimer = i * 0.9f
            e.fireTimer = 2.4f
            e.dropsPrismGuaranteed = (i == 1)
        }
    }

    fun spawnRiftSurgeWing(tier: SectorTier, aroundX: Float) {
        riftSurgeTimer = 9f
        for (i in 0..3) {
            val e = enemies.acquire() ?: return
            e.kind = EnemyKind.AETHER_INTERCEPTOR
            e.tier = tier
            e.x = SectorWorld.wrapX(aroundX + 260f + i * 48f)
            e.y = 180f + (i % 2) * 140f
            e.vx = -170f
            e.vy = if (i % 2 == 0) 60f else -60f
            e.hp = EnemyKind.AETHER_INTERCEPTOR.baseHp
            e.maxHp = EnemyKind.AETHER_INTERCEPTOR.baseHp
            e.phaseTimer = i * 0.5f
            e.fireTimer = 1.1f + i * 0.25f
            e.dropsPrismGuaranteed = true
            e.doublePrism = true
        }
    }

    fun spawnEnemy(kind: EnemyKind, tier: SectorTier, world: SectorWorld, orbX: Float): EnemyEntity? {
        val e = enemies.acquire() ?: return null
        val layer = world.layerFor(tier)
        val spawnX = SectorWorld.wrapX(orbX + (if (rng.nextBoolean()) 1f else -1f) * rng.nextRange(320f, 520f))
        e.kind = kind
        e.tier = tier
        e.x = spawnX
        e.hp = kind.baseHp + if (world.realm.id >= 6) 1 else 0
        e.maxHp = e.hp
        e.phaseTimer = rng.nextRange(0f, 6.28f)
        e.dropsPrismGuaranteed = rng.nextBoolean(0.32f)

        when (kind) {
            EnemyKind.GLOOM_MOTE -> {
                e.y = rng.nextRange(170f, 380f)
                e.vx = if (rng.nextBoolean()) 90f else -90f
                e.vy = 0f
                e.fireTimer = 2.6f
            }
            EnemyKind.BONE_SKIPPER -> {
                e.y = layer.floorY(spawnX) + 40f
                e.vx = if (SectorWorld.wrapDeltaX(spawnX, orbX) >= 0f) 125f else -125f
                e.vy = 190f
                e.fireTimer = 99f
            }
            EnemyKind.VORTEX_SPINNER -> {
                e.y = rng.nextRange(180f, 360f)
                e.vx = if (rng.nextBoolean()) 135f else -135f
                e.vy = 0f
                e.fireTimer = 1.9f
            }
            EnemyKind.SPIRE_TURRET -> {
                val ceiling = rng.nextBoolean()
                e.y = if (ceiling) layer.ceilY(spawnX) - 20f else layer.floorY(spawnX) + 20f
                e.vx = 0f
                e.vy = 0f
                e.fireTimer = 1.5f
            }
            EnemyKind.AETHER_INTERCEPTOR -> {
                e.y = rng.nextRange(150f, 390f)
                e.vx = if (SectorWorld.wrapDeltaX(spawnX, orbX) >= 0f) 185f else -185f
                e.vy = rng.nextRange(-75f, 75f)
                e.fireTimer = 1.4f
            }
            EnemyKind.RIFT_WARDEN -> {
                e.y = rng.nextRange(200f, 340f)
                e.vx = if (rng.nextBoolean()) 75f else -75f
                e.vy = 0f
                e.fireTimer = 1.7f
                e.dropsPrismGuaranteed = true
            }
            else -> Unit
        }
        return e
    }

    fun step(
        world: SectorWorld,
        crucible: CrucibleState,
        orb: OrbState,
        dt: Float,
        events: SimEventQueue,
    ) {
        if (voidInkTimer > 0f) voidInkTimer = max(0f, voidInkTimer - dt)
        if (prismMirageTimer > 0f) prismMirageTimer = max(0f, prismMirageTimer - dt)
        if (riftSurgeTimer > 0f) riftSurgeTimer = max(0f, riftSurgeTimer - dt)

        // Ensure Pigment Spheres stay stocked per layer while Crucible needs that color
        sphereRespawnCooldown -= dt
        if (sphereRespawnCooldown <= 0f) {
            sphereRespawnCooldown = 2.6f
            for (layer in world.layers) {
                val activeSpheres = enemies.countActive {
                    it.kind == EnemyKind.PIGMENT_SPHERE && it.tier == layer.tier
                }
                if (activeSpheres < 3) {
                    val needed = layer.allowedColors.filter {
                        when (it) {
                            PigmentColor.RED -> crucible.needRed()
                            PigmentColor.GREEN -> crucible.needGreen()
                            PigmentColor.BLUE -> crucible.needBlue()
                        }
                    }
                    val chosenList = if (needed.isNotEmpty()) needed else layer.allowedColors
                    if (chosenList.isNotEmpty()) {
                        val c = chosenList[rng.nextInt(chosenList.size)]
                        val sx = SectorWorld.wrapX(orb.x + rng.nextRange(380f, 1100f))
                        spawnSphere(layer.tier, c, sx, rng.nextRange(180f, 380f))
                    }
                }
            }
        }

        // Periodic wave spawning on current tier
        waveSpawnCooldown -= dt
        val nonSphereActive = enemies.countActive { it.kind != EnemyKind.PIGMENT_SPHERE && it.tier == orb.currentTier }
        if (waveSpawnCooldown <= 0f && nonSphereActive < 7 && !boss.active) {
            waveSpawnCooldown = (3.4f - world.realm.id * 0.22f).coerceAtLeast(1.5f)
            if (prismDroneWavesRemaining > 0) {
                prismDroneWavesRemaining--
                spawnPrismDroneWave(orb.currentTier, orb.x + 420f)
            } else {
                val kind = pickEnemyKindForRealm(world.realm.id)
                spawnEnemy(kind, orb.currentTier, world, orb.x)
            }
        }

        val mirageSpinMult = if (prismMirageTimer > 0f) 1.65f else 1f
        val windX = if (prismMirageTimer > 0f) -85f else 0f

        // Update enemies
        for (i in 0 until enemies.capacity) {
            val e = enemies.items[i]
            if (!e.active) continue
            if (e.hitFlashTimer > 0f) e.hitFlashTimer = max(0f, e.hitFlashTimer - dt)
            e.phaseTimer += dt * mirageSpinMult
            val layer = world.layerFor(e.tier)

            when (e.kind) {
                EnemyKind.PIGMENT_SPHERE -> {
                    e.x = SectorWorld.wrapX(e.x + e.vx * dt)
                    e.y += sin(e.phaseTimer * 1.4f) * 32f * dt
                    e.y = e.y.coerceIn(layer.floorY(e.x) + 46f, layer.ceilY(e.x) - 46f)
                }
                EnemyKind.GLOOM_MOTE -> {
                    e.x = SectorWorld.wrapX(e.x + e.vx * dt)
                    e.y += sin(e.phaseTimer * 2.8f) * 70f * dt
                    e.y = e.y.coerceIn(layer.floorY(e.x) + 34f, layer.ceilY(e.x) - 34f)
                }
                EnemyKind.BONE_SKIPPER -> {
                    val dxOrb = SectorWorld.wrapDeltaX(e.x, orb.x)
                    if (e.tier == orb.currentTier && abs(dxOrb) < 420f) {
                        val targetVx = if (dxOrb >= 0f) 135f else -135f
                        e.vx += (targetVx - e.vx) * (2.5f * dt).coerceAtMost(1f)
                    }
                    e.vy -= 420f * dt
                    e.x = SectorWorld.wrapX(e.x + e.vx * dt)
                    e.y += e.vy * dt
                    val f = layer.floorY(e.x) + e.kind.radius
                    if (e.y <= f) {
                        e.y = f
                        e.vy = 240f
                    }
                    val c = layer.ceilY(e.x) - e.kind.radius
                    if (e.y >= c) {
                        e.y = c
                        e.vy = -120f
                    }
                }
                EnemyKind.VORTEX_SPINNER -> {
                    e.x = SectorWorld.wrapX(e.x + e.vx * mirageSpinMult * dt)
                    e.y += sin(e.phaseTimer * 3.8f) * 110f * dt
                    e.y = e.y.coerceIn(layer.floorY(e.x) + 36f, layer.ceilY(e.x) - 36f)
                }
                EnemyKind.SPIRE_TURRET -> {
                    // Stationary anchored turret
                }
                EnemyKind.AETHER_INTERCEPTOR -> {
                    e.x = SectorWorld.wrapX(e.x + e.vx * dt)
                    e.y += e.vy * dt
                    val f = layer.floorY(e.x) + 36f
                    val c = layer.ceilY(e.x) - 36f
                    if (e.y <= f || e.y >= c) {
                        e.vy = -e.vy
                        e.y = e.y.coerceIn(f, c)
                    }
                }
                EnemyKind.RIFT_WARDEN -> {
                    e.x = SectorWorld.wrapX(e.x + e.vx * dt)
                    e.y += cos(e.phaseTimer * 1.9f) * 44f * dt
                    e.y = e.y.coerceIn(layer.floorY(e.x) + 46f, layer.ceilY(e.x) - 46f)
                }
                EnemyKind.MALAKOR_ARCHON -> Unit
            }

            // Enemy firing when in player's tier & horizontal screen neighborhood
            if (e.tier == orb.currentTier && e.kind != EnemyKind.PIGMENT_SPHERE) {
                e.fireTimer -= dt
                val dx = SectorWorld.wrapDeltaX(e.x, orb.x)
                if (e.fireTimer <= 0f && abs(dx) < 460f) {
                    when (e.kind) {
                        EnemyKind.GLOOM_MOTE -> {
                            e.fireTimer = 3.2f
                            if (world.realm.id >= 2) {
                                fireAimedBullet(e.tier, e.x, e.y, orb.x, orb.y, 175f)
                            }
                        }
                        EnemyKind.VORTEX_SPINNER -> {
                            e.fireTimer = 2.0f
                            fireAimedBullet(e.tier, e.x, e.y, orb.x, orb.y, 210f)
                        }
                        EnemyKind.SPIRE_TURRET -> {
                            e.fireTimer = 2.1f
                            val dirY = if (e.y > 270f) -1f else 1f
                            projectiles.spawn(false, e.tier, e.x, e.y, -110f, dirY * 165f, radius = 6f, r = 0.96f, g = 0.62f, b = 0.04f, lifeTimer = 2.4f)
                            projectiles.spawn(false, e.tier, e.x, e.y, 110f, dirY * 165f, radius = 6f, r = 0.96f, g = 0.62f, b = 0.04f, lifeTimer = 2.4f)
                        }
                        EnemyKind.AETHER_INTERCEPTOR -> {
                            e.fireTimer = 1.6f
                            fireAimedBullet(e.tier, e.x, e.y, orb.x, orb.y, 240f)
                        }
                        EnemyKind.RIFT_WARDEN -> {
                            e.fireTimer = 1.8f
                            fireAimedBullet(e.tier, e.x, e.y, orb.x, orb.y, 215f)
                        }
                        else -> e.fireTimer = 3.0f
                    }
                }
            }
        }

        // Update Malakor boss if active
        if (boss.active) {
            stepBoss(world, orb, dt, events)
        }

        // Update Droplets
        for (i in 0 until droplets.capacity) {
            val d = droplets.items[i]
            if (!d.active) continue
            d.lifeTimer -= dt
            if (d.lifeTimer <= 0f) {
                d.active = false
                continue
            }
            d.vx += (windX - d.vx) * (1.8f * dt).coerceAtMost(1f)
            d.vy -= 190f * dt
            d.x = SectorWorld.wrapX(d.x + d.vx * dt)
            d.y += d.vy * dt
            val floor = world.layerFor(d.tier).floorY(d.x) + 8f
            if (d.y <= floor) {
                d.active = false
                if (!d.isBonusComet && d.tier == orb.currentTier) {
                    events.push(SimEventType.DROPLET_SHATTER, d.x, floor, color = d.color)
                }
            }
        }

        // Update Pickups
        for (i in 0 until pickups.capacity) {
            val p = pickups.items[i]
            if (!p.active) continue
            p.lifeTimer -= dt
            if (p.lifeTimer <= 0f) {
                p.active = false
                continue
            }
            p.vy -= 110f * dt
            p.x = SectorWorld.wrapX(p.x + p.vx * dt)
            p.y += p.vy * dt
            val floor = world.layerFor(p.tier).floorY(p.x) + 14f
            if (p.y <= floor) {
                p.y = floor
                p.vy = 110f
            }
        }

        // Update Projectiles
        for (i in 0 until projectiles.capacity) {
            val p = projectiles.items[i]
            if (!p.active) continue
            p.lifeTimer -= dt
            if (p.lifeTimer <= 0f) {
                p.active = false
                continue
            }
            p.x = SectorWorld.wrapX(p.x + p.vx * dt)
            p.y += p.vy * dt
            val layer = world.layerFor(p.tier)
            if (p.y < layer.floorY(p.x) || p.y > layer.ceilY(p.x)) {
                p.active = false
            }
        }
    }

    private fun stepBoss(world: SectorWorld, orb: OrbState, dt: Float, events: SimEventQueue) {
        boss.tier = orb.currentTier
        boss.orbitAngle = (boss.orbitAngle + dt * 1.9f) % (2f * PI.toFloat())
        val targetX = SectorWorld.wrapX(orb.x + 280f)
        val dx = SectorWorld.wrapDeltaX(boss.x, targetX)
        boss.x = SectorWorld.wrapX(boss.x + dx * (1.2f * dt).coerceAtMost(1f))
        boss.y = 280f + sin(boss.orbitAngle * 1.4f) * 95f

        boss.phaseTimer -= dt
        if (boss.phaseTimer <= 0f) {
            boss.phase = when (boss.phase) {
                BossPhase.MONOCHROME_BEAM_SWEEP -> {
                    boss.phaseTimer = 7.5f
                    BossPhase.VOID_ORBITERS
                }
                BossPhase.VOID_ORBITERS -> {
                    boss.phaseTimer = 6.5f
                    BossPhase.CHROMATIC_CORE_EXPOSURE
                }
                else -> {
                    boss.phaseTimer = 7.5f
                    for (n in 0..2) if (boss.nodeHp[n] <= 0) boss.nodeHp[n] = 2
                    BossPhase.MONOCHROME_BEAM_SWEEP
                }
            }
            events.push(SimEventType.BOSS_PHASE_SHIFT, boss.x, boss.y)
        }

        boss.fireTimer -= dt
        if (boss.fireTimer <= 0f) {
            when (boss.phase) {
                BossPhase.MONOCHROME_BEAM_SWEEP -> {
                    boss.fireTimer = 0.85f
                    for (k in -1..1) {
                        projectiles.spawn(false, boss.tier, boss.x - 30f, boss.y + k * 24f, -250f, k * 45f, radius = 7f, r = 0.9f, g = 0.9f, b = 0.95f, lifeTimer = 2.2f)
                    }
                }
                BossPhase.VOID_ORBITERS -> {
                    boss.fireTimer = 1.2f
                    fireAimedBullet(boss.tier, boss.x, boss.y, orb.x, orb.y, 240f)
                    if (enemies.countActive { it.kind == EnemyKind.GLOOM_MOTE } < 4) {
                        spawnEnemy(EnemyKind.GLOOM_MOTE, boss.tier, world, orb.x)
                    }
                }
                BossPhase.CHROMATIC_CORE_EXPOSURE -> {
                    boss.fireTimer = 1.1f
                    for (k in -2..2) {
                        projectiles.spawn(false, boss.tier, boss.x, boss.y, -220f, k * 55f, radius = 6f, r = 0.98f, g = 0.44f, b = 0.52f, lifeTimer = 2.1f)
                    }
                }
                BossPhase.NONE -> Unit
            }
        }
    }

    private fun fireAimedBullet(tier: SectorTier, fx: Float, fy: Float, tx: Float, ty: Float, speed: Float) {
        val dx = SectorWorld.wrapDeltaX(fx, tx)
        val dy = ty - fy
        val len = hypot(dx, dy).coerceAtLeast(1f)
        projectiles.spawn(
            fromPlayer = false,
            tier = tier,
            x = fx,
            y = fy,
            vx = (dx / len) * speed,
            vy = (dy / len) * speed,
            radius = 6f,
            r = 0.98f,
            g = 0.44f,
            b = 0.52f,
            lifeTimer = 2.4f,
        )
    }

    private fun pickEnemyKindForRealm(realmId: Int): EnemyKind {
        val roll = rng.nextInt(100)
        return when {
            realmId == 1 -> if (roll < 60) EnemyKind.GLOOM_MOTE else EnemyKind.BONE_SKIPPER
            realmId == 2 -> when {
                roll < 45 -> EnemyKind.GLOOM_MOTE
                roll < 75 -> EnemyKind.BONE_SKIPPER
                else -> EnemyKind.VORTEX_SPINNER
            }
            realmId == 3 -> when {
                roll < 35 -> EnemyKind.GLOOM_MOTE
                roll < 65 -> EnemyKind.SPIRE_TURRET
                else -> EnemyKind.VORTEX_SPINNER
            }
            realmId <= 5 -> when {
                roll < 25 -> EnemyKind.GLOOM_MOTE
                roll < 45 -> EnemyKind.BONE_SKIPPER
                roll < 68 -> EnemyKind.VORTEX_SPINNER
                roll < 86 -> EnemyKind.SPIRE_TURRET
                else -> EnemyKind.AETHER_INTERCEPTOR
            }
            else -> when {
                roll < 20 -> EnemyKind.BONE_SKIPPER
                roll < 42 -> EnemyKind.VORTEX_SPINNER
                roll < 62 -> EnemyKind.SPIRE_TURRET
                roll < 84 -> EnemyKind.AETHER_INTERCEPTOR
                else -> EnemyKind.RIFT_WARDEN
            }
        }
    }
}
