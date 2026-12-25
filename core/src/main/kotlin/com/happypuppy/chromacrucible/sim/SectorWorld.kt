package com.happypuppy.chromacrucible.sim

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class ConduitPortal(
    val id: Int,
    val x: Float,
    val fromTier: SectorTier,
    val toTier: SectorTier,
    val isCeiling: Boolean,
    val targetX: Float,
)

data class SectorRadarHint(
    val needUp: Boolean = false,
    val needDown: Boolean = false,
    val upColorsMask: Int = 0,
    val downColorsMask: Int = 0,
) {
    companion object {
        const val MASK_R = 1 shl 0
        const val MASK_G = 1 shl 1
        const val MASK_B = 1 shl 2
    }
}

class SectorLayer(
    val tier: SectorTier,
    val realmId: Int,
    val allowedColors: List<PigmentColor>,
    private val portalsOnLayer: List<ConduitPortal>,
) {
    private val phaseA = (realmId * 1.17f + tier.index * 0.85f)
    private val phaseB = (realmId * 0.63f + tier.index * 1.45f)

    fun portals(): List<ConduitPortal> = portalsOnLayer

    fun floorY(rawX: Float): Float {
        val x = SectorWorld.wrapX(rawX)
        val angle = (x / SectorWorld.SECTOR_WIDTH) * (2f * PI.toFloat())
        val wave = 0.5f + 0.5f * (
            0.55f * sin(angle * 4f + phaseA) +
                0.30f * cos(angle * 7f - phaseB) +
                0.15f * sin(angle * 11f + phaseA * 0.5f)
            )
        val raw = 48f + wave * 76f // inside 44..130u
        val flatten = conduitFlattenFactor(x, ceiling = false)
        return raw * (1f - flatten) + 64f * flatten
    }

    fun ceilY(rawX: Float): Float {
        val x = SectorWorld.wrapX(rawX)
        val angle = (x / SectorWorld.SECTOR_WIDTH) * (2f * PI.toFloat())
        val wave = 0.5f + 0.5f * (
            0.60f * cos(angle * 3f + phaseB) +
                0.25f * sin(angle * 8f - phaseA) +
                0.15f * cos(angle * 10f + phaseB * 0.4f)
            )
        val raw = 458f + wave * 42f // inside 456..504u
        val flatten = conduitFlattenFactor(x, ceiling = true)
        return raw * (1f - flatten) + 482f * flatten
    }

    fun floorNormalX(rawX: Float): Float {
        val dx = 6f
        val dy = floorY(rawX + dx) - floorY(rawX - dx)
        val slope = dy / (2f * dx)
        val len = hypot(slope, 1f)
        return -slope / len
    }

    fun floorNormalY(rawX: Float): Float {
        val dx = 6f
        val dy = floorY(rawX + dx) - floorY(rawX - dx)
        val slope = dy / (2f * dx)
        val len = hypot(slope, 1f)
        return 1f / len
    }

    private fun conduitFlattenFactor(x: Float, ceiling: Boolean): Float {
        var maxFlat = 0f
        for (i in portalsOnLayer.indices) {
            val portal = portalsOnLayer[i]
            if (portal.isCeiling != ceiling) continue
            val d = abs(SectorWorld.wrapDeltaX(x, portal.x))
            if (d < 48f) {
                val factor = ((48f - d) / 24f).coerceIn(0f, 1f)
                if (factor > maxFlat) maxFlat = factor
            }
        }
        return maxFlat
    }
}

class SectorWorld(val realm: RealmSpec) {
    val layers: List<SectorLayer>
    val portals: List<ConduitPortal>

    init {
        val builtPortals = ArrayList<ConduitPortal>(8)
        var nextId = 1
        if (realm.tierCount <= 2) {
            // 2 tiers: UPPER (0) and LOWER (1) linked via floor/ceiling Conduits
            val xs = floatArrayOf(680f, 2060f)
            for (x in xs) {
                builtPortals.add(ConduitPortal(nextId++, x, SectorTier.UPPER, SectorTier.LOWER, isCeiling = false, targetX = x))
                builtPortals.add(ConduitPortal(nextId++, x, SectorTier.LOWER, SectorTier.UPPER, isCeiling = true, targetX = x))
            }
        } else {
            // 3 tiers: UPPER (0) <-> MIDDLE (1) <-> LOWER (2)
            val upperMidXs = floatArrayOf(620f, 2120f)
            for (x in upperMidXs) {
                builtPortals.add(ConduitPortal(nextId++, x, SectorTier.UPPER, SectorTier.MIDDLE, isCeiling = false, targetX = x))
                builtPortals.add(ConduitPortal(nextId++, x, SectorTier.MIDDLE, SectorTier.UPPER, isCeiling = true, targetX = x))
            }
            val midLowXs = floatArrayOf(1280f, 2520f)
            for (x in midLowXs) {
                builtPortals.add(ConduitPortal(nextId++, x, SectorTier.MIDDLE, SectorTier.LOWER, isCeiling = false, targetX = x))
                builtPortals.add(ConduitPortal(nextId++, x, SectorTier.LOWER, SectorTier.MIDDLE, isCeiling = true, targetX = x))
            }
        }
        portals = builtPortals

        val tiers = if (realm.tierCount <= 2) {
            listOf(SectorTier.UPPER, SectorTier.LOWER)
        } else {
            listOf(SectorTier.UPPER, SectorTier.MIDDLE, SectorTier.LOWER)
        }

        layers = tiers.mapIndexed { idx, tier ->
            val colors = realm.tierColors.getOrElse(idx) { listOf(PigmentColor.RED) }
            val layerPortals = builtPortals.filter { it.fromTier == tier }
            SectorLayer(tier, realm.id, colors, layerPortals)
        }
    }

