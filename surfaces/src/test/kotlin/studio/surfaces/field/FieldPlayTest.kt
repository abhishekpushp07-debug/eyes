package studio.surfaces.field

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.Order
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places in a roll.
internal class FieldPlayTest {
    private val everything = SaverScope { true }
    private val brief = HouseSample.brief

    private fun FieldPlay.again(open: (Long) -> FieldPlay): FieldPlay {
        val saver = fieldSaver(open)
        val saved = with(saver) { everything.save(this@again) }
        return checkNotNull(saver.restore(checkNotNull(saved)))
    }

    @Test
    fun aWatchGoesOnWhereItStood() {
        val watch = GateSample.scene(kept = listOf(0), elapsedMs = LATER)
        val back = watch.again { Watch.open(GateSample.watch, GateSample.evening, watch.order, it) } as Watch
        assertEquals(watch.time to watch.roll.kept, back.time to back.roll.kept)
        assertNull(back.given)
    }

    @Test
    fun whatIsKeptIsWhatIsGiven() {
        val plan = RaidDraft(brief, mapOf("four" to "side", "two" to "yard"))
        val walk = StreetSample.walk("cloth.near", "over.near")
        for (play in listOf(plan, RaidDraft(brief), walk, GateSample.scene(kept = listOf(0)), GateSample.scene())) {
            val order = play.order
            play.give()
            assertEquals(order, play.given)
            assertEquals(order, play.order)
        }
    }

    @Test
    fun aSceneOutlivesItsPageAndANewQuestionStartsAnew() {
        val memory = FieldMemory()
        val watch = GateSample.scene()
        memory[FIRST] = watch
        assertSame(watch, memory[FIRST])
        assertNull(memory[SECOND])
        memory[SECOND] = RaidDraft(brief)
        assertNull(memory[FIRST])
    }

    private companion object {
        const val LATER = 23_456L
        const val FIRST = "first"
        const val SECOND = "second"
    }
}
