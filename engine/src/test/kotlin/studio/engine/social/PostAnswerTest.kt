package studio.engine.social

import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.query.fileAnswers
import studio.engine.query.submitAnswer
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A question waits for a post. What stands on a page can be handed in, and nothing else. */
@Suppress("MagicNumber")
internal class PostAnswerTest {
    private val square = OpContext.InThread(pond)
    private var host = "home"

    /** A question in the chat before she takes her post down, if he is to do something in that moment. */
    private var stop: List<Op> = emptyList()
    private val table
        get() =
            SocialTable(
                post = listOf(Post("home", pc(1)), Post("regret", pc(4)), Post("late", pc(9 + stop.size))),
                story = listOf(Story("brief", pc(2), minutes = 30)),
                comment = listOf(Comment(pc(3), host, "asks")),
            )

    private fun evening(vararg answers: Target): EpisodePack {
        val options =
            answers.mapIndexed { at, target ->
                val result = if (at == 0) ChoiceResult.RIGHT else ChoiceResult.WRONG
                OptionDef("Way $at", result = result, targets = listOf(target))
            }
        val which = InteractionDef(Presentation.TOOL, "search", Resolution.RETRY, "Which?", null, options)
        val ops =
            listOf(
                Op.Enter(square),
                say("Home by nine", day(1, 20)),
                say("Look at the lake", day(1, 20, 1)),
                say("With whom?", day(1, 20, 5), bo),
                say("I hate them all", day(1, 20, 10)),
                *stop.toTypedArray(),
                Op.Sys(SysEvent(Edit.DELETED), day(1, 20, 12)),
                say("Good night", day(1, 21)),
                Op.Enter(OpContext.InThread(talk)),
                Op.Ask(0),
                say("One more thing", day(1, 22)),
                Op.Lock("Night", true),
            )
        val told = pack(1, ops, table, EditTable(listOf(Edit(pc(5 + stop.size), pc(4)))))
        return EpisodePack(told.header, told.ops, listOf(which, CARD), direction = told.direction)
    }

    private fun played(
        vararg answers: Target,
        act: (SessionClock) -> Unit,
    ) = (villageTitle to evening(*answers)).sessionClock().use { time ->
        val way = listOf(square, OpContext.InThread(talk)).map { Intent.Focus(it) }
        for (one in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock()) + way) time.perform(one)
        act(time)
    }

    /** What becomes of [target] when he hands it in: taken, a miss that he is told of, or refused. */
    private fun handed(
        target: Target,
        vararg answers: Target,
        first: TitleSession.() -> Input? = { null },
    ): String {
        var told = "taken"
        played(*answers) { time ->
            val session = time.director
            session.first()?.let { time.perform(Intent.Play(it)) }
            val before = session.journal.inputs.size
            val robot = robotHas(evening(*answers), session.journal.inputs, target)
            if (!session.submitAnswer(session.state.value, Input.Submit(0, target)) { told = "miss" }) told = "refused"
            time.advanceUntilIdle()
            assertEquals(told == "taken", session.journal.inputs.size > before, "$target")
            // The robot sees no screen. Of whatever is asked for it must believe the same as the phone.
            if (answers.any { it::class == target::class }) assertEquals(told != "refused", robot, "$target")
        }
        return told
    }

    private fun robotHas(
        pack: EpisodePack,
        inputs: List<Input>,
        target: Target,
    ): Boolean {
        val start = World.start(villageTitle, pack)
        var step = Vm.run(pack, start)
        var hand = Vm.hand(villageTitle, pack, start).after(step)
        for (input in inputs) {
            step = assertNotNull(Vm.apply(pack, step.world, input).getOrNull())
            hand = hand.after(step)
        }
        return hand.holds(target)
    }

    private fun TitleSession.row(words: String) =
        state.value.view
            .items(square)
            .filterIsInstance<Item.Bubble>()
            .single { words in it.body.toString() }
            .seq

    @Test
    fun whatStandsOnAPageIsHandedIn() {
        val asked = arrayOf<Target>(PostTarget("home"), CommentTarget("asks"))
        for (target in asked) assertEquals("taken", handed(target, *asked), "$target")
        assertEquals("miss", handed(PostTarget("pond/6"), *asked), "a line that no row names is still a post")
    }

    @Test
    fun whatNobodySeesIsRefused() {
        val gone = listOf("brief" to "its half hour is over", "regret" to "she took it down", "late" to "not told yet")
        for ((id, why) in gone) assertEquals("refused", handed(PostTarget(id), PostTarget(id)), why)
    }

    /** Its half hour is over, and what somebody wrote under it went with it. */
    @Test
    fun aCommentThatNobodySeesIsRefusedToo() {
        host = "brief"
        val under = CommentTarget("asks")
        assertEquals("refused", handed(under, under))
    }

    /** She took it down after he had kept it. Her words are in his hand, and what he has he can hand in. */
    @Test
    fun whatHeKeptBeforeSheTookItDownHeStillHas() {
        val chat = OpContext.InThread(talk)
        stop = listOf(Op.Enter(chat), Op.Ask(1), Op.Enter(square))
        val regret = PostTarget("regret")
        played(regret) { time ->
            val session = time.director
            val deeds = listOf(Input.SavePin(pond, session.row("I hate them all")), Input.Choose(1, 0))
            for (deed in deeds.map(Intent::Play) + listOf(square, chat).map { Intent.Focus(it) }) time.perform(deed)
            val now = session.state.value
            assertEquals("Which?", now.interaction?.prompt)
            assertTrue(session.submitAnswer(now, Input.Submit(0, regret)) { error("a miss") })
        }
    }

    @Test
    fun whatHeKeptHeStillHas() {
        val brief = PostTarget("brief")
        assertEquals("taken", handed(brief, brief) { Input.SavePin(pond, row("Look at the lake")) })
    }

    @Test
    fun thePageHearsOnlyWhichKindIsAskedFor() {
        fun kinds(vararg answers: Target): Pair<Boolean, Boolean> {
            var kinds = false to false
            played(*answers) { time ->
                val takes = assertNotNull(time.director.fileAnswers(time.director.state.value))
                assertFalse(takes.message)
                kinds = takes.post to takes.comment
            }
            return kinds
        }
        assertEquals(true to false, kinds(PostTarget("home")))
        assertEquals(false to true, kinds(CommentTarget("asks")))
        assertEquals(true to true, kinds(PostTarget("home"), CommentTarget("asks")))
        assertTrue(handed(CommentTarget("asks"), PostTarget("home")) == "refused", "nobody asked for a comment")
    }

    private companion object {
        val CARD = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Well?", null, listOf(OptionDef("Yes")))
    }
}
