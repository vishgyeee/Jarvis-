package com.jarvis

/**
 * Battery-aware listening policy for the background voice service.
 *
 * Always-listening microphone work is the most expensive thing this app does, so the service
 * slows down and finally stops itself as the battery drops. Charging always means full speed.
 */
object BatteryGuard {
    const val SAVING_THRESHOLD = 20
    const val CRITICAL_THRESHOLD = 10

    enum class State(val label: String) {
        UNKNOWN("Unknown"),
        CHARGING("Charging"),
        HEALTHY("Healthy"),
        SAVING("Saving"),
        CRITICAL("Critical")
    }

    data class Advice(
        val state: State,
        val delayMultiplier: Int,
        val allowBackgroundListening: Boolean,
        val message: String
    )

    fun advise(percent: Int, charging: Boolean, saverEnabled: Boolean = true): Advice {
        if (percent < 0) {
            return Advice(State.UNKNOWN, 1, true, "Battery level nahi mila — normal listening.")
        }
        if (charging) {
            return Advice(State.CHARGING, 1, true, "Phone charge par hai — poora listening chalega.")
        }
        if (!saverEnabled) {
            return Advice(State.HEALTHY, 1, true, "Battery saver OFF hai — listening normal rahegi.")
        }
        return when {
            percent <= CRITICAL_THRESHOLD -> Advice(
                State.CRITICAL, 6, false,
                "Battery " + percent + "% — background listening band kar di taaki phone na band ho."
            )
            percent <= SAVING_THRESHOLD -> Advice(
                State.SAVING, 2, true,
                "Battery " + percent + "% — listening dheema (2x gap) taaki battery bache."
            )
            else -> Advice(State.HEALTHY, 1, true, "Battery " + percent + "% — normal listening.")
        }
    }

    /** Scales an existing listen delay by the battery advice, bounded to a sane maximum. */
    fun scaleDelay(baseMs: Long, advice: Advice): Long {
        val scaled = baseMs * advice.delayMultiplier.coerceIn(1, 8)
        return scaled.coerceIn(300L, 60_000L)
    }
}
