package me.kavishdevar.librepods.services

import me.kavishdevar.librepods.services.ProximityPrompt.Action.*
import org.junit.Assert.assertEquals
import org.junit.Test

class ProximityPromptTest {
    private val prompt = ProximityPrompt()

    private fun seen(
        time: Long, lid: Boolean = false, docked: Boolean = lid,
        connected: Boolean = false, available: Boolean = !connected,
        notifications: Boolean = true, overlay: Boolean = false
    ) = prompt.sighting(time, lid, docked, available, connected, { notifications }, { overlay })

    @Test fun nearbyWorksWithoutOverlayPermission() {
        assertEquals(NOTIFY, seen(0))
        assertEquals(NONE, seen(1, lid = true, overlay = true))
    }

    @Test fun openCasePrefersNotificationEvenWhenOverlaysAreAllowed() {
        assertEquals(NOTIFY, seen(0, lid = true, overlay = true))
        assertEquals(NONE, seen(1, lid = true, connected = true, overlay = true))
    }

    @Test fun dismissalSurvivesShortScanGaps() {
        assertEquals(NOTIFY, seen(0))
        assertEquals(NONE, seen(8_000))
        assertEquals(NONE, seen(31_000))
        assertEquals(NOTIFY, seen(61_000))
    }

    @Test fun connectedCaseCardRemainsOptional() {
        assertEquals(NONE, seen(0, lid = true, connected = true))
        assertEquals(SHOW_CARD, seen(1, lid = true, connected = true, overlay = true))
        assertEquals(CLOSE, seen(2, docked = true, connected = true))
    }

    @Test fun removingBudsDoesNotRepeatThePrompt() {
        assertEquals(NOTIFY, seen(0, lid = true))
        assertEquals(NONE, seen(1))
        assertEquals(CLOSE, seen(2, docked = true))
        assertEquals(NOTIFY, seen(3, lid = true))
    }

    @Test fun deniedNotificationsDoNotFallBackToOverlay() {
        assertEquals(NONE, seen(0, lid = true, notifications = false, overlay = true))
        assertEquals(NOTIFY, seen(1))
    }

    @Test fun closedCaseAndUnavailableBudsDoNotTriggerNearbyNotification() {
        assertEquals(NONE, seen(0, docked = true))
        assertEquals(NONE, seen(1, available = false))
        assertEquals(NONE, seen(2, connected = true))
    }
}
