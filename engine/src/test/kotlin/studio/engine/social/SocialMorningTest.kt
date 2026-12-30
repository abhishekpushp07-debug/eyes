package studio.engine.social

import kotlinx.coroutines.launch
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.kernel.StoryClock
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A real session: the night is played to its end, he takes the phone up in the morning, and nobody has said a word yet. */
@Suppress("MagicNumber")
internal class SocialMorningTest {
    /** Posted at 22:10. The last word of the night is said at 23:00. */
    private fun night(minutes: Int) =
        pack(
            1,
            listOf(
                Op.Enter(OpContext.InThread(pond)),
                say("Look at this sleeve", day(1, 22, 10)),
                say("Good night", day(1, 23)),
                Op.Lock("Night", true),
            ),
            SocialTable(story = listOf(Story("sleeve", pc(1), minutes))),
        )

    private fun morning(opening: StoryClock?) =
        pack(
            2,
            listOf(
                Op.Enter(OpContext.InThread(talk)),
                say("Are you up?", day(2, 9), bo),
                Op.Lock("Day", true),
            ),
        ).withFirstAuthoredTime(opening)

    private fun atDawn(
        minutes: Int,
        opening: StoryClock?,
        look: (SessionState, Social.Feed) -> Unit,
    ) {
        val packs = SamplePacks { _, number -> villageTitle to if (number == 1) night(minutes) else morning(opening) }
        SaveRig(AtomicStore(MemoryFileSpace()), villageTitle.manifest.id, packs).use { rig ->
            val session = rig.open()

            fun tell(intent: Intent) {
                session.intent(intent)
                rig.time.advance(1_000)
            }
            for (one in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(OpContext.InThread(pond)))) {
                tell(one)
            }
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            tell(Intent.StartEpisode(2))
            tell(Intent.Unlock())
            var past = Social.Past.None
            rig.time.scope.launch { past = Social.past(session) }
            rig.time.advance(0)
            val frame = session.state.value
            assertEquals(2 to 0, frame.episode.episode to frame.view.revealed)
            look(frame, Social.feed(frame, square, past))
            rig.close(session)
        }
    }

    private fun assertOver(
        frame: SessionState,
        feed: Social.Feed,
    ) {
        val ring = feed.stories.single()
        assertFalse(ring.up, "it ended in the night")
        assertFalse("sleeve" in feed.toString().replace("id=sleeve", ""), "no word of it is left")
        assertNull(Social.keep(frame, ring.line))
        val posts = feed.entries.filterIsInstance<Social.PostView>()
        assertEquals(listOf("Good night", "Last winter"), posts.map { it.words })
        assertNotNull(Social.keep(frame, posts.first().line), "what stands can be kept already")
    }

    @Test
    fun whatEndedInTheNightIsOverBeforeTheMorningSaysAWord() = atDawn(600, StoryClock(8 * 60 + 10), ::assertOver)

    @Test
    fun aMorningWithoutAnHourHasThatOfTheLastWordOfTheNight() = atDawn(50, null, ::assertOver)

    @Test
    fun whatStillRunsHasTheTimeLeftThatItHasWhenTheMorningOpens() =
        atDawn(600, StoryClock(8 * 60)) { frame, feed ->
            val ring = feed.stories.single()
            assertTrue(ring.up)
            assertEquals(10 to "Look at this sleeve", ring.left to ring.words)
            assertNotNull(Social.keep(frame, ring.line))
        }
}
