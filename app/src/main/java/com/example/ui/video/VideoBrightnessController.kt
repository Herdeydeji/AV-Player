package com.example.ui.video

import android.app.Activity
import android.content.Context
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class BrightnessMode {
    SYSTEM,
    WINDOW_OVERRIDE
}

data class VideoBrightnessState(
    val isVideoBrightnessActive: Boolean = false,
    val previousBrightnessMode: BrightnessMode = BrightnessMode.SYSTEM,
    val previousBrightnessValue: Float = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE,
    val currentVideoBrightness: Float = 0.5f,
    val restorationRequired: Boolean = false
)

/**
 * Manages scoped temporary screen brightness during video playback in Audity.
 *
 * Ensures that any brightness adjustments made via gestures or player controls
 * remain strictly scoped to the active video playback session and are reliably
 * restored to the previous system or window brightness mode upon exit, navigation,
 * dismissal, or lifecycle backgrounding.
 */
class VideoBrightnessController {

    companion object {
        private const val TAG = "VideoBrightnessCtrl"
        const val MIN_BRIGHTNESS = 0.01f
        const val MAX_BRIGHTNESS = 1.0f
    }

    var state by mutableStateOf(VideoBrightnessState())
        private set

    private var initialSessionCaptured = false

    /**
     * Attaches to the active Activity window when video playback starts.
     * Captures the pre-video brightness state (system vs window override) exactly once
     * per session, so subsequent rotations or gesture drags never overwrite the original value.
     */
    fun attach(activity: Activity?) {
        if (activity == null) return
        if (initialSessionCaptured) {
            // Already attached in this session; re-apply temporary video brightness if active
            if (state.isVideoBrightnessActive) {
                applyWindowBrightness(activity, state.currentVideoBrightness)
            }
            return
        }

        try {
            val window = activity.window ?: return
            val lp = window.attributes
            val currentScreenBrightness = lp.screenBrightness

            val mode: BrightnessMode
            val savedValue: Float

            if (currentScreenBrightness < 0f) {
                // Device/app is using system-managed brightness
                mode = BrightnessMode.SYSTEM
                savedValue = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            } else {
                // Window had an explicit brightness override
                mode = BrightnessMode.WINDOW_OVERRIDE
                savedValue = currentScreenBrightness.coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)
            }

            // Determine baseline for the HUD gauge without modifying the window
            val baseline = getEffectiveBaselineBrightness(activity, currentScreenBrightness)

            state = VideoBrightnessState(
                isVideoBrightnessActive = false,
                previousBrightnessMode = mode,
                previousBrightnessValue = savedValue,
                currentVideoBrightness = baseline,
                restorationRequired = false
            )
            initialSessionCaptured = true
            Log.d(TAG, "Attached to session. Pre-video mode: $mode, value: $savedValue, baseline: $baseline")
        } catch (e: Exception) {
            Log.e(TAG, "Error attaching brightness controller", e)
        }
    }

    /**
     * Calculates the effective visual baseline brightness (0.01..1.0) for UI display.
     */
    fun getEffectiveBaselineBrightness(context: Context, windowBrightness: Float): Float {
        if (windowBrightness >= 0f) {
            return windowBrightness.coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)
        }
        return try {
            val sysVal = Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS
            )
            (sysVal / 255f).coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)
        } catch (e: Exception) {
            0.5f
        }
    }

    /**
     * Adjusts the temporary video brightness by delta (from vertical swipe gesture).
     * Returns the updated brightness fraction (0.01..1.0).
     */
    fun adjustVideoBrightness(activity: Activity?, delta: Float): Float {
        val target = (state.currentVideoBrightness + delta).coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)
        setVideoBrightness(activity, target)
        return target
    }

    /**
     * Applies a specific temporary video brightness level (0.01..1.0) to the window.
     */
    fun setVideoBrightness(activity: Activity?, brightness: Float) {
        val clamped = brightness.coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)
        state = state.copy(
            isVideoBrightnessActive = true,
            currentVideoBrightness = clamped,
            restorationRequired = true
        )
        if (activity != null) {
            applyWindowBrightness(activity, clamped)
        }
    }

    private fun applyWindowBrightness(activity: Activity, brightness: Float) {
        try {
            val window = activity.window ?: return
            val lp = window.attributes
            lp.screenBrightness = brightness
            window.attributes = lp
            Log.d(TAG, "Applied temporary window brightness: $brightness")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply window brightness", e)
        }
    }

    /**
     * Re-applies the temporary video brightness when returning from background or configuration change,
     * only if a video brightness override is currently active.
     */
    fun reapplyIfActive(activity: Activity?) {
        if (activity == null || !state.isVideoBrightnessActive) return
        applyWindowBrightness(activity, state.currentVideoBrightness)
    }

    /**
     * Restores the exact pre-video brightness state.
     * This operation is idempotent and safe to call multiple times.
     */
    fun restore(activity: Activity?) {
        if (activity == null) return
        if (!state.restorationRequired && !state.isVideoBrightnessActive) {
            return // Nothing to restore
        }

        try {
            val window = activity.window ?: return
            val lp = window.attributes
            if (state.previousBrightnessMode == BrightnessMode.SYSTEM || state.previousBrightnessValue < 0f) {
                // Restore system brightness control
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            } else {
                // Restore explicit previous window brightness
                lp.screenBrightness = state.previousBrightnessValue
            }
            window.attributes = lp
            Log.d(TAG, "Restored pre-video brightness. screenBrightness = ${lp.screenBrightness}")
        } catch (e: Exception) {
            Log.e(TAG, "Error restoring brightness", e)
        } finally {
            state = state.copy(
                isVideoBrightnessActive = false,
                restorationRequired = false
            )
        }
    }

    /**
     * Completely ends the video brightness session, restoring pre-video brightness
     * and resetting session state.
     */
    fun detach(activity: Activity?) {
        restore(activity)
        initialSessionCaptured = false
    }
}
