package studio.app

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import studio.app.cues.resolveCue
import studio.media.tension.Band
import studio.media.tension.TensionState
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
        assertEquals(HeartbeatMode.AUTO, TitleCues().heartbeat)
        assertEquals(HeartbeatMode.AUTO, TitleCues(overrides = selection).heartbeat)
        for (name in listOf("auto", "bound", "off", "invalid")) {
            val data = Json.parseToJsonElement("""{"heartbeat":{"mode":"$name"}}""").jsonObject
            val policy = TitleCues(overrides = data).heartbeat
            assertEquals(if (name == "auto") Band.PEAK else Band.CALM, policy.sustained(Band.PEAK))
            assertEquals(name == "auto" || name == "bound", policy.allows(reminder))
            assertEquals(true, policy.allows(confirmation))
        }
    }

    @Test
    fun tensionUsesTheBoundDurationEvenWhenThereIsNoAudioLayer() {
        var now = ORIGIN
        val state = TensionState({ now })
        val data = Json.parseToJsonElement("""{"tension":{"rampMs":900}}""").jsonObject
        val cues = TitleCues(overrides = data)
        cues.target(state, PEAK)
        now = HALF_RAMP
        state.tick()
        assertEquals(MIDPOINT, state.level.floatValue)
        now += HALF_RAMP
        assertFalse(state.tick())
        assertEquals(PEAK, state.level.floatValue)
        state.reset()
        TitleCues().target(state, PEAK)
        now += DEFAULT_HALF_RISE
        state.tick()
        assertEquals(MIDPOINT, state.level.floatValue)
    }

    private companion object {
        const val PEAK = 1f
        const val MIDPOINT = 0.5f
        const val ORIGIN = 0L
        const val HALF_RAMP = 450L
        const val DEFAULT_HALF_RISE = 2000L
        const val SAMPLE_BYTES = 1800L
        const val QUARTER = 0.25f
        const val START = 55L
        const val END = 7000L
        const val OVERLAP = 1000L
    }
}
