package com.happypuppy.chromacrucible

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.chromacrucible.audio.CrucibleAudioController
import com.happypuppy.chromacrucible.input.CrucibleControls
import com.happypuppy.chromacrucible.platform.GdxPreferencesStore
import com.happypuppy.chromacrucible.platform.NoOpPlatformBridge
import com.happypuppy.chromacrucible.platform.PlatformBridge
import com.happypuppy.chromacrucible.platform.PreferencesStore
import com.happypuppy.chromacrucible.render.ChromaRevealShader
import com.happypuppy.chromacrucible.render.CrucibleSprites
import com.happypuppy.chromacrucible.render.CrucibleWorldRenderer
import com.happypuppy.chromacrucible.sim.ControlScheme
import com.happypuppy.chromacrucible.sim.CrucibleEngine
import com.happypuppy.chromacrucible.sim.CrucibleSaveCodec
import com.happypuppy.chromacrucible.sim.CrucibleSaveData
import com.happypuppy.chromacrucible.sim.GameMode
import com.happypuppy.chromacrucible.sim.GamePhase
import com.happypuppy.chromacrucible.sim.PresetMode
import com.happypuppy.chromacrucible.sim.RealmCatalog
import com.happypuppy.chromacrucible.ui.CrucibleTypography
import com.happypuppy.chromacrucible.ui.CrucibleUiOverlay
import com.happypuppy.chromacrucible.ui.GameUiPalette
import com.happypuppy.chromacrucible.ui.HighScoreTab
import com.happypuppy.chromacrucible.ui.ScreenRoute
import com.happypuppy.chromacrucible.ui.StartupSplashController
import com.happypuppy.chromacrucible.ui.UiAction
import com.happypuppy.chromacrucible.ui.UiLayoutCalculator
import com.happypuppy.chromacrucible.ui.UiViewportFrame

