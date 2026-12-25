package com.happypuppy.chromacrucible.platform

/**
 * 4-edge safe-area insets in Gdx viewport pixels/points (matching Gdx.graphics coordinate space).
 */
data class SafeAreaInsets(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
)

enum class HapticKind {
    TAP,
    PICKUP,
    WARP,
    BLAST,
    HIT,
}

/**
 * Platform capability bridge injected into [com.happypuppy.chromacrucible.ChromaCrucibleGdxGame]
 * so `:core` has zero `android.*`, `androidx.*`, or `BuildConfig` references.
 */
interface PlatformBridge {
    val appVersionName: String
    val appVersionCode: Int
    val privacyPolicyUrl: String
    val rateAppSubtitle: String

    /** Ratio converting physical `dp` (Android) / points (iOS Logical) to Gdx.graphics pixels/points. */
    fun gdxUnitsPerDp(): Float

    fun safeAreaInsets(): SafeAreaInsets

    fun isSystemReducedMotion(): Boolean

    /** Refreshes cached platform metrics (safe-area insets, reduced motion) on lifecycle/resize boundaries. */
    fun refreshMetrics() {}

    fun vibrate(kind: HapticKind)

    fun openStoreReview()

    fun openPrivacyPolicy()

    fun onFirstFrameRendered()
}

object NoOpPlatformBridge : PlatformBridge {
    override val appVersionName: String = "1.0.0"
    override val appVersionCode: Int = 1
    override val privacyPolicyUrl: String = "https://guyguy2.github.io/ChromaCrucible/privacy.html"
    override val rateAppSubtitle: String = "Rate Chroma Crucible"

    override fun gdxUnitsPerDp(): Float = 1f
    override fun safeAreaInsets(): SafeAreaInsets = SafeAreaInsets()
    override fun isSystemReducedMotion(): Boolean = false
    override fun vibrate(kind: HapticKind) = Unit
    override fun openStoreReview() = Unit
    override fun openPrivacyPolicy() = Unit
    override fun onFirstFrameRendered() = Unit
}
