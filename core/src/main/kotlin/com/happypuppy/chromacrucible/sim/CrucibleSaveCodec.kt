package com.happypuppy.chromacrucible.sim

object CrucibleSaveCodec {
    private const val MAGIC = "CCSAVE1"

    fun encode(data: CrucibleSaveData): String {
        val sb = StringBuilder(512)
        sb.append(MAGIC).append('\n')
        sb.append("modern=").append(encodeScores(data.modernHighScores)).append('\n')
        sb.append("classic=").append(encodeScores(data.classicHighScores)).append('\n')
        sb.append("ta_pb=").append(data.timeAttackPbMs.take(9).joinToString(",")).append('\n')
        sb.append("ta_medals=").append(data.timeAttackMedals.take(9).joinToString(",") { it.rank.toString() }).append('\n')
        sb.append("unlocked_ta=").append(data.unlockedTimeAttackWorld.coerceIn(1, 8)).append('\n')

        val r = data.campaignResume
        if (r != null) {
            sb.append("resume=")
                .append(r.realmId).append(',')
                .append(r.presetMode.name).append(',')
                .append(r.score).append(',')
                .append(r.integrity).append(',')
                .append(r.maxIntegrity).append(',')
                .append(r.sealsMask).append(',')
                .append(r.blastCharges).append(',')
                .append(r.maxBlastCharges).append(',')
                .append(r.campaignElapsedMs).append('\n')
        } else {
            sb.append("resume=NONE\n")
        }

        val s = data.settings
        sb.append("sound=").append(s.soundEnabled).append('\n')
        sb.append("music=").append(s.musicEnabled).append('\n')
        sb.append("haptics=").append(s.hapticsEnabled).append('\n')
        sb.append("reduced_motion=").append(s.reducedMotion).append('\n')
        sb.append("auto_fire=").append(s.autoFireEnabled).append('\n')
        sb.append("auto_claim=").append(s.autoClaimEnabled).append('\n')
        sb.append("control_scheme=").append(s.controlScheme.name).append('\n')
        sb.append("left_handed=").append(s.leftHandedHud).append('\n')
        sb.append("default_preset=").append(s.defaultPreset.name).append('\n')
        return sb.toString()
    }

    fun decode(raw: String?): CrucibleSaveData {
        if (raw.isNullOrBlank()) return CrucibleSaveData()
        val lines = raw.lines().filter { it.isNotBlank() }
        if (lines.isEmpty() || lines.first().trim() != MAGIC) {
            return CrucibleSaveData()
        }

        val kv = HashMap<String, String>(20)
        for (i in 1 until lines.size) {
            val line = lines[i]
            val eq = line.indexOf('=')
            if (eq > 0) {
                kv[line.substring(0, eq).trim()] = line.substring(eq + 1).trim()
            }
        }

        val modernScores = decodeScores(kv["modern"], PresetMode.MODERN_TOUCH)
        val classicScores = decodeScores(kv["classic"], PresetMode.CLASSIC_BOUNCE)

        val pbRaw = kv["ta_pb"]?.split(',') ?: emptyList()
        val pbList = List(9) { idx ->
            pbRaw.getOrNull(idx)?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        }

        val medalsRaw = kv["ta_medals"]?.split(',') ?: emptyList()
        val medalsList = List(9) { idx ->
            val rank = medalsRaw.getOrNull(idx)?.toIntOrNull() ?: 0
            ParMedal.entries.firstOrNull { it.rank == rank } ?: ParMedal.NONE
        }

        val unlockedTa = kv["unlocked_ta"]?.toIntOrNull()?.coerceIn(1, 8) ?: 1

        val resume = decodeResume(kv["resume"])

        val settings = CrucibleSettings(
            soundEnabled = kv["sound"]?.toBooleanStrictOrNull() ?: true,
            musicEnabled = kv["music"]?.toBooleanStrictOrNull() ?: true,
            hapticsEnabled = kv["haptics"]?.toBooleanStrictOrNull() ?: true,
            reducedMotion = kv["reduced_motion"]?.toBooleanStrictOrNull() ?: false,
            autoFireEnabled = kv["auto_fire"]?.toBooleanStrictOrNull() ?: true,
            autoClaimEnabled = kv["auto_claim"]?.toBooleanStrictOrNull() ?: false,
            controlScheme = kv["control_scheme"]?.let { name ->
                ControlScheme.entries.firstOrNull { it.name == name }
            } ?: ControlScheme.STICK,
            leftHandedHud = kv["left_handed"]?.toBooleanStrictOrNull() ?: false,
            defaultPreset = kv["default_preset"]?.let { name ->
                PresetMode.entries.firstOrNull { it.name == name }
            } ?: PresetMode.MODERN_TOUCH,
        )

        return CrucibleSaveData(
            modernHighScores = modernScores,
            classicHighScores = classicScores,
            timeAttackPbMs = pbList,
            timeAttackMedals = medalsList,
            unlockedTimeAttackWorld = unlockedTa,
            campaignResume = resume,
            settings = settings,
        )
    }

    fun insertHighScore(
        existing: List<HighScoreEntry>,
        score: Int,
        realmReached: Int,
        preset: PresetMode,
    ): Pair<List<HighScoreEntry>, Boolean> {
        if (score <= 0) return existing to false
        val prevBest = existing.maxOfOrNull { it.score } ?: 0
        val updated = (existing + HighScoreEntry(score, realmReached.coerceIn(1, 8), preset))
            .sortedWith(compareByDescending<HighScoreEntry> { it.score }.thenByDescending { it.realmReached })
            .take(5)
        return updated to (score > prevBest)
    }

    private fun encodeScores(scores: List<HighScoreEntry>): String {
        if (scores.isEmpty()) return ""
        return scores.take(5).joinToString(";") { "${it.score}:${it.realmReached}" }
    }

    private fun decodeScores(raw: String?, preset: PresetMode): List<HighScoreEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(';')
            .mapNotNull { entry ->
                val parts = entry.split(':')
                val score = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
                val realm = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 8) ?: 1
                if (score <= 0) null else HighScoreEntry(score, realm, preset)
            }
            .sortedByDescending { it.score }
            .take(5)
    }

    private fun decodeResume(raw: String?): CampaignResumeSnapshot? {
        if (raw.isNullOrBlank() || raw == "NONE") return null
        val p = raw.split(',')
        if (p.size < 9) return null
        val realmId = p[0].toIntOrNull()?.coerceIn(1, 8) ?: return null
        val preset = PresetMode.entries.firstOrNull { it.name == p[1] } ?: return null
        val score = p[2].toIntOrNull()?.coerceAtLeast(0) ?: return null
        val integrity = p[3].toIntOrNull()?.coerceIn(1, 9) ?: return null
        val maxIntegrity = p[4].toIntOrNull()?.coerceIn(1, 9) ?: return null
        val sealsMask = p[5].toIntOrNull() ?: 0
        val blastCharges = p[6].toIntOrNull()?.coerceIn(0, 6) ?: 0
        val maxBlast = p[7].toIntOrNull()?.coerceIn(1, 6) ?: 3
        val elapsedMs = p[8].toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        return CampaignResumeSnapshot(
            realmId = realmId,
            presetMode = preset,
            score = score,
            integrity = integrity,
            maxIntegrity = maxIntegrity,
            sealsMask = sealsMask,
            blastCharges = blastCharges,
            maxBlastCharges = maxBlast,
            campaignElapsedMs = elapsedMs,
        )
    }
}
