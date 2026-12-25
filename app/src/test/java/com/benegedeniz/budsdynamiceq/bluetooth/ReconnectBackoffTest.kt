package com.benegedeniz.budsdynamiceq.bluetooth

import org.junit.Assert.assertEquals
import org.junit.Test

class ReconnectBackoffTest {

    @Test
    fun backoff_growsThenCapsAt30s() {
        assertEquals(1_000L, ReconnectBackoff.delayMsForAttempt(1))
        assertEquals(2_000L, ReconnectBackoff.delayMsForAttempt(2))
        assertEquals(4_000L, ReconnectBackoff.delayMsForAttempt(3))
        assertEquals(8_000L, ReconnectBackoff.delayMsForAttempt(4))
        assertEquals(15_000L, ReconnectBackoff.delayMsForAttempt(5))
        assertEquals(30_000L, ReconnectBackoff.delayMsForAttempt(6))
        assertEquals(30_000L, ReconnectBackoff.delayMsForAttempt(100))
    }
}