class ChromaCrucibleGdxGame(
    private val platformBridge: PlatformBridge = NoOpPlatformBridge,
    private val storeFactory: () -> PreferencesStore = { GdxPreferencesStore() },
) : ApplicationAdapter() {

    private lateinit var worldCamera: OrthographicCamera
    private lateinit var worldViewport: ExtendViewport
    private lateinit var uiCamera: OrthographicCamera
    private lateinit var uiViewport: ExtendViewport

    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer
    private lateinit var font: BitmapFont
    private var fontScaleFactor: Float = CrucibleTypography.ARCADE_FONT_SCALE_FACTOR

    private lateinit var sprites: CrucibleSprites
    private lateinit var revealShader: ChromaRevealShader
    private lateinit var worldRenderer: CrucibleWorldRenderer
    private lateinit var audio: CrucibleAudioController
    private lateinit var controls: CrucibleControls
    private lateinit var uiOverlay: CrucibleUiOverlay

    private lateinit var store: PreferencesStore
    private lateinit var saveData: CrucibleSaveData
    private val engine = CrucibleEngine()
    private val splash = StartupSplashController()

    private var route: ScreenRoute = ScreenRoute.SPLASH
    private var routeBeforeSubModal: ScreenRoute = ScreenRoute.TITLE
    private var lastRealmRecorded: Int = 1
    private var runOutcomeRecorded: Boolean = false
    private var animTime: Float = 0f
    private var firstFrameNotified: Boolean = false
    private var cachedCatchBack: Boolean? = null

    private val touchUi = Vector2()

    override fun create() {
        worldCamera = OrthographicCamera()
        worldViewport = ExtendViewport(UiLayoutCalculator.BASE_WORLD_W, UiLayoutCalculator.BASE_WORLD_H, worldCamera)
        worldViewport.apply(true)

        uiCamera = OrthographicCamera()
        uiViewport = ExtendViewport(UiLayoutCalculator.BASE_WORLD_W, UiLayoutCalculator.BASE_WORLD_H, uiCamera)
        uiViewport.apply(true)

        batch = SpriteBatch()
        shapes = ShapeRenderer()

        val fntFile = Gdx.files.internal("fonts/arcade_ui.fnt")
        if (fntFile.exists()) {
            font = BitmapFont(fntFile).apply {
                region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                setUseIntegerPositions(false)
                setFixedWidthGlyphs("0123456789")
            }
            fontScaleFactor = CrucibleTypography.ARCADE_FONT_SCALE_FACTOR
        } else {
            font = BitmapFont().apply {
                region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                setFixedWidthGlyphs("0123456789")
            }
            fontScaleFactor = CrucibleTypography.FALLBACK_FONT_SCALE_FACTOR
        }

        store = storeFactory()
        saveData = CrucibleSaveCodec.decode(store.getString(SAVE_KEY, ""))

        sprites = CrucibleSprites()
        revealShader = ChromaRevealShader()
        worldRenderer = CrucibleWorldRenderer(sprites, revealShader, fontScaleFactor)
        audio = CrucibleAudioController(platformBridge).apply {
            applySettings(saveData.settings, platformBridge.isSystemReducedMotion())
        }
        controls = CrucibleControls()
        uiOverlay = CrucibleUiOverlay(sprites, fontScaleFactor, platformBridge).apply {
            setupSelectedPreset = saveData.settings.defaultPreset
        }

        engine.setHighScore(saveData.overallBestScore())
        installInputProcessor()

        if (Gdx.graphics.width > 0 && Gdx.graphics.height > 0) {
            worldViewport.update(Gdx.graphics.width, Gdx.graphics.height, false)
            uiViewport.update(Gdx.graphics.width, Gdx.graphics.height, true)
        }
    }

    override fun resize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        if (!::worldViewport.isInitialized || !::uiViewport.isInitialized) return
        worldViewport.update(width, height, false)
        uiViewport.update(width, height, true)
    }

    override fun render() {
        val rawDt = Gdx.graphics.deltaTime
        val dt = rawDt.coerceIn(0f, 0.05f)
        animTime += dt

        val systemReducedMotion = platformBridge.isSystemReducedMotion()
        val effectiveReducedMotion = saveData.settings.reducedMotion || systemReducedMotion
        audio.applySettings(saveData.settings, systemReducedMotion)

        if (route == ScreenRoute.SPLASH) {
            splash.step(rawDt, effectiveReducedMotion)
            if (!splash.isActive) {
                route = ScreenRoute.TITLE
            }
        }

        val frame = computeUiFrame()
        val geo = UiLayoutCalculator.computeGameplayControls(
            frame,
            leftHandedHud = saveData.settings.leftHandedHud,
            autoFireEnabled = saveData.settings.autoFireEnabled,
        )

        if (route == ScreenRoute.PLAYING && (engine.phase == GamePhase.PLAYING || engine.phase == GamePhase.BONUS_WAVE)) {
            val input = controls.pollInput(
                dt = dt,
                autoFireEnabled = saveData.settings.autoFireEnabled,
                autoClaimEnabled = saveData.settings.autoClaimEnabled,
                scheme = saveData.settings.controlScheme,
            )
            engine.stepFrame(rawDt, input)
            audio.consumeEvents(engine.events)
            worldRenderer.updateCamera(engine.orb.x, engine.orb.facingDir, dt)
            syncSimPhaseTransitions()
        }

        // Sync music & Android BACK interception
        val inGameplayMusic = route == ScreenRoute.PLAYING || route == ScreenRoute.SANCTUARY_LAB
        val useHarvest = engine.phase == GamePhase.BONUS_WAVE || engine.phase == GamePhase.SANCTUARY_LAB
        audio.syncMusic(shouldPlay = route != ScreenRoute.SPLASH && inGameplayMusic, useHarvestTrack = useHarvest)
        updateCatchBackKey()

        val (shakeX, shakeY) = audio.stepShake(dt)

        Gdx.gl.glClearColor(GameUiPalette.BG_CANVAS.r, GameUiPalette.BG_CANVAS.g, GameUiPalette.BG_CANVAS.b, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        // Render world if not strictly in READY Title screen
        if (engine.phase != GamePhase.READY && route != ScreenRoute.SPLASH) {
            worldViewport.apply()
            worldRenderer.render(
                worldViewport = worldViewport,
                worldCamera = worldCamera,
                batch = batch,
                shapes = shapes,
                font = font,
                engine = engine,
                shakeX = shakeX,
                shakeY = shakeY,
                reducedMotion = effectiveReducedMotion,
            )
        }

        // Render UI & touch deck in screen-fixed uiViewport
        uiViewport.apply(true)
        batch.projectionMatrix = uiCamera.combined
        shapes.projectionMatrix = uiCamera.combined

        if (route == ScreenRoute.PLAYING) {
            controls.render(
                shapes = shapes,
                batch = batch,
                font = font,
                fontScaleFactor = fontScaleFactor,
                geo = geo,
                upgradeBar = engine.upgradeBar,
                blastCharges = engine.orb.smartBlastCharges,
                autoFireEnabled = saveData.settings.autoFireEnabled,
                scheme = saveData.settings.controlScheme,
                pulseTime = animTime,
                reducedMotion = effectiveReducedMotion,
            )
        }

        uiOverlay.render(
            batch = batch,
            shapes = shapes,
            font = font,
            route = route,
            frame = frame,
            engine = engine,
            saveData = saveData,
            settings = saveData.settings,
            geo = geo,
            splash = splash,
            animTime = animTime,
            reducedMotion = effectiveReducedMotion,
        )

        if (!firstFrameNotified) {
            firstFrameNotified = true
            platformBridge.onFirstFrameRendered()
        }
    }

    override fun pause() {
        if (engine.phase == GamePhase.PLAYING || engine.phase == GamePhase.BONUS_WAVE) {
            engine.pauseIfPlaying()
            if (route == ScreenRoute.PLAYING) {
                route = ScreenRoute.PAUSED
            }
            persistCampaignResume()
        }
        controls.reset()
        audio.pauseAllMusic()
    }

    override fun dispose() {
        revealShader.dispose()
        sprites.dispose()
        audio.dispose()
        batch.dispose()
        shapes.dispose()
        font.dispose()
    }

    private fun computeUiFrame(): UiViewportFrame {
        return UiLayoutCalculator.computeFrame(
            uiWorldW = uiViewport.worldWidth,
            uiWorldH = uiViewport.worldHeight,
            cameraPosX = uiCamera.position.x,
            cameraPosY = uiCamera.position.y,
            safePx = platformBridge.safeAreaInsets(),
            screenW = Gdx.graphics.width.toFloat(),
            screenH = Gdx.graphics.height.toFloat(),
            gdxUnitsPerDp = platformBridge.gdxUnitsPerDp(),
        )
    }

    private fun syncSimPhaseTransitions() {
        if (engine.currentRealmIndex != lastRealmRecorded) {
            lastRealmRecorded = engine.currentRealmIndex
            if (engine.gameMode == GameMode.CAMPAIGN && engine.currentRealmIndex > saveData.unlockedTimeAttackWorld) {
                saveData = saveData.copy(unlockedTimeAttackWorld = engine.currentRealmIndex)
                saveToStore()
            }
            persistCampaignResume()
        }

        when (engine.phase) {
            GamePhase.SANCTUARY_LAB -> {
                if (route != ScreenRoute.SANCTUARY_LAB) {
                    controls.reset()
                    route = ScreenRoute.SANCTUARY_LAB
                    persistCampaignResume()
                }
            }
            GamePhase.LEVEL_COMPLETE -> {
                if (route != ScreenRoute.LEVEL_COMPLETE) {
                    controls.reset()
                    recordRunOutcome()
                    route = ScreenRoute.LEVEL_COMPLETE
                }
            }
            GamePhase.GAME_OVER -> {
                if (route != ScreenRoute.GAME_OVER) {
                    controls.reset()
                    recordRunOutcome()
                    route = ScreenRoute.GAME_OVER
                }
            }
            GamePhase.CAMPAIGN_VICTORY -> {
                if (route != ScreenRoute.CAMPAIGN_VICTORY) {
                    controls.reset()
                    recordRunOutcome()
                    route = ScreenRoute.CAMPAIGN_VICTORY
                }
            }
            else -> Unit
        }
    }

    private fun recordRunOutcome() {
        if (runOutcomeRecorded) return
        runOutcomeRecorded = true
        var updated = saveData

        if (engine.gameMode == GameMode.CAMPAIGN) {
            val (nextList, isBest) = if (engine.presetMode == PresetMode.MODERN_TOUCH) {
                CrucibleSaveCodec.insertHighScore(updated.modernHighScores, engine.score, engine.currentRealmIndex, PresetMode.MODERN_TOUCH)
            } else {
                CrucibleSaveCodec.insertHighScore(updated.classicHighScores, engine.score, engine.currentRealmIndex, PresetMode.CLASSIC_BOUNCE)
            }
            uiOverlay.isNewBestFlag = isBest
            updated = if (engine.presetMode == PresetMode.MODERN_TOUCH) {
                updated.copy(modernHighScores = nextList, campaignResume = null)
            } else {
                updated.copy(classicHighScores = nextList, campaignResume = null)
            }
        } else if (engine.phase == GamePhase.LEVEL_COMPLETE) {
            val idx = if (engine.gameMode == GameMode.TIME_ATTACK_SPRINT) 0 else engine.currentRealmIndex.coerceIn(1, 8)
            val prevPb = updated.timeAttackPbMs.getOrElse(idx) { 0L }
            val pbList = updated.timeAttackPbMs.toMutableList()
            val medalList = updated.timeAttackMedals.toMutableList()
            val isNewPb = prevPb == 0L || engine.runElapsedMs < prevPb
            if (isNewPb) {
                pbList[idx] = engine.runElapsedMs
            }
            if (engine.lastEarnedMedal.rank > medalList[idx].rank) {
                medalList[idx] = engine.lastEarnedMedal
            }
            uiOverlay.isNewBestFlag = isNewPb
            updated = updated.copy(timeAttackPbMs = pbList, timeAttackMedals = medalList)
        } else {
            uiOverlay.isNewBestFlag = false
        }

        saveData = updated
        engine.setHighScore(saveData.overallBestScore())
        saveToStore()
    }

    private fun persistCampaignResume() {
        val snap = engine.buildResumeSnapshot() ?: return
        saveData = saveData.copy(campaignResume = snap)
        saveToStore()
    }

    private fun saveToStore() {
        store.putString(SAVE_KEY, CrucibleSaveCodec.encode(saveData))
        store.flush()
    }

    private fun handleAction(action: UiAction) {
        audio.playUiTap()
        when (action) {
            UiAction.SkipSplash -> {
                if (splash.skip()) route = ScreenRoute.TITLE
            }
            UiAction.ResumeCampaign -> {
                val snap = saveData.campaignResume ?: return
                runOutcomeRecorded = false
                uiOverlay.isNewBestFlag = false
                engine.startCampaign(snap.presetMode, resumeSnapshot = snap)
                lastRealmRecorded = engine.currentRealmIndex
                worldRenderer.resetCamera(engine.orb.x)
                controls.reset()
                route = ScreenRoute.PLAYING
            }
            is UiAction.OpenSetup -> {
                uiOverlay.setupTimeAttackTab = action.timeAttack
                uiOverlay.setupSelectedPreset = saveData.settings.defaultPreset
                route = ScreenRoute.PLAY_SETUP
            }
            is UiAction.ToggleSetupTab -> uiOverlay.setupTimeAttackTab = action.timeAttack
            is UiAction.SelectSetupPreset -> uiOverlay.setupSelectedPreset = action.preset
            UiAction.OpenHighScores -> {
                if (route != ScreenRoute.CONFIRM_RESET_SCORES) {
                    routeBeforeSubModal = if (route == ScreenRoute.TITLE || route == ScreenRoute.PAUSED) route else ScreenRoute.TITLE
                }
                route = ScreenRoute.HIGH_SCORES
            }
            UiAction.OpenSettings -> {
                if (route != ScreenRoute.ABOUT) {
                    routeBeforeSubModal = route
                }
                route = ScreenRoute.SETTINGS
            }
            UiAction.OpenAbout -> {
                if (route != ScreenRoute.SETTINGS) {
                    routeBeforeSubModal = route
                }
                route = ScreenRoute.ABOUT
            }
            UiAction.CloseSubModal -> {
                route = if (route == ScreenRoute.ABOUT && routeBeforeSubModal == ScreenRoute.SETTINGS) {
                    ScreenRoute.SETTINGS
                } else if (route == ScreenRoute.PLAY_SETUP || route == ScreenRoute.HIGH_SCORES) {
                    ScreenRoute.TITLE
                } else {
                    routeBeforeSubModal
                }
            }
            is UiAction.StartCampaign -> {
                runOutcomeRecorded = false
                uiOverlay.isNewBestFlag = false
                engine.startCampaign(action.preset, startRealmId = 1)
                lastRealmRecorded = engine.currentRealmIndex
                worldRenderer.resetCamera(engine.orb.x)
                controls.reset()
                persistCampaignResume()
                route = ScreenRoute.PLAYING
            }
            is UiAction.StartTimeAttackRealm -> {
                runOutcomeRecorded = false
                uiOverlay.isNewBestFlag = false
                engine.startTimeAttackRealm(action.realmId, saveData.settings.defaultPreset)
                lastRealmRecorded = engine.currentRealmIndex
                worldRenderer.resetCamera(engine.orb.x)
                controls.reset()
                route = ScreenRoute.PLAYING
            }
            UiAction.StartTimeAttackSprint -> {
                runOutcomeRecorded = false
                uiOverlay.isNewBestFlag = false
                engine.startTimeAttackSprint(saveData.settings.defaultPreset)
                lastRealmRecorded = engine.currentRealmIndex
                worldRenderer.resetCamera(engine.orb.x)
                controls.reset()
                route = ScreenRoute.PLAYING
            }
            UiAction.PauseGame -> {
                engine.pauseIfPlaying()
                controls.reset()
                route = ScreenRoute.PAUSED
            }
            UiAction.ResumeGame -> {
                engine.resumeFromPause()
                controls.reset()
                route = ScreenRoute.PLAYING
            }
            UiAction.RequestRestart -> route = ScreenRoute.CONFIRM_RESTART
            UiAction.ConfirmRestart -> {
                runOutcomeRecorded = false
                uiOverlay.isNewBestFlag = false
                when (engine.gameMode) {
                    GameMode.CAMPAIGN -> engine.startCampaign(engine.presetMode, startRealmId = 1)
                    GameMode.TIME_ATTACK_REALM -> engine.startTimeAttackRealm(engine.currentRealmIndex, engine.presetMode)
                    GameMode.TIME_ATTACK_SPRINT -> engine.startTimeAttackSprint(engine.presetMode)
                }
                worldRenderer.resetCamera(engine.orb.x)
                controls.reset()
                route = ScreenRoute.PLAYING
            }
            UiAction.RequestMainMenu -> route = ScreenRoute.CONFIRM_MAIN_MENU
            UiAction.ConfirmMainMenu -> {
                persistCampaignResume()
                engine.returnToReady()
                controls.reset()
                route = ScreenRoute.TITLE
            }
            is UiAction.SelectSanctuarySeal -> {
                engine.selectSanctuarySeal(action.seal)
                worldRenderer.resetCamera(engine.orb.x)
                controls.reset()
                route = if (engine.phase == GamePhase.CAMPAIGN_VICTORY) ScreenRoute.CAMPAIGN_VICTORY else ScreenRoute.PLAYING
                persistCampaignResume()
            }
            UiAction.SkipSanctuary -> {
                engine.skipSanctuaryToNextRealm()
                worldRenderer.resetCamera(engine.orb.x)
                controls.reset()
                route = ScreenRoute.PLAYING
                persistCampaignResume()
            }
            UiAction.PlayAgain -> handleAction(UiAction.ConfirmRestart)
            is UiAction.SwitchHighScoreTab -> uiOverlay.highScoreTab = action.tab
            UiAction.RequestResetScores -> route = ScreenRoute.CONFIRM_RESET_SCORES
            UiAction.ConfirmResetScores -> {
                saveData = saveData.copy(
                    modernHighScores = emptyList(),
                    classicHighScores = emptyList(),
                    timeAttackPbMs = List(9) { 0L },
                    timeAttackMedals = List(9) { RealmCatalog.medalForRealm(1, 999_999L) },
                )
                saveToStore()
                engine.setHighScore(0)
                route = ScreenRoute.HIGH_SCORES
            }
            UiAction.ToggleSound -> updateSettings { it.copy(soundEnabled = !it.soundEnabled) }
            UiAction.ToggleMusic -> updateSettings { it.copy(musicEnabled = !it.musicEnabled) }
            UiAction.ToggleHaptics -> updateSettings { it.copy(hapticsEnabled = !it.hapticsEnabled) }
            UiAction.ToggleReducedMotion -> updateSettings { it.copy(reducedMotion = !it.reducedMotion) }
            UiAction.CycleDefaultPreset -> updateSettings {
                it.copy(defaultPreset = if (it.defaultPreset == PresetMode.MODERN_TOUCH) PresetMode.CLASSIC_BOUNCE else PresetMode.MODERN_TOUCH)
            }
            UiAction.ToggleControlScheme -> updateSettings {
                it.copy(controlScheme = if (it.controlScheme == ControlScheme.STICK) ControlScheme.RELATIVE_DRAG else ControlScheme.STICK)
            }
            UiAction.ToggleAutoFire -> updateSettings { it.copy(autoFireEnabled = !it.autoFireEnabled) }
            UiAction.ToggleAutoClaim -> updateSettings { it.copy(autoClaimEnabled = !it.autoClaimEnabled) }
            UiAction.ToggleLeftHanded -> updateSettings { it.copy(leftHandedHud = !it.leftHandedHud) }
            UiAction.OpenPrivacyPolicy -> platformBridge.openPrivacyPolicy()
            UiAction.OpenRateApp -> platformBridge.openStoreReview()
        }
    }

    private fun updateSettings(transform: (com.happypuppy.chromacrucible.sim.CrucibleSettings) -> com.happypuppy.chromacrucible.sim.CrucibleSettings) {
        saveData = saveData.copy(settings = transform(saveData.settings))
        audio.applySettings(saveData.settings, platformBridge.isSystemReducedMotion())
        saveToStore()
    }

    private fun updateCatchBackKey() {
        val shouldCatch = route != ScreenRoute.TITLE
        if (cachedCatchBack != shouldCatch) {
            cachedCatchBack = shouldCatch
            Gdx.input.setCatchKey(Input.Keys.BACK, shouldCatch)
        }
    }

    private fun handleBackKey(): Boolean {
        return when (route) {
            ScreenRoute.SPLASH -> {
                handleAction(UiAction.SkipSplash)
                true
            }
            ScreenRoute.PLAYING -> {
                handleAction(UiAction.PauseGame)
                true
            }
            ScreenRoute.PAUSED -> {
                handleAction(UiAction.ResumeGame)
                true
            }
            ScreenRoute.CONFIRM_RESTART, ScreenRoute.CONFIRM_MAIN_MENU -> {
                route = ScreenRoute.PAUSED
                true
            }
            ScreenRoute.CONFIRM_RESET_SCORES -> {
                route = ScreenRoute.HIGH_SCORES
                true
            }
            ScreenRoute.SETTINGS, ScreenRoute.ABOUT, ScreenRoute.PLAY_SETUP, ScreenRoute.HIGH_SCORES -> {
                handleAction(UiAction.CloseSubModal)
                true
            }
            ScreenRoute.LEVEL_COMPLETE, ScreenRoute.GAME_OVER, ScreenRoute.CAMPAIGN_VICTORY -> {
                handleAction(UiAction.ConfirmMainMenu)
                true
            }
            ScreenRoute.TITLE, ScreenRoute.SANCTUARY_LAB -> false
        }
    }

    private fun installInputProcessor() {
        Gdx.input.inputProcessor = object : InputAdapter() {
            override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                uiViewport.unproject(touchUi.set(screenX.toFloat(), screenY.toFloat()))
                val ux = touchUi.x
                val uy = touchUi.y

                if (route != ScreenRoute.PLAYING) {
                    uiOverlay.handleTap(ux, uy)?.let { action ->
                        handleAction(action)
                    }
                    return true // Overlay input isolation: block passthrough
                }

                val frame = computeUiFrame()
                val geo = UiLayoutCalculator.computeGameplayControls(
                    frame,
                    leftHandedHud = saveData.settings.leftHandedHud,
                    autoFireEnabled = saveData.settings.autoFireEnabled,
                )
                if (geo.pauseButton.contains(ux, uy)) {
                    handleAction(UiAction.PauseGame)
                    return true
                }
                return controls.onTouchDown(
                    pointer = pointer,
                    ux = ux,
                    uy = uy,
                    geo = geo,
                    scheme = saveData.settings.controlScheme,
                    autoFireEnabled = saveData.settings.autoFireEnabled,
                )
            }

            override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
                if (route != ScreenRoute.PLAYING) return true
                uiViewport.unproject(touchUi.set(screenX.toFloat(), screenY.toFloat()))
                val frame = computeUiFrame()
                val geo = UiLayoutCalculator.computeGameplayControls(
                    frame,
                    leftHandedHud = saveData.settings.leftHandedHud,
                    autoFireEnabled = saveData.settings.autoFireEnabled,
                )
                return controls.onTouchDragged(pointer, touchUi.x, touchUi.y, geo, saveData.settings.controlScheme)
            }

            override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (route != ScreenRoute.PLAYING) return true
                return controls.onTouchUp(pointer)
            }

            override fun keyDown(keycode: Int): Boolean {
                if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE) {
                    return handleBackKey()
                }
                if (keycode == Input.Keys.P && route == ScreenRoute.PLAYING) {
                    handleAction(UiAction.PauseGame)
                    return true
                }
                if (route == ScreenRoute.PLAYING) {
                    return controls.onKeyDown(keycode)
                }
                return false
            }
        }
    }

    companion object {
        private const val SAVE_KEY = "chroma_crucible_save_v1"
    }
}
