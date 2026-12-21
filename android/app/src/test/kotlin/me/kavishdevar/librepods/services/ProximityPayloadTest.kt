package me.kavishdevar.librepods.services

import me.kavishdevar.librepods.core.bluetooth.ble.ProximityPayload
import me.kavishdevar.librepods.core.bluetooth.ble.ScanSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProximityPayloadTest {
    private fun packet(length: Byte, flags: Byte) = byteArrayOf(7, length, flags) + ByteArray(24)

    @Test fun standardPayloadAcceptsDifferentPairingFlags() {
        assertEquals(ProximityPayload.BUDS, ProximityPayload.classify(packet(25, 1)))
        assertEquals(ProximityPayload.BUDS, ProximityPayload.classify(packet(25, 0)))
    }

    @Test fun pairedExtendedPayloadIsRecognized() {
        assertEquals(ProximityPayload.BUDS, ProximityPayload.classify(packet(26, 1) + 0.toByte()))
    }

    @Test fun caseIsNeverReportedAsAnEarbud() {
        assertEquals(ProximityPayload.CASE, ProximityPayload.classify(packet(25, 6)))
    }

    @Test fun truncatedOrUnrelatedPacketsAreIgnored() {
        assertNull(ProximityPayload.classify(byteArrayOf()))
        assertNull(ProximityPayload.classify(packet(25, 1).copyOf(26)))
        assertNull(ProximityPayload.classify(packet(24, 0)))
        assertNull(ProximityPayload.classify(packet(25, 1).also { it[0] = 8 }))
    }

    @Test fun diagnosticCountsBeforeFiltering() {
        val sample = ScanSample()
        sample.record(null)
        sample.record(byteArrayOf(2, 3))
        sample.record(packet(25, 6))
        sample.record(packet(25, 1))
        sample.record(packet(25, 1))
        sample.record(byteArrayOf(7, 1))
        assertEquals(6, sample.results)
        assertEquals(5, sample.apple)
        assertEquals(1, sample.cases)
        assertEquals(2, sample.buds)
        assertEquals(1, sample.otherProximity)
    }

    @Test fun freshScanDoesNotCarryOverPreviousCounts() {
        val previous = ScanSample()
        previous.record(packet(25, 1))
        val next = ScanSample()
        assertEquals(0, next.results)
        assertEquals(0, next.buds)
    }
}
