package me.kavishdevar.librepods.core.bluetooth.ble

/** Process-local scan counters. Never retain Bluetooth addresses, names or key material here. */
class NearbyDiagnostics {
    var scanning = false
    var scanError: Int? = null
    var identities = 0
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

    fun record(appleData: ByteArray?) {
        results++
        if (appleData == null) return
        apple++
        when (ProximityPayload.classify(appleData)) {
            ProximityPayload.BUDS -> buds++
            ProximityPayload.CASE -> cases++
            null -> if (appleData.firstOrNull() == 7.toByte()) otherProximity++
        }
    }
}
