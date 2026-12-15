package com.happypuppy.chromacrucible.sim

object RealmCatalog {
    val realms: List<RealmSpec> = listOf(
        RealmSpec(
            id = 1,
            name = "Ashen Spire",
            biome = "Floating Monoliths",
            backdropKey = "bg_realm_spire",
            tierCount = 2,
            targetR = 12,
            targetG = 0,
            targetB = 0,
            targetColorName = "Crimson",
            accentHex = 0xEF4444,
            parGoldSec = 58f,
            parSilverSec = 82f,
            parBronzeSec = 115f,
            tierColors = listOf(
                listOf(PigmentColor.RED),
                listOf(PigmentColor.RED),
            ),
        ),
        RealmSpec(
            id = 2,
            name = "Pale Fen",
            biome = "Petrified Marsh",
            backdropKey = "bg_realm_fen",
            tierCount = 2,
            targetR = 0,
            targetG = 14,
            targetB = 0,
            targetColorName = "Emerald",
            accentHex = 0x34D399,
            parGoldSec = 64f,
            parSilverSec = 90f,
            parBronzeSec = 125f,
            tierColors = listOf(
                listOf(PigmentColor.GREEN),
                listOf(PigmentColor.GREEN),
            ),
        ),
        RealmSpec(
            id = 3,
            name = "Chalk Cavern",
            biome = "Crystal Subterrane",
            backdropKey = "bg_realm_cavern",
            tierCount = 2,
            targetR = 0,
            targetG = 0,
            targetB = 14,
            targetColorName = "Cobalt",
            accentHex = 0x38BDF8,
            parGoldSec = 68f,
            parSilverSec = 94f,
            parBronzeSec = 130f,
            tierColors = listOf(
                listOf(PigmentColor.BLUE),
                listOf(PigmentColor.BLUE),
            ),
        ),
        RealmSpec(
            id = 4,
            name = "Soot Clockwork",
            biome = "Steampunk Gearworks",
            backdropKey = "bg_realm_clockwork",
            tierCount = 3,
            targetR = 8,
            targetG = 8,
            targetB = 0,
            targetColorName = "Solar Gold",
            accentHex = 0xF59E0B,
            parGoldSec = 78f,
            parSilverSec = 108f,
            parBronzeSec = 145f,
            tierColors = listOf(
                listOf(PigmentColor.RED),
                listOf(PigmentColor.RED, PigmentColor.GREEN),
                listOf(PigmentColor.GREEN),
            ),
        ),
        RealmSpec(
            id = 5,
            name = "Mist Observatory",
            biome = "Astral Orrery",
            backdropKey = "bg_realm_fen",
            tierCount = 3,
            targetR = 0,
            targetG = 9,
            targetB = 9,
            targetColorName = "Astral Cyan",
            accentHex = 0x22D3EE,
            parGoldSec = 84f,
            parSilverSec = 114f,
            parBronzeSec = 152f,
            tierColors = listOf(
                listOf(PigmentColor.GREEN),
                listOf(PigmentColor.GREEN, PigmentColor.BLUE),
                listOf(PigmentColor.BLUE),
            ),
        ),
        RealmSpec(
            id = 6,
            name = "Cinder Basilica",
            biome = "Shattered Glass Arches",
            backdropKey = "bg_realm_spire",
            tierCount = 3,
            targetR = 10,
            targetG = 0,
            targetB = 10,
            targetColorName = "Amethyst Violet",
            accentHex = 0xC084FC,
            parGoldSec = 90f,
            parSilverSec = 122f,
            parBronzeSec = 165f,
            tierColors = listOf(
                listOf(PigmentColor.RED),
                listOf(PigmentColor.RED, PigmentColor.BLUE),
                listOf(PigmentColor.BLUE),
            ),
        ),
        RealmSpec(
            id = 7,
            name = "Rust Foundry",
            biome = "Crucible Furnaces",
            backdropKey = "bg_realm_cavern",
            tierCount = 3,
            targetR = 14,
            targetG = 7,
            targetB = 0,
            targetColorName = "Alchemical Amber",
            accentHex = 0xFB923C,
            parGoldSec = 96f,
            parSilverSec = 130f,
            parBronzeSec = 175f,
            tierColors = listOf(
                listOf(PigmentColor.RED),
                listOf(PigmentColor.RED, PigmentColor.GREEN),
                listOf(PigmentColor.GREEN),
            ),
        ),
        RealmSpec(
            id = 8,
            name = "Malakor's Zenith",
            biome = "Monochrome Sanctum",
            backdropKey = "bg_realm_clockwork",
            tierCount = 3,
            targetR = 8,
            targetG = 8,
            targetB = 8,
            targetColorName = "Prismatic White",
            accentHex = 0xF8FAFC,
            parGoldSec = 125f,
            parSilverSec = 165f,
            parBronzeSec = 220f,
            tierColors = listOf(
                listOf(PigmentColor.RED),
                listOf(PigmentColor.GREEN),
                listOf(PigmentColor.BLUE),
            ),
        ),
    )

    val sprintGoldSec: Float = 210f
    val sprintSilverSec: Float = 285f
    val sprintBronzeSec: Float = 380f

    fun forId(id: Int): RealmSpec = realms[(id - 1).coerceIn(0, realms.lastIndex)]

    fun medalForRealm(realmId: Int, elapsedMs: Long): ParMedal {
        val spec = forId(realmId)
        val sec = elapsedMs / 1000f
        return when {
            sec <= spec.parGoldSec -> ParMedal.GOLD
            sec <= spec.parSilverSec -> ParMedal.SILVER
            sec <= spec.parBronzeSec -> ParMedal.BRONZE
            else -> ParMedal.NONE
        }
    }

    fun medalForSprint(elapsedMs: Long): ParMedal {
        val sec = elapsedMs / 1000f
        return when {
            sec <= sprintGoldSec -> ParMedal.GOLD
            sec <= sprintSilverSec -> ParMedal.SILVER
            sec <= sprintBronzeSec -> ParMedal.BRONZE
            else -> ParMedal.NONE
        }
    }

    fun pickThreeSeals(sealsMask: Int, rng: DeterministicRng): List<SanctuarySeal> {
        val available = SanctuarySeal.entries.filter { (sealsMask and it.bit) == 0 }
        val pool = if (available.size >= 3) available.toMutableList() else SanctuarySeal.entries.toMutableList()
        val chosen = ArrayList<SanctuarySeal>(3)
        while (chosen.size < 3 && pool.isNotEmpty()) {
            val idx = rng.nextInt(pool.size)
            chosen.add(pool.removeAt(idx))
        }
        return chosen
    }
}
