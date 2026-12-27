package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.ViewState
import studio.script.model.CanonicalJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

private const val LEGACY_PAGE = 1
private const val OVERFLOW_PAGE = 2

internal class DraftSelectionTest {
    @Test
    fun olderDraftsKeepTheirWordsAndOmitSelectionUntilABlankIsChosen() {
        val old = """{"page":1,"words":[null,"ink",null]}"""
        val draft = Json.decodeFromString(ViewState.Draft.serializer(), old)
        assertEquals(ViewState.Draft(LEGACY_PAGE, persistentListOf(null, "ink", null)), draft)
        assertNull(draft.selected)
        assertEquals(old, CanonicalJson.encode(ViewState.Draft.serializer(), draft).decodeToString())
    }

    @Test
    fun changingOnlyTheSelectedBlankSurvivesSavingAndClearing() {
        val words = persistentListOf(null, "ink", null)
        var file = miniSave()
        for (index in listOf(words.indices.first, words.indices.last, null)) {
            val draft = ViewState.Draft(LEGACY_PAGE, words, index)
            val view = file.view.copy(player = file.view.player.copy(draft = draft))
            assertNotEquals(file.view, view)
            file = file.copy(view = view)
            assertEquals(file, SaveCodec.decode(SaveCodec.encode(file)).getOrNull())
        }
    }

    @Test
    fun malformedIndicesCannotSelectAnotherPageOrBlank() {
        val words = persistentListOf("ink", null)
        val draft = ViewState.Draft(OVERFLOW_PAGE, words, words.indices.last)
        val file = miniSave()
        val view = file.view.copy(player = file.view.player.copy(draft = draft))
        val json = CanonicalJson.encode(SaveFile.serializer(), file.copy(view = view)).decodeToString()
        val corrupt =
            listOf(
                json.replace("\"selected\":1", "\"selected\":18446744073709551617"),
                json.replace("\"page\":2", "\"page\":18446744073709551618"),
                json.replace("\"page\":2", "\"page\":+2"),
                json.replace("\"selected\":1", "\"selected\":01"),
            )
        for (invalid in corrupt) {
            assertNotEquals(json, invalid)
            val bytes = SaveCodec.envelope(file.formatVersion, invalid.encodeToByteArray())
            assertNull(SaveCodec.decode(bytes).getOrNull())
        }
    }
}
