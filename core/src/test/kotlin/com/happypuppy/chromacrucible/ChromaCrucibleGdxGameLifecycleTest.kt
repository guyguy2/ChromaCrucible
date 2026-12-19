package com.happypuppy.chromacrucible

import org.junit.Test

class ChromaCrucibleGdxGameLifecycleTest {

    @Test
    fun resizeBeforeCreate_doesNotThrow() {
        // gdx-backend-robovm invokes resize() via IOSUIViewController.viewDidLayoutSubviews
        // during UIWindow.setRootViewController(), before ApplicationAdapter.create() runs.
        val game = ChromaCrucibleGdxGame()
        game.resize(874, 402)
    }
}
