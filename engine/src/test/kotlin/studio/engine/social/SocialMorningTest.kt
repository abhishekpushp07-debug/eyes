package studio.engine.social

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.search.PhoneSearch
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.kernel.StoryClock
import studio.script.model.ir.EpisodePack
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

    /** What was played, as a phone reads it that needs its time. */
    private class Disk(
        private val packs: PackSource,
    ) : PackSource by packs {
        var read: CompletableDeferred<Unit>? = null

        override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
            read?.await()
            return packs.episode(key)
        }
    }

    private fun SaveRig.tell(
        session: TitleSession,
        intent: Intent,
    ) {
        session.intent(intent)
        time.advance(1_000)
    }

    /** The night is over and the phone lies there, still locked. */
    private fun inTheMorning(
        minutes: Int,
        opening: StoryClock?,
        act: (SaveRig, TitleSession, Disk) -> Unit,
    ) {
        val disk =
            Disk(SamplePacks { _, number -> villageTitle to if (number == 1) night(minutes) else morning(opening) })
        SaveRig(AtomicStore(MemoryFileSpace()), villageTitle.manifest.id, disk).use { rig ->
            val session = rig.open()
            for (one in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(OpContext.InThread(pond)))) {
                rig.tell(session, one)
            }
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            rig.tell(session, Intent.StartEpisode(2))
            act(rig, session, disk)
            rig.close(session)
        }
    }

    private fun atDawn(
        minutes: Int,
        opening: StoryClock?,
        look: (SessionState, Social.Feed) -> Unit,
    ) = inTheMorning(minutes, opening) { rig, session, _ ->
        rig.tell(session, Intent.Unlock())
        var past = Social.Past.None
        rig.time.scope.launch { past = Social.past(session) }
        rig.time.advance(0)
        val frame = session.state.value
        assertEquals(2 to 0, frame.episode.episode to frame.view.revealed)
        look(frame, Social.feed(frame, square, past))
    }

    /**
     * The feed asks for last night once a day. While the disk is read he unlocks the phone and somebody writes, and what
     * was asked for a frame from before that is still the night. Only a run that is over has none.
     */
    @Test
    fun lastNightComesAlsoWhenTheStoryGoesOnWhileItIsRead() =
        inTheMorning(600, null) { rig, session, disk ->
            val before = session.state.value
            val slow = CompletableDeferred<Unit>()
            disk.read = slow
            var past: Social.Past? = null
            val read = mutableListOf<Int>()
            rig.time.scope.launch { past = Social.past(session) }
            rig.time.scope.launch { read += session.pastEpisodes(before).size }
            rig.tell(session, Intent.Unlock())
            rig.tell(session, Intent.Focus(OpContext.InThread(talk)))
            assertTrue(session.state.value.view.revealed > before.view.revealed)
            assertNull(past)
            slow.complete(Unit)
            rig.time.advance(0)
            val feed = Social.feed(session.state.value, square, checkNotNull(past))
            assertEquals("Good night", (feed.entries.first() as Social.PostView).words)
            assertEquals(listOf(1), read)
            val over = before.copy(playback = before.playback.dec())
            rig.time.scope.launch { read += session.pastEpisodes(over).size }
            rig.time.advance(0)
            assertEquals(listOf(1, 0), read, "a run that is over")
            // Whoever still asks for that run takes last night from nobody: an answer on the page would be refused for good.
            assertEquals(
                1,
                session.past
                    .read(session.state.value)
                    .episodes.size,
            )
            assertEquals(
                0,
                session.past
                    .read(over)
                    .episodes.size,
            )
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

    /** The morning brings no row for the feed. What ended in the night the search of the phone does not find either. */
    @Test
    fun theSearchOfThePhoneFindsNothingThatEndedInTheNight() {
        for ((opening, found) in listOf(StoryClock(8 * 60) to 1, StoryClock(8 * 60 + 10) to 0)) {
            inTheMorning(600, opening) { rig, session, _ ->
                rig.tell(session, Intent.Unlock())
                PhoneSearch(session, villageTitle).use { phone ->
                    rig.time.scope.launch { phone.prepareHistory() }
                    rig.time.advance(0)
                    assertEquals(found, phone.query("sleeve").size, "$opening")
                    assertEquals(1, phone.query("night").size)
                }
            }
        }
    }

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
