// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.haptics

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.data.HapticsLogic
import app.spectra.tweaker.data.HapticsLogic.Plan
import app.spectra.tweaker.data.HapticsLogic.Predefined
import app.spectra.tweaker.data.HapticsLogic.Primitive
import app.spectra.tweaker.privilege.PrivilegeManager
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Plays tap and scroll haptics. The service and the Test buttons share it, so they always match. */
class SpectraHaptics(context: Context) {
    private val vibrator: Vibrator =
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator

    val hasAmplitude: Boolean = vibrator.hasAmplitudeControl()

    val primitives: Set<Primitive> = Primitive.entries.filter { vibrator.areAllPrimitivesSupported(id(it)) }.toSet()

    /**
     * [systemTouchMuted]: Android's touch vibration is switched off, so play as accessibility
     * feedback, which that switch does not silence.
     */
    fun play(pattern: String, intensity: Int, systemTouchMuted: Boolean) {
        runCatching {
            val effect = effect(HapticsLogic.plan(pattern, intensity, primitives, hasAmplitude))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val usage = if (systemTouchMuted) VibrationAttributes.USAGE_ACCESSIBILITY else VibrationAttributes.USAGE_TOUCH
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(usage))
            } else {
                val usage = if (systemTouchMuted) {
                    AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY
                } else {
                    AudioAttributes.USAGE_ASSISTANCE_SONIFICATION
                }
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(usage).build())
            }
        }.onFailure { SpectraLog.w("SpectraHaptics", "vibrate failed: ${it.message}") }
    }

    private fun effect(plan: Plan): VibrationEffect = when (plan) {
        is Plan.Composed -> VibrationEffect.startComposition().also { c ->
            repeat(plan.count) { i -> c.addPrimitive(id(plan.primitive), plan.scale, if (i == 0) 0 else plan.delayMs) }
        }.compose()
        is Plan.OneShot -> VibrationEffect.createOneShot(plan.ms, plan.amplitude)
        is Plan.TwoHits -> VibrationEffect.createWaveform(
            longArrayOf(0, plan.ms, plan.gapMs, plan.ms),
            intArrayOf(0, plan.amplitude, 0, plan.amplitude),
            -1,
        )
        is Plan.Stock -> VibrationEffect.createPredefined(
            when (plan.effect) {
                Predefined.CLICK -> VibrationEffect.EFFECT_CLICK
                Predefined.TICK -> VibrationEffect.EFFECT_TICK
                Predefined.HEAVY_CLICK -> VibrationEffect.EFFECT_HEAVY_CLICK
                Predefined.DOUBLE_CLICK -> VibrationEffect.EFFECT_DOUBLE_CLICK
            },
        )
    }

    private fun id(p: Primitive): Int = when (p) {
        Primitive.CLICK -> VibrationEffect.Composition.PRIMITIVE_CLICK
        Primitive.TICK -> VibrationEffect.Composition.PRIMITIVE_TICK
        Primitive.LOW_TICK -> VibrationEffect.Composition.PRIMITIVE_LOW_TICK
        Primitive.THUD -> VibrationEffect.Composition.PRIMITIVE_THUD
    }
}

/** Switches Android's own touch vibration off through Shizuku/ADB and puts the old value back. */
object SystemTouchHaptics {
    private const val KEY = "haptic_feedback_enabled"

    private fun run(context: Context, command: String): String? {
        val result = PrivilegeManager.default(context).runCommandDetailed(command)
        return if (result.exitCode == 0) result.stdout.trim() else null
    }

    /** Returns true only when Android confirms the new value. */
    suspend fun mute(context: Context): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (!AppPreferences.get(AppPreferences.HAPTICS_SYSTEM_MUTED, false).first()) {
                val old = run(context, "settings get system $KEY") ?: return@runCatching false
                // Saved before writing, so the old value survives a crash in between.
                AppPreferences.set(AppPreferences.HAPTICS_SYSTEM_ORIGINAL, old)
                AppPreferences.set(AppPreferences.HAPTICS_SYSTEM_MUTED, true)
            }
            val ok = run(context, "settings put system $KEY 0") != null &&
                run(context, "settings get system $KEY") == "0"
            if (!ok) restore(context)
            ok
        }.getOrDefault(false)
    }

    /** Returns false when no shell is ready; the saved value is kept for a later try. */
    suspend fun restore(context: Context): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (!AppPreferences.get(AppPreferences.HAPTICS_SYSTEM_MUTED, false).first()) return@runCatching true
            val old = AppPreferences.get(AppPreferences.HAPTICS_SYSTEM_ORIGINAL, "1").first()
            val command = when (old) {
                "0", "1" -> "settings put system $KEY $old"
                else -> "settings delete system $KEY"
            }
            val ok = run(context, command) != null
            if (ok) AppPreferences.set(AppPreferences.HAPTICS_SYSTEM_MUTED, false)
            ok
        }.getOrDefault(false)
    }
}
