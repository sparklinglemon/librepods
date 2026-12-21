package me.kavishdevar.librepods.core.bluetooth.ble

/** Process-local scan counters. Never retain Bluetooth addresses, names or key material here. */
class NearbyDiagnostics {
    var matchesPairedDevice: ((String) -> Boolean)? = null
    var scanning = false
    var scanError: Int? = null
    var identities = 0
    var identitiesWithBatteryKey = 0
    var results = 0
    var broadcasts = 0
    var matched = 0
    var lastMatchMs: Long? = null
    var lastState = ""
    var inEar = false
    var notificationSent = false
    var connectionAttempted = false
}

/** Apple proximity payloads only. A format match alone never establishes identity. */
enum class ProximityPayload {
    BUDS, CASE;

    companion object {
        fun classify(data: ByteArray): ProximityPayload? = when {
            data.size < 3 || data[0].toInt() != 7 -> null
            data[2].toInt() == 6 -> CASE
            data.size < 27 -> null
            data[1].toInt() == 25 || data[2].toInt() == 1 -> BUDS
            else -> null
        }
    }
}

/** Counts events, including repeat sightings. No packet contents are retained. */
class ScanSample {
    var results = 0
        private set
    var apple = 0
        private set
    var buds = 0
        private set
    var cases = 0
        private set
    var otherProximity = 0
        private set

    var paired = 0
        private set
    var pairedApple = 0
        private set
    var pairedProximity = 0
        private set
    var embedded = 0
        private set

    private val types = IntArray(256)
    private val pairedTypes = IntArray(256)

    fun topTypes(pairedOnly: Boolean = false): String {
        val counts = if (pairedOnly) pairedTypes else types
        return counts.indices.filter { counts[it] > 0 }
            .sortedByDescending { counts[it] }.take(6)
            .joinToString(" · ") { "0x%02X × %d".format(it, counts[it]) }
            .ifEmpty { "—" }
    }

    fun record(appleData: ByteArray?, known: Boolean = false) {
        results++
        if (known) paired++
        if (appleData == null) return
        apple++
        if (known) pairedApple++

        // Walk the declared message boundaries. Bytes inside a message may
        // coincidentally be 0x07 and are not evidence of a proximity message.
        var offset = 0
        while (offset + 2 <= appleData.size) {
            val type = appleData[offset].toInt() and 0xff
            val length = appleData[offset + 1].toInt() and 0x1f
            val end = offset + 2 + length
            if (offset == 0 || end <= appleData.size) {
                types[type]++
                if (known) pairedTypes[type]++
            }
            if (type == 7) {
                if (offset > 0 && end > appleData.size) break
                if (offset > 0) embedded++
                if (known) pairedProximity++
                val message = appleData.copyOfRange(offset, minOf(end, appleData.size))
                when (ProximityPayload.classify(message)) {
                    ProximityPayload.BUDS -> buds++
                    ProximityPayload.CASE -> cases++
                    null -> otherProximity++
                }
                break
            }
            if (length == 0 || end > appleData.size) break
            offset = end
        }
    }
}
