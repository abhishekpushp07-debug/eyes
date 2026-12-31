package studio.app

import java.io.IOException
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test
import studio.app.dev.HotReload
import studio.app.dev.HotReload.Accepted
import studio.app.dev.HotReload.Active
import studio.app.dev.HotReload.Edition
import studio.app.dev.HotReload.Entry
import studio.app.dev.HotReload.Frame
import studio.app.dev.HotReload.Pack
import studio.app.dev.HotReload.Row

class HotReloadTest {
    private data class Pin(val number: Int)
    private val accepted = Pin(2)
    private var selected: Pin? = accepted
    private val base = Edition("demo/s1/e2", "a", "s")
    private val text = base.copy(contentHash = "b")
    private val edit = text.copy(structureHash = "t")
    private val finished = byteArrayOf(3, 7, 5)
    private val carry = finished.first().toInt()
    private val seed = 11L
    private val journal = (1..3).map { Entry("q$it", it, "r$it") }
    private val attempts = mutableListOf<Int>()
    private var histories = 0

    private fun frame(n: Int, word: String = "x"): Frame<Int> {
        val rows = (0..n).map { Row("a$it", (it + 1) * 10, word) }
        val all = if (n == 3) rows + Row("p", 50, "p") else rows
        return Frame(carry + n, seed * 31 + carry + n, all)
    }

    private val old = Active(base, journal, frame(3).copy(shown = 4))

    private fun pack(
        edition: Edition = edit,
        replay: (Int, Accepted<Int>) -> Accepted<Int>? = { _, trial -> trial },
        history: () -> String? = { "h2" },
    ) = Pack<Int, Int, String>(edition, { frame(0, "y") }, { world, input ->
        attempts += input
        val n = world - carry + 1
        if (input != n) null else replay(n, Accepted("q$n", "r$n", frame(n, "y")))
    }, {
        histories++
        history()
    })

    private fun apply(pack: Pack<Int, Int, String>) =
        HotReload.changed(accepted, { selected }, old) { pack }

    @Test fun wordingReplaysAllInputsAndRebuildsHistoryWithWorldHashUnchanged() {
        val redraw = checkNotNull(apply(pack(text)))
        assertEquals(listOf(1, 2, 3), attempts)
        assertEquals(old.frame.hash, redraw.active.frame.hash)
        assertEquals("x", old.frame.rows[3].words)
        assertEquals("y", redraw.active.frame.rows.take(redraw.active.frame.shown).last().words)
        assertEquals("h2", redraw.history)
        assertEquals(1, histories)
        assertEquals("Updated wording at line 40.", redraw.notice)
        assertArrayEquals(byteArrayOf(3, 7, 5), finished)
    }

    @Test fun insertAfterVisibleRowLeavesPendingRowsHidden() {
        val redraw = checkNotNull(apply(pack(replay = { n, trial ->
            val f = trial.frame
            val rows = f.rows.take(4) + Row("extra", 41, "z") + f.rows.drop(4)
            if (n < 3) trial else trial.copy(frame = Frame(f.world, f.hash + 1, rows))
        })))
        assertEquals(4, redraw.active.frame.shown)
        assertEquals(40, redraw.active.frame.line)
        assertEquals(listOf(41, 50), redraw.active.frame.rows.drop(4).map { it.line })
        assertEquals(journal, redraw.active.journal)
    }

    @Test fun readerCanReuseItsRowsBetweenEditsWhileTheRendererDrains() {
        val buffer = frame(3, "y").rows.toMutableList()
        fun replay(n: Int, trial: Accepted<Int>) = if (n < 3) trial
            else trial.copy(frame = trial.frame.copy(rows = buffer))
        val visible = checkNotNull(apply(pack(text, ::replay)))
        val pin = Pin(3)
        selected = pin
        buffer[3] = Row("a3", 41, "z")
        val pending = checkNotNull(HotReload.changed(pin, { selected }, visible.active) {
            pack(text.copy(contentHash = "c"), ::replay) { "h3" }
        })
        buffer.clear()
        assertEquals(frame(3, "y").copy(shown = 4), visible.active.frame)
        assertEquals("h2", visible.history)
        assertEquals(Row("a3", 41, "z"), pending.active.frame.rows[3])
        assertEquals(4, pending.active.frame.shown)
        assertEquals(5, pending.active.frame.rows.size)
        assertEquals("h3", pending.history)
        assertEquals("Updated wording at line 41.", pending.notice)
    }

