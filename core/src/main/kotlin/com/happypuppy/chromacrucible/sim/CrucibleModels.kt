package com.happypuppy.chromacrucible.sim

enum class GamePhase {
    READY,
    PLAYING,
    PAUSED,
    BONUS_WAVE,
    SANCTUARY_LAB,
    LEVEL_COMPLETE,
    GAME_OVER,
    CAMPAIGN_VICTORY,
}

enum class GameMode {
    CAMPAIGN,
    TIME_ATTACK_REALM,
    TIME_ATTACK_SPRINT,
}

enum class PresetMode(val scoreMultiplier: Float) {
    MODERN_TOUCH(1.0f),
    CLASSIC_BOUNCE(1.5f),
}

enum class ControlScheme {
    STICK,
    RELATIVE_DRAG,
}

enum class PigmentColor {
    RED,
    GREEN,
    BLUE,
}

enum class SectorTier(val index: Int, val label: String) {
    UPPER(0, "UPPER"),
    MIDDLE(1, "MIDDLE"),
    LOWER(2, "LOWER"),
}

enum class UpgradeSlot(val slotNumber: Int, val shortLabel: String) {
    NONE(0, ""),
    THRUST(1, "THRUST"),
    HOVER(2, "HOVER"),
    TWIN(3, "TWIN"),
    FAMILIAR(4, "FAM"),
    SPRAY(5, "SPRAY"),
    BLAST(6, "BLAST"),
    AEGIS(7, "AEGIS"),
    ;

    companion object {
        private val BY_SLOT = entries.associateBy { it.slotNumber }
        fun fromSlot(slot: Int): UpgradeSlot = BY_SLOT[slot] ?: NONE
    }
}

enum class SprayOwner {
    NONE,
    ORB,
    FAMILIAR,
}

enum class FamiliarControlMode {
    ORBIT,
    SWOOP_DASH,
    MANUAL_TETHER,
}

enum class AnomalyKind(val label: String) {
    PURE_PEARL("PURE PEARL"),
    VOID_INK("VOID INK"),
    PRISM_MIRAGE("PRISM MIRAGE"),
    RIFT_SURGE("RIFT SURGE"),
    STARLIGHT_ELIXIR("STARLIGHT ELIXIR"),
}

enum class EnemyKind(val points: Int, val baseHp: Int, val radius: Float) {
    GLOOM_MOTE(100, 1, 16f),
    PIGMENT_SPHERE(200, 3, 22f),
    BONE_SKIPPER(180, 1, 18f),
    VORTEX_SPINNER(250, 2, 20f),
    SPIRE_TURRET(300, 2, 20f),
    AETHER_INTERCEPTOR(350, 2, 20f),
    RIFT_WARDEN(500, 5, 26f),
    MALAKOR_ARCHON(5000, 36, 48f),
}

enum class BossPhase {
    NONE,
    MONOCHROME_BEAM_SWEEP,
    VOID_ORBITERS,
    CHROMATIC_CORE_EXPOSURE,
}

enum class SanctuarySeal(val bit: Int, val title: String, val summary: String) {
    RETAIN_THRUST(1 shl 0, "ALCHEMICAL THRUSTERS", "Keep THRUST active across realms"),
    TWIN_INITIATE(1 shl 1, "TWIN INITIATION", "Start next realm with Twin Blasters"),
    MAGNET_SURGE(1 shl 2, "ASTRAL MAGNET +35%", "Boost Tincta droplet magnet range"),
    EXTRA_INTEGRITY(1 shl 3, "TEMPERED VESSEL", "+1 Max & current Orb Integrity"),
    BLAST_RESERVOIR(1 shl 4, "BLAST RESERVOIR", "+1 Smart Blast cap & charge"),
}

enum class ParMedal(val rank: Int, val label: String) {
    NONE(0, "NONE"),
    BRONZE(1, "BRONZE"),
    SILVER(2, "SILVER"),
    GOLD(3, "GOLD"),
}

