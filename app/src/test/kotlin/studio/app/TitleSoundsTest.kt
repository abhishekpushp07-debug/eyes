package studio.app

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import studio.app.cues.resolveCue
import studio.media.tension.Band
import java.io.File

internal class TitleSoundsTest {
    private val selection =
        Json
            .parseToJsonElement(
                """
                {
                    "cue": {
                        "alert": { "file": "effects/bell.ogg", "gain": 0.25, "loopEndMs": 100 },
                        "missing": { "file": "missing.ogg", "loopEndMs": 150 }
                    },
                    "bed": { "hall": { "file": "room.ogg", "loopStartMs": 55, "loopEndMs": 7000 } },
                    "tension": { "file": "wind.ogg", "loopEndMs": 6000, "overlapMs": 1000 },
                    "contact": { "friend": "alert" }
                }
                """.trimIndent(),
            ).jsonObject

    @Test
    fun verifiedSelectionRetainsLoopTimingGainAndContactOverride() {
        val set =
            resolveSounds(selection, { SAMPLE_BYTES }) { path ->
                if (path == "missing.ogg") null else File(path.substringAfterLast('/'))
            }
        assertEquals(
            "bell.ogg",
            set.cues
                .getValue("alert")
                .file.name,
        )
        assertEquals(QUARTER, set.cues.getValue("alert").gain)
        assertEquals(SAMPLE_BYTES, set.cues.getValue("alert").decodedBytes)
        assertFalse("missing" in set.cues)
        assertEquals("alert", set.contacts["friend"])
        assertEquals(START, set.beds.getValue("hall").start)
        assertEquals(END, set.beds.getValue("hall").end)
        assertEquals(OVERLAP, set.pressure?.overlap)
        assertNull(resolveSounds(selection) { null }.pressure)
    }

    @Test
    fun titlesCanKeepOnlyBoundHeartbeatsOrSilenceThemWithoutMutingOtherTouches() {
        val reminder = requireNotNull(resolveCue("reminder", false)?.haptic)
        val confirmation = requireNotNull(resolveCue("pin.saved", false)?.haptic)
        assertEquals("heartbeat", reminder)
        assertEquals(HeartbeatMode.AUTO, heartbeatMode(null))
        assertEquals(HeartbeatMode.AUTO, heartbeatMode(selection))
        for (name in listOf("auto", "bound", "off", "invalid")) {
            val data = Json.parseToJsonElement("""{"heartbeat":{"mode":"$name"}}""").jsonObject
            val policy = heartbeatMode(data)
            assertEquals(if (name == "auto") Band.PEAK else Band.CALM, policy.sustained(Band.PEAK))
            assertEquals(name == "auto" || name == "bound", policy.allows(reminder))
            assertEquals(true, policy.allows(confirmation))
        }
    }

    private companion object {
        const val SAMPLE_BYTES = 1800L
        const val QUARTER = 0.25f
        const val START = 55L
        const val END = 7000L
        const val OVERLAP = 1000L
    }
}
