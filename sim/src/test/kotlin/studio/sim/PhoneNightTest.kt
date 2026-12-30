package studio.sim

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.director.Pace
import studio.engine.phone.Phones
import studio.engine.query.Selectors
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** One night on two phones: 00:20 on hers, 23:55 on his, 00:30 on hers. The date goes back and forth with the hour. */
internal class PhoneNightTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun theDateGoesBackAndForthWithThePhones() {
        val clocks = mutableListOf<String>()
        val frames = play()
        for (frame in frames) {
            val clock = frame.storyClock ?: continue
            val line = "${Phones.inHand(frame)?.phone} ${clock.date} ${clock.clock}"
            if (clocks.lastOrNull() != line) clocks.add(line)
        }
        assertEquals(
            listOf(
                "ash 1 Jan 2030 23:51",
                "ash 2 Jan 2030 00:20",
                "kit 1 Jan 2030 23:55",
                "kit 1 Jan 2030 23:56",
                "ash 2 Jan 2030 00:30",
                "ash 2 Jan 2030 00:31",
            ),
            clocks,
        )
        val his = frames.filter { Phones.inHand(it)?.phone?.value == "kit" }
        assertTrue(his.isNotEmpty())
        for (frame in his) {
            assertEquals(
                emptyList(),
                frame.days("kit-ash").filter { "2 Jan" in it },
                "His phone knows what comes later",
            )
        }
        assertEquals(listOf("1 Jan 2030", "2 Jan 2030"), frames.last().days("ash-kit"))
        assertEquals(listOf("1 Jan 2030"), frames.last().days("kit-ash"))
    }

    /**
     * What a lock may show on a phone that is taken up before the first minute of the episode, and the hours in its list.
     * The minute of the lock is the clock of the story, never the later of it and the opening minute.
     */
    @Test
    fun aPhoneTakenUpBeforeTheOpeningMinuteHasItsOwnHour() {
        val frames = play(NIGHT.replace("23:55", "23:40").replace("23:56", "23:41"))
        val his = frames.filter { Phones.inHand(it)?.phone?.value == "kit" }
        assertTrue(his.any { it.director.locked }, "The player takes his phone up from its lock")
        for (frame in his) {
            val clock = assertNotNull(frame.storyClock)
            assertTrue(clock < assertNotNull(frame.view.openingMinute), "$clock")
            assertEquals("1 Jan 2030", clock.date.toString())
        }
        assertEquals(
            "23:40",
            his
                .first()
                .storyClock
                ?.clock
                .toString(),
        )
        assertEquals("23:41", his.last().stamp("kit-ash"))
        val hers = frames.filter { Phones.inHand(it)?.phone?.value == "ash" }
        assertEquals(listOf(null, "23:51", "00:20", "00:30", "00:31"), hers.map { it.stamp("ash-kit") }.distinct())
    }

    /** A message that lies on both phones, in one of two wordings. Whichever he chooses is the one that has come. */
    @Test
    fun theOtherPhoneShowsTheWordingHeChose() {
        val seen =
            (FIRST..RUNS).map { seed ->
                val last = play(PLAN, seed).last()
                val sent = last.words("ash-kit") - "When?"
                assertEquals(sent, last.words("kit-ash") - setOf("When?", "Good."), "$seed")
                sent
            }
        assertEquals(setOf(listOf("At ten."), listOf("At noon.")), seen.toSet())
    }

    private fun SessionState.words(chat: String): List<String> =
        view.items(OpContext.InThread(ThreadId(chat))).mapNotNull { ((it as? Item.Bubble)?.body as? Body.Text)?.text }

    /** What stands at the right of a chat in the list: the hour of a message of the same day, else its date. */
    private fun SessionState.stamp(chat: String): String? =
        runBlocking { Selectors(MutableStateFlow(this@stamp)).conversationRows.first() }
            .find { it.row.id.value == chat }
            ?.time

    /** The day lines of a chat. */
    private fun SessionState.days(chat: String): List<String> {
        val items = view.items(OpContext.InThread(ThreadId(chat)))
        return items.indices.mapNotNull { items.dayBreak(it)?.toString() }
    }

    private fun play(
        script: String = NIGHT,
        seed: Long = FIRST,
    ): List<SessionState> {
        val title = folder.newFolder().toPath()
        for ((name, text) in FILES + ("seasons/s1/e1.story" to script)) {
            val file = title.resolve(name)
            Files.createDirectories(file.parent)
            Files.writeString(file, text.trimIndent() + "\n")
        }
        val source = assertNotNull(ManifestReader.read(title).getOrNull())
        val out = assertNotNull(Emitter.emit(source, folder.newFolder().toPath()).getOrNull())
        val frames = mutableListOf<SessionState>()
        val data = assertNotNull(CompiledInputs.read(out).getOrNull())
        runLiveSession(data, seed, Pace.NORMAL, watch = frames::add)
        return frames
    }

    private companion object {
        const val FIRST = 1L
        const val RUNS = 6L
        val FILES =
            mapOf(
                "title.toml" to
                    """
                    id = "night"
                    name = "One Night"
                    version = 1
                    engineApi = 1
                    seasons = [{ id = "s1", name = "One", episodes = [{ id = "e1", number = 1, file = "e1.story" }] }]
                    apps = [{ id = "chat", kind = "chat", label = "Chats" }]
                    """,
                "cast.toml" to
                    """
                    contacts = [
                        { id = "self", name = "ME", kind = "ME" },
                        { id = "ash", name = "Ash" },
                        { id = "kit", name = "Kit" },
                    ]
                    threads = []
                    """,
            )
        const val NIGHT =
            """
            = EP 1 | One Night | 1 Jan 2030 | A night on two phones.
            # PHONE: Ash, from 23:50
            @ Kit
            23:51 Kit: Are you there?
            00:20 Kit: Good night.
            # PHONE: Kit, from 23:55, the same night again
            @ Ash
            23:56 ME: I am at the gate.
            # PHONE: Ash, from 00:30
            @ Kit
            00:31 ME: Still awake?
            ! 00:40 · Later
            """
        const val PLAN =
            """
            = EP 1 | One Night | 1 Jan 2030 | A plan on two phones.
            # PHONE: Ash, from 21:00
            @ Kit
            21:01 Kit: When?
            ? When
            - [ok] At ten => You type. {TEN}
            - [ok] At noon => You type.
            % IF TEN | ten
            # SAME: M0101
            21:02 ME: At ten.
            % END
            % IF -TEN | noon
            # SAME: M0102
            21:02 ME: At noon.
            % END
            # PHONE: Kit, from 21:05
            # AWAY: 21:01 to 21:03
            @ Ash
            21:01 ME: When?
            % IF TEN | ten
            # SAME: M0101
            21:02 Ash: At ten.
            % END
            % IF -TEN | noon
            # SAME: M0102
            21:02 Ash: At noon.
            % END
            # AWAY END
            21:06 ME: Good.
            ! 21:10 · Later
            """
    }
}
