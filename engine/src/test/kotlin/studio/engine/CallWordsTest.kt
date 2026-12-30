package studio.engine

import kotlinx.coroutines.launch
import studio.engine.director.Pace
import studio.engine.query.CallLog.Way
import studio.engine.query.callLog
import studio.engine.query.callWords
import studio.engine.query.permitsAnswer
import studio.engine.query.visibleArgumentMessage
import studio.engine.save.AtomicStore
import studio.engine.search.PhoneSearch
import studio.engine.session.CallState
import studio.engine.session.call
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What was said on the phone, while it is said and when it is over. */
internal class CallWordsTest : TwoEvenings() {
    /** The same evening, still running, and the call was not kept. */
    @Test
    fun aSpokenWordOfThisEveningIsFoundNowhere() {
        rig(AtomicStore(MemoryFileSpace()), kept = false).use { rig ->
            val session = rig.open()
            rig.twoEvenings(session)
            PhoneSearch(session, title).use { index ->
                assertEquals(listOf(chat.id), index.query("Meanwhile").map { it.thread })
                assertTrue(index.query("Giraffe").isEmpty())
            }
            rig.close(session)
        }
    }

    @Test
    fun aSpokenWordIsFoundNowhereAndTheSameWordInAKeptCallOnce() {
        rig(AtomicStore(MemoryFileSpace())).use { rig ->
            val session = rig.open()
            rig.twoEvenings(session)
            PhoneSearch(session, title).use { index ->
                rig.time.scope.launch { index.prepareHistory() }
                rig.time.advanceUntilIdle()
                assertTrue(index.query("Zebra").isEmpty())
                assertEquals(listOf(line.id), index.query("Giraffe").map { it.thread })
                assertEquals(listOf(line.id), index.query("Okapi").map { it.thread })
                assertEquals(listOf(chat.id), index.query("yesterday").map { it.thread })
            }
            var rows = emptyList<Item>()
            rig.time.scope.launch { rows = session.history(line.id).map { it.item } }
            rig.time.advanceUntilIdle()
            assertEquals(
                listOf("Giraffe", "Okapi"),
                rows.filterIsInstance<Item.Bubble>().map { (it.body as Body.Text).text },
            )
            rig.close(session)
        }
    }

    /** He may read again what was said while the call stands. What came in the chat meanwhile is not part of it. */
    @Test
    fun theWordsOfACallAreThereUntilItGoes() {
        pace = Pace.NORMAL
        rig(AtomicStore(MemoryFileSpace())).use { rig ->
            val session = rig.open()
            val words = mutableListOf<List<String>>()
            val meanwhile = mutableSetOf<List<Way>>()
            rig.time.observe(session.state) { frame ->
                if (frame.call is CallState.Connected) meanwhile += frame.callLog().calls.map { it.way }
                val now = frame.callWords().map { ((it as Item.Bubble).body as Body.Text).text }
                if (words.lastOrNull() != now) words += now
            }
            rig.twoEvenings(session)
            val placed = listOf(listOf("Giraffe"), listOf("Giraffe", "Okapi"))
            assertEquals(listOf(emptyList(), listOf("Zebra"), emptyList()) + placed + listOf(emptyList()), words)
            // While somebody is on the line his call is not yet in the list.
            assertEquals(setOf(listOf(Way.Missed), listOf(Way.Declined)), meanwhile)
            rig.close(session)
        }
    }

    /** The line has just closed and its room still stands. What was said is there to read until the room goes. */
    @Test
    fun theWordsStandAsLongAsTheClosedCallDoes() {
        pace = Pace.NORMAL
        rig(AtomicStore(MemoryFileSpace())).use { rig ->
            val session = rig.open()
            val closed = mutableListOf<Boolean>()
            rig.time.observe(session.state) { frame ->
                if (frame.call is CallState.Ended) closed += frame.callWords().isNotEmpty()
            }
            rig.twoEvenings(session)
            assertTrue(closed.isNotEmpty() && closed.all { it }, "$closed")
            rig.close(session)
        }
    }

    @Test
    fun onlyAKeptWordCanBeHeldAgainstSomebody() {
        for ((kept, exhibit) in listOf(true to true, true to false, false to true, false to false)) {
            rig(AtomicStore(MemoryFileSpace()), kept, exhibit).use { rig ->
                val session = rig.open()
                rig.twoEvenings(session)
                val frame = session.state.value
                val word =
                    frame.view
                        .items(OpContext.InThread(line.id))
                        .filterIsInstance<Item.Bubble>()
                        .single { it.body == Body.Text("Giraffe") }
                val target = Target.Message(line.id, "Giraffe")
                val quote = Input.Submit(LAST, target, seq = word.seq)
                val permits =
                    if (exhibit) {
                        session.visibleArgumentMessage(frame, line.id, word.seq) != null
                    } else {
                        session.permitsAnswer(frame, quote, listOf(target))
                    }
                assertEquals(kept, permits, "kept $kept, exhibit $exhibit")
                rig.close(session)
            }
        }
    }
}
