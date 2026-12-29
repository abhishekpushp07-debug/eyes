package studio.script.model

import kotlinx.serialization.json.Json
import studio.kernel.StoryInstant
import studio.script.model.ir.SayMeta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class SetForLaterSerialTest {
    @Test
    fun theSettingTimeRoundTripsAndALineWithoutItIsWrittenAsBefore() {
        val later = SayMeta(setAt = StoryInstant(SET))
        assertTrue(later.sendsItself)
        assertFalse(SayMeta().sendsItself)
        assertEquals("""{"delayedStoryMinutes":null,"forwarded":false}""", written(SayMeta()))
        assertEquals(later, Json.decodeFromString(SayMeta.serializer(), written(later)))
    }

    private fun written(meta: SayMeta) = CanonicalJson.encode(SayMeta.serializer(), meta).decodeToString()

    private companion object {
        const val SET = 850L
    }
}
