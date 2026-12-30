package studio.engine.social

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.CheckedVm
import studio.engine.director.DirectorState
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.StoryRows
import studio.engine.world.World
import studio.kernel.SeasonId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.Comment
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals

/** The words of the player's own character stand below whatever page is open, so the page has to be able to say where they go. */
@Suppress("MagicNumber")
internal class SocialReplyTest {
    private val night =
        pack(
            1,
            listOf(Op.Enter(OpContext.InThread(pond)), say("Home by nine", day(1, 20)), Op.Lock("Night", true)),
            SocialTable(post = listOf(Post("home", pc(1)))),
        )
    private val lines =
        listOf(
            Op.Enter(OpContext.InThread(pond)),
            say("Awake", day(2, 8), bo),
            say("You were not at home", day(2, 9), me.id),
            say("Good morning", day(2, 9, 5), me.id),
            say("Slept?", day(2, 9, 6), me.id),
            Op.Lock("Day", true),
        )
    private val under =
        SocialTable(
            post = listOf(Post("awake", pc(1, 2))),
            comment = listOf(Comment(pc(2, 2), "home"), Comment(pc(4, 2), "awake")),
        )
    private val past = Social.Past(listOf(seen(night, CheckedVm.run(night, World.start(villageTitle, night)))))

    private fun seen(
        pack: EpisodePack,
        step: Step,
    ) = RevealedWorld(step.world, step.world.seq, pack, StoryRows.Builder().record(step).build())

    @Test
    fun aCommentSaysUnderWhoseLineItGoesAndAPostOfHisOwnUnderNobodys() {
        val day = pack(2, lines, under)
        val time =
            VirtualDirector({ scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, villageTitle, day, clock, dispatcher = dispatcher)
            }, { it.state })
        time.use {
            fun tell(intent: Intent) {
                time.director.intent(intent)
                time.advanceUntilIdle()
            }
            tell(Intent.SetPace(Pace.FAST))
            tell(Intent.Unlock())
            tell(Intent.Focus(OpContext.InThread(pond)))
            val waits =
                List(3) {
                    val now = time.director.state.value
                    val words = now.director.ready?.text
                    (words to Social.replyTo(now, past)).also { tell(Intent.Play(Input.Send)) }
                }
            assertEquals(listOf("You were not at home" to ann, "Good morning" to null, "Slept?" to bo), waits)
        }
    }

    /** Episodes are counted anew in every season, and in the first of each somebody writes in the same line. */
    @Test
    fun theFirstEveningOfAnotherSeasonIsNotLastNight() {
        val autumn =
            night.run {
                EpisodePack(
                    header.copy(season = SeasonId("autumn")),
                    listOf(ops.first(), say("Rain", day(1, 20), bo), ops.last()),
                )
            }
        val years =
            Social.Past(listOf(seen(autumn, CheckedVm.run(autumn, World.start(villageTitle, autumn)))) + past.episodes)
        val day = pack(2, lines, under)
        val step = CheckedVm.run(day, World.start(villageTitle, day))
        val now = SessionState(seen(day, step), DirectorState(revealed = step.world.seq), SessionStatus.PLAYING)
        assertEquals(ann, Social.replyTo(now, years))
    }

    @Test
    fun withoutLastNightNobodyIsNamed() {
        val day = pack(2, lines, under)
        val step = CheckedVm.run(day, World.start(villageTitle, day))
        val now = SessionState(seen(day, step), DirectorState(revealed = step.world.seq), SessionStatus.PLAYING)
        assertEquals(ann, Social.replyTo(now, past))
        assertEquals(null, Social.replyTo(now, Social.Past.None))
    }
}