data class RealmSpec(
    val id: Int,
    val name: String,
    val biome: String,
    val backdropKey: String,
    val tierCount: Int,
    val targetR: Int,
    val targetG: Int,
    val targetB: Int,
    val targetColorName: String,
    val accentHex: Int,
    val parGoldSec: Float,
    val parSilverSec: Float,
    val parBronzeSec: Float,
    val tierColors: List<List<PigmentColor>>,
) {
    val totalTarget: Int get() = targetR + targetG + targetB
}

data class SimInput(
    var moveX: Float = 0f,
    var moveY: Float = 0f,
    var fireHeld: Boolean = false,
    var claimPressed: Boolean = false,
    var swoopTapped: Boolean = false,
    var tetherActive: Boolean = false,
    var tetherDeltaX: Float = 0f,
    var tetherDeltaY: Float = 0f,
    var blastPressed: Boolean = false,
    var autoFireEnabled: Boolean = true,
    var autoClaimEnabled: Boolean = false,
) {
    fun set(
        moveX: Float = 0f,
        moveY: Float = 0f,
        fireHeld: Boolean = false,
        claimPressed: Boolean = false,
        swoopTapped: Boolean = false,
        tetherActive: Boolean = false,
        tetherDeltaX: Float = 0f,
        tetherDeltaY: Float = 0f,
        blastPressed: Boolean = false,
        autoFireEnabled: Boolean = true,
        autoClaimEnabled: Boolean = false,
    ): SimInput {
        this.moveX = moveX
        this.moveY = moveY
        this.fireHeld = fireHeld
        this.claimPressed = claimPressed
        this.swoopTapped = swoopTapped
        this.tetherActive = tetherActive
        this.tetherDeltaX = tetherDeltaX
        this.tetherDeltaY = tetherDeltaY
        this.blastPressed = blastPressed
        this.autoFireEnabled = autoFireEnabled
        this.autoClaimEnabled = autoClaimEnabled
        return this
    }
}

enum class SimEventType {
    ORB_BOUNCE,
    LASER_PULSE,
    SPREAD_SPRAY,
    DROPLET_CATCH,
    DROPLET_SHATTER,
    CAULDRON_BUBBLE,
    PAINT_SPLASH,
    PRISM_PICKUP,
    UPGRADE_CLAIM,
    SMART_BLAST,
    FAMILIAR_SWOOP,
    CONDUIT_WARP,
    WORLD_REPAINT,
    ORB_HIT,
    BONUS_LIFE,
    ANOMALY_TRIGGER,
    BOSS_PHASE_SHIFT,
    BOSS_DEFEATED,
}

class SimEventRecord(
    var type: SimEventType = SimEventType.ORB_BOUNCE,
    var x: Float = 0f,
    var y: Float = 0f,
    var scalar: Float = 0f,
    var color: PigmentColor? = null,
)

class SimEventQueue(private val capacity: Int = 64) {
    private val items = Array(capacity) { SimEventRecord() }
    var count: Int = 0
        private set

    fun clear() {
        count = 0
    }

    fun push(type: SimEventType, x: Float = 0f, y: Float = 0f, scalar: Float = 0f, color: PigmentColor? = null) {
        if (count >= capacity) return
        val rec = items[count++]
        rec.type = type
        rec.x = x
        rec.y = y
        rec.scalar = scalar
        rec.color = color
    }

    fun get(index: Int): SimEventRecord = items[index]
}

class ParticleRecord(
    var active: Boolean = false,
    var tierIndex: Int = 0,
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 0.4f,
    var size: Float = 4f,
    var r: Float = 1f,
    var g: Float = 1f,
    var b: Float = 1f,
)

class ParticlePool(val capacity: Int = 96) {
    val items = Array(capacity) { ParticleRecord() }
    private var cursor = 0

    fun clear() {
        for (i in 0 until capacity) items[i].active = false
        cursor = 0
    }

