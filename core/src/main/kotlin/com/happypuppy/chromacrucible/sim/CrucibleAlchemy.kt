package com.happypuppy.chromacrucible.sim

import kotlin.math.max
import kotlin.math.min

data class DropletCollectResult(
    val overflow: Boolean,
    val baseScore: Int,
    val blastChargeFraction: Float,
    val completedCrucibleNow: Boolean,
)

class CrucibleState {
    var targetR: Int = 12
        private set
    var targetG: Int = 0
        private set
    var targetB: Int = 0
        private set

    var filledR: Int = 0
        private set
    var filledG: Int = 0
        private set
    var filledB: Int = 0
        private set

    var shockwaveProgress: Float = 0f
    var shockwaveActive: Boolean = false

    val isComplete: Boolean
        get() = filledR >= targetR && filledG >= targetG && filledB >= targetB

    val totalTarget: Int
        get() = max(1, targetR + targetG + targetB)

    val totalFilled: Int
        get() = filledR + filledG + filledB

    val overallReveal: Float
        get() = (totalFilled.toFloat() / totalTarget.toFloat()).coerceIn(0f, 1f)

    val rProgress: Float
        get() = if (targetR > 0) (filledR.toFloat() / targetR.toFloat()).coerceIn(0f, 1f) else overallReveal * 0.45f

    val gProgress: Float
        get() = if (targetG > 0) (filledG.toFloat() / targetG.toFloat()).coerceIn(0f, 1f) else overallReveal * 0.45f

    val bProgress: Float
        get() = if (targetB > 0) (filledB.toFloat() / targetB.toFloat()).coerceIn(0f, 1f) else overallReveal * 0.45f

    fun needRed(): Boolean = filledR < targetR
    fun needGreen(): Boolean = filledG < targetG
    fun needBlue(): Boolean = filledB < targetB

    fun resetForRealm(spec: RealmSpec) {
        targetR = spec.targetR
        targetG = spec.targetG
        targetB = spec.targetB
        filledR = 0
        filledG = 0
        filledB = 0
        shockwaveProgress = 0f
        shockwaveActive = false
    }

    fun collectDroplet(color: PigmentColor): DropletCollectResult {
        val wasComplete = isComplete
        val overflow = when (color) {
            PigmentColor.RED -> {
                if (filledR < targetR) {
                    filledR++
                    false
                } else true
            }
            PigmentColor.GREEN -> {
                if (filledG < targetG) {
                    filledG++
                    false
                } else true
            }
            PigmentColor.BLUE -> {
                if (filledB < targetB) {
                    filledB++
                    false
                } else true
            }
        }
        val completedNow = !wasComplete && isComplete
        if (completedNow) {
            shockwaveActive = true
            shockwaveProgress = 0.01f
        }
        return if (overflow) {
            DropletCollectResult(
                overflow = true,
                baseScore = 150,
                blastChargeFraction = 0.03f,
                completedCrucibleNow = completedNow,
            )
        } else {
            DropletCollectResult(
                overflow = false,
                baseScore = 120,
                blastChargeFraction = 0f,
                completedCrucibleNow = completedNow,
            )
        }
    }

    fun stepShockwave(dt: Float) {
        if (!shockwaveActive) return
        shockwaveProgress = min(1f, shockwaveProgress + dt * 1.15f)
    }

    fun shaderChannelMix(color: PigmentColor): Float {
        val base = when (color) {
            PigmentColor.RED -> max(rProgress, overallReveal * 0.45f)
            PigmentColor.GREEN -> max(gProgress, overallReveal * 0.45f)
            PigmentColor.BLUE -> max(bProgress, overallReveal * 0.45f)
        }
        return max(base, shockwaveProgress).coerceIn(0f, 1f)
    }
}
