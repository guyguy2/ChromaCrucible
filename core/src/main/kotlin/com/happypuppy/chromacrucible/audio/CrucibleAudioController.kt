package com.happypuppy.chromacrucible.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.TimeUtils
import com.happypuppy.chromacrucible.platform.HapticKind
import com.happypuppy.chromacrucible.platform.PlatformBridge
import com.happypuppy.chromacrucible.sim.CrucibleSettings
import com.happypuppy.chromacrucible.sim.SimEventQueue
import com.happypuppy.chromacrucible.sim.SimEventType
import kotlin.random.Random

class CrucibleAudioController(
    private val platformBridge: PlatformBridge,
    private val minRepeatMs: Long = 50L,
) : Disposable {
    var soundEnabled: Boolean = true
    var musicEnabled: Boolean = true
    var hapticsEnabled: Boolean = true
    var reducedMotion: Boolean = false

    private val sounds = HashMap<String, Sound>(16)
    private val lastPlayedMs = HashMap<String, Long>(16)
    private var overtureMusic: Music? = null
    private var harvestMusic: Music? = null
    private var activeTrack: Music? = null

    private var trauma: Float = 0f
    var shakeX: Float = 0f
        private set
    var shakeY: Float = 0f
        private set

    init {
        registerSound("orb_bounce", "sfx/orb_bounce.wav")
        registerSound("laser_pulse", "sfx/laser_pulse.wav")
        registerSound("spread_spray", "sfx/spread_spray.wav")
        registerSound("droplet_chime", "sfx/droplet_chime.wav")
        registerSound("droplet_shatter", "sfx/droplet_shatter.wav")
        registerSound("cauldron_bubble", "sfx/cauldron_bubble.wav")
        registerSound("paint_splash", "sfx/paint_splash.wav")
        registerSound("prism_pickup", "sfx/prism_pickup.wav")
        registerSound("upgrade_claim", "sfx/upgrade_claim.wav")
        registerSound("smart_blast", "sfx/smart_blast.wav")
        registerSound("familiar_swoop", "sfx/familiar_swoop.wav")
        registerSound("conduit_warp", "sfx/conduit_warp.wav")
        registerSound("world_repaint", "sfx/world_repaint.wav")
        registerSound("orb_hit", "sfx/orb_hit.wav")
        registerSound("ui_tap", "sfx/ui_tap.wav")

        overtureMusic = loadMusic("music/chroma_overture.wav")
        harvestMusic = loadMusic("music/cauldron_harvest.wav")
    }

    fun applySettings(settings: CrucibleSettings, systemReducedMotion: Boolean) {
        soundEnabled = settings.soundEnabled
        musicEnabled = settings.musicEnabled
        hapticsEnabled = settings.hapticsEnabled
        reducedMotion = settings.reducedMotion || systemReducedMotion
        if (!musicEnabled) {
            pauseAllMusic()
        }
    }

    fun syncMusic(shouldPlay: Boolean, useHarvestTrack: Boolean) {
        if (!musicEnabled || !shouldPlay) {
            pauseAllMusic()
            return
        }
        val desired = if (useHarvestTrack) (harvestMusic ?: overtureMusic) else overtureMusic
        if (desired == null) return
        if (activeTrack != null && activeTrack !== desired && activeTrack!!.isPlaying) {
            activeTrack!!.pause()
        }
        activeTrack = desired
        if (!desired.isPlaying) {
            desired.play()
        }
    }

    fun pauseAllMusic() {
        if (overtureMusic?.isPlaying == true) overtureMusic?.pause()
        if (harvestMusic?.isPlaying == true) harvestMusic?.pause()
    }

    fun playUiTap() {
        playSfx("ui_tap", volume = 0.72f)
        triggerHaptic(HapticKind.TAP)
    }

    fun consumeEvents(events: SimEventQueue) {
        for (i in 0 until events.count) {
            val ev = events.get(i)
            when (ev.type) {
                SimEventType.ORB_BOUNCE -> playSfx("orb_bounce", volume = (0.45f + ev.scalar * 0.35f).coerceIn(0.35f, 0.9f), pitch = 0.88f + ev.scalar * 0.2f)
                SimEventType.LASER_PULSE -> playSfx("laser_pulse", volume = 0.42f, pitchJitter = 0.06f)
                SimEventType.SPREAD_SPRAY -> playSfx("spread_spray", volume = 0.55f, pitchJitter = 0.04f)
                SimEventType.DROPLET_CATCH -> {
                    playSfx("droplet_chime", volume = 0.82f, pitch = 0.85f + ev.scalar * 0.55f)
                    triggerHaptic(HapticKind.PICKUP)
                }
                SimEventType.DROPLET_SHATTER -> playSfx("droplet_shatter", volume = 0.40f, pitchJitter = 0.08f)
                SimEventType.CAULDRON_BUBBLE -> playSfx("cauldron_bubble", volume = 0.65f, pitch = 0.9f + ev.scalar * 0.3f)
                SimEventType.PAINT_SPLASH -> {
                    playSfx("paint_splash", volume = 0.78f, pitchJitter = 0.05f)
                    addTrauma(0.18f)
                }
                SimEventType.PRISM_PICKUP -> {
                    playSfx("prism_pickup", volume = 0.85f)
                    triggerHaptic(HapticKind.PICKUP)
                }
                SimEventType.UPGRADE_CLAIM -> {
                    playSfx("upgrade_claim", volume = 0.90f)
                    triggerHaptic(HapticKind.PICKUP)
                }
                SimEventType.SMART_BLAST -> {
                    playSfx("smart_blast", volume = 0.95f)
                    triggerHaptic(HapticKind.BLAST)
                    addTrauma(0.62f)
                }
                SimEventType.FAMILIAR_SWOOP -> playSfx("familiar_swoop", volume = 0.65f, pitchJitter = 0.05f)
                SimEventType.CONDUIT_WARP -> {
                    playSfx("conduit_warp", volume = 0.80f)
                    triggerHaptic(HapticKind.WARP)
                }
                SimEventType.WORLD_REPAINT -> {
                    playSfx("world_repaint", volume = 0.95f)
                    triggerHaptic(HapticKind.BLAST)
                    addTrauma(0.45f)
                }
                SimEventType.ORB_HIT -> {
                    playSfx("orb_hit", volume = 0.92f)
                    triggerHaptic(HapticKind.HIT)
                    addTrauma(0.55f * ev.scalar.coerceAtLeast(0.5f))
                }
                SimEventType.BONUS_LIFE -> {
                    playSfx("upgrade_claim", volume = 0.95f, pitch = 1.15f)
                    triggerHaptic(HapticKind.PICKUP)
                }
                SimEventType.ANOMALY_TRIGGER -> {
                    playSfx("prism_pickup", volume = 0.85f, pitch = 0.82f)
                    triggerHaptic(HapticKind.WARP)
                }
                SimEventType.BOSS_PHASE_SHIFT -> {
                    playSfx("conduit_warp", volume = 0.88f, pitch = 0.78f)
                    addTrauma(0.32f)
                }
                SimEventType.BOSS_DEFEATED -> {
                    playSfx("smart_blast", volume = 1.0f)
                    playSfx("world_repaint", volume = 1.0f)
                    triggerHaptic(HapticKind.BLAST)
                    addTrauma(0.85f)
                }
            }
        }
    }

    fun updateShake(dt: Float, maxOffset: Float = 10f) {
        if (reducedMotion || trauma <= 0f) {
            trauma = 0f
            shakeX = 0f
            shakeY = 0f
            return
        }
        trauma = (trauma - 2.6f * dt.coerceAtMost(0.05f)).coerceAtLeast(0f)
        val mag = trauma * trauma * maxOffset
        shakeX = (Random.nextFloat() * 2f - 1f) * mag
        shakeY = (Random.nextFloat() * 2f - 1f) * mag
    }

    fun stepShake(dt: Float, maxOffset: Float = 10f): Pair<Float, Float> {
        updateShake(dt, maxOffset)
        return shakeX to shakeY
    }

    private fun addTrauma(amount: Float) {
        if (reducedMotion) return
        trauma = (trauma + amount).coerceIn(0f, 1f)
    }

    private fun triggerHaptic(kind: HapticKind) {
        if (hapticsEnabled) {
            platformBridge.vibrate(kind)
        }
    }

    private fun playSfx(key: String, volume: Float = 0.85f, pitch: Float = 1f, pitchJitter: Float = 0f) {
        if (!soundEnabled) return
        val sfx = sounds[key] ?: return
        val now = TimeUtils.millis()
        val prev = lastPlayedMs[key] ?: 0L
        if (now - prev < minRepeatMs) return
        lastPlayedMs[key] = now
        val p = if (pitchJitter > 0f) pitch + (Random.nextFloat() * 2f - 1f) * pitchJitter else pitch
        sfx.play(volume, p.coerceIn(0.5f, 2f), 0f)
    }

    private fun registerSound(key: String, path: String) {
        val fh = Gdx.files.internal(path)
        if (fh.exists()) {
            sounds[key] = Gdx.audio.newSound(fh)
        }
    }

    private fun loadMusic(path: String): Music? {
        val fh = Gdx.files.internal(path)
        if (!fh.exists()) return null
        return Gdx.audio.newMusic(fh).apply {
            isLooping = true
            volume = 0.45f
        }
    }

    override fun dispose() {
        pauseAllMusic()
        sounds.values.forEach { it.dispose() }
        sounds.clear()
        overtureMusic?.dispose()
        harvestMusic?.dispose()
        overtureMusic = null
        harvestMusic = null
        activeTrack = null
    }
}
