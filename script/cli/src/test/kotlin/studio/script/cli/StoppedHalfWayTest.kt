package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.cli.IntakeEvening.Companion.chapter
import studio.script.cli.story.ChapterFile
import studio.script.cli.story.Disk
import studio.script.cli.story.Exchange
import studio.script.cli.story.Move
import studio.script.cli.story.MoveIn
import studio.script.cli.story.Seal
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.moveTo
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The computer goes off in the middle. Nothing is tidied up after that, and still the title is the old one or the new one. */
@Suppress("MagicNumber")
class StoppedHalfWayTest {
    @get:Rule val temporary = TemporaryFolder()

    /** No [java.io.IOException]: nobody catches it, as nobody catches the end of the current. */
    private class Off : Error("the current is gone")

    /** Goes off before its step number [at], or half way through it. */
    private class Failing(
        private val at: Int,
        private val half: Boolean = false,
    ) : Disk() {
        var steps = 0

        private fun step(
            begin: () -> Unit,
            whole: () -> Unit,
        ) {
            if (steps++ != at) return whole()
            if (half) begin()
            throw Off()
        }

        override fun write(
            file: Path,
            bytes: ByteArray,
        ) = step({ super.write(file, bytes.copyOf(bytes.size / 2)) }) { super.write(file, bytes) }

        override fun move(
            from: Path,
            to: Path,
        ) = step({}) { super.move(from, to) }

        override fun delete(path: Path) =
            step({
                path
                    .toFile()
                    .walk()
                    .firstOrNull { it.isFile }
                    ?.delete()
            }) { super.delete(path) }
    }

    private fun Path.state(): Map<String, String> =
        toFile().walk().filter { it.isFile }.associate { it.relativeTo(toFile()).path to it.readText() }

    /** Until one goes through to its end: every place where it can stop, before a step and in the middle of it. */
    private fun everyStop(run: (Disk) -> Unit): Int {
        for (at in 0..99) if (runCatching { run(Failing(at)) }.isSuccess) return at
        error("it never came to its end")
    }

    @Test
    fun aFolderThatIsExchangedIsTheOldOneOrTheNewOneWhereverItStops() {
        val old = mapOf("e1.txt" to "old", "book/a.toml" to "mine")
        val new = old + ("e1.txt" to "new") + ("e2.txt" to "two")
        val seen = mutableSetOf<Map<String, String>>()
        val count = steps { place, disk -> Exchange(place, disk).run { change() } }
        for (at in 0..<count) {
            for (half in listOf(false, true)) {
                val place = title()
                assertFailsWith<Off>("$at") { Exchange(place, Failing(at, half)).run { change() } }
                // The next evening, or only a look at it.
                Exchange(place).settle()
                val now = place.state()
                assertTrue(now == old || now == new, "stopped at $at, half $half: ${now.keys}")
                seen += now
                assertEquals(
                    listOf("lamp"),
                    place.parent
                        .toFile()
                        .list()
                        ?.toList(),
                    "nothing is left lying",
                )
            }
        }
        assertEquals(setOf(old, new), seen, "it stopped before and after the one step that counts")
    }

    private fun Exchange.change() {
        open()
        folder.resolve("e1.txt").writeText("new")
        folder.resolve("e2.txt").writeText("two")
        take()
    }

    private fun title(): Path =
        temporary.newFolder().toPath().resolve("lamp").also {
            it
                .resolve("book")
                .createDirectories()
                .resolve("a.toml")
                .writeText("mine")
            it.resolve("e1.txt").writeText("old")
        }

    private fun steps(run: (Path, Disk) -> Unit): Int = everyStop { run(title(), it) }

    private val drafts by lazy { temporary.newFolder().toPath() }

    private fun draft(
        number: Int,
        text: String,
    ) = ChapterFile(number, drafts.resolve("$text.txt").also { it.writeText(text) })

    private fun season(): Path =
        temporary.newFolder().toPath().resolve("s1").also {
            Seal.take(listOf(draft(1, "one"), draft(2, "two")), it)
            it.resolve("e1.bind.toml").writeText("mine")
        }

    /** Two chapters come in, one of them anew. The seal always fits what lies there. */
    @Test
    fun chaptersAndTheirSealStopTogether() {
        fun Path.anew(disk: Disk) = Seal.take(listOf(draft(2, "two again"), draft(3, "three")), this, setOf(2), disk)
        val old = season().state()
        val new = season().also { it.anew(Disk()) }.state()
        val seen = mutableSetOf<Map<String, String>>()
        val count = everyStop { season().anew(it) }
        for (at in 0..<count) {
            for (half in listOf(false, true)) {
                val season = season()
                assertFailsWith<Off>("$at") { season.anew(Failing(at, half)) }
                Seal.take(listOf(draft(1, "one")), season)
                assertEquals(emptyList(), Seal.broken(season), "stopped at $at, half $half")
                seen += season.state().also { assertTrue(it == old || it == new, "$at, $half: ${it.keys}") }
            }
        }
        assertEquals(setOf(old, new), seen)
    }

    /** The whole command, stopped at each of its steps. The next one goes on as if nothing had been. */
    @Test
    fun theNextEveningGoesOnAsIfNothingHadBeen() {
        val evening = IntakeEvening(temporary.newFolder().toPath())
        evening.file("e1.txt", chapter(1))
        assertFalse(evening.move().refused)
        evening.season.resolve("e1.bind.toml").appendText("# mine\n")
        val before = evening.state()
        evening.file("e2.txt", chapter(2))
        for (stop in MoveIn.Step.entries) {
            assertFailsWith<Off>("$stop") {
                MoveIn(Move(evening.drafts, evening.place)) { if (it == stop) throw Off() }.run()
            }
            assertEquals(before, evening.state(), "$stop")
        }
        assertFalse(evening.move().refused)
        assertEquals(before["seasons/s1/e1.bind.toml"], evening.state()["seasons/s1/e1.bind.toml"])
        assertTrue(evening.season.resolve("e2.txt").exists())
    }

    /**
     * It was killed between its two moves: the old title is out of its place, and the new one, whole, not yet in it. Beside them
     * the lock of the dead one. Now her folder is not clear, so nothing moves in, and still the title comes back.
     */
    @Test
    fun aTitleOutOfItsPlaceComesBackEvenWhenNothingMovesIn() {
        val evening = IntakeEvening(temporary.newFolder().toPath())
        evening.file("e1.txt", chapter(1))
        evening.move()
        val before = evening.state()
        val titles = evening.place.parent
        evening.place.toFile().copyRecursively(titles.resolve(".lamp.new").toFile())
        evening.place.moveTo(titles.resolve(".lamp.old"))
        titles.resolve(".lamp.lock").writeText("")
        evening.file("e2.txt", "Hello")
        assertTrue(evening.move().refused)
        assertEquals(before, evening.state())
        assertEquals(listOf("lamp"), titles.toFile().list()?.toList())
    }
}
