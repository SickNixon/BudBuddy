package com.benegedeniz.budsdynamiceq.bluetooth

/**
 * Exponential reconnect backoff: 1s, 2s, 4s, 8s, 15s, then capped at 30s.
 *
 * There is deliberately no attempt limit here. The old behaviour (5 tries
 * at a fixed 2s, then the service stopped itself) lost the race whenever
 * another app — typically Galaxy Wearable — held the SPP channel for the
 * first seconds after ACL connect, and nothing ever retried while the ACL
 * link stayed up. Retrying is bounded by lifecycle instead: an explicit
 * disconnect, ACL disconnect, Bluetooth being switched off, or a newer
 * connect() superseding this one (generation token in BudsController).
 */
object ReconnectBackoff {
    const val MAX_DELAY_MS = 30_000L

    /** Delay after the [failedAttempts]-th consecutive failure (1-based). */
    fun delayMsForAttempt(failedAttempts: Int): Long {
        if (failedAttempts <= 1) return 1_000L
        // 1, 2, 4, 8, 15, then capped at 30. Shift clamped against overflow.
        val shifted = 1_000L shl (failedAttempts - 1).coerceAtMost(5)
        return minOf(shifted, if (failedAttempts == 5) 15_000L else MAX_DELAY_MS)
            .coerceAtMost(MAX_DELAY_MS)
    }
}
