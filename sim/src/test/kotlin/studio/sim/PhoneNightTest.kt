package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.director.Pace
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.kernel.ThreadId
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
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

    /** The day lines of a chat. */
    private fun SessionState.days(chat: String): List<String> {
        val items = view.items(OpContext.InThread(ThreadId(chat)))
        return items.indices.mapNotNull { items.dayBreak(it)?.toString() }
    }

    private fun play(): List<SessionState> {
        val title = folder.newFolder("title").toPath()
        for ((name, text) in FILES) {
            val file = title.resolve(name)
            Files.createDirectories(file.parent)
            Files.writeString(file, text.trimIndent() + "\n")
        }
        val source = assertNotNull(ManifestReader.read(title).getOrNull())
        val out = assertNotNull(Emitter.emit(source, folder.newFolder("out").toPath()).getOrNull())
        val frames = mutableListOf<SessionState>()
        val data = assertNotNull(CompiledInputs.read(out).getOrNull())
        runLiveSession(data, SEED, Pace.NORMAL, frames)
        return frames
    }

    private companion object {
        const val SEED = 1L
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
                "seasons/s1/e1.story" to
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
                    """,
            )
    }
}
