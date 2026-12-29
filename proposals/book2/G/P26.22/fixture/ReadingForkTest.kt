package studio.sim

import kotlin.test.*
import studio.engine.vm.*
import studio.engine.world.*
import studio.kernel.Outcome
import studio.kernel.Rng
import studio.script.model.ir.*
import studio.script.model.ir.Target
import studio.kernel.AssetId
import studio.sim.moves.ReadingMoves
import studio.sim.moves.ReadingMoves.Visible

internal class ReadingForkTest {
    private val item = Target.File(AssetId("item"))
    private val other = Target.File(AssetId("other"))
    private val first = Step(World(Pending(0)), emptyList(), Block.NeedsChoice(0))
    private val question = InteractionDef(Presentation.TOOL, null, Resolution.RETRY, "", null,
        listOf(OptionDef("pick", targets = listOf(Details(item)))))
    private val rows = Visible(emptyList(), emptyList(), 0, listOf(item, other))

    @Test fun probeUsesCurrentForkAndDoesNotSpendAnOption() {
        var calls = 0
        val pack = EpisodePack(listOf(question)) { world, input ->
            assertSame(first.world, world)
            assertEquals(Input.Submit(0, Details(other)), input)
            calls++
            Outcome.Ok(first)
        }
        val batch = assertNotNull(ReadingMoves.inspect(pack, first, Rng(7)) { rows })
        assertEquals(1, calls)
        assertEquals(1, batch.probes)
        assertEquals(OptionKey(0, 0), batch.moves.first().key)
        val tried = first.copy(world = World(Pending(0, mapOf(0 to Attempt(setOf(0))))))
        assertTrue(assertNotNull(ReadingMoves.inspect(pack, tried, Rng(7)) { rows }).moves.isEmpty())
        assertEquals(1, calls)
    }

    @Test fun aMissCannotCloseChangeOrSpendTheQuestion() {
        for (bad in listOf(first.copy(block = Block.Ended), first.copy(block = Block.Faulted),
            first.copy(world = World(Pending(1))),
            first.copy(world = World(Pending(0, mapOf(0 to Attempt(setOf(0)))))))) {
            val pack = EpisodePack(listOf(question)) { _, _ -> Outcome.Ok(bad) }
            assertNull(ReadingMoves.inspect(pack, first, Rng(7)) { rows })
        }
    }

    @Test fun staleCursorAndAmbiguousOrWithdrawnEvidenceNeverDispatch() {
        val pack = EpisodePack(listOf(question)) { _, _ -> error("unexpected dispatch") }
        for (block in listOf(Block.Ended, Block.NeedsChoice(1))) {
            assertNull(ReadingMoves.inspect(pack, first.copy(block = block), Rng(7)) { error("unexpected read") })
        }
        for (panels in listOf(listOf(item, item, other), listOf(other))) {
            val batch = assertNotNull(ReadingMoves.inspect(pack, first, Rng(7)) { rows.copy(panels = panels) })
            assertEquals(1, batch.unavailable)
            assertTrue(batch.moves.isEmpty())
        }
    }

    private val chat = studio.kernel.ThreadId("chat")
    private val sender = studio.kernel.ContactId("sender")
    private val bubble = Item.Bubble(7, null, sender, Body.Text("One, TWO three four."))
    private val phrase = Phrase(Target.Message(chat, "one two three four"), "two three")
    private val prompt = InteractionDef(Presentation.TOOL, null, Resolution.RETRY, "", null,
        listOf(OptionDef("mark", targets = listOf(phrase))))

    private fun chatStep(vararg items: Item) =
        first.copy(world = World(Pending(0), mapOf(chat to ThreadState(items.toList()))))

    @Test fun onlyDisplayedLiveBubblesSupplyChatPhrasesAndMisses() {
        val step = chatStep(bubble)
        val pack = EpisodePack(listOf(prompt)) { _, _ -> Outcome.Ok(step) }
        val shown = mapOf(chat to setOf(7))
        val batch = assertNotNull(ReadingMoves.inspectChat(pack, step, Rng(3), shown))
        assertEquals(Input.Submit(0, phrase), batch.inputs.first())
        assertEquals(3, batch.probes)
        val noDispatch = EpisodePack(listOf(prompt)) { _, _ -> error("hidden source") }
        for (changed in listOf(chatStep(Item.Deleted(bubble)), chatStep(bubble.copy(seq = 8)),
            chatStep(bubble.copy(body = Body.Media("image", caption = "One, TWO three four."))),
            chatStep(bubble.copy(body = Body.Text("two three"))))) {
            val hidden = assertNotNull(ReadingMoves.inspectChat(noDispatch, changed, Rng(3), shown))
            assertTrue(hidden.inputs.isEmpty())
            assertEquals(1, hidden.unavailable)
        }
    }

    @Test fun ambiguousChatOccurrencesDoNotSelectAnArbitraryMessage() {
        val pack = EpisodePack(listOf(prompt)) { _, _ -> error("ambiguous source") }
        val shown = mapOf(chat to setOf(7, 8))
        val duplicate = bubble.copy(seq = 8, body = Body.Text("one two three four"))
        val batch = ReadingMoves.inspectChat(pack, chatStep(bubble, duplicate), Rng(4), shown)
        assertTrue(assertNotNull(batch).inputs.isEmpty())
        assertNull(ReadingMoves.inspectChat(pack, chatStep(bubble, Item.Deleted(bubble)), Rng(4), shown))
    }
}
