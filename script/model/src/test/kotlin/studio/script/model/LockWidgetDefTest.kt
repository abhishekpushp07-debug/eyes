package studio.script.model

import kotlinx.serialization.json.Json
import studio.kernel.StoryInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

internal class LockWidgetDefTest {
    private val countdown = LockWidgetDef("departure", condition = "READY-MUTED", deadline = StoryInstant(DEADLINE))
    private val line = LockWidgetDef("platform", "A")

    @Test
    fun oldPhoneProfilesKeepTheirEncodingAndNewOnesFreezeBothForms() {
        val serializer = PhoneProfile.serializer()
        val empty = Json.decodeFromString(serializer, "{}")
        assertFalse("widgets" in CanonicalJson.encode(serializer, empty).decodeToString())
        val widgets = mutableListOf(countdown, line)
        val profile = PhoneProfile(widgets = widgets)
        widgets.clear()
        val encoded = CanonicalJson.encode(serializer, profile).decodeToString()
        val decoded = Json.decodeFromString(serializer, encoded)
        assertEquals(listOf(countdown, line), decoded.widgets)
        assertEquals(profile, decoded)
    }

    @Test
    fun invalidOrAmbiguousWidgetsNeverReachTheUi() {
        assertFailsWith<IllegalArgumentException> { line.copy(value = "") }
        assertFailsWith<IllegalArgumentException> { line.copy(key = " ") }
        assertFailsWith<IllegalArgumentException> { line.copy(value = "row\nrow") }
        assertFailsWith<IllegalArgumentException> { countdown.copy(value = "x") }
        assertFailsWith<IllegalArgumentException> { countdown.copy(condition = "not valid") }
        assertFailsWith<IllegalArgumentException> { PhoneProfile(widgets = listOf(line, countdown, line)) }
        val entry = Json.encodeToString(LockWidgetDef.serializer(), line)
        val excess = """{"widgets":[$entry,$entry,$entry]}"""
        assertFailsWith<IllegalArgumentException> { Json.decodeFromString(PhoneProfile.serializer(), excess) }
    }

    private companion object {
        const val DEADLINE = 123L
    }
}
