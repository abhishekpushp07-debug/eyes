package studio.apps.social.story

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.ENGLISH
import studio.apps.social.PictureSlot
import studio.apps.social.SocialHost
import studio.apps.social.SocialSamples
import studio.apps.social.feed.FeedActs
import studio.apps.social.onScreen
import studio.apps.social.places
import studio.apps.social.press
import studio.apps.social.rememberWords
import studio.apps.social.said
import studio.apps.social.spokenIn
import studio.apps.social.story.StorySamples.ANN
import studio.apps.social.story.StorySamples.WORDS
import studio.apps.social.story.StorySamples.card
import studio.apps.social.story.StorySamples.gone
import studio.apps.social.story.StorySamples.over
import studio.apps.social.tree
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class StoryScreenTest {
    private var stories by mutableStateOf(StorySamples.up)
    private var open by mutableStateOf<String?>(ANN)
    private val looked = mutableListOf<String>()

    @Test
    fun keepingIsOneTouchAndCanBeTakenBackWhileItIsUp() =
        reading {
            press("Keep")
            settle()
            assertTrue(stories.first().life.kept)
            assertTrue("Kept" in said())
            press("Let go")
            settle()
            assertFalse(stories.first().life.kept)
            assertTrue("3 hours left" in said())
        }

    @Test
    fun whatEndsWhileItIsOpenStaysUntilHeTurnsAway() =
        reading {
            change(ANN) { it.gone() }
            settle()
            assertTrue(WORDS in said())
            assertTrue(STAYS in said())
            assertFalse("Keep" in said(), "Nothing is left to decide")
            press("Next story")
            settle()
            press("Story before")
            settle()
            assertFalse(WORDS in said())
            assertTrue("Gone since this morning, 08:10" in said())
        }

    @Test
    fun keptOnesOpenAgainAfterTheirEnd() {
        change(ANN) { it.over() }
        reading {
            assertTrue(WORDS in said())
            assertTrue("Up until this morning, 08:10. Only you have it now." in said())
            assertFalse("Let go" in said(), "It would be gone for good")
        }
    }

    @Test
    fun whatIsGoneDoesNotOpen() {
        stories = persistentListOf(StorySamples.up.first().gone())
        reading { assertEquals(null, open) }
    }

    /** After a kill the page comes back with the story it stood on, and that one may be over by then. */
    @Test
    fun whatIsGoneDoesNotLeadToTheStoryOfSomebodyElse() {
        change(ANN) { it.gone() }
        reading {
            assertEquals(null, open)
            assertEquals(emptyList(), looked)
        }
    }

    @Test
    fun theStoryLooksAtOneAfterTheOther() =
        reading {
            key(KeyEvent.KEYCODE_DPAD_RIGHT)
            settle()
            key(KeyEvent.KEYCODE_DPAD_RIGHT)
            settle()
            key(KeyEvent.KEYCODE_DPAD_LEFT)
            settle()
            assertEquals(listOf(ANN, "ben", "mira", "ben"), looked)
        }

    @Test
    fun oneOfAnEarlierEveningCannotBeKept() {
        stories = persistentListOf(StorySamples.ann.copy(take = false))
        reading {
            assertTrue(StorySamples.WORDS in said())
            assertFalse("Keep" in said())
        }
    }

    /** By finger, because then the focus does not go to the card and cannot bring it into sight. */
    @Test
    fun backReturnsToTheCardHeLookedAtLast() {
        stories = StorySamples.many
        open = "s1"
        reading {
            repeat(TURNS) {
                press("Next story")
                settle()
            }
            assertFalse("Next story" in said(), "The last page turns only back")
            press("Back")
            settle()
            val card = places("Story by Person 8. 3 hours left.").single()
            assertEquals(CARD, card.width, NEARLY, "what is out of sight has no width: $card")
        }
    }

    @Test
    fun theWatchersOpenIntoMinutesAndNames() =
        reading {
            assertFalse("Kabir" in said())
            press("2 people watched")
            settle()
            assertTrue(listOf("23:50", "Kabir").all { it in said() })
            assertTrue("Today" in tree(), "Ben came after midnight: ${tree()}")
        }

    @Test
    fun whatPeopleWroteStandsUnderItAndCanBeKeptWhileTheStoryIsUp() {
        open = "mira"
        change("mira") { it.copy(comments = persistentListOf(StorySamples.note)) }
        reading {
            assertTrue("Comments" in said() && ASKS in said())
            press(ASKS)
            settle()
            assertEquals(listOf("Keep", "Keep"), said().filter { it == "Keep" }, "the story, and what Ben wrote")
            change("mira") { it.gone().copy(comments = persistentListOf()) }
            settle()
            assertTrue(ASKS in said(), "${said()}")
            assertFalse("Keep" in said(), "it went with the story")
        }
    }

    /** Words need no height of their own. A picture does: it may hold what he looks for. */
    @Test
    fun aStoryOfWordsGivesWayToWhatPeopleWroteAndAPictureDoesNot() {
        for ((id, gives) in listOf("mira" to true, ANN to false)) {
            open = id
            reading {
                fun below() = places(said().single { "hours left" in it }).single().top
                val alone = below()
                change(id) { it.copy(comments = persistentListOf(StorySamples.note)) }
                settle()
                val then = below()
                assertEquals(gives, then < alone, "$id: $then after $alone")
                if (gives) assertTrue(places(ASKS).single().bottom < SCREEN, "${places(ASKS)}")
            }
        }
    }

    private fun reading(block: SocialHost.() -> Unit) =
        onScreen({
            CompositionLocalProvider(LocalInputModeManager provides ByFinger) {
                StudioTheme(reduceMotion = true) { spokenIn(ENGLISH) { Reader() } }
            }
        }) {
            settle()
            block()
        }

    /** The strip and the screen over it, as the app will place them. */
    @Composable
    private fun Reader() {
        val shown = open
        val acts = StoryActs({ looked += it }, ::keep) { open = null }
        if (shown == null) {
            val cards = stories.map { it.card() }.toPersistentList()
            StoryStrip(StripFace(cards, looked.lastOrNull()), rememberWords(), painted, FeedActs({}, {}, { open = it }))
        } else {
            StoryScreen(stories, shown, acts, painted)
        }
    }

    private fun keep(id: String) = change(id) { it.copy(life = it.life.copy(kept = !it.life.kept)) }

    private fun change(
        id: String,
        how: (StoryFace) -> StoryFace,
    ) {
        stories = stories.map { if (it.id == id) how(it) else it }.toPersistentList()
    }

    private fun SocialHost.settle() = advance(SETTLE)

    private object ByFinger : InputModeManager {
        override val inputMode = InputMode.Touch

        override fun requestInputMode(inputMode: InputMode) = false
    }

    private companion object {
        const val SETTLE = 640L
        const val TURNS = 7
        const val ASKS = "Ben, 00:03. Me neither."
        const val CARD = 88f
        const val NEARLY = 1f
        const val SCREEN = 640f
        const val STAYS = "Its time is up: this morning, 08:10. It is gone once you leave."
        val painted: PictureSlot = { asset, modifier -> SocialSamples.Painted(asset, modifier) }
    }
}
