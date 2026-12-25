package com.happypuppy.chromacrucible

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.WindowInsets
import com.happypuppy.chromacrucible.platform.HapticKind
import com.happypuppy.chromacrucible.platform.PlatformBridge
import com.happypuppy.chromacrucible.platform.SafeAreaInsets

class AndroidPlatformBridge(
    private val activity: Activity,
    private val onFirstFrameCallback: () -> Unit,
) : PlatformBridge {
    private val appContext: Context = activity.applicationContext

    @Volatile
    private var cachedInsets: SafeAreaInsets = SafeAreaInsets()

    @Volatile
    private var hasAppliedInsets: Boolean = false

    @Volatile
    private var cachedSystemReducedMotion: Boolean = false

    init {
        refreshSystemReducedMotion()
    }

    override val appVersionName: String = BuildConfig.VERSION_NAME
    override val appVersionCode: Int = BuildConfig.VERSION_CODE
    override val privacyPolicyUrl: String = "https://guyguy2.github.io/ChromaCrucible/privacy.html"
    override val rateAppSubtitle: String = appContext.getString(R.string.rate_on_play_store)
    @Suppress("unused")
    private val appTagline: String = appContext.getString(R.string.tagline)

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Throwable) {
        null
    }

    fun updateInsets(left: Float, top: Float, right: Float, bottom: Float) {
        cachedInsets = SafeAreaInsets(left, top, right, bottom)
        hasAppliedInsets = true
    }

    override fun gdxUnitsPerDp(): Float =
        activity.resources.displayMetrics.density.coerceAtLeast(1f)

    override fun safeAreaInsets(): SafeAreaInsets {
        if (hasAppliedInsets) return cachedInsets
        val rootInsets = activity.window?.decorView?.rootWindowInsets ?: return SafeAreaInsets()
        val insets = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            rootInsets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        } else {
            @Suppress("DEPRECATION")
            return SafeAreaInsets(
                left = rootInsets.systemWindowInsetLeft.toFloat(),
                top = rootInsets.systemWindowInsetTop.toFloat(),
                right = rootInsets.systemWindowInsetRight.toFloat(),
                bottom = rootInsets.systemWindowInsetBottom.toFloat(),
            )
        }
        return SafeAreaInsets(
            left = insets.left.toFloat(),
            top = insets.top.toFloat(),
            right = insets.right.toFloat(),
            bottom = insets.bottom.toFloat(),
        )
    }

    fun refreshSystemReducedMotion() {
        cachedSystemReducedMotion = try {
            Settings.Global.getFloat(
                appContext.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f,
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }

    override fun isSystemReducedMotion(): Boolean = cachedSystemReducedMotion

    override fun vibrate(kind: HapticKind) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val durationMs = when (kind) {
            HapticKind.TAP -> 14L
            HapticKind.PICKUP -> 22L
            HapticKind.WARP -> 26L
            HapticKind.BLAST -> 40L
            HapticKind.HIT -> 48L
        }
        val amp = when (kind) {
            HapticKind.TAP -> 85
            HapticKind.PICKUP -> 145
            HapticKind.WARP -> 165
            HapticKind.BLAST -> 225
            HapticKind.HIT -> 240
        }
        try {
            vib.vibrate(VibrationEffect.createOneShot(durationMs, amp))
        } catch (_: Throwable) {
            // Ignore device-specific haptic exceptions
        }
    }

    override fun openStoreReview() {
        activity.runOnUiThread {
            val marketIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse(playStoreMarketUri(appContext.packageName)),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                activity.startActivity(marketIntent)
            } catch (_: ActivityNotFoundException) {
                openUrl(playStoreWebUrl(appContext.packageName))
            }
        }
    }

    override fun openPrivacyPolicy() {
        activity.runOnUiThread {
            openUrl(privacyPolicyUrl)
        }
    }

    override fun onFirstFrameRendered() {
        onFirstFrameCallback()
    }

    private fun openUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            activity.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Safe no-op if no browser installed
        }
    }

    companion object {
        internal fun playStoreMarketUri(packageName: String): String =
            "market://details?id=$packageName"

        internal fun playStoreWebUrl(packageName: String): String =
            "https://play.google.com/store/apps/details?id=$packageName"
    }
}
