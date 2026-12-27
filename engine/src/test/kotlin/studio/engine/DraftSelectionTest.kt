package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import studio.engine.save.SaveCodec
import studio.engine.session.ViewState
import studio.script.model.CanonicalJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

internal class DraftSelectionTest {
    @Test
    fun olderDraftsKeepTheirWordsAndOmitSelectionUntilABlankIsChosen() {
        val old = """{"page":1,"words":[null,"ink",null]}"""
        val draft = Json.decodeFromString(ViewState.Draft.serializer(), old)
        assertEquals(ViewState.Draft(1, persistentListOf(null, "ink", null)), draft)
        assertNull(draft.selected)
        assertEquals(old, CanonicalJson.encode(ViewState.Draft.serializer(), draft).decodeToString())
    }

    @Test
    fun changingOnlyTheSelectedBlankSurvivesSavingAndClearing() {
        val words = persistentListOf(null, "ink", null)
        var file = miniSave()
        for (index in listOf(words.indices.first, words.indices.last, null)) {
            val draft = ViewState.Draft(1, words, index)
            val view = file.view.copy(player = file.view.player.copy(draft = draft))
            assertNotEquals(file.view, view)
            file = file.copy(view = view)
            assertEquals(file, SaveCodec.decode(SaveCodec.encode(file)).getOrNull())
        }
    }
}
