package studio.script.model

import kotlinx.serialization.json.Json
import studio.kernel.AppId
import studio.kernel.EngineApi
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.TitleId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class PhoneProfileTest {
    @Test
    fun ghostKeyboardDefaultsPreserveOldRecordsAndTitlesCanConfigureIt() {
        val format = Json { encodeDefaults = true }
        val codec = PhoneProfile.serializer()
        val original = format.decodeFromString(codec, "{}")
        assertTrue(original.ghostKeyboardEnabled)
        assertEquals("Space", original.ghostKeyboardLabel)
        assertFalse("ghostKeyboard" in format.encodeToString(codec, original))
        val overrides = """{"ghostKeyboardEnabled":false,"ghostKeyboardLabel":"Espacio"}"""
        val configured = format.decodeFromString(codec, overrides)
        assertEquals(PhoneProfile(ghostKeyboardEnabled = false, ghostKeyboardLabel = "Espacio"), configured)
        assertEquals(configured, format.decodeFromString(codec, format.encodeToString(codec, configured)))
    }

    @Test
    fun aCaseIsAColourThatStandsOutAndOldPacksHaveNone() {
        val format = Json { encodeDefaults = true }
        val codec = PhoneProfile.serializer()
        assertFalse("case" in format.encodeToString(codec, format.decodeFromString(codec, "{}")))
        val copper = PhoneProfile(case = "#B8683C")
        assertEquals(copper, format.decodeFromString(codec, format.encodeToString(codec, copper)))
        val faults =
            listOf("#B8683C", "copper", "#10181A").map { color ->
                PhoneProfile(case = color).validate(AppDef.defaults).problemsOrEmpty().map { it.severity }
            }
        assertEquals(listOf(emptyList(), listOf(Severity.ERROR), listOf(Severity.WARNING)), faults)
    }

    @Test
    fun ghostKeyboardLabelMustBeNonblankAndSingleLine() {
        for (label in listOf(" ", "Two\nlines")) {
            val issue = PhoneProfile(ghostKeyboardLabel = label).validate(AppDef.defaults).problemsOrEmpty().single()
            assertEquals("phone.ghostKeyboardLabel", issue.ref?.file)
        }
    }

    @Test
    fun onlineLingerDefaultsToTwentyFiveSecondsAndCanBeOverridden() {
        val format = Json { encodeDefaults = true }
        val codec = PhoneProfile.serializer()
        val original = format.decodeFromString(codec, "{}")
        assertEquals(DEFAULT_LINGER, original.onlineLingerMs)
        assertTrue("onlineLingerMs" !in format.encodeToString(codec, original))
        val configured = format.decodeFromString(codec, """{"onlineLingerMs":6000}""")
        assertEquals(PhoneProfile(onlineLingerMs = CUSTOM_LINGER), configured)
        assertEquals(configured, format.decodeFromString(codec, format.encodeToString(codec, configured)))
        val invalid = PhoneProfile(onlineLingerMs = INVALID_LINGER).validate(AppDef.defaults).problemsOrEmpty().single()
        assertEquals("phone.onlineLingerMs", invalid.ref?.file)
    }

    @Test
    fun defaultsToDarkAndPreservesExplicitLight() {
        val codec = PhoneProfile.serializer()
        assertTrue(PhoneProfile().dark)
        assertTrue(Json.decodeFromString(codec, "{}").dark)
        val light = Json.decodeFromString(codec, """{"dark":false}""")
        assertFalse(light.dark)
        assertEquals(PhoneProfile(dark = false), light)
        assertEquals(light, Json.decodeFromString(codec, Json.encodeToString(codec, light)))
    }

    @Test
    fun gestureHintsCanBeDisabledWithoutChangingExistingPhoneRecords() {
        val format = Json { encodeDefaults = true }
        val codec = PhoneProfile.serializer()
        val original = format.decodeFromString(codec, "{}")
        assertTrue(original.gestureCoach)
        assertTrue("gestureCoach" !in format.encodeToString(codec, original))
        val disabled = format.decodeFromString(codec, """{"gestureCoach":false}""")
        assertEquals(PhoneProfile(gestureCoach = false), disabled)
        assertEquals(disabled, format.decodeFromString(codec, format.encodeToString(codec, disabled)))
    }

    @Test
    fun decodesTokenOverridesAndDockInOrder() {
        val json = """{"dark":false,"tokens":{"accent":"#012345","radius":"8"},"dock":["files","chat","messages"]}"""
        val profile = Json.decodeFromString(PhoneProfile.serializer(), json)
        assertEquals(mapOf("accent" to "#012345", "radius" to "8"), profile.tokens)
        assertEquals(listOf("files", "chat", "messages"), profile.dock.map { it.value })
        val result = profile.validate(AppDef.defaults, setOf("radius", "accent"))
        assertEquals(profile, result.getOrNull())
        assertTrue(result.problemsOrEmpty().isEmpty())
    }

    @Test
    fun indicatorExpressionsAreValidatedAndListsAreFrozen() {
        val spec = StatusIndicator(studio.kernel.AssetId("badge"), "Connected", "LINKED-MUTED")
        val indicators = mutableListOf(spec)
        val profile = PhoneProfile(indicators = indicators)
        indicators.clear()
        val json = Json.encodeToString(PhoneProfile.serializer(), profile)
        assertEquals(listOf(spec), Json.decodeFromString(PhoneProfile.serializer(), json).indicators)
        kotlin.test.assertFailsWith<IllegalArgumentException> { spec.copy(condition = "not valid") }
    }

    @Test
    fun newTokenIsOnlyAWarning() {
        val profile = PhoneProfile(tokens = mapOf("future" to "123"))
        val result = profile.validate(AppDef.defaults)
        assertNotNull(result.getOrNull())
        val warning = result.problemsOrEmpty().single()
        assertEquals(ProblemCode.SEMANTIC_TOKEN_UNKNOWN, warning.code)
        assertEquals(Severity.WARNING, warning.severity)
    }

    @Test
    fun requiresInstalledAppsOnBothSurfaces() {
        val ids = mutableListOf(AppId("missing"))
        val phone = PhoneProfile(dock = ids, grid = ids)
        ids.clear()
        val manifest =
            TitleManifest(
                TitleId("sample-game"),
                "Sample",
                VERSION,
                EngineApi.CURRENT,
                seasons = emptyList(),
                phone = phone,
            )
        val problems = manifest.validate().problemsOrEmpty()
        assertEquals(listOf("phone.grid[0]", "phone.dock[0]"), problems.map { it.ref?.file })
        assertTrue(problems.all { it.code == ProblemCode.SEMANTIC_APP_UNKNOWN })
    }

    @Test
    fun rejectsBatteryAboveFullCharge() {
        val invalid = PhoneProfile(battery = OVERCHARGE)
        val issue = invalid.validate(AppDef.defaults).problemsOrEmpty().single()
        assertEquals(ProblemCode.SEMANTIC_BATTERY_RANGE, issue.code)
    }

    private companion object {
        const val VERSION = 1
        const val OVERCHARGE = 101
        const val DEFAULT_LINGER = 25_000L
        const val INVALID_LINGER = -1L
        const val CUSTOM_LINGER = 6_000L
    }
}
