package studio.engine

import studio.engine.query.Presence
import studio.engine.query.PresenceEvent
import studio.engine.query.PresenceLabel
import kotlin.test.Test
import kotlin.test.assertEquals

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class PresenceTest {
    @Test
    fun writtenValuePersistsAndRemovalIsFinal() {
        val online = Presence().apply(PresenceEvent.Online, 0L, 300L)
        assertEquals(PresenceLabel.Online, online.at(30_000L))
        val seen = online.apply(PresenceEvent.Seen("18.47"), 30_100L, 300L)
        assertEquals(PresenceLabel.Seen("18.47"), seen.at(30_100L))
        val gone = seen.apply(PresenceEvent.Removed, 30_200L, 300L)
        assertEquals(PresenceLabel.Blank, gone.apply(PresenceEvent.Online, 30_300L, 300L).at(30_300L))
        assertEquals(PresenceLabel.Blank, gone.apply(PresenceEvent.Sent, 30_300L, 300L).at(30_300L))
    }

    @Test
    fun noSyntheticPresenceOutsideTheLingerWindow() {
        val none = Presence()
        assertEquals(PresenceLabel.Blank, none.at(500L))
        val sent = none.apply(PresenceEvent.Sent, 500L, 300L)
        assertEquals(PresenceLabel.Online, sent.at(799L))
        assertEquals(PresenceLabel.Blank, sent.at(800L))
        val seen = sent.apply(PresenceEvent.Seen("yesterday"), 600L, 300L)
        assertEquals(PresenceLabel.Seen("yesterday"), seen.at(600L))
        val again = seen.apply(PresenceEvent.Sent, 700L, 300L)
        assertEquals(PresenceLabel.Blank, again.at(1_000L))
        val online = Presence().apply(PresenceEvent.Online, 100L, 300L)
        assertEquals(PresenceLabel.Online, online.apply(PresenceEvent.Sent, 700L, 300L).at(1_000L))
    }
}
