package com.happypuppy.chromacrucible.ios

import com.badlogic.gdx.backends.iosrobovm.IOSApplication
import com.happypuppy.chromacrucible.platform.HapticKind
import com.happypuppy.chromacrucible.platform.PlatformBridge
import com.happypuppy.chromacrucible.platform.SafeAreaInsets
import org.robovm.apple.dispatch.DispatchQueue
import org.robovm.apple.foundation.NSThread
import org.robovm.apple.foundation.NSURL
import org.robovm.apple.uikit.UIAccessibilityGlobals
import org.robovm.apple.uikit.UIApplication
import org.robovm.apple.uikit.UIApplicationOpenURLOptions
import org.robovm.apple.uikit.UIImpactFeedbackGenerator
import org.robovm.apple.uikit.UIImpactFeedbackStyle
import org.robovm.apple.uikit.UINotificationFeedbackGenerator
import org.robovm.apple.uikit.UINotificationFeedbackType
import org.robovm.objc.block.VoidBooleanBlock

class IosPlatformBridge(
    override val appVersionName: String,
    override val appVersionCode: Int,
    private val iosAppProvider: () -> IOSApplication?,
    private val appleAppId: String = "",
) : PlatformBridge {
    override val privacyPolicyUrl: String = "https://guyguy2.github.io/ChromaCrucible/privacy.html"
    override val rateAppSubtitle: String = "Rate Chroma Crucible on the App Store"

    private var lightImpact: UIImpactFeedbackGenerator? = null
    private var mediumImpact: UIImpactFeedbackGenerator? = null
    private var rigidImpact: UIImpactFeedbackGenerator? = null
    private var notificationGenerator: UINotificationFeedbackGenerator? = null

    /** In HdpiMode.Logical, Gdx.graphics operates in UIKit points so 1 dp == 1 Gdx unit. */
    override fun gdxUnitsPerDp(): Float = 1.0f

    override fun safeAreaInsets(): SafeAreaInsets {
        return try {
            val insets = iosAppProvider()?.uiWindow?.safeAreaInsets ?: return SafeAreaInsets()
            SafeAreaInsets(
                left = insets.left.toFloat(),
                top = insets.top.toFloat(),
                right = insets.right.toFloat(),
                bottom = insets.bottom.toFloat(),
            )
        } catch (_: Throwable) {
            SafeAreaInsets()
        }
    }

    override fun isSystemReducedMotion(): Boolean {
        return try {
            UIAccessibilityGlobals.isReduceMotionEnabled()
        } catch (_: Throwable) {
            false
        }
    }

    override fun vibrate(kind: HapticKind) {
        runOnMainThread {
            try {
                when (kind) {
                    HapticKind.TAP -> {
                        val gen = lightImpact ?: createImpactGenerator(UIImpactFeedbackStyle.Light).also { lightImpact = it }
                        gen.prepare()
                        gen.impactOccurred()
                    }
                    HapticKind.PICKUP, HapticKind.WARP -> {
                        val gen = mediumImpact ?: createImpactGenerator(UIImpactFeedbackStyle.Medium).also { mediumImpact = it }
                        gen.prepare()
                        gen.impactOccurred()
                    }
                    HapticKind.BLAST -> {
                        val gen = rigidImpact ?: createImpactGenerator(UIImpactFeedbackStyle.Rigid).also { rigidImpact = it }
                        gen.prepare()
                        gen.impactOccurred()
                    }
                    HapticKind.HIT -> {
                        val gen = notificationGenerator ?: UINotificationFeedbackGenerator().also { notificationGenerator = it }
                        gen.prepare()
                        gen.notificationOccurred(UINotificationFeedbackType.Error)
                    }
                }
            } catch (_: Throwable) {
                // Ignore simulator haptic errors
            }
        }
    }

    override fun openStoreReview() {
        runOnMainThread {
            try {
                val id = appleAppId.trim()
                if (id.isNotEmpty()) {
                    val reviewUrl = "itms-apps://itunes.apple.com/app/id$id?action=write-review"
                    UIApplication.getSharedApplication().openURL(
                        NSURL(reviewUrl),
                        UIApplicationOpenURLOptions(),
                        VoidBooleanBlock { },
                    )
                } else {
                    @Suppress("DEPRECATION")
                    org.robovm.apple.storekit.SKStoreReviewController.requestReview()
                }
            } catch (_: Throwable) {
                // Best-effort review prompt
            }
        }
    }

    override fun openPrivacyPolicy() {
        runOnMainThread {
            try {
                UIApplication.getSharedApplication().openURL(
                    NSURL(privacyPolicyUrl),
                    UIApplicationOpenURLOptions(),
                    VoidBooleanBlock { },
                )
            } catch (_: Throwable) {
                // Best-effort browser launch
            }
        }
    }

    override fun onFirstFrameRendered() = Unit

    private fun runOnMainThread(block: () -> Unit) {
        if (NSThread.isCurrentThreadMainThread()) {
            block()
        } else {
            try {
                DispatchQueue.getMainQueue().async { block() }
            } catch (_: Throwable) {
                // Ignore dispatch errors
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun createImpactGenerator(style: UIImpactFeedbackStyle): UIImpactFeedbackGenerator =
        UIImpactFeedbackGenerator(style)
}
