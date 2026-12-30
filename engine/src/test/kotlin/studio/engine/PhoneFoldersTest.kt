package studio.engine

import kotlinx.coroutines.launch
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.putJsonArray
import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.ELEVEN
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.HandOverStory.Companion.SINGLE
import studio.engine.HandOverStory.Companion.START
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.script.model.AppDef
import studio.script.model.AttentionMode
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
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhonesTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** A folder lies on one phone. Its papers are there and nowhere else, but what he has read he knows. */
internal class PhoneFoldersTest {
    private val two = TwoPhones()
    private val hour = two.hour
    private val header = hour.fixture.second.header
    private val browser = AppDef(AppId("files"), "files", "Files")
    private val papers =
        listOf("list" to "desk", "note" to "bag", "bill" to "shelf").map { (id, folder) ->
            paper(id, folder)
        }

    /** Nobody names the shelf, so it lies on the first phone. */
    private val title =
        two.title().run {
            val phones = checkNotNull(PhonesTable.TABLE.of(this)).devices
            val devices = phones.map { it.copy(folders = listOf(if (it.id == ASH) "desk" else "bag")) }
            copy(
                manifest =
                    manifest.run {
                        TitleManifest(
                            id,
                            name,
                            version,
                            engineApi,
                            seasons = seasons,
                            apps = listOf(browser),
                            attention = attention,
                        )
                    },
                files = FileDirectory(listOf("desk", "bag", "shelf").map { FileFolder(it, it) }, papers),
                tables = mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(devices))),
            )
        }
    private val pack = pack()

    private fun pack(question: InteractionDef? = null) =
        hour
            .phones(
                listOf(Op.Enter(hour.old), hour.line(hour.old, "One", ELEVEN)) +
                    listOfNotNull(question?.let { Op.Ask(0) }) +
                    listOf(
                        hour.handOver(KIT, ELEVEN),
                        Op.Enter(hour.one),
                        hour.line(hour.one, "Two", ELEVEN),
                        hour.handOver(ASH, null),
                        Op.Enter(hour.old),
                        hour.line(hour.old, "Three", ELEVEN),
                        hour.handOver(KIT, null),
                        Op.Lock("End", true),
                    ),
                questions = listOfNotNull(question),
            ).let { plain ->
                val words =
                    papers.associate { paper ->
                        "doc.${paper.id.value}" to buildJsonObject { putJsonArray("pages") { add("Of ${paper.id}") } }
                    }
                EpisodePack(plain.header, plain.ops, plain.interactions, direction = words).withTables(plain.tables)
            }

    private fun paper(
        id: String,
        folder: String,
    ) = FileDef(
        AssetId(id),
        FileDetails(folder, id, header.date),
        FileContent.Document(id, FileOrigin(header.season, header.episode), SINGLE),
        FileVisibility.Always,
    )

    private fun TitleSession.inFolders(frame: SessionState = state.value) =
        assertNotNull(revealedFiles(frame)).run { folders.map { it.id } to files.map { it.id.value } }

    private fun TitleSession.known() = assertNotNull(knownFiles(state.value)).visible.files.map { it.id.value }

    /** At a change the phone lies there locked, and a locked phone shows no folder. */
    private fun SessionClock.takeUp() {
        director.intent(Intent.Unlock())
        advance(START.toLong())
    }

    @Test
    fun aPhoneHasItsOwnFoldersAndTheFirstOneThoseThatNobodyNames() {
        (title to pack).sessionClock().use { time ->
            time.advance(START.toLong())
            time.takeUp()
            assertEquals(listOf("desk", "shelf") to listOf("list", "bill"), time.director.inFolders())
            assertEquals(listOf("list", "bill"), time.director.known())
            val first = time.director.revealedFiles(time.director.state.value)
            time.perform(Intent.Focus(hour.old))
            time.takeUp()
            assertEquals(KIT, held(time.director.state.value))
            assertEquals(listOf("bag") to listOf("note"), time.director.inFolders())
            assertEquals(listOf("list", "note", "bill"), time.director.known())
            time.advanceUntilIdle()
            time.takeUp()
            assertEquals(ASH, held(time.director.state.value))
            // The same papers are the same directory, so nothing on the screen is built again.
            assertSame(first, time.director.revealedFiles(time.director.state.value))
        }
    }

    /** A line he kept from the first phone is still his on the second, and he can let it go there. */
    @Test
    fun aKeptLineStaysWithHimOnEveryPhone() {
        // The story waits for his answer, so he has the time to look into a folder.
        val question =
            InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Well?", null, listOf(OptionDef("Yes")))
        (title to pack(question)).sessionClock().use { time ->
            val session = time.director
            val line = Target.Line(AssetId("list"), SINGLE)

            fun keep(saved: Boolean) {
                val phone = held(session.state.value)
                val done = mutableListOf<Boolean>()
                time.scope.launch { done += session.setLinePin(session.state.value, line, saved) }
                time.advance(START.toLong())
                assertEquals(phone to listOf(true), held(session.state.value) to done)
            }
            time.advance(START.toLong())
            time.takeUp()
            time.perform(Intent.Focus(hour.old))
            time.advanceUntilIdle()
            time.perform(Intent.Focus(OpContext.InApp(browser.id)))
            keep(true)
            time.perform(Intent.Focus(hour.old))
            time.perform(Intent.Play(Input.Choose(0, 0)))
            time.advanceUntilIdle()
            time.takeUp()
            assertEquals(KIT, held(session.state.value))
            assertEquals(listOf(line), session.savedLines(session.state.value).map { it.line })
            // From what he has kept, not from a folder: the paper lies on the other phone.
            keep(false)
            assertTrue(session.savedLines(session.state.value).isEmpty())
        }
    }

    /** One phone, or several without a word about folders: everything as before, on the first one. */
    @Test
    fun withoutAWordEverythingLiesOnTheFirstPhone() {
        val plain = two.title().copy(files = title.files)
        for ((told: TitlePack, story) in listOf(
            plain to pack,
            hour.title(AttentionMode.FREE).copy(files = title.files) to sample().second,
        )) {
            (told to story).sessionClock().use { time ->
                time.advance(START.toLong())
                time.takeUp()
                assertEquals(listOf("list", "note", "bill"), time.director.inFolders().second)
            }
        }
    }
}
