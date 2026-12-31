package studio.apps.files

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.paper.ReaderPlay
import studio.apps.files.paper.read
import studio.engine.session.Intent
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private typealias Saved = Map<String, List<Any?>>

/** The app is ended while a paper lies in his hand. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class KeptPaperTest {
    private val app = AppDef(AppId("archive"), "files", "A")
    private val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList(), apps = listOf(app))
    private val header = PackHeader(manifest.id, SeasonId("s"), ONE, "", DATE, "")
    private val ask =
        InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Who?", null, listOf(OptionDef("Nobody")))
    private val pack =
        EpisodePack(
            header,
            listOf(Op.Ask(NONE), Op.Lock("", true)),
            listOf(ask),
            direction =
                WORDS.entries.associate { (name, words) ->
                    "doc.${name.lowercase()}" to JsonObject(mapOf("pages" to JsonArray(listOf(JsonPrimitive(words)))))
                },
        )

    @Test
    fun `it lies in his hand again, and only its name was written down`() {
        val left = lifted()
        val written = left.values.flatten().joinToString()
        assertTrue("keys" in written, written)
        assertFalse(WORDS.values.any { it in written }, written)
        archive(left, KEYS, NOTES) {
            assertTrue(PUT_DOWN in spoken(), "${spoken()}")
            assertTrue(spoken().any { WORDS.getValue(KEYS) in it }, "${spoken()}")
        }
    }

    /** What a page remembers of its place belongs to that file alone (finding of round sixteen). */
    @Test
    fun `the next paper he opens lies in the reader`() {
        archive(lifted(), KEYS, NOTES) {
            if (PUT_DOWN in spoken()) press(FILES)
            opensTheNotes()
        }
    }

    /** The story has taken it back meanwhile. He stands one step above it, not on an empty page. */
    @Test
    fun `a paper that is gone leaves him in the list, and nothing of it on the next one`() {
        archive(lifted(), NOTES) {
            assertFalse(PUT_DOWN in spoken(), "${spoken()}")
            opensTheNotes()
        }
    }

    private fun ReaderPlay.opensTheNotes() {
        press(NOTES)
        assertTrue(spoken().any { WORDS.getValue(NOTES) in it }, "${spoken()}")
        assertFalse(PUT_DOWN in spoken(), "He has not lifted this one: ${spoken()}")
    }

    private fun lifted(): Saved =
        archive(null, KEYS, NOTES) {
            press(KEYS)
            press("Lift")
            assertTrue(PUT_DOWN in spoken(), "${spoken()}")
        }

    /** One life of the app with these [papers] in the phone, from what the last one has [left]. */
    private fun archive(
        left: Saved?,
        vararg papers: String,
        play: ReaderPlay.() -> Unit,
    ): Saved =
        title(papers.toList()).let { title ->
            title.playing(pack).use { run ->
                val session = run.director
                session.intent(Intent.Focus(OpContext.InApp(app.id)))
                run.advanceUntilIdle()
                val plugin = filesApp(session, title, pack, EmptyCoroutineContext)
                val registry = SaveableStateRegistry(left) { true }
                var saved: Saved = emptyMap()
                title.filesHost(session).use { host ->
                    ViewFrames().read({
                        CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                            plugin.Screen(AppRoute(app.id), host)
                        }
                    }) {
                        play()
                        saved = registry.performSave()
                    }
                }
                assertEquals(NONE, session.state.value.committedInputs)
                saved
            }
        }

    private fun title(papers: List<String>) =
        TitlePack(
            manifest,
            Cast(listOf(Contact(ContactId("self"), "B", kind = ContactKind.ME)), emptyList()),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            files =
                FileDirectory(
                    listOf(FileFolder("work", "Work")),
                    papers.map { name ->
                        val id = name.lowercase()
                        val source = FileContent.Document(id, FileOrigin(header.season, ONE), ONE)
                        FileDef(AssetId(id), FileDetails("work", name, DATE), source, FileVisibility.Always)
                    },
                ),
        )

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val YEAR = 2030
        const val KEYS = "Keys"
        const val NOTES = "Notes"
        const val PUT_DOWN = "Put down"
        const val FILES = "Files"
        val WORDS = mapOf(KEYS to "North door", NOTES to "Low tide")
        val DATE = StoryDate(YEAR, ONE, ONE)
    }
}
