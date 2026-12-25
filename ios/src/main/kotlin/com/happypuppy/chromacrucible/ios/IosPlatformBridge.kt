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

    @Volatile
    private var cachedInsets: SafeAreaInsets = SafeAreaInsets()

    @Volatile
    private var cachedReducedMotion: Boolean = false

    @Volatile
    private var hasQueriedMetrics: Boolean = false

    /** In HdpiMode.Logical, Gdx.graphics operates in UIKit points so 1 dp == 1 Gdx unit. */
    override fun gdxUnitsPerDp(): Float = 1.0f

    override fun refreshMetrics() {
        var nextLeft = 0f
        var nextTop = 0f
        var nextRight = 0f
        var nextBottom = 0f
        try {
            val app = iosAppProvider()
            if (app != null) {
                val vcView = app.uiViewController?.view
                val win = app.uiWindow
                val insets = vcView?.safeAreaInsets ?: win?.safeAreaInsets
                if (insets != null) {
                    val bounds = vcView?.bounds ?: win?.bounds
                    val rawLeft = insets.left.toFloat()
                    val rawTop = insets.top.toFloat()
                    val rawRight = insets.right.toFloat()
                    val rawBottom = insets.bottom.toFloat()
                    // On iOS 27.2 Simulator with libGDX/UIScene, landscape views (874x402) can report
                    // unrotated portrait cutout insets ({top=62, left=0, bottom=34, right=0}). Remap the
                    // notch/Dynamic Island clearance to left/right when strictly landscape with top > 40pt.
                    if (bounds != null && bounds.size.width > bounds.size.height &&
                        rawLeft == 0f && rawRight == 0f && rawTop > 40f
                    ) {
                        nextLeft = rawTop
                        nextTop = 0f
                        nextRight = rawTop
                        nextBottom = minOf(rawBottom, 21f)
                    } else {
                        nextLeft = rawLeft
                        nextTop = rawTop
                        nextRight = rawRight
                        nextBottom = rawBottom
                    }
                }
            }
        } catch (_: Throwable) {
            nextLeft = 0f
            nextTop = 0f
            nextRight = 0f
            nextBottom = 0f
        }

        val current = cachedInsets
        if (current.left != nextLeft ||
            current.top != nextTop ||
            current.right != nextRight ||
            current.bottom != nextBottom
        ) {
            cachedInsets = SafeAreaInsets(
                left = nextLeft,
                top = nextTop,
                right = nextRight,
                bottom = nextBottom,
            )
        }

        cachedReducedMotion = try {
            UIAccessibilityGlobals.isReduceMotionEnabled()
        } catch (_: Throwable) {
            false
        }
        hasQueriedMetrics = true
    }

    override fun safeAreaInsets(): SafeAreaInsets {
        if (!hasQueriedMetrics) refreshMetrics()
        return cachedInsets
    }

    override fun isSystemReducedMotion(): Boolean {
        if (!hasQueriedMetrics) refreshMetrics()
        return cachedReducedMotion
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
                    val windowScene = iosAppProvider()?.uiWindow?.windowScene
                    @Suppress("DEPRECATION")
                    if (windowScene != null) {
                        org.robovm.apple.storekit.SKStoreReviewController.requestReviewInScene(windowScene)
                    } else {
                        org.robovm.apple.storekit.SKStoreReviewController.requestReview()
                    }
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
