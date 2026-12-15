package com.happypuppy.chromacrucible

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidSplashContractTest {

    @Test
    fun splashThemeResourcesAndBrandAssetsMatchCanvasContract() {
        val appDir = resolveAppDir()
        val colorsXml = File(appDir, "src/main/res/values/colors.xml").readText()
        val stylesXml = File(appDir, "src/main/res/values/styles.xml").readText()
        val stylesV31Xml = File(appDir, "src/main/res/values-v31/styles.xml").readText()
        val manifestXml = File(appDir, "src/main/AndroidManifest.xml").readText()
        val launcherKt = File(appDir, "src/main/java/com/happypuppy/chromacrucible/AndroidLauncher.kt").readText()
        val splashIcon = File(appDir, "src/main/res/drawable/ic_splash.xml")
        val splashBranding = File(appDir, "src/main/res/drawable-xxxhdpi/splash_branding_happy_puppy.webp")
        val splashBrandingNight = File(appDir, "src/main/res/drawable-night-xxxhdpi/splash_branding_happy_puppy.webp")
        val studioLogo = File(appDir, "src/main/assets/images/happy_puppy_logo.png")

        assertTrue("colors.xml must pin #0B1020", colorsXml.contains("#0B1020", ignoreCase = true))
        assertTrue("styles.xml must define Theme.ChromaCrucible", stylesXml.contains("Theme.ChromaCrucible"))
        assertTrue("styles.xml must define Theme.ChromaCrucible.Starting", stylesXml.contains("Theme.ChromaCrucible.Starting"))
        assertTrue("styles.xml must inherit Theme.SplashScreen", stylesXml.contains("Theme.SplashScreen"))
        assertTrue("values-v31/styles.xml must set windowSplashScreenBrandingImage", stylesV31Xml.contains("windowSplashScreenBrandingImage"))
        assertTrue("AndroidManifest.xml must apply Theme.ChromaCrucible", manifestXml.contains("@style/Theme.ChromaCrucible"))
        assertTrue("AndroidManifest.xml must apply Theme.ChromaCrucible.Starting", manifestXml.contains("@style/Theme.ChromaCrucible.Starting"))
        assertTrue("AndroidLauncher must installSplashScreen with 1200ms safety cap", launcherKt.contains("installSplashScreen()") && launcherKt.contains("1_200L"))
        assertTrue("res/drawable/ic_splash.xml must exist", splashIcon.exists() && splashIcon.length() > 0L)
        assertTrue("res/drawable-xxxhdpi/splash_branding_happy_puppy.webp must exist", splashBranding.exists() && splashBranding.length() > 0L)
        assertTrue("res/drawable-night-xxxhdpi/splash_branding_happy_puppy.webp must exist", splashBrandingNight.exists() && splashBrandingNight.length() > 0L)
        assertTrue("assets/images/happy_puppy_logo.png must exist", studioLogo.exists() && studioLogo.length() > 0L)
    }

    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "src/main/res").exists()) cwd else File(cwd, "app")
    }
}