    @Test fun lostRowReadChecksSelectionOnceBeforePropagating() {
        val failure = IOException("rows unavailable")
        val rows = object : AbstractList<Row>() {
            override val size = 1
            override fun get(index: Int): Row {
                selected = null
                throw failure
            }
        }
        var withdrawals = 0
        val caught = assertThrows(IOException::class.java) {
            HotReload.changed(accepted, {
                if (selected == null) withdrawals++
                selected
            }, old) {
                pack(text, { n, trial ->
                    if (n < 3) trial else trial.copy(frame = trial.frame.copy(rows = rows))
                })
            }
        }
        assertSame(failure, caught)
        assertEquals(1, withdrawals)
        assertEquals(0, histories)
    }

    @Test fun lostJournalReadCannotHideAWithdrawal() = retainedRead(journalReader = true)

    @Test fun lostCursorReadCannotHideAWithdrawal() = retainedRead(journalReader = false)

    private fun retainedRead(journalReader: Boolean) {
        for (withdrawn in listOf(true, false)) {
            val failure = IOException("reader closed")
            var lost = false
            var restored = false
            var retired = false
            var checks = 0
            var loads = 0
            fun <T> reader(items: List<T>) = object : AbstractList<T>() {
                override val size = items.size
                override fun get(index: Int): T {
                    if (restored) return items[index]
                    lost = true
                    throw failure
                }
            }
            val prior = if (journalReader) old.copy(journal = reader(journal))
                else old.copy(frame = old.frame.copy(rows = reader(old.frame.rows)))
            fun replay() = HotReload.changed(accepted, {
                if (lost && !restored) {
                    checks++
                    if (withdrawn) retired = true
                }
                accepted.takeUnless { retired }
            }, prior) {
                loads++
                pack(text)
            }
            assertSame(failure, assertThrows(IOException::class.java) { replay() })
            assertEquals(0, histories)
            restored = true
            val retry = replay()
            if (withdrawn) {
                assertNull(retry)
                assertEquals(1, loads)
            } else {
                assertEquals("h2", checkNotNull(retry).history)
                assertEquals(2, loads)
            }
            assertEquals(1, checks)
        }
    }

    @Test fun partialReplayReadsEachInputOnceAndLeavesTheUnusedTailClosed() {
        val reads = mutableListOf<Int>()
        val entries = object : AbstractList<Entry<Int>>() {
            override val size = journal.size
            override fun get(index: Int): Entry<Int> {
                reads += index
                return journal[index]
            }
        }
        val redraw = HotReload.changed(accepted, { selected }, old.copy(journal = entries)) {
            pack(replay = { n, trial -> trial.takeUnless { n == 2 } })
        }
        assertEquals(journal.take(1), checkNotNull(redraw).active.journal)
        assertEquals(listOf(0, 1), reads)
        assertEquals("h2", redraw.history)
    }

    @Test fun changedResultOnStillLegalOptionStopsBeforeThatInputAndDiscardsItsEffects() {
        val redraw = checkNotNull(apply(pack(replay = { n, trial ->
            if (n == 2) trial.copy(result = "x") else trial
        })))
        assertEquals(listOf(1, 2), attempts)
        assertEquals(journal.take(1), redraw.active.journal)
        assertEquals(frame(1, "y"), redraw.active.frame)
        assertEquals("Stopped before input 2 at line 20.", redraw.notice)
        assertArrayEquals(byteArrayOf(3, 7, 5), finished)
    }

