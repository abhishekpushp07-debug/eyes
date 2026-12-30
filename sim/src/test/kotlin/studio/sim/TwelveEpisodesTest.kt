package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.casefile.caseFile
import studio.engine.casefile.previously
import studio.engine.query.CaseFile
import studio.engine.query.Ledgers
import studio.engine.save.SaveCodec
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.testkit.Bench
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * A made-up season of twelve small evenings. Each brings a paper, a promise and a thing that he may tell or keep, and
 * asks for a paper of long ago. At the end everything that came of it has to be there still, small and quick.
 */
internal class TwelveEpisodesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val title by lazy(::compile)

    @Test
    fun theTwelfthEveningKnowsWhatHappenedOnAllTheOthers() {
        StoredPhone(title.title, title.episodes).use { phone ->
            val frame = phone.season(newProcess = true)
            assertEquals(evenings.map { "room-$it" }, frame.knows("ash"))
            assertEquals(told.map { "room-$it" }, frame.knows("tarn"), "Only what he was told, whenever that was")
            assertEquals(emptyList(), frame.knows("wick"))
        }
    }

    @Test
    fun theCaseFileAndTheRecapHoldAllTwelve() {
        val files =
            listOf(true, false).map { newProcess ->
                StoredPhone(title.title, title.episodes).use { phone ->
                    phone.season(newProcess)
                    phone.file()
                }
            }
        val file = files.first()
        assertEquals(file, files.last(), "Twelve processes tell the same as one")
        assertEquals(evenings.map { it to PinId(pin(it)) }, file.exhibits.map { it.number to it.pin })
        assertEquals(evenings.toList(), file.exhibits.map { it.episode })
        assertEquals(evenings.toList(), file.days.map { it.number })
        assertEquals(evenings.drop(FIRST).map { listOf(old(it)) }, file.proved.map { it.exhibits.toList() })
        assertEquals((told - LAST).map { promise(it) }, file.open.map { it.words }, "Those he told, Olm tells nothing")
        val recap = file.previously(MONTH)
        assertEquals(SCENES, recap.size)
        assertEquals(recap.size, recap.distinctBy { it.date }.size)
        assertEquals(LAST, recap.last().day, "What he did last is told to him")
        assertTrue(recap.any { it.words == promise(told.first()) }, "$recap")
    }

    @Test
    fun loadingRecapAndLedgerStayInsideTheirTimeAndTheSaveInsideItsSize() {
        StoredPhone(title.title, title.episodes).use { phone ->
            val frame = phone.season(newProcess = true, until = LAST.dec())
            val size = SaveCodec.encode(phone.saved()).size
            phone.answers = emptyMap()
            val open = phone.open()
            open.intent(Intent.StartEpisode(LAST))
            phone.play(open) { it.episode.episode == LAST && it.interaction != null }
            phone.stop(open)
            val load = Bench.ownMedianMs { phone.stop(phone.open()) }
            val recap = Bench.ownMedianMs { assertEquals(SCENES, phone.file().previously(MONTH).size) }
            val ledger = Bench.ownMedianMs { people.forEach { frame.knows(it) } }
            System.out.appendLine(
                "Episode 12: load $load ms, case file and recap $recap ms, ledger $ledger ms, $size bytes",
            )
            assertTrue(load < LOAD_MS, "$load")
            assertTrue(recap < CASE_MS, "$recap")
            assertTrue(ledger < INPUT_MS, "$ledger")
            assertTrue(size < SAVE_BYTES, "$size")
        }
    }

    /** Every evening to its end, in one sitting or with a new process for each. The last frame of the last one. */
    private fun StoredPhone.season(
        newProcess: Boolean,
        until: Int = LAST,
    ): SessionState {
        var session = open()
        for (evening in evenings.take(until)) {
            val reply = if (evening in told) TELL else KEEP
            answers =
                mapOf(REPLY to Input.Choose(REPLY, reply), PROOF to Input.Present(PROOF, PinId(pin(old(evening)))))
            if (evening > FIRST) session.intent(Intent.StartEpisode(evening))
            play(session) { it.episode.episode == evening && it.status == SessionStatus.EPISODE_ENDED }
            if (newProcess && evening < until) {
                stop(session)
                session = open()
            }
        }
        return session.state.value.also { stop(session) }
    }

    private fun StoredPhone.file(): CaseFile {
        val session: TitleSession = open()
        return ask { session.caseFile(session.state.value) }.also { stop(session) }
    }

    private fun SessionState.knows(who: String): List<String> =
        Ledgers
            .known(this, ContactId(who))
            .map { it.fact.value }
            .distinct()
            .sortedBy { it.substringAfter('-').toInt() }

    private fun compile(): CompiledInputs {
        val root = folder.newFolder("rooms").toPath()
        val texts =
            evenings.associate { "seasons/s1/e$it.story" to story(it) } +
                mapOf(
                    "title.toml" to MANIFEST.trimIndent() +
                        evenings.joinToString(
                            ",",
                            "\nepisodes = [",
                            "]\n",
                        ) { "{id='e$it', number=$it, file='e$it.story'}" } +
                        REST.trimIndent(),
                    "cast.toml" to CAST.trimIndent(),
                    "book/threads.toml" to evenings.take(LAST - WAIT).joinToString("\n", transform = ::owed),
                    "book/ledger.toml" to evenings.joinToString("\n", transform = ::fact),
                )
        for ((name, text) in texts) {
            val file = root.resolve(name)
            Files.createDirectories(file.parent)
            Files.writeString(file, "$text\n")
        }
        val source = ManifestReader.read(root).let { assertNotNull(it.getOrNull(), "${it.problemsOrEmpty()}") }
        val emitted = Emitter.emit(source, folder.newFolder("out").toPath())
        val faults = emitted.problemsOrEmpty().filter { it.severity == Severity.ERROR }
        assertEquals(emptyList(), faults.map { "${it.ref} ${it.message}" })
        return checkNotNull(CompiledInputs.read(assertNotNull(emitted.getOrNull())).getOrNull())
    }

    private companion object {
        const val FIRST = 1
        const val LAST = 12
        const val HALF = 2
        const val WAIT = 2
        const val THIRDS = 3
        const val NONE = 0
        const val REPLY = 0
        const val PROOF = 1
        const val TELL = 0
        const val KEEP = 1
        const val SCENES = 6

        /** Thirty days away. */
        const val MONTH = 2_592_000_000L

        /** Budgets of P10.08 (load), P72.12 (the chapters of a case) and P07 (one input), and of P72.22 for the save. */
        const val LOAD_MS = 40.0
        const val CASE_MS = 200.0
        const val INPUT_MS = 2.0
        const val SAVE_BYTES = 48_000

        val evenings = FIRST..LAST
        val told = evenings.filter { it % THIRDS == NONE }
        val people = listOf("ash", "olm", "tarn", "wick")

        fun pin(evening: Int) = "P%02d".format(evening)

        /** The paper that he is asked for on an evening. */
        fun old(evening: Int) = evening.inc() / HALF

        fun promise(evening: Int) = "Room $evening was open last night. Who had the key, I will tell you."

        fun story(evening: Int): String =
            buildList {
                add("= EP $evening | Day $evening | %02d Mar 2031 | Room $evening was open.".format(evening))
                add("* 08:30 · You are on the stairs · the light is on")
                add("+ ${pin(evening)} | Key $evening | It hung at room $evening.")
                add("@ Olm")
                add("08:31 Olm: ${promise(evening)}")
                add("@ Tarn")
                add("08:40 Tarn: What was that noise?")
                add("? Reply")
                add("- [ok] Say: \"I will tell you.\" => Tarn: \"Please.\" {TOLD_$evening}")
                add("- [ok] Say: \"Nothing that I heard.\" => Tarn: \"Good.\"")
                add("% IF TOLD_$evening | He tells him")
                add("08:42 ME: Room $evening stood open.")
                add("% END")
                add("@ Olm")
                if (evening > FIRST) {
                    add("08:45 Olm: Which key hung at room ${old(evening)}?")
                    add("? What do you put on the table?")
                    add("- [pin ${pin(old(evening))}] The key of room ${old(evening)} => Olm: \"Yes.\"")
                    if (old(evening) != evening) add("- [pin ${pin(evening)} x] The newest => Olm: \"An older one.\"")
                }
                val since = evening - WAIT
                if (since >= FIRST) {
                    add("% IF -TOLD_$since | He kept it to himself")
                    add("08:50 Olm: About room $since: it was the porter.")
                    add("% END")
                }
                add("08:55 Olm: Sleep well.")
                add("! 08:58 · Bus · Line 7 is on time.")
            }.joinToString("\n")

        fun owed(evening: Int): String =
            "[[thread]]\nid = 'room-$evening'\nmade = 'e$evening message(olm, 08:31, \"Room $evening was\")'\n" +
                "kept = ['e${evening + WAIT} message(olm, 08:50, \"About room $evening\")']\n" +
                "words = '${promise(evening)}'\n"

        fun fact(evening: Int): String =
            "[[fact]]\nid = 'room-$evening'\nis = 'Room $evening was open'\n" +
                "told = ['e$evening message(olm, 08:31, \"Room $evening was\")', " +
                "'e$evening message(tarn, 08:42, \"Room $evening stood\")']\n"

        const val MANIFEST = """
            id = 'rooms'
            name = 'Rooms'
            version = 1
            engineApi = 1
            [[seasons]]
            id = 's1'
            name = 'One'
        """
        const val REST = """
            [vocab]
            me = 'ME'
            unknownToken = 'unsure'
            replyPrompts = ['Reply']
            [[apps]]
            id = 'chat'
            kind = 'chat'
            label = 'Talk'
            [[apps]]
            id = 'evidence'
            kind = 'evidence'
            label = 'Papers'
            [[apps]]
            id = 'bus'
            kind = 'external'
            label = 'Bus'
        """
        const val CAST = """
            contacts = [
              {id='ash', name='Ash', aliases=['ME'], kind='ME'},
              {id='olm', name='Olm', brushOffs=['Not that.'], exhausted='Tomorrow.'},
              {id='tarn', name='Tarn'},
              {id='wick', name='Wick'},
            ]
            threads = [
              {id='olm', written='Olm', title='Olm', kind='CHAT', host='chat', members=['ash', 'olm']},
              {id='tarn', written='Tarn', title='Tarn', kind='CHAT', host='chat', members=['ash', 'tarn']},
            ]
        """
    }
}
