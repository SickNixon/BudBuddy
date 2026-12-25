package com.benegedeniz.budsdynamiceq.data.model

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Subdrive / PureDrive / PureBoost, wired to the buds' real 9-band custom EQ
 * (SPP MSG_ID_CUSTOM_EQUALIZE_SEND 0x89 + EQUALIZER 0x07 commit, see
 * BudsController.sendCustomEqualizerBands). These are NOT separate DSP
 * plugins running on the phone or in the buds — the buds expose no such
 * host — so each control is an honest, deterministic mapping onto the
 * 9 bands the hardware actually accepts:
 * [63, 125, 250, 500, 1k, 2k, 4k, 8k, 16k] Hz, gain -10..+10.
 *
 * All controls are percentages 0..100, matching Pat's S26 preset values.
 *
 * Subdrive is the master amount for the three sub weights (24/48/78 Hz,
 * all below the lowest 63 Hz hardware band, so they are blended into the
 * 63/125 Hz bands). Per-band ceilings reuse the FrankenWindows adaptive
 * engine's "100% = proportionally close to too much" maxima
 * (24 Hz: 7 dB, 48 Hz: 8 dB, 78 Hz: 6 dB) before blending, so even
 * everything-at-100 cannot pin the 63 Hz band at the +10 rail.
 *
 * PureDrive is the EQ-mapped analogue of Airwindows PurestDrive: body /
 * harmonic density in the low-mids and mids (250/500/1k/2k) with a slight
 * 4 kHz tame, since the Buds 4 Pro already shout around 3.15 kHz. It is
 * not saturation and is not labelled as such in the UI.
 *
 * PureBoost is the air band only: 8 kHz and especially 16 kHz, where the
 * Buds 4 Pro response falls off a cliff. It deliberately does not lift
 * 4 kHz. (On the old S26 build PureBoost was a dead/no-op control; here
 * it moves real SPP bands.)
 */
data class FrankenDriveSettings(
    val subdrive: Int = PAT_DEFAULT_SUBDRIVE,
    val hz24: Int = PAT_DEFAULT_HZ24,
    val hz48: Int = PAT_DEFAULT_HZ48,
    val hz78: Int = PAT_DEFAULT_HZ78,
    val pureDrive: Int = DEFAULT_PURE_DRIVE,
    val pureBoost: Int = DEFAULT_PURE_BOOST
) {
    fun clamped(): FrankenDriveSettings = copy(
        subdrive = subdrive.coerceIn(0, 100),
        hz24 = hz24.coerceIn(0, 100),
        hz48 = hz48.coerceIn(0, 100),
        hz78 = hz78.coerceIn(0, 100),
        pureDrive = pureDrive.coerceIn(0, 100),
        pureBoost = pureBoost.coerceIn(0, 100)
    )

    /** The exact 9 gains sent over SPP, in CustomEqualizer.BAND_LABELS order. */
    fun toBands(): List<Int> {
        val s = clamped()
        val master = s.subdrive / 100.0
        // Sub weights, in dB, before blending into the hardware bands.
        val sub24Db = MAX_DB_HZ24 * (s.hz24 / 100.0) * master
        val sub48Db = MAX_DB_HZ48 * (s.hz48 / 100.0) * master
        val sub78Db = MAX_DB_HZ78 * (s.hz78 / 100.0) * master

        val drive = s.pureDrive / 100.0
        val boost = s.pureBoost / 100.0

        val bands = doubleArrayOf(
            // 63 Hz: normalised blend of the three sub weights (48 Hz led).
            0.25 * sub24Db + 0.50 * sub48Db + 0.25 * sub78Db,
            // 125 Hz: kick body, mostly the 78 Hz weight spilling up.
            0.20 * sub48Db + 0.55 * sub78Db,
            // 250 Hz: PureDrive body, plus a trace of sub spill.
            0.15 * sub78Db + 2.0 * drive,
            // 500 Hz: PureDrive body.
            3.0 * drive,
            // 1 kHz: PureDrive harmonic presence.
            2.0 * drive,
            // 2 kHz: a little PureDrive clarity, kept under the shout peak.
            1.0 * drive,
            // 4 kHz: PureDrive tames the presence peak slightly; PureBoost
            // never touches this band.
            -1.0 * drive,
            // 8 kHz: PureBoost air.
            3.0 * boost,
            // 16 kHz: PureBoost air reclaim, where the buds roll off hardest.
            5.0 * boost
        )
        return CustomEqualizer.clamp(bands.map { roundHalfAwayFromZero(it) })
    }

    fun serialize(): String {
        val s = clamped()
        return listOf(s.subdrive, s.hz24, s.hz48, s.hz78, s.pureDrive, s.pureBoost)
            .joinToString(",")
    }

    companion object {
        // Pat Default, locked 2026-12-24. Do not retune these four.
        const val PAT_DEFAULT_SUBDRIVE = 85
        const val PAT_DEFAULT_HZ24 = 55
        const val PAT_DEFAULT_HZ48 = 85
        const val PAT_DEFAULT_HZ78 = 55

        // Not Pat-locked: sensible starting points, adjustable in the UI.
        // PureBoost defaults on so the air band is actually applied.
        const val DEFAULT_PURE_DRIVE = 40
        const val DEFAULT_PURE_BOOST = 50

        private const val MAX_DB_HZ24 = 7.0
        private const val MAX_DB_HZ48 = 8.0
        private const val MAX_DB_HZ78 = 6.0

        val PAT_DEFAULT = FrankenDriveSettings()

        fun parseStored(raw: String?): FrankenDriveSettings {
            if (raw.isNullOrBlank()) return PAT_DEFAULT
            val parts = raw.split(',')
            if (parts.size != 6) return PAT_DEFAULT
            return try {
                val v = parts.map { it.trim().toInt() }
                FrankenDriveSettings(v[0], v[1], v[2], v[3], v[4], v[5]).clamped()
            } catch (_: NumberFormatException) {
                PAT_DEFAULT
            }
        }

        /** Predictable rounding (2.5 -> 3, -0.5 -> -1), unlike banker's rounding. */
        internal fun roundHalfAwayFromZero(value: Double): Int =
            if (value >= 0) floor(value + 0.5).toInt() else ceil(value - 0.5).toInt()
    }
}
