package com.fitstore.app.core.domain

import com.fitstore.app.core.model.DeviceKind

/** Reads what the Bluetooth heart rate standard sends. Watches, bands and straps of every brand use the same format. */
object HeartRate {
    /** The beats per minute in one message, or null when the device says it is not touching skin or sends nonsense. */
    fun read(bytes: ByteArray): Int? {
        if (bytes.size < 2) return null
        val flags = bytes[0].toInt()
        val wide = flags and 0x01 != 0
        val knowsContact = flags and 0x04 != 0
        val touching = flags and 0x02 != 0
        if (knowsContact && !touching) return null
        if (wide && bytes.size < 3) return null
        val bpm = (bytes[1].toInt() and 0xFF) or if (wide) (bytes[2].toInt() and 0xFF) shl 8 else 0
        return bpm.takeIf { it in 25..250 }
    }

    /** Bluetooth does not say what a device looks like, so this goes by its name. */
    fun kindOf(name: String): DeviceKind {
        val n = name.lowercase()
        fun has(vararg words: String) = words.any { it in n }
        return when {
            has("bud", "airdopes", "pods", "headphone", "headset", "speaker", "soundbar", " tv", "nirvana", "rockerz") -> DeviceKind.Other
            has("strap", "hrm", "polar h", "tickr", "chest", "heart rate") -> DeviceKind.Strap
            has("watch", "gear s", "versa", "sense", "colorfit", "forerunner", "fenix", "venu", "vivoactive", "instinct", "epix", "amazfit", "gts", "gtr", "bip", "t-rex", "suunto", "coros", "pace") -> DeviceKind.Watch
            has("band", "mi smart", "vivosmart", "whoop", "charge", "inspire") -> DeviceKind.Band
            // Brands that make little else, so their names are mostly watches.
            has("fitbit", "noise", "boat", "wave", "fire-boltt", "fireboltt", "firebolt", "ninja", "fastrack", "titan", "crossbeats", "dizo", "colmi", "huawei", "honor", "oneplus", "realme") -> DeviceKind.Watch
            else -> DeviceKind.Other
        }
    }
}

object HeartRateMath {
    /**
     * Many watch apps write heart rate all day but no resting value. The calmest tenth of a day's readings comes
     * close to it. Too few readings say nothing, so they give null.
     */
    fun resting(bpm: List<Int>): Int? {
        if (bpm.size < 20) return null
        val calm = bpm.sorted().take(maxOf(3, bpm.size / 10))
        return calm.average().toInt()
    }
}
