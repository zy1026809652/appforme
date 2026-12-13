package com.findx9pro.telemetry.core.designsystem

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Find X9 Pro X-axis linear motor haptic feedback wrapper.
 * Uses hardware PRIMITIVE_TICK for chart scrubbing and PRIMITIVE_CLICK for confirmations.
 */
class AppleHaptics(context: Context) {

    private val vibrator: Vibrator? = try {
        val vm = context.applicationContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } catch (_: Throwable) {
        null
    }

    private val supportsPrimitives: Boolean = try {
        vibrator?.areAllPrimitivesSupported(
            VibrationEffect.Composition.PRIMITIVE_TICK,
            VibrationEffect.Composition.PRIMITIVE_CLICK
        ) == true
    } catch (_: Throwable) {
        false
    }

    fun tick() {
        val v = vibrator ?: return
        try {
            if (supportsPrimitives) {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.35f)
                    .compose()
                v.vibrate(effect)
            } else {
                v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            }
        } catch (_: Throwable) { }
    }

    fun click() {
        val v = vibrator ?: return
        try {
            if (supportsPrimitives) {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.7f)
                    .compose()
                v.vibrate(effect)
            } else {
                v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            }
        } catch (_: Throwable) { }
    }
}
