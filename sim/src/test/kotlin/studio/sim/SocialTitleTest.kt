package studio.sim

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.StreamTable
import studio.script.model.ir.Body
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.SocialTable
import studio.script.model.story.StoryLine
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The small title that lives in public, played by thousands who do as they like, by one who keeps nothing and by one who stops the clip. */
@Suppress("MagicNumber") // Frames and episodes of the small title.
internal class SocialTitleTest {
    @get:Rule
    val temp = TemporaryFolder()
    private val page = ThreadId("page")
    private val folder = Fixtures.repoRoot().resolve("titles/_fixtures/p63")
    private val episodes by lazy {
        val read = DevelopmentInputs.read(folder)
        assertNotNull(read.getOrNull(), read.problemsOrEmpty().toString())
    }
    private val title: TitlePack by lazy {
        val out = temp.newFolder().toPath()
        val emitted = Emitter.emit(assertNotNull(ManifestReader.read(folder).getOrNull()), out)
        val unknown = emitted.problemsOrEmpty().filter { it.code != ProblemCode.ASSET_MISSING }
        assertEquals(emptyList(), unknown.map { it.message }, "The clip is a placeholder, everything else is there")
        assertNotNull(CompiledInputs.read(out.resolve("p63")).getOrNull()).title
    }

    @Test
    fun everyRunEndsAndMeetsEveryAnswerRightAndWrong() {
        val result = Playtest(title, episodes, emptyList()).run(RUNS, SEED)
        val stops = result.report.stops.map { stops -> stops.filterValues { it > 0 } }
        assertEquals(List(episodes.size) { mapOf(Stop.ENDED to RUNS) }, stops)
        assertEquals(SimulationFailures(), result.failures)
        for ((episode, visits) in episodes.zip(result.report.visits)) {
            for ((question, def) in episode.pack.interactions.withIndex()) {
                val picked = def.options.indices.map { visits[OptionKey(question, it)] ?: 0 }
                assertTrue(picked.all { it >= OFTEN }, "${def.prompt} $picked")
                System.out.appendLine("${def.prompt} $picked")
            }
        }
        val asked = episodes.flatMap { it.pack.interactions }.filter { it.prompt != "Reply" }
        assertEquals(
            QUESTIONS,
            asked.count { def ->
                def.options
                    .map { it.result }
                    .toSet()
                    .size > 1
            },
        )
        for ((episode, reached) in episodes.zip(result.report.ops)) {
            assertEquals(
                emptyList(),
                episode.pack.ops.indices
                    .filterNot(reached::get),
                "Both endings are met",
            )
        }
    }

    @Test
    fun whoeverKeepsNothingAnswersEveryQuestionAndReachesTheEnd() {
        val played = season { _, _ -> null }
        assertEquals(setOf("P03", "P04", "P05", "P08"), played.last().held(), "The list went with the story")
        assertEquals(PROOFS, played.sumOf { it.right() }, "He can walk past a question, but he need not")
    }

    /** The question of the morning has the clock in the clip as its first answer. He has it from one picture and from nothing else. */
    @Test
    fun oneKeptPictureAnswersInTheMorning() {
        for ((frame, right) in listOf(283 to false, 284 to true, 292 to true, 293 to false)) {
            val shown = Input.Present(0, PinId("P07"))
            val played = season { world, moves -> world.stopped(frame) ?: shown.takeIf { it in moves } }
            val morning = played.last()
            assertEquals(right, "P07" in morning.held(), "$frame")
            assertEquals(right, shown in morning.journal, "$frame")
            assertEquals(PROOFS, played.sumOf { it.right() }, "$frame: without it the till roll says the same")
        }
    }

    /** Rasmus changed his comment. Each pin of it has the words and the minute of its own line, and only the first ones prove it. */
    @Test
    fun onlyWhatHeAskedFirstProvesThatHeDidNotKnow() {
        val question =
            episodes
                .first()
                .pack.interactions
                .indexOfFirst { it.prompt == "Show him when he did not know." }
        val lines =
            season { _, _ -> null }
                .first()
                .world.threads
                .getValue(page)
                .items
        val asked = lines.single { (it as? Item.Bubble)?.body == Body.Text("Which hook?") }
        val changed = lines.single { (it as? Item.Pill)?.event?.kind == Edit.EDITED }
        assertEquals("18:31", asked.at?.clock.toString())
        assertNotEquals(asked.at, changed.at)
        for ((line, right) in listOf(asked to true, changed to false)) {
            val shown = Input.Present(question, PlayerPin(page, line.seq, 1))
            val plan = mutableListOf(Input.SavePin(page, line.seq), shown)
            val (evening, morning) =
                season { _, moves ->
                    val open = moves.any { it is Input.Present && it.interaction == question }
                    plan.firstOrNull()?.takeIf { it != shown || open }?.also(plan::remove)
                }
            assertEquals(right, "P06" in morning.held())
            assertEquals(if (right) 0 else 1, assertNotNull(evening.world.result).stats.proofsWrong)
            assertEquals(2, evening.right(), "Who has only the new words shows him the notice on her phone")
        }
    }

