package studio.engine.social

import kotlinx.coroutines.launch
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.query.submitAnswer
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.SeasonId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PostTarget
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.script.model.story.StoryLine
import studio.script.model.story.Tally
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Last night's posts still stand in the feed this morning, and people go on writing under them. A question may ask for either. */
@Suppress("MagicNumber")
internal class NextMorningAnswerTest {
    private val feed = OpContext.InThread(pond)
    private val chat = OpContext.InThread(talk)
    private val home = Post("home", pc(1), likes = listOf(Tally(day(1, 20), 3)))
    private val night =
        pack(
            1,
            listOf(
                Op.Enter(feed),
                say("Home by nine", day(1, 20)),
                say("Look at the lake", day(1, 20, 1)),
                say("I hate them all", day(1, 20, 2)),
                Op.Enter(chat),
                Op.Ask(0),
                Op.Lock("Night", true),
            ),
            SocialTable(
                post = listOf(home, Post("regret", pc(3))),
                story = listOf(Story("lake", pc(2), minutes = 600)),
            ),
        ).asking(InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Well?", null, listOf(OptionDef("Yes"))))

    /** A pack names a post of last night once more when more people liked it over night. */
    private fun morning(
        answer: Target,
        liked: Boolean,
    ): EpisodePack {
        val option = OptionDef("That one", result = ChoiceResult.RIGHT, targets = listOf(answer))
        val again = home.copy(likes = home.likes + Tally(day(2, 7), 12)).takeIf { liked }
        return pack(
            2,
            listOf(
                Op.Enter(feed),
                say("With whom?", day(2, 8), bo),
                Op.Sys(SysEvent(Edit.DELETED), day(2, 8, 1)),
                say("Coffee", day(2, 8, 5)),
                say("Two sugars", day(2, 8, 6), bo),
                Op.Enter(chat),
                Op.Ask(0),
                Op.Enter(feed),
                say("Tea", day(2, 9)),
                Op.Lock("Day", true),
            ),
            SocialTable(
                post = listOfNotNull(again, Post("coffee", pc(3, 2)), Post("tea", pc(8, 2))),
                comment = listOf(Comment(pc(1, 2), "home", "asks"), Comment(pc(4, 2), "coffee", "sugar")),
            ),
            EditTable(listOf(Edit(pc(2, 2), pc(3)))),
        ).asking(InteractionDef(Presentation.TOOL, "search", Resolution.RETRY, "Which?", null, listOf(option)))
    }

    private fun EpisodePack.asking(question: InteractionDef) =
        EpisodePack(header, ops, listOf(question), direction = direction, tables = tables)

    /**
     * Whether [answer] stands on the page of that morning, whether the story takes it from his hand, and whether a robot has it.
     * In the night he kept the line [kept]. With [again] the app was killed before he looked at the page.
     */
    private fun handed(
        answer: Target,
        kept: Int? = null,
        liked: Boolean = false,
        again: Boolean = false,
    ): List<Boolean> {
        val packs = listOf(night, morning(answer, liked))
        val deeds = listOfNotNull(kept?.let { Input.SavePin(pond, it) }, Input.Choose(0, 0))
        val source = SamplePacks { _, number -> villageTitle to packs[number - 1] }
        return SaveRig(AtomicStore(MemoryFileSpace()), villageTitle.manifest.id, source).use { rig ->
            var session = rig.open()
            rig.tell(session, Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(feed), Intent.Focus(chat))
            rig.tell(session, *deeds.map(Intent::Play).toTypedArray())
            rig.tell(session, Intent.StartEpisode(2), Intent.Unlock(), Intent.Focus(feed), Intent.Focus(chat))
            if (again) {
                rig.close(session)
                session = rig.open()
                rig.tell(session, Intent.Unlock(), Intent.Focus(chat))
            }
            val sees = rig.sees(session, answer)
            val frame = session.state.value
            assertEquals("Which?", frame.interaction?.prompt)
            val taken = session.submitAnswer(frame, Input.Submit(0, answer)) { error("a miss") }
            rig.time.advance(1_000)
            assertEquals(taken, session.state.value.interaction == null, "What is taken is played")
            rig.close(session)
            listOf(sees, taken, robotHas(packs, deeds, answer))
        }
    }

    private fun SaveRig.tell(
        session: TitleSession,
        vararg intents: Intent,
    ) = intents.forEach {
        session.intent(it)
        time.advance(10_000)
    }

    private fun SaveRig.sees(
        session: TitleSession,
        answer: Target,
    ): Boolean {
        var past = Social.Past.None
        time.scope.launch { past = Social.past(session) }
        time.advance(0)
        val id = (answer as? CommentTarget)?.id ?: (answer as PostTarget).id
        return Social.feed(session.state.value, square, past).things().any { it.id == id }
    }

    /** The robot plays the same two evenings without a phone. */
    private fun robotHas(
        packs: List<EpisodePack>,
        deeds: List<Input>,
        answer: Target,
    ): Boolean {
        val (night, morning) = packs
        val evening = World.start(villageTitle, night, Carry())
        var step = Vm.run(night, evening)
        var hand = Vm.hand(villageTitle, night, evening).after(step)
        for (deed in deeds) {
            step = assertNotNull(Vm.apply(night, step.world, deed).getOrNull())
            hand = hand.after(step)
        }
        val start = World.start(villageTitle, morning, assertNotNull(step.world.result).carry)
        return Vm.hand(villageTitle, morning, start, hand).after(Vm.run(morning, start)).holds(answer)
    }

    private val all = List(3) { true }
    private val none = List(3) { false }

    /** The page offers it to him. If the story does not take it, he stands before the question for ever. */
    @Test
    fun whatStandsOnThePageThisMorningIsHandedIn() {
        val asked = listOf(PostTarget("home"), CommentTarget("asks"), PostTarget("coffee"), CommentTarget("sugar"))
        for (answer in asked) {
            assertEquals(all, handed(answer), "$answer")
            assertEquals(all, handed(answer, liked = true), "$answer, and more people liked last night's post")
            assertEquals(all, handed(answer, again = true), "$answer after a killed app")
        }
    }

    @Test
    fun whatIsOverOrTakenDownOrNotToldYetIsRefused() {
        for (id in listOf("lake", "regret", "tea")) {
            assertEquals(none, handed(PostTarget(id)), id)
            assertEquals(none, handed(PostTarget(id), again = true), "$id after a killed app")
        }
    }

    @Test
    fun whatHeKeptLastNightHeStillHas() {
        for ((id, line) in listOf("lake" to 2, "regret" to 3)) {
            assertEquals(all, handed(PostTarget(id), kept = line), id)
            assertEquals(all, handed(PostTarget(id), kept = line, again = true), "$id after a killed app")
        }
    }

    /** The pages of a season begin empty. What people wrote under a post of the last one is on none of them. */
    @Test
    fun whatStoodOnThePagesOfAnotherSeasonTheRobotHasNoMore() {
        val asks = CommentTarget("asks")
        val same = morning(asks, liked = false)
        val summer = SeasonId("summer")
        val table = SocialTable(comment = listOf(Comment(StoryLine(summer, 2, 1), "home", "asks")))
        val other =
            EpisodePack(same.header.copy(season = summer), same.ops, same.interactions)
                .withTables(emptyMap(), mapOf(SocialTable.TABLE.name to SocialTable.TABLE.encode(table)))
        assertEquals(
            true to false,
            robotHas(listOf(night, same), QUIET, asks) to robotHas(listOf(night, other), QUIET, asks),
        )
    }

    private companion object {
        val QUIET = listOf(Input.Choose(0, 0))
    }
}