    @Test fun replacementQuestionWithSameAnswerAndResultRestartsFromCarry() {
        val redraw = checkNotNull(apply(pack(replay = { _, trial -> trial.copy(site = "other") })))
        assertEquals(listOf(1), attempts)
        assertTrue(redraw.active.journal.isEmpty())
        assertEquals(frame(0, "y"), redraw.active.frame)
        assertEquals("Restarted from carry at line 10.", redraw.notice)
    }

    @Test fun rejectedInputOnMatchingHeaderCannotLoseProgress() {
        for (edition in listOf(base, text)) {
            assertNull(apply(pack(edition, { n, trial -> trial.takeUnless { n == 2 } })))
        }
        assertEquals(listOf(1, 2, 1, 2), attempts)
        assertEquals(0, histories)
    }

    @Test fun unavailableReplyStillChecksForASelectionChange() {
        for (point in listOf("load", "start", "last input", "history")) {
            var changed = false
            var retired = false
            fun <T> answer(at: String, value: T): T? {
                check(!changed)
                if (point != at) return value
                changed = true
                return null
            }
            val candidate = Pack<Int, Int, String>(text, { answer("start", frame(0)) }, { _, n ->
                val trial = Accepted("q$n", "r$n", frame(n))
                if (n == journal.size) answer("last input", trial) else trial
            }, { answer("history", "h2") })
            val result = HotReload.changed(accepted, {
                if (changed) retired = true
                accepted.takeUnless { retired }
            }, old) { answer("load", candidate) }
            assertNull(point, result)
            assertTrue(point, retired)
        }
    }

    @Test fun throwingReadObservesTheChangeOnceAndKeepsThePreviousEdit() {
        val previous = checkNotNull(apply(pack(text)))
        val pin = Pin(3)
        val points = listOf("load", "start", "input 1", "input 2", "input 3", "history")
        for ((index, point) in points.withIndex()) {
            val failure = IOException(point)
            val calls = mutableListOf<String>()
            var changed = false
            var checks = 0
            fun <T> reply(at: String, value: T): T {
                calls += at
                if (point != at) return value
                changed = true
                throw failure
            }
            val candidate = Pack<Int, Int, String>(edit.copy(contentHash = "c"), {
                reply("start", frame(0, "z"))
            }, { _, n ->
                reply("input $n", Accepted("q$n", "r$n", frame(n, "z")))
            }, { reply("history", "h3") })
            val caught = assertThrows(IOException::class.java) {
                HotReload.changed(pin, {
                    if (changed) checks++
                    pin.takeUnless { changed }
                }, previous.active) { reply("load", candidate) }
            }
            assertSame(point, failure, caught)
            assertEquals(point, 1, checks)
            assertEquals(point, points.take(index + 1), calls)
            assertEquals(Active(text, journal, frame(3, "y").copy(shown = 4)), previous.active)
            assertEquals("h2", previous.history)
            assertArrayEquals(byteArrayOf(3, 7, 5), finished)
        }
    }

    @Test fun failedSelectionAfterAThrowPreservesBothFailuresAndNeverRetries() {
        fun verify(read: Throwable, check: Throwable, expected: Throwable) {
            var selections = 0
            var loads = 0
            val caught = assertThrows(Throwable::class.java) {
                HotReload.changed<Pin, Int, Int, String>(accepted, {
                    if (++selections == 1) accepted else throw check
                }, old) {
                    loads++
                    throw read
                }
            }
            assertSame(expected, caught)
            assertEquals(2, selections)
            assertEquals(1, loads)
            if (read === check) assertTrue(caught.suppressed.isEmpty())
            else assertSame(if (expected === read) check else read, caught.suppressed.single())
        }
        val io = IOException()
        verify(io, io, io)
        verify(io, IOException(), io)
        val cancelled = CancellationException()
        verify(cancelled, IOException(), cancelled)
        val lost = CancellationException()
        verify(IOException(), lost, lost)
    }

    @Test fun failingSelectorAfterASuccessfulReadIsNotProbedAgain() {
        var checks = 0
        val failure = IOException()
        val caught = assertThrows(IOException::class.java) {
            HotReload.changed(accepted, {
                if (++checks == 1) accepted else throw failure
            }, old) { pack() }
        }
        assertSame(failure, caught)
        assertEquals(2, checks)
        assertTrue(attempts.isEmpty())
        assertEquals(0, histories)
    }