    /** Whoever took the comment too late still has the notice on her phone. Without it the writer may not ask. */
    @Test
    fun theQuestionNeedsAWayForWhoeverCameTooLate() {
        val says = without("- [pin P08]", episode = 1)
        assertContains(says, "\"Show him when he did not know.\" cannot be answered on every road: the comment")
        assertContains(says, "has other words since e1 line 9")
    }

    /** In the morning the list is gone with its story. What he wrote to her is there for whoever did not keep it. */
    @Test
    fun theNightTakesTheListWithTheStory() {
        val says = without("- [pin P04]", episode = 2)
        assertContains(says, "\"Show him who knew it.\" cannot be answered on every road: the story 'quay'")
        assertContains(says, "is gone at 8 Mar 2031, 07:10")
    }

    /** Pia held a brass key into her camera, and the light went out. Whoever saw it hears of it before he sits down with Rasmus. */
    @Test
    fun theBrassKeyOfTheNightIsSpokenOfInTheMorning() {
        val morning = season { _, _ -> null }.last().world
        val lines = morning.threads.values.flatMap { thread -> thread.items.filterIsInstance<Item.Bubble>() }
        val key = lines.filter { "brass one" in (it.body as? Body.Text)?.text.orEmpty() }.sortedBy { it.at }
        assertEquals(listOf("pia", "rasmus"), key.map { it.from.value })
        val clocks = key.map { it.at?.clock.toString() }
        assertTrue(clocks.first() < "08:00", "$clocks: before the first question of the morning")
    }

    /** At eight the roll proves that Rasmus stood at the till, so it says so itself. Nine minutes later it cannot have "no name on it". */
    @Test
    fun theTillRollSaysWhoStoodThere() {
        val roll =
            episodes
                .first()
                .pack.pins
                .single { it.id == PinId("P03") }
        assertContains(roll.description, "Rasmus")
    }

    /** The evening has all that the app can show: a comment that came down, the list of who looked, a live room to its end. */
    @Test
    fun theFirstEveningHasACommentThatCameDownAListAndALiveRoom() {
        val night = episodes.first().pack
        val seen = assertNotNull(SocialTable.TABLE.of(night)).story.single().watchers
        val list = night.pins.single { it.id == PinId("P02") }.description
        val opened =
            seen
                .first { it.who == ContactId("rasmus") }
                .at.clock
                .format()
        assertContains(list, "Rasmus opened it at ${opened.replace(':', '.')}")
        val says = { at: StoryLine -> (night.ops[at.pc] as Op.Sys).event }
        val edits = assertNotNull(EditTable.TABLE.of(night)).edit
        assertEquals(listOf(Edit.EDITED, Edit.DELETED), edits.map { says(it.at).kind })
        val stream = assertNotNull(StreamTable.TABLE.of(night)).stream.single()
        val room = listOf(stream.open, stream.captions.single(), stream.effects.single().at, assertNotNull(stream.end))
        assertEquals(room.sortedBy { it.pc }, room, "it opens, she holds up the key, the lamp goes out, it ends")
    }

    /** What the writer is told when the [line] is not in his script. */
    private fun without(
        line: String,
        episode: Int,
    ): String {
        val copy = temp.newFolder("p63")
        assertTrue(folder.toFile().copyRecursively(copy, overwrite = true))
        val script = copy.resolve("seasons/s1/e$episode.story")
        script.writeText(script.readLines().filterNot { it.startsWith(line) }.joinToString("\n"))
        return DevelopmentInputs
            .read(copy.toPath())
            .problemsOrEmpty()
            .map { it.message }
            .single()
    }

    private fun World.stopped(frame: Int): Input? {
        val reel = threads[page]?.items?.find { (it as? Item.Bubble)?.body == Body.Text("Closing the counter.") }
        if (reel == null || inventory.playerPins.isNotEmpty() || episode.episode > 1) return null
        return Input.SavePin(page, reel.seq, Moment(AssetId("counter"), frame))
    }

    private fun Evening.right() = assertNotNull(world.result).stats.proofsRight

    private fun Evening.held() =
        world.inventory.pins.keys
            .map { it.value }
            .toSet()

    /** Both evenings by somebody who answers right and accepts no offer. [touch] is what he keeps by himself, which the robots never do. */
    private fun season(touch: (World, List<Input>) -> Input?): List<Evening> {
        var carry = Carry()
        return episodes.map { (pack) ->
            val journal = mutableListOf<Input>()
            var step = Vm.run(pack, World.start(title, pack, carry))
            while (step.block != Block.Ended) {
                val moves = VmMoves.valid(pack, step, Rng(SEED), title.manifest.vocab)
                val offered = moves.filter { it.kind != MoveKind.CLAIM }.ifEmpty { moves }
                val input =
                    touch(step.world, moves.map { it.input })
                        ?: FirstRight<Input>().choose(offered, journal, Rng(SEED)).input
                step = assertNotNull(Vm.apply(pack, step.world, input).getOrNull(), "$input after $journal")
                assertTrue(step.block != Block.Faulted && journal.size < RUNS, "$journal")
                journal += input
            }
            carry = assertNotNull(step.world.result).carry
            Evening(step.world, journal)
        }
    }

    private class Evening(
        val world: World,
        val journal: List<Input>,
    )

    private companion object {
        const val RUNS = 2000
        const val SEED = 63L
        const val OFTEN = 50
        const val QUESTIONS = 6
        const val PROOFS = 4
    }
}
