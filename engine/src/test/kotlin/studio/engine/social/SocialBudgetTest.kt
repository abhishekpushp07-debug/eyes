package studio.engine.social

import studio.engine.CheckedVm
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.StoryRows
import studio.engine.world.World
import studio.kernel.StoryInstant
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.script.model.story.Tally
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A full evening on one page: 200 posts, 600 comments and 40 changes of words, read through the public door. */
@Suppress("MagicNumber")
internal class SocialBudgetTest {
    private val base = day(1, 1).epochMinute

    private fun at(line: Int) = StoryInstant(base + line)

    private val posts = List(200) { 1 + it * 4 }
    private val lines =
        posts.flatMap { post ->
            listOf(say("Post number $post", at(post))) +
                List(3) { say("Comment $it on $post", at(post), bo) }
        }
    private val changes = posts.take(40)
    private val pack =
        pack(
            1,
            listOf(Op.Enter(OpContext.InThread(pond))) + lines +
                changes.map { Op.Sys(SysEvent(Edit.EDITED, mapOf(Edit.WORDS to "Post $it, changed")), at(900)) } +
                Op.Lock("Night", true),
            SocialTable(
                post = posts.map { Post("p$it", pc(it), listOf(Tally(at(it), 1L), Tally(at(900), it + 9L))) },
                comment = posts.flatMap { post -> List(3) { Comment(pc(post + 1 + it), on = "p$post") } },
            ),
            EditTable(changes.mapIndexed { index, post -> Edit(pc(lines.size + 1 + index), pc(post)) }),
        )

    private val frame =
        run {
            val step = CheckedVm.run(pack, World.start(villageTitle, pack))
            val view = RevealedWorld(step.world, step.world.seq, pack, StoryRows.Builder().record(step).build())
            SessionState(view, DirectorState(revealed = view.revealed), SessionStatus.PLAYING)
        }

    @Test
    fun twoHundredPostsWithSixHundredCommentsCostUnderFourMilliseconds() {
        val feed = Social.feed(frame, square)
        val shown = feed.entries.filterIsInstance<Social.PostView>().filter { it.comments.isNotEmpty() }
        assertEquals(
            listOf(200, 600, 40),
            listOf(
                shown.size,
                shown.sumOf { it.comments.size },
                shown.count {
                    it.line.change !=
                        null
                },
            ),
        )
        assertEquals(posts.map { it + 9L }.sum(), shown.sumOf { it.likes ?: 0 })
        // The time of this thread alone: another build on the computer does not count (decision 45).
        val clock = ManagementFactory.getThreadMXBean()
        val times =
            List(240) {
                val start = clock.currentThreadCpuTime
                Social.feed(frame, square)
                (clock.currentThreadCpuTime - start) / 1_000
            }.drop(40).sorted()
        System.out.appendLine(
            "P63.23 feed of 200 posts and 600 comments: median ${times[100]} us, slowest ${times.last()} us",
        )
        assertTrue(times[100] < 4_000, "median ${times[100]} us")
    }
}
