package studio.sim

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ProblemCode
import studio.script.compiler.check.Compositions
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.ClauseTarget
import studio.script.model.story.Clauses
import studio.script.model.story.Statement
import studio.script.model.story.question
import java.nio.file.Files
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A form typed in a title, compiled like a writer's and handed in on every page: the machine gives the answers it promises. */
internal class WrittenPagesTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val inputs by lazy {
        val source = temp.newFolder().toPath()
        val season = Files.createDirectories(source.resolve("seasons/s1"))
        source.resolve("title.toml").writeText(TITLE)
        source.resolve("cast.toml").writeText(CAST)
        season.resolve("e1.story").writeText(STORY)
        season.resolve("e1.bind.toml").writeText(BINDING)
        val out = temp.newFolder().toPath()
        val emitted = Emitter.emit(assertNotNull(ManifestReader.read(source).getOrNull()), out)
        // Until the composer is mounted its questions wait for Phase 71, and a draft says so.
        val wrong = emitted.problemsOrEmpty().filterNot { it.code == ProblemCode.STORY_NEED_PLANNED }
        assertEquals(emptyList(), wrong.map { it.message })
        assertNotNull(CompiledInputs.read(out.resolve("desk")).getOrNull())
    }
    private val pack get() = inputs.episodes.single()

    private fun form(id: String): Statement = assertNotNull(Clauses.TABLE.of(pack)?.get(id))

    /** What each page is answered with, the pages by the ids on them. */
    private fun answers(
        id: String,
        world: World,
    ): Map<String, String> {
        val form = form(id)
        val ask = assertNotNull(pack.question(form.at))
        return Compositions(form).pages.associate { page ->
            val step = assertNotNull(Vm.apply(pack, world, Input.Submit(ask, ClauseTarget(page))).getOrNull(), "$page")
            val heard = step.emits.filterIsInstance<Emit.ItemAdded>().map { it.item }
            page.joinToString(" ") to heard.filterIsInstance<Item.PlayerAction>().single().label
        }
    }

    @Test
    fun everyPageOfTheTitleGetsTheAnswerItsRowsPromise() {
        val start = Vm.run(pack, World.start(inputs.title, pack)).world
        val signed = mapOf("knew" to SIGNED, "tuesday" to SIGNED, "monday" to SIGNED, "tuesday knew" to BACK)
        assertEquals(signed, answers("first", start), "monday and knew cannot stand together")
        val page = Input.Submit(assertNotNull(pack.question(form("first").at)), ClauseTarget(listOf("knew")))
        val asked = assertNotNull(Vm.apply(pack, start, page).getOrNull()).world
        val replies = answers("second", asked)
        assertEquals(PAGES, replies.size)
        assertEquals(mapOf("not me nell" to "Three words"), replies.filterValues { it != "Two words" })
    }

    private companion object {
        const val SIGNED = "You sign"
        const val BACK = "Kit pushes it back"
        const val PAGES = 7
        val TITLE =
            """
            id = "desk"
            name = "Desk"
            version = 1
            engineApi = 1
            locale = "en"
            [[seasons]]
            id = "s1"
            name = "One"
            episodes = [{ id = "e1", number = 1, file = "e1.story", name = "One" }]
            [[apps]]
            id = "chat"
            kind = "chat"
            label = "Chats"
            """.trimIndent()
        val CAST =
            """
            [[contacts]]
            id = "ash"
            name = "Ash"
            kind = "ME"
            [[contacts]]
            id = "kit"
            name = "Kit"
            [[threads]]
            id = "kit"
            written = "Kit"
            title = "Kit"
            kind = "CHAT"
            host = "chat"
            members = ["ash", "kit"]
            """.trimIndent()
        val STORY =
            """
            = EP 1 | One | 29 Feb 2028 | A borrowed key and a clerk who wants it in writing.
            * 09:58 · You are at Room One · two chairs
            @ Kit
            10:02 Kit: Sit down, please.
            ? Write it down.
            - [x] $BACK => Kit: "And which of the two?"
            - [ok] $SIGNED => Kit nods.
            ? Two words, please.
            - [x] Three words => Kit: "I asked for two."
            - [ok] Two words => Kit writes.
            ! 10:09 · Chats · One new message.
            """.trimIndent() + "\n"
        val BINDING =
            """
            [[choice]]
            at = "Write it down."
            resolve = "retry"
            [[choice.option]]
            at = "$BACK"
            targets = ["clauses(needs(day), needs(knew))"]
            [[choice.option]]
            at = "$SIGNED"
            targets = ["clauses()"]
            [[choice]]
            at = "Two words"
            [[choice.option]]
            at = "Three words"
            targets = ["clauses(least(3))"]
            [[choice.option]]
            at = "Two words"
            targets = ["clauses(most(2))"]
            [statements.first]
            at = "Write it down."
            kind = "statement"
            pen = true
            paper = { id = "first", title = "Statement", by = "ash" }
            rules = [{ apart = ["early", "knew"], why = "Did you know, or not?" }]
            clauses = [
              { id = "tuesday", slot = "day", text = "On Tuesday I had the key.", says = ["day"] },
              { id = "monday", slot = "day", text = "On Monday I had the key.", says = ["day", "early"] },
              { id = "knew", text = "I knew the box was empty.", says = ["knew"] },
            ]
            [statements.second]
            at = "Two words"
            kind = "reply"
            words = 2
            clauses = [{ id = "not", text = "Not" }, { id = "me", text = "me" }, { id = "nell", text = "Nell" }]
            """.trimIndent()
    }
}
