package studio.apps.social

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.save.AtomicStore
import studio.engine.session.FileSpace
import studio.engine.session.Intent
import studio.engine.session.SessionStorage
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.Comment
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The next day the feed goes on above what stood there last night. The own line at the end holds the evening open. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class EarlierEveningTest {
    private val night =
        evening(
            Op.Enter(OpContext.InThread(pond)),
            say(ann, HOME, 20),
            Op.Lock("Night", true),
            social = SocialTable(post = listOf(Post("home", lineAt(1)))),
        )
    private val next =
        evening(
            Op.Enter(OpContext.InThread(pond)),
            Op.Say(ben.id, Body.Text(BOAT), at(9, 0) + DAY),
            Op.Say(me.id, Body.Text(MINE), at(10, 0) + DAY),
            Op.Lock("Night", true),
            episode = 2,
            social = SocialTable(comment = listOf(Comment(lineAt(2).copy(episode = 2), on = "home"))),
        )
    private val disk = Disk()

    /** The app stands open, as it does when he looks into it first thing. */
    private fun nextDay(check: RunningPhone.() -> Unit) =
        played(night, next = NextDay(next) { SessionStorage(AtomicStore(disk), disk) }) {
            turnTo(OpContext.InApp(square))
            assertTrue(sees(HOME), "${screen.said()}")
            time.director.intent(Intent.StartEpisode(2))
            time.advanceUntilIdle()
            check()
        }

    private fun RunningPhone.open() {
        settle()
        time.director.intent(Intent.Unlock())
        turnTo(OpContext.InApp(square))
    }

    @Test
    fun whatStoodThereLastNightStandsBelowUnderItsDayAndOpens() =
        nextDay {
            open()
            val lines = listOf(BOAT, "Yesterday", HOME)
            assertEquals(lines, screen.said().mapNotNull { said -> lines.find { it in said } }, "${screen.said()}")
            touch(HOME)
            assertTrue(sees(HOME) && !sees(BOAT))
        }

    /** The phone needs its time to read last night. Meanwhile the story goes on, and that he looks into the feed is news to it, too. */
    @Test
    fun lastNightIsThereAlsoWhenTheStoryGoesOnWhileThePhoneReadsIt() =
        nextDay {
            disk.waits = true
            open()
            assertTrue(sees(BOAT) && !sees(HOME), "${screen.said()}")
            disk.answers()
            settle()
            assertTrue(sees(BOAT) && sees(HOME), "${screen.said()}")
        }

    /** Whose post he answers is known once last night is read. Until then nothing is said about it, or it would say that it is a new post. */
    @Test
    fun hisAnswerToLastNightNeverPassesForAPostOfHisOwn() =
        nextDay {
            disk.waits = true
            open()
            assertTrue(sees(MINE) && !sees("New post") && !sees("Comment to"), "${screen.said()}")
            disk.answers()
            settle()
            assertTrue(sees(MINE) && sees("Comment to Ann"), "${screen.said()}")
        }

    /** What was played, in memory. It answers at once, or when the test lets it. */
    private class Disk :
        CoroutineDispatcher(),
        FileSpace {
        private val slots = mutableMapOf<String, ByteArray>()
        private val asked = ArrayDeque<Runnable>()
        var waits = false

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) = if (waits) asked += block else block.run()

        fun answers() {
            waits = false
            while (asked.isNotEmpty()) asked.removeFirst().run()
        }

        override fun read(name: String) = slots[name]?.copyOf()

        override fun writeTemp(
            name: String,
            bytes: ByteArray,
        ) = slots.set(name, bytes.copyOf())

        override fun sync(name: String) = Unit

        override fun rename(
            from: String,
            to: String,
        ): Boolean = slots.remove(from)?.let { slots[to] = it } != null

        override fun delete(name: String) {
            slots.remove(name)
        }

        override fun list() = slots.keys.toPersistentList()
    }

    private companion object {
        const val HOME = "Home by nine"
        const val BOAT = "The last boat is the best one"
        const val MINE = "Sleep well"
        const val DAY = 1_440L
    }
}
