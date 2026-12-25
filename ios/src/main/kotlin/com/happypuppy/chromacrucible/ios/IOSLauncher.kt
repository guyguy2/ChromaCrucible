package com.happypuppy.chromacrucible.ios

import com.badlogic.gdx.backends.iosrobovm.IOSApplication
import com.badlogic.gdx.backends.iosrobovm.IOSApplicationConfiguration
import com.badlogic.gdx.graphics.glutils.HdpiMode
import com.happypuppy.chromacrucible.ChromaCrucibleGdxGame
import org.robovm.apple.foundation.NSAutoreleasePool
import org.robovm.apple.foundation.NSBundle
import org.robovm.apple.uikit.UIApplication
import org.robovm.objc.ObjCClass

class IOSLauncher : IOSApplication.Delegate() {
    internal var iosApplication: IOSApplication? = null
        private set
    internal var platformBridge: IosPlatformBridge? = null
        private set

    override fun createApplication(): IOSApplication {
        val config = IOSApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useHaptics = false
            allowIpod = true
            statusBarVisible = false
            orientationPortrait = false
            orientationLandscape = true
            hdpiMode = HdpiMode.Logical
        }
        val (versionName, versionCode) = readBundleVersion()
        val bridge = IosPlatformBridge(
            appVersionName = versionName,
            appVersionCode = versionCode,
            iosAppProvider = { iosApplication },
            appleAppId = APPLE_APP_ID,
        )
        platformBridge = bridge
        return IOSApplication(
            ChromaCrucibleGdxGame(platformBridge = bridge),
            config,
        ).also { iosApplication = it }
    }

    override fun didBecomeActive(application: UIApplication?) {
        super.didBecomeActive(application)
        platformBridge?.refreshMetrics()
    }

    private fun readBundleVersion(): Pair<String, Int> {
        return try {
            val bundle = NSBundle.getMainBundle()
            val versionName = bundle.getInfoDictionaryObject("CFBundleShortVersionString")
                ?.toString()
                ?.takeIf { it.isNotBlank() }
                ?: DEFAULT_VERSION_NAME
            val versionCode = bundle.getInfoDictionaryObject("CFBundleVersion")
                ?.toString()
                ?.toIntOrNull()
                ?: DEFAULT_VERSION_CODE
            versionName to versionCode
        } catch (_: Throwable) {
            DEFAULT_VERSION_NAME to DEFAULT_VERSION_CODE
        }
    }

    companion object {
        private const val DEFAULT_VERSION_NAME = "1.0.0"
        private const val DEFAULT_VERSION_CODE = 1
        private const val APPLE_APP_ID = ""

        @JvmStatic
        fun main(argv: Array<String>) {
            val pool = NSAutoreleasePool()
            ObjCClass.getByType(IOSSceneDelegate::class.java)
            UIApplication.main<UIApplication, IOSLauncher>(argv, null, IOSLauncher::class.java)
            pool.close()
        }
    }
}