    fun layerFor(tier: SectorTier): SectorLayer =
        layers.firstOrNull { it.tier == tier } ?: layers.first()

    fun layerByIndex(index: Int): SectorLayer =
        layers[index.coerceIn(0, layers.lastIndex)]

    fun tierIndex(tier: SectorTier): Int =
        layers.indexOfFirst { it.tier == tier }.coerceAtLeast(0)

    fun findEnteringConduit(
        tier: SectorTier,
        orbX: Float,
        orbY: Float,
        orbRadius: Float,
    ): ConduitPortal? {
        val layer = layerFor(tier)
        val layerPortals = layer.portals()
        for (i in layerPortals.indices) {
            val p = layerPortals[i]
            val dx = abs(wrapDeltaX(orbX, p.x))
            if (dx >= CONDUIT_CAPTURE_HALF_WIDTH) continue
            if (p.isCeiling) {
                val ceil = layer.ceilY(p.x)
                if (orbY + orbRadius >= ceil - 28f) return p
            } else {
                val floor = layer.floorY(p.x)
                if (orbY - orbRadius <= floor + 28f) return p
            }
        }
        return null
    }

    fun landingYForConduit(portal: ConduitPortal, orbRadius: Float): Float {
        val destLayer = layerFor(portal.toTier)
        return if (portal.isCeiling) {
            // Entered ceiling portal -> emerge near floor of upper tier
            destLayer.floorY(portal.targetX) + orbRadius + 38f
        } else {
            // Entered floor crater -> emerge near ceiling of lower tier
            destLayer.ceilY(portal.targetX) - orbRadius - 38f
        }
    }

    fun computeRadarHint(
        currentTier: SectorTier,
        needR: Boolean,
        needG: Boolean,
        needB: Boolean,
    ): SectorRadarHint {
        val currentIdx = tierIndex(currentTier)
        var needUp = false
        var needDown = false
        var upMask = 0
        var downMask = 0

        for (i in layers.indices) {
            if (i == currentIdx) continue
            val colors = layers[i].allowedColors
            var mask = 0
            for (c in colors) {
                if (c == PigmentColor.RED && needR) mask = mask or SectorRadarHint.MASK_R
                if (c == PigmentColor.GREEN && needG) mask = mask or SectorRadarHint.MASK_G
                if (c == PigmentColor.BLUE && needB) mask = mask or SectorRadarHint.MASK_B
            }
            if (mask != 0) {
                if (i < currentIdx) {
                    needUp = true
                    upMask = upMask or mask
                } else {
                    needDown = true
                    downMask = downMask or mask
                }
            }
        }
        return SectorRadarHint(needUp, needDown, upMask, downMask)
    }

    fun computeRadarHintMask(
        currentTier: SectorTier,
        needR: Boolean,
        needG: Boolean,
        needB: Boolean,
    ): Int {
        val currentIdx = tierIndex(currentTier)
        var resultMask = 0
        for (i in layers.indices) {
            if (i == currentIdx) continue
            val colors = layers[i].allowedColors
            var neededOnLayer = false
            for (cIdx in colors.indices) {
                val c = colors[cIdx]
                if ((c == PigmentColor.RED && needR) ||
                    (c == PigmentColor.GREEN && needG) ||
                    (c == PigmentColor.BLUE && needB)
                ) {
                    neededOnLayer = true
                    break
                }
            }
            if (neededOnLayer) {
                resultMask = if (i < currentIdx) {
                    resultMask or RADAR_NEED_UP
                } else {
                    resultMask or RADAR_NEED_DOWN
                }
            }
        }
        return resultMask
    }

    companion object {
        const val SECTOR_WIDTH = 2880f
        const val HALF_SECTOR_WIDTH = 1440f
        const val SECTOR_HEIGHT = 540f
        const val CONDUIT_CAPTURE_HALF_WIDTH = 26f
        const val RADAR_NEED_UP = 1 shl 0
        const val RADAR_NEED_DOWN = 1 shl 1

        fun wrapX(x: Float): Float {
            var v = x % SECTOR_WIDTH
            if (v < 0f) v += SECTOR_WIDTH
            return v
        }

        /**
         * Shortest signed horizontal delta from [fromX] to [toX] in [-1440, +1440).
         */
        fun wrapDeltaX(fromX: Float, toX: Float): Float {
            var d = wrapX(toX) - wrapX(fromX)
            if (d >= HALF_SECTOR_WIDTH) d -= SECTOR_WIDTH
            if (d < -HALF_SECTOR_WIDTH) d += SECTOR_WIDTH
            return d
        }
    }
}
