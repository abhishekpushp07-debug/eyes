package studio.engine.phone

import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.save.AtomicStore
import studio.engine.search.PhoneSearch
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.pack.TitlePack
import studio.script.model.story.LockDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame

/** A folder with a paper and an old chat behind a lock, and every way past that lock. */
@Suppress("MagicNumber") // Minutes, rows and options of the sample, written where they are read.
internal class ShutFolderTest {
    private val sample = ExamSample
    private val pack = sample.episode(sample.exam(minutes = 3), sample.lock(before = LockDef.Door.Folder("zip")))

    /** The sample with last year's chat in the locked folder. */
    private val title: TitlePack =
        sample.title.run {
            val old =
                ThreadDef(ThreadId("old"), "Last year", ThreadKind.ARCHIVE, "Last year", cast.threads.first().host)
            val directory = assertNotNull(files)
            val hidden = directory.files.single { it.id == sample.hidden.id }
            val book = FileDef(AssetId("year"), hidden.details, FileContent.OldChat(old.id), hidden.visibleFrom)
            copy(
                cast = Cast(cast.contacts, cast.threads + old),
                seeds = SeedHistory(listOf(SeedEntry(-1, old.id, sample.at(10), ContactId("nell"), "Blue ladder"))),
                files = FileDirectory(directory.folders, directory.files + book),
            )
        }

    private class Found(
        val folders: List<String>,
        val files: List<String>,
        val hits: Int,
    )

    private fun TitleSession.look(search: PhoneSearch): Found {
        val frame = state.value
        val files = assertNotNull(revealedFiles(frame))
        assertSame(files, revealedFiles(frame), "A page asks again whether its list is still the one of this frame")
        val hits = search.query("ladder").size
        return Found(files.folders.map { it.id }, files.files.map { it.id.value }, hits)
    }

    private fun assertShut(found: Found) {
        assertEquals(listOf("papers", "zip"), found.folders, "The player has to see that something is closed")
        assertEquals(listOf("list", "sheet"), found.files)
        assertEquals(0, found.hits)
    }

    /** One search stays open the whole way, as it does on the phone. */
    private fun after(vararg way: (TitleSession) -> Intent): Found =
        sample.open(pack, title).use { time ->
            PhoneSearch(time.director, title).use { search ->
                assertShut(time.director.look(search))
                for (step in way) {
                    time.perform(step(time.director))
                    time.goOn()
                }
                time.director.look(search)
            }
        }

    @Test
    fun aWrongAnswerOfTheWriterLeavesItShut() = assertShut(after({ Intent.Play(Input.Choose(0, 1)) }))

    @Test
    fun timeOverLeavesItShut() =
        assertShut(
            after({ Intent.Look(it.state.value.playback, sample.chat) }, { Intent.Play(Input.Timeout(0)) }),
        )

    @Test
    fun theRightCodeBringsTheFolderAndAllThatIsInIt() {
        val open = after({ Intent.Play(Input.Choose(0, 0)) })
        assertEquals(listOf("papers", "zip"), open.folders)
        assertEquals(listOf("list", "sheet", "hidden", "year"), open.files)
        assertEquals(1, open.hits)
    }

    /** He left it shut, and the next evening asks no lock of its own: the folder lies open. The compiler counts on it. */
    @Test
    fun aLockHoldsForItsOwnEvening() {
        val packs = SamplePacks { _, number -> title to if (number == 1) pack else sample.episode(number = 2) }
        SaveRig(AtomicStore(MemoryFileSpace()), title.manifest.id, packs).use { rig ->
            val session = rig.open()
            session.intent(Intent.SetPace(Pace.INSTANT))
            rig.goOn(session)

            fun files() = assertNotNull(session.revealedFiles(session.state.value)).files.map { it.id.value }
            assertEquals(listOf("list", "sheet"), files())
            session.intent(Intent.Look(session.state.value.playback, sample.chat))
            rig.goOn(session)
            session.intent(Intent.Play(Input.Timeout(0)))
            rig.goOn(session)
            assertEquals(listOf("list", "sheet"), files())
            session.intent(Intent.Play(Input.Choose(1, 0)))
            rig.goOn(session)
            session.intent(Intent.StartEpisode(2))
            rig.goOn(session)
            assertEquals(2, session.state.value.episode.episode)
            assertEquals(listOf("list", "sheet", "hidden", "year"), files())
            rig.close(session)
        }
    }
}
