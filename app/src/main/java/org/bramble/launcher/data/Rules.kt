package org.bramble.launcher.data

/** Pure policy decisions, independent of Android and wall-clock changes. */
object Rules {
    fun retryDelayMillis(failures: Int): Long = when {
        failures < 5 -> 0
        else -> (30_000L shl (failures - 5).coerceIn(0, 5)).coerceAtMost(900_000L)
    }
    fun remainingDelay(deadline: Long, elapsed: Long): Long = (deadline - elapsed).coerceAtLeast(0)
    fun visibleApproved(order: List<String>, installed: Set<String>): List<String> =
        order.distinct().filter(installed::contains)
    fun pinValid(pin: String) = pin.length in 6..12 && pin.all { it in '0'..'9' }
}
