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

    /**
     * What a nearby device is, or null when it is not worn for fitness (earbuds, phones, laptops, TVs). [appearance] is
     * what the device announces about itself, [major] its Bluetooth class once paired. Both are often missing, so the name
     * decides the rest. [live] devices share heart rate, so they count even with a name that says nothing.
     */
    fun classify(name: String?, appearance: Int? = null, major: Int? = null, live: Boolean = false): DeviceKind? {
        // Appearance categories from the Bluetooth assigned numbers: phone 1, computer 2, watch 3, heart rate sensor 13,
        // audio 33 to 37, outdoor sports watch 81.
        when (appearance?.shr(6)) {
            1, 2, in 33..37 -> return null
            3, 81 -> return DeviceKind.Watch
            13 -> return DeviceKind.Strap
        }
        // Bluetooth classes: computer 0x100, phone 0x200, audio 0x400, wearable 0x700, health 0x900.
        when (major) {
            0x100, 0x200, 0x400 -> return null
        }
        val n = name.orEmpty().lowercase()
        if (OtherThings.any { it in n }) return null
        val kind = kindOf(n)
        return when {
            kind != DeviceKind.Other -> kind
            major == 0x700 -> DeviceKind.Watch
            live -> DeviceKind.Strap
            major == 0x900 -> DeviceKind.Band
            else -> null
        }
    }

    private val OtherThings = listOf("bud", "airdopes", "pods", "headphone", "headset", "speaker", "soundbar", " tv", "nirvana", "rockerz", "phone", "laptop", "keyboard", "mouse")

    /** Bluetooth does not say what a device looks like, so this goes by its name. */
    fun kindOf(name: String): DeviceKind {
        val n = name.lowercase()
        fun has(vararg words: String) = words.any { it in n }
        return when {
            OtherThings.any { it in n } -> DeviceKind.Other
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
