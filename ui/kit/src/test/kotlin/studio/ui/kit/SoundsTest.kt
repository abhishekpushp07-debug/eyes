package studio.ui.kit

import org.junit.Test
import studio.ui.kit.tokens.Sounds
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SoundsTest {
    @Test
    fun identifiersAreUniqueAndNamespaced() {
        assertEquals(TOKEN_COUNT, Sounds.all.size)
        assertEquals(Sounds.all.size, Sounds.all.distinct().size)
        val id = Regex("""ui(\.[a-z]+)+""")
        Sounds.all.forEach {
            assertTrue(id.matches(it))
            assertEquals(it, Sounds.forCue(it))
        }
        assertNull(Sounds.forCue("none"))
    }

    @Test
    fun mapsAllDirectorDefaults() {
        val expected =
            mapOf(
                "message.sent" to "ui.send",
                "message.incoming" to "ui.receive",
                "message.elsewhere" to "ui.receive.other",
                "pin.saved" to "ui.pin",
                "proof.confirm" to "ui.right",
                "proof.reject" to "ui.wrong",
                "card.earned" to "ui.card",
                "member.removed" to "ui.removed",
                "reminder" to "ui.reminder",
                "call" to "ui.call",
                "episode.end" to "ui.lock",
            )
        for ((cue, id) in expected) {
            assertTrue(id in Sounds.all)
            assertEquals(id, Sounds.forCue(cue))
        }
    }

    private companion object {
        const val TOKEN_COUNT = 15
    }
}
