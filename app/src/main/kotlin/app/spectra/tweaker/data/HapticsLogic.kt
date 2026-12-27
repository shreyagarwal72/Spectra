// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.data

/** Pure haptics decisions, kept free of Android classes so they can be unit tested. */
object HapticsLogic {
    val TAP_PATTERNS = listOf("Click", "Tick", "Heavy Click", "Double Click", "Soft", "Custom")
    val SCROLL_PATTERNS = listOf("Short", "Tick", "Soft")
    const val DEFAULT_TAP = "Click"
    const val DEFAULT_SCROLL = "Short"
    const val SCROLL_MIN_GAP_MS = 80L

    enum class Primitive { CLICK, TICK, LOW_TICK, THUD }

    enum class Predefined { CLICK, TICK, HEAVY_CLICK, DOUBLE_CLICK }

    sealed interface Plan {
        /** [delayMs] is the pause before the second and later hits. */
        data class Composed(val primitive: Primitive, val scale: Float, val count: Int = 1, val delayMs: Int = 0) : Plan
        data class OneShot(val ms: Long, val amplitude: Int) : Plan
        data class TwoHits(val ms: Long, val gapMs: Long, val amplitude: Int) : Plan
        data class Stock(val effect: Predefined) : Plan
    }

    /** Richest option the motor supports: primitives, then amplitude control, then Android's stock effects. */
    fun plan(pattern: String, intensity: Int, supported: Set<Primitive>, hasAmplitude: Boolean): Plan {
        val amp = intensity.coerceIn(1, 255)
        val scale = amp / 255f
        fun composed(p: Primitive, s: Float = scale, count: Int = 1, delay: Int = 0): Plan? =
            if (p in supported) Plan.Composed(p, s, count, delay) else null
        fun shot(ms: Long, a: Int = amp): Plan? = if (hasAmplitude) Plan.OneShot(ms, a.coerceIn(1, 255)) else null
        val softAmp = (amp * 0.4f).toInt()

        return when (pattern) {
            "Short" -> shot(6) ?: composed(Primitive.TICK) ?: Plan.Stock(Predefined.TICK)
            "Tick" -> composed(Primitive.TICK) ?: shot(10) ?: Plan.Stock(Predefined.TICK)
            "Heavy Click" -> composed(Primitive.THUD) ?: shot(35) ?: Plan.Stock(Predefined.HEAVY_CLICK)
            "Double Click" -> composed(Primitive.CLICK, count = 2, delay = 80)
                ?: if (hasAmplitude) Plan.TwoHits(18, 80, amp) else Plan.Stock(Predefined.DOUBLE_CLICK)
            "Soft" -> composed(Primitive.LOW_TICK) ?: composed(Primitive.TICK, scale * 0.4f)
                ?: shot(8, softAmp) ?: Plan.Stock(Predefined.TICK)
            "Custom" -> shot(20) ?: composed(Primitive.CLICK) ?: Plan.Stock(Predefined.CLICK)
            else -> composed(Primitive.CLICK) ?: shot(18) ?: Plan.Stock(Predefined.CLICK)
        }
    }

    /** True when the strength slider changes something for [pattern]. */
    fun intensityMatters(pattern: String, supported: Set<Primitive>, hasAmplitude: Boolean): Boolean =
        plan(pattern, 10, supported, hasAmplitude) != plan(pattern, 255, supported, hasAmplitude)

    /** Lets at most one event through every [minGapMs]. */
    class Throttle(private val minGapMs: Long) {
        private var last: Long? = null
        fun allow(nowMs: Long): Boolean {
            val previous = last
            if (previous != null && nowMs - previous < minGapMs) return false
            last = nowMs
            return true
        }
    }
}
