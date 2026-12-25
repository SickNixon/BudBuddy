package com.benegedeniz.budsdynamiceq.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrankenDriveTest {

    @Test
    fun patDefault_isLockedSubValues() {
        val s = FrankenDriveSettings.PAT_DEFAULT
        assertEquals(85, s.subdrive)
        assertEquals(55, s.hz24)
        assertEquals(85, s.hz48)
        assertEquals(55, s.hz78)
    }

    @Test
    fun patDefault_bandsIncludeSubBodyAndAir() {
        // 63, 125, 250, 500, 1k, 2k, 4k, 8k, 16k
        assertEquals(
            listOf(4, 3, 1, 1, 1, 0, 0, 2, 3),
            FrankenDriveSettings.PAT_DEFAULT.toBands()
        )
    }

    @Test
    fun pureBoost_onlyLiftsAirBands() {
        val off = FrankenDriveSettings.PAT_DEFAULT.copy(pureBoost = 0).toBands()
        val full = FrankenDriveSettings.PAT_DEFAULT.copy(pureBoost = 100).toBands()
        // Everything below 8k is untouched by PureBoost, including 4k.
        assertEquals(off.subList(0, 7), full.subList(0, 7))
        assertEquals(0, off[7])
        assertEquals(0, off[8])
        assertEquals(3, full[7])
        assertEquals(5, full[8])
    }

    @Test
    fun subdriveZero_killsSubBandsButNotAir() {
        val bands = FrankenDriveSettings.PAT_DEFAULT.copy(subdrive = 0).toBands()
        assertEquals(0, bands[0])
        assertEquals(0, bands[1])
        assertTrue(bands[8] > 0)
    }

    @Test
    fun everythingMax_staysOffTheRails() {
        val bands = FrankenDriveSettings(100, 100, 100, 100, 100, 100).toBands()
        assertEquals(listOf(7, 5, 3, 3, 2, 1, -1, 3, 5), bands)
        assertTrue(bands.all { it in CustomEqualizer.GAIN_MIN..CustomEqualizer.GAIN_MAX })
    }

    @Test
    fun everythingZero_isFlat() {
        assertEquals(
            CustomEqualizer.FLAT,
            FrankenDriveSettings(0, 0, 0, 0, 0, 0).toBands()
        )
    }

    @Test
    fun serializeAndParse_roundTripAndClamp() {
        val s = FrankenDriveSettings(85, 55, 85, 55, 40, 50)
        assertEquals("85,55,85,55,40,50", s.serialize())
        assertEquals(s, FrankenDriveSettings.parseStored(s.serialize()))
        assertEquals(
            FrankenDriveSettings(100, 0, 100, 0, 100, 0),
            FrankenDriveSettings.parseStored("999,-5,100,0,100,0")
        )
        assertEquals(FrankenDriveSettings.PAT_DEFAULT, FrankenDriveSettings.parseStored(null))
        assertEquals(FrankenDriveSettings.PAT_DEFAULT, FrankenDriveSettings.parseStored("nope"))
    }

    @Test
    fun frankenPreset_usesWearableCustomPayload() {
        assertEquals(0x07.toByte(), EqPreset.FRANKEN_DRIVE.payloadByte)
        assertTrue(EqPreset.FRANKEN_DRIVE.isCustom)
    }
}
