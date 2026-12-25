package com.midknight.pixelnotes.domain

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class HapticManager(context: Context) {
    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    fun tick() {
        performVibration(
            primitiveId = VibrationEffect.Composition.PRIMITIVE_TICK,
            primitiveScale = 0.5f,
            fallbackEffect = VibrationEffect.EFFECT_TICK
        )
    }

    fun click() {
        performVibration(
            primitiveId = VibrationEffect.Composition.PRIMITIVE_CLICK,
            primitiveScale = 0.7f,
            fallbackEffect = VibrationEffect.EFFECT_CLICK
        )
    }

    fun heavyClick() {
        performVibration(
            primitiveId = VibrationEffect.Composition.PRIMITIVE_CLICK,
            primitiveScale = 1.0f,
            fallbackEffect = VibrationEffect.EFFECT_HEAVY_CLICK
        )
    }

    fun selection() {
        performVibration(
            primitiveId = VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
            primitiveScale = 1.0f,
            fallbackEffect = VibrationEffect.EFFECT_TICK
        )
    }

    private fun performVibration(
        primitiveId: Int,
        primitiveScale: Float,
        fallbackEffect: Int
    ) {
        val activeVibrator = vibrator ?: return
        try {
            if (!activeVibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                activeVibrator.areAllPrimitivesSupported(primitiveId)
            ) {
                activeVibrator.vibrate(
                    VibrationEffect.startComposition()
                        .addPrimitive(primitiveId, primitiveScale)
                        .compose()
                )
            } else {
                activeVibrator.vibrate(VibrationEffect.createPredefined(fallbackEffect))
            }
        } catch (_: Exception) {
        }
    }
}
