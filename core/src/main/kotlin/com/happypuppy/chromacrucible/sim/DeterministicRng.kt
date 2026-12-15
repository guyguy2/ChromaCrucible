package com.happypuppy.chromacrucible.sim

/**
 * Pure-Kotlin deterministic SplitMix64 PRNG so wave choreography, Pigment Sphere
 * spawns, and droplet drops replay identically across JVM tests and runs.
 */
class DeterministicRng(initialSeed: Long = DEFAULT_SEED) {
    private var state: Long = initialSeed

    fun reset(seed: Long) {
        state = seed
    }

    fun nextLong(): Long {
        state += -0x61c8864680b583ebL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2d6924a5e4c2e1L
        return z xor (z ushr 31)
    }

    fun nextFloat(): Float {
        val bits = (nextLong() ushr 40).toInt()
        return bits / 16777216f
    }

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        val r = (nextLong() ushr 1) % bound.toLong()
        return r.toInt()
    }

    fun nextRange(min: Float, max: Float): Float = min + (max - min) * nextFloat()

    fun nextBoolean(chance: Float = 0.5f): Boolean = nextFloat() < chance

    companion object {
        const val DEFAULT_SEED = 0x5A1C_B7E9_23F1_049DL
    }
}
