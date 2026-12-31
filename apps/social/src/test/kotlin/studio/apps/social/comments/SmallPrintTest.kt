package studio.apps.social.comments

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.ENGLISH
import studio.apps.social.HINDI
import studio.apps.social.SocialHost
import studio.apps.social.SocialSamples
import studio.apps.social.SocialWords
import studio.apps.social.drawn
import studio.apps.social.feed.Change
import studio.apps.social.feed.SmallPrint
import studio.apps.social.node
import studio.apps.social.onScreen
import studio.apps.social.press
import studio.apps.social.said
import studio.apps.social.spokenIn
import studio.apps.social.tree
import studio.script.model.Words
import studio.script.model.words.P63Words
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SmallPrintTest {
    private val kept = mutableListOf<String>()

    @Test
    fun sixStatesHaveSixLabelsInThreeLanguages() {
        val said = PostSamples.WORDS
        assertEquals(
            listOf(
                "Ben, 23:49. $said",
                "Ben, 23:49. $said Edited at 23:52",
                "Ben, 23:49. Taken down at 00:14 · Today",
                "Ben, 23:49. $said Kept",
                "Ben, 23:49. $said Edited at 23:52. Kept",
                "Ben, 23:49. $said Taken down at 00:14 · Today. Kept",
            ),
            labels(ENGLISH),
        )
        assertEquals(
            listOf(
                "Ben, 23:49। $said",
                "Ben, 23:49। $said 23:52 पर बदला गया",
                "Ben, 23:49। 00:14 · Today पर हटाया गया",
                "Ben, 23:49। $said रखा हुआ",
                "Ben, 23:49। $said 23:52 पर बदला गया। रखा हुआ",
                "Ben, 23:49। $said 00:14 · Today पर हटाया गया। रखा हुआ",
            ),
            labels(HINDI),
        )
        val words = Words.of(HINGLISH)
        val edited = words.text(P63Words.A11Y_EDITED, "time" to "23:52")
        val gone = words.text(P63Words.A11Y_GONE, "time" to "00:14 · Today")
        assertEquals(
            listOf(
                "Ben, 23:49. $said",
                "Ben, 23:49. $said $edited",
                "Ben, 23:49. $gone",
                "Ben, 23:49. $said Rakha hua",
                "Ben, 23:49. $said $edited. Rakha hua",
                "Ben, 23:49. $said $gone. Rakha hua",
            ),
            labels(HINGLISH),
        )
    }

    @Test
    fun whatWasTakenDownIsInNoNodeUnlessItIsKept() {
        opened(persistentListOf(PostSamples.states[GONE])) {
            assertTrue(tree().any { "Taken down" in it })
            assertFalse(tree().any { PostSamples.WORDS in it })
        }
        opened(persistentListOf(PostSamples.states[GONE_KEPT])) {
            assertTrue(tree().any { PostSamples.WORDS in it })
        }
    }

    @Test
    fun aLongPressKeepsAndAScreenReaderFindsTheSameByName() =
        opened(persistentListOf(PostSamples.plain, PostSamples.states[GONE])) {
            val comment = node("Ben, 23:49. ${PostSamples.WORDS}")
            val long = checkNotNull(comment.config.getOrNull(SemanticsActions.OnLongClick))
            assertEquals("Keep", long.label)
            assertTrue(checkNotNull(long.action)())
            val named = comment.actions().single { it.label == "Keep" }
            assertTrue(named.action())
            assertEquals(listOf("plain", "plain"), kept)
            val gone = node("Ben, 23:49. Taken down at 00:14 · Today")
            assertNull(gone.config.getOrNull(SemanticsActions.OnClick))
            assertNull(gone.config.getOrNull(SemanticsActions.OnLongClick))
            assertTrue(gone.actions().isEmpty())
        }

    @Test
    fun aTouchOpensTheWordsBeforeAndTheWordToKeep() =
        opened(persistentListOf(PostSamples.states[EDITED])) {
            val spoken = "Ben, 23:49. ${PostSamples.WORDS} Edited at 23:52"
            val post = listOf("Keep")
            assertEquals(post, said().filter { it == "Keep" })
            assertFalse(PostSamples.BEFORE in said())
            press(spoken)
            advance(SETTLE)
            assertTrue(PostSamples.BEFORE in said())
            assertEquals(post + "Keep", said().filter { it == "Keep" })
            press(spoken)
            advance(SETTLE)
            assertFalse(PostSamples.BEFORE in said())
        }

    /** The words of a comment are one label for the ear. For the eye the day has a line of its own. */
    @Test
    fun aCommentOfAnotherDayShowsItsDay() {
        val dated = PostSamples.plain.run { copy(id = "dated", by = by.copy(day = "Today")) }
        opened(persistentListOf(PostSamples.plain, dated)) {
            val (plain, day) =
                listOf("Ben, 23:49", "Ben, 23:49 · Today").map { node("$it. ${PostSamples.WORDS}").boundsInRoot.height }
            assertTrue(day > plain, "$day is not higher than $plain")
        }
    }

    /** What does nothing does not look as if it did. Where words were changed the sign stands beside the change, and there is only one. */
    @Test
    fun whatAnswersATouchShowsIt() {
        val states = listOf(PLAIN, EDITED, GONE)
        val signs =
            states.map { state ->
                val comment = PostSamples.states[state]
                lateinit var drawn: List<Boolean>
                opened(persistentListOf(comment)) {
                    val row = node(SocialWords(Words.of(ENGLISH)).spoken(comment)).boundsInRoot
                    val edge = row.copy(left = row.right - SIGN)
                    drawn = listOf(edge.copy(bottom = row.top + SIGN), edge.copy(top = row.bottom - SIGN)).map(::drawn)
                }
                drawn
            }
        assertEquals(listOf(true, true, false), signs.map { true in it }, "$signs")
        assertEquals(listOf(false, true), signs[EDITED])
    }

    @Test
    fun thePostItselfOpensItsWordsBeforeAndCanBeKept() =
        opened(persistentListOf()) {
            val old = "Home the whole evening."
            assertFalse(old in said())
            press("Edited at 23:52. Before 23:52")
            advance(SETTLE)
            assertTrue(old in said())
            press("Keep")
            assertEquals(listOf("tea"), kept)
            assertTrue("Nobody commented." in said())
        }

    @Test
    fun whoeverHasTheWordsBeforeCanReadThemAlsoWhenNothingCanBeKept() =
        opened(persistentListOf(PostSamples.states[EDITED].copy(take = null))) {
            press("Ben, 23:49. ${PostSamples.WORDS} Edited at 23:52")
            advance(SETTLE)
            assertTrue(PostSamples.BEFORE in said())
        }

    /** The comments went with it. To say that there were none would be a false trail. */
    @Test
    fun aPostThatWasTakenDownDoesNotSayThatNobodyCommented() {
        val gone = SmallPrint(gone = Change("00:14", "Today"))
        opened(persistentListOf(), gone) {
            assertTrue(tree().any { "Taken down" in it })
            assertEquals(emptyList(), said().filter { "omment" in it })
        }
        opened(persistentListOf(PostSamples.plain), gone.copy(kept = true)) {
            assertTrue("Comments" in said() && said().any { PostSamples.WORDS in it })
        }
    }

    private fun labels(language: String): List<String> {
        val words = SocialWords(Words.of(language))
        return PostSamples.states.map(words::spoken)
    }

    private fun SemanticsNode.actions() = config.getOrNull(SemanticsActions.CustomActions).orEmpty()

    private fun opened(
        comments: PersistentList<CommentFace>,
        print: SmallPrint = PostSamples.post.print,
        block: SocialHost.() -> Unit,
    ) {
        val post = PostSamples.post.copy(said = PostSamples.post.said.copy(picture = null), print = print)
        val acts = PostActs({ kept += it }, {}, {})
        onScreen({
            StudioTheme {
                spokenIn(ENGLISH) {
                    PostScreen(PostPage(post, comments, Take.KEEP), acts, { a, m -> SocialSamples.Painted(a, m) })
                }
            }
        }) {
            advance(SETTLE)
            block()
        }
    }

    private companion object {
        const val HINGLISH = "hi-Latn"
        const val SIGN = 32f
        const val PLAIN = 0
        const val EDITED = 1
        const val GONE = 2
        const val GONE_KEPT = 5
        const val SETTLE = 320L
    }
}
