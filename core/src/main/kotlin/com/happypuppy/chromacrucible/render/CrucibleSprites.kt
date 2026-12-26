package com.happypuppy.chromacrucible.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.utils.Disposable

class CrucibleSprites : Disposable {
    val happyPuppyLogo: Texture? = loadOptional("images/happy_puppy_logo.png", Texture.TextureFilter.Linear)

    val bgTitleSanctum: Texture = loadRequired("sprites/bg_title_sanctum.png", Texture.TextureFilter.Nearest)
    val bgTitleMid: Texture = loadRequired("sprites/bg_title_mid.png", Texture.TextureFilter.Nearest)
    val bgRealmSpire: Texture = loadRequired("sprites/bg_realm_spire.png", Texture.TextureFilter.Nearest)
    val bgRealmFen: Texture = loadRequired("sprites/bg_realm_fen.png", Texture.TextureFilter.Nearest)
    val bgRealmCavern: Texture = loadRequired("sprites/bg_realm_cavern.png", Texture.TextureFilter.Nearest)
    val bgRealmClockwork: Texture = loadRequired("sprites/bg_realm_clockwork.png", Texture.TextureFilter.Nearest)
    val bgMidSpire: Texture = loadRequired("sprites/bg_mid_spire.png", Texture.TextureFilter.Nearest)
    val bgMidFen: Texture = loadRequired("sprites/bg_mid_fen.png", Texture.TextureFilter.Nearest)
    val bgMidCavern: Texture = loadRequired("sprites/bg_mid_cavern.png", Texture.TextureFilter.Nearest)
    val bgMidClockwork: Texture = loadRequired("sprites/bg_mid_clockwork.png", Texture.TextureFilter.Nearest)

    val orbAlembic: Texture = loadRequired("sprites/orb_alembic.png", Texture.TextureFilter.Nearest)
    val orbHoverAura: Texture = loadRequired("sprites/orb_hover_aura.png", Texture.TextureFilter.Nearest)
    val familiarTincta: Texture = loadRequired("sprites/familiar_tincta.png", Texture.TextureFilter.Nearest)
    val spherePigment: Texture = loadRequired("sprites/sphere_pigment.png", Texture.TextureFilter.Nearest)
    val dropletPaint: Texture = loadRequired("sprites/droplet_paint.png", Texture.TextureFilter.Nearest)
    val tokenPrism: Texture = loadRequired("sprites/token_prism.png", Texture.TextureFilter.Nearest)
    val anomalyOrb: Texture = loadRequired("sprites/anomaly_orb.png", Texture.TextureFilter.Nearest)
    val conduitGate: Texture = loadRequired("sprites/conduit_gate.png", Texture.TextureFilter.Nearest)
    val crucibleVessel: Texture = loadRequired("sprites/crucible_vessel.png", Texture.TextureFilter.Nearest)

    val enemyMote: Texture = loadRequired("sprites/enemy_mote.png", Texture.TextureFilter.Nearest)
    val enemySkipper: Texture = loadRequired("sprites/enemy_skipper.png", Texture.TextureFilter.Nearest)
    val enemySpinner: Texture = loadRequired("sprites/enemy_spinner.png", Texture.TextureFilter.Nearest)
    val enemyTurret: Texture = loadRequired("sprites/enemy_turret.png", Texture.TextureFilter.Nearest)
    val enemyRaider: Texture = loadRequired("sprites/enemy_raider.png", Texture.TextureFilter.Nearest)
    val enemyWarden: Texture = loadRequired("sprites/enemy_warden.png", Texture.TextureFilter.Nearest)
    val bossMalakor: Texture = loadRequired("sprites/boss_malakor.png", Texture.TextureFilter.Nearest)

    private val allTextures = listOfNotNull(
        happyPuppyLogo,
        bgTitleSanctum,
        bgTitleMid,
        bgRealmSpire,
        bgRealmFen,
        bgRealmCavern,
        bgRealmClockwork,
        bgMidSpire,
        bgMidFen,
        bgMidCavern,
        bgMidClockwork,
        orbAlembic,
        orbHoverAura,
        familiarTincta,
        spherePigment,
        dropletPaint,
        tokenPrism,
        anomalyOrb,
        conduitGate,
        crucibleVessel,
        enemyMote,
        enemySkipper,
        enemySpinner,
        enemyTurret,
        enemyRaider,
        enemyWarden,
        bossMalakor,
    )

    fun backdropForKey(key: String): Texture = when (key) {
        "bg_realm_spire" -> bgRealmSpire
        "bg_realm_fen" -> bgRealmFen
        "bg_realm_cavern" -> bgRealmCavern
        "bg_realm_clockwork" -> bgRealmClockwork
        else -> bgTitleSanctum
    }

    fun midBackdropForKey(key: String): Texture = when (key) {
        "bg_realm_spire" -> bgMidSpire
        "bg_realm_fen" -> bgMidFen
        "bg_realm_cavern" -> bgMidCavern
        "bg_realm_clockwork" -> bgMidClockwork
        else -> bgTitleMid
    }

    private fun loadRequired(path: String, filter: Texture.TextureFilter): Texture {
        return Texture(Gdx.files.internal(path)).apply {
            setFilter(filter, filter)
        }
    }

    private fun loadOptional(path: String, filter: Texture.TextureFilter): Texture? {
        val fh = Gdx.files.internal(path)
        if (!fh.exists()) return null
        return Texture(fh).apply {
            setFilter(filter, filter)
        }
    }

    override fun dispose() {
        for (tex in allTextures) {
            tex.dispose()
        }
    }
}