    fun spawn(
        tierIndex: Int,
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        life: Float,
        size: Float,
        r: Float,
        g: Float,
        b: Float,
    ) {
        val p = items[cursor]
        cursor = (cursor + 1) % capacity
        p.active = true
        p.tierIndex = tierIndex
        p.x = x
        p.y = y
        p.vx = vx
        p.vy = vy
        p.life = life
        p.maxLife = life.coerceAtLeast(0.01f)
        p.size = size
        p.r = r
        p.g = g
        p.b = b
    }

    fun step(dt: Float) {
        for (i in 0 until capacity) {
            val p = items[i]
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy -= 140f * dt
        }
    }
}

class FloatingTextRecord(
    var active: Boolean = false,
    var tierIndex: Int = 0,
    var x: Float = 0f,
    var y: Float = 0f,
    var text: String = "",
    var life: Float = 0f,
    var maxLife: Float = 0.8f,
    var r: Float = 1f,
    var g: Float = 1f,
    var b: Float = 1f,
)

class FloatingTextPool(val capacity: Int = 20) {
    val items = Array(capacity) { FloatingTextRecord() }
    private var cursor = 0

    fun clear() {
        for (i in 0 until capacity) items[i].active = false
        cursor = 0
    }

    fun spawn(tierIndex: Int, x: Float, y: Float, text: String, r: Float, g: Float, b: Float, life: Float = 0.85f) {
        val item = items[cursor]
        cursor = (cursor + 1) % capacity
        item.active = true
        item.tierIndex = tierIndex
        item.x = x
        item.y = y
        item.text = text
        item.life = life
        item.maxLife = life
        item.r = r
        item.g = g
        item.b = b
    }

    fun step(dt: Float) {
        for (i in 0 until capacity) {
            val item = items[i]
            if (!item.active) continue
            item.life -= dt
            if (item.life <= 0f) {
                item.active = false
            } else {
                item.y += 28f * dt
            }
        }
    }
}

data class HighScoreEntry(
    val score: Int,
    val realmReached: Int,
    val presetMode: PresetMode,
)

data class CampaignResumeSnapshot(
    val realmId: Int = 1,
    val presetMode: PresetMode = PresetMode.MODERN_TOUCH,
    val score: Int = 0,
    val integrity: Int = 3,
    val maxIntegrity: Int = 3,
    val sealsMask: Int = 0,
    val blastCharges: Int = 1,
    val maxBlastCharges: Int = 3,
    val campaignElapsedMs: Long = 0L,
)

data class CrucibleSettings(
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val autoFireEnabled: Boolean = true,
    val autoClaimEnabled: Boolean = false,
    val controlScheme: ControlScheme = ControlScheme.STICK,
    val leftHandedHud: Boolean = false,
    val defaultPreset: PresetMode = PresetMode.MODERN_TOUCH,
)

data class CrucibleSaveData(
    val modernHighScores: List<HighScoreEntry> = emptyList(),
    val classicHighScores: List<HighScoreEntry> = emptyList(),
    val timeAttackPbMs: List<Long> = List(9) { 0L },
    val timeAttackMedals: List<ParMedal> = List(9) { ParMedal.NONE },
    val unlockedTimeAttackWorld: Int = 1,
    val campaignResume: CampaignResumeSnapshot? = null,
    val settings: CrucibleSettings = CrucibleSettings(),
) {
    fun bestScoreFor(preset: PresetMode): Int =
        when (preset) {
            PresetMode.MODERN_TOUCH -> modernHighScores.maxOfOrNull { it.score } ?: 0
            PresetMode.CLASSIC_BOUNCE -> classicHighScores.maxOfOrNull { it.score } ?: 0
        }

    fun overallBestScore(): Int = maxOf(
        bestScoreFor(PresetMode.MODERN_TOUCH),
        bestScoreFor(PresetMode.CLASSIC_BOUNCE),
    )
}