    @Test fun rejectedInputOnNewStructureKeepsTheFittingPrefix() {
        val redraw = checkNotNull(apply(pack(replay = { n, trial -> trial.takeUnless { n == 3 } })))
        assertEquals(journal.take(2), redraw.active.journal)
        assertEquals(frame(2, "y"), redraw.active.frame)
        assertEquals("Stopped before input 3 at line 30.", redraw.notice)
        assertEquals(1, histories)
    }

    @Test fun insertBeforeAnchorMovesTheLineInsteadOfReusingAnOrdinal() {
        val redraw = checkNotNull(apply(pack(replay = { _, trial ->
            val f = trial.frame
            val rows = listOf(Row("early", 1, "z")) + f.rows.map { it.copy(line = it.line + 1) }
            trial.copy(frame = Frame(f.world, f.hash, rows))
        })))
        assertEquals(5, redraw.active.frame.shown)
        assertEquals(41, redraw.active.frame.line)
    }

    @Test fun sameActivePackCanRefreshFinishedViewsAlone() {
        val result = checkNotNull(apply(pack(base, history = { "closed" })))
        assertEquals("closed", result.history)
        assertEquals("Replayed at line 40.", result.notice)
        assertEquals(old.frame.hash, result.active.frame.hash)
    }

    @Test fun equalGenerationFromAnotherOccurrencePreventsEvenTheLoad() {
        selected = Pin(accepted.number)
        var loaded = false
        assertNull(HotReload.changed(accepted, { selected }, old) {
            loaded = true
            pack()
        })
        assertFalse(loaded)
    }

    @Test fun reinstallDuringLoadOrStartCannotRunTheNextCallback() {
        val initial = pack()
        var starts = 0
        val followed = Pack(text, {
            starts++
            selected = accepted.copy()
            initial.start()
        }, initial.advance, initial.history)
        assertNull(HotReload.changed(accepted, { selected }, old) {
            selected = accepted.copy()
            followed
        })
        assertEquals(0, starts)
        selected = accepted
        assertNull(apply(followed))
        assertEquals(1, starts)
        assertTrue(attempts.isEmpty())
        assertEquals(0, histories)
    }

    @Test fun identicalReinstallInterruptsReplayAtTheRetiredInput() {
        assertNull(apply(pack(replay = { _, trial ->
            selected = accepted.copy()
            trial
        })))
        assertEquals(listOf(1), attempts)
        assertEquals(0, histories)
    }

    @Test fun retirementDuringReplayOrHistorySuppressesTheWholeRedraw() {
        assertNull(apply(pack(replay = { _, trial ->
            selected = null
            trial
        })))
        assertEquals(0, histories)
        selected = accepted
        assertNull(apply(pack(history = {
            selected = accepted.copy()
            "late"
        })))
        assertEquals(1, histories)
    }

    @Test fun invalidEditionHashDriftOrUnavailableHistoryCannotPublish() {
        assertNull(apply(pack(edit.copy(episodeKey = "other/s1/e2"))))
        assertNull(apply(pack(edit.copy(contentHash = ""))))
        assertTrue(attempts.isEmpty())
        assertNull(apply(pack(text, { _, trial -> trial.copy(frame = trial.frame.copy(hash = -1)) })))
        assertEquals(0, histories)
        assertNull(apply(pack(history = { null })))
    }

    @Test fun ambiguousOrBlankCursorCannotJumpToAnotherItem() {
        assertNull(apply(pack(replay = { _, trial ->
            val f = trial.frame
            trial.copy(frame = f.copy(rows = f.rows + Row("a3", 88, "z")))
        })))
        val rows = old.frame.rows.map { it.copy(anchor = "") }
        assertNull(HotReload.changed(accepted, { selected }, old.copy(frame = old.frame.copy(rows = rows))) {
            pack()
        })
        assertEquals(0, histories)
    }
}
