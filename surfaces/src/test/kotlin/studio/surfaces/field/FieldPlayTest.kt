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

    private fun FieldPlay.again(open: (List<String>) -> FieldPlay): FieldPlay {
        val saver = fieldSaver(open)
        val saved = with(saver) { everything.save(this@again) }
        return checkNotNull(saver.restore(checkNotNull(saved)))
    }

    @Test
    fun aWatchGoesOnWhereItStood() {
        val watch = GateSample.scene(kept = listOf(0), elapsedMs = LATER)
        val open = { words: List<String> -> Watch.open(GateSample.watch, GateSample.evening, words) }
        val back = watch.again(open) as Watch
        assertEquals(watch.time to watch.roll.kept, back.time to back.roll.kept)
        assertNull(back.given)
        watch.give()
        assertEquals(watch.given, watch.again(open).given)
        val empty = GateSample.scene().also { it.give() }
        assertEquals(Order(emptyList()), empty.again(open).given)
    }

    @Test
    fun aPlanAndAnOrderComeBackAsTheyWere() {
        val open = { words: List<String> -> RaidDraft(brief, words.order().moves.associate { it.what to it.at }) }
        val draft = RaidDraft(brief, mapOf("four" to "side", "two" to "yard"))
        assertEquals(draft.posts, (draft.again(open) as RaidDraft).posts)
        draft.give()
        assertEquals(draft.given, draft.again(open).given)
        val nobody = RaidDraft(brief).also { it.give() }
        assertEquals(Order(emptyList()), nobody.again(open).given)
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
