package me.kavishdevar.librepods.services

/** One prompt per encounter. A brief gap in BLE reception is not a new encounter. */
internal class ProximityPrompt {
    enum class Action { NOTIFY, SHOW_CARD, CLOSE, NONE }

    private var lastSeen: Long? = null
    private var shown = false

    fun sighting(
        now: Long,
        lidOpen: Boolean,
        inCase: Boolean,
        canConnect: Boolean,
        connected: Boolean,
        notificationsAllowed: () -> Boolean,
        cardAllowed: () -> Boolean
    ): Action {
        val previous = lastSeen
        lastSeen = now
        if (previous == null || now - previous >= 30_000) {
            shown = false
        }

        // Taking the buds out keeps the encounter active. Docking them and closing
        // the lid ends it, even if the previous packet was from outside the case.
        if (!lidOpen && inCase) {
            val close = shown
            shown = false
            return if (close) Action.CLOSE else Action.NONE
        }
        if (shown) return Action.NONE
        val action = when {
            canConnect && notificationsAllowed() -> Action.NOTIFY
            connected && lidOpen && cardAllowed() -> Action.SHOW_CARD
            else -> return Action.NONE
        }
        shown = true
        return action
    }
}
