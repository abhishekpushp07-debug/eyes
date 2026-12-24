package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.AnchorView
import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.engine.query.interactionView
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.actTargets
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.Fold
import studio.kernel.Hash
import studio.kernel.PinId
import studio.script.model.ir.Anchor
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class InteractionViewTest {
    private val sample = sample(referenceId)
    private val pack = sample.second

    @Test
    fun inspectorPointsToTheDeliveredLineAndStaysFixedAfterTheReply() {
        val index = pack.interactions.indexOfFirst { it.present == Presentation.PROOF }
        val open = episodeOneAt { it.block == Block.NeedsChoice(index) }.world
        val view = assertNotNull(open.interactionView(pack, index))
        val def = pack.interactions[index]
        val expected = assertIs<Anchor.ByText>(def.anchor)
        assertEquals(INSPECTOR_FRAGMENT, Hash.sha256(expected.fragment.encodeToByteArray()).hex)
        val anchor = assertNotNull(view.anchor)
        assertEquals(expected.thread, anchor.thread)
        val line =
            open.threads
                .getValue(anchor.thread)
                .items
                .single { it.seq == anchor.seq }
        val bubble = assertIs<Item.Bubble>(line)
        assertTrue(expected.fragment in Fold.normalize(assertIs<Body.Text>(bubble.body).text))
        assertEquals(Presentation.PROOF, view.present)
        assertEquals(def.prompt, view.prompt)
        assertEquals(open.patience.getValue(bubble.from), view.patienceLeft)
        assertTrue(view.dismissible)
        assertTrue(view.options.isEmpty())
        val record = open.pending.attempt(index).copy(hints = ONE)
        val hinted = open.copy(pending = open.pending.update(index, record))
        assertEquals(ONE, assertNotNull(hinted.interactionView(pack, index)).hints)
        val near = validStep(pack, open, Input.Present(index, PinId("P01"))).world
        val aside = validStep(pack, near, Input.Dismiss(index)).world
        val later = assertNotNull(aside.interactionView(pack, index))
        assertEquals(view.anchor, later.anchor)
        assertFalse(later.dismissible)
        val resolved = validStep(pack, aside, Input.Present(index, PinId("P02"))).world
        assertNull(resolved.interactionView(pack, index))
    }

    @Test
    fun lastFromContactSkipsThePlayersLaterLine() {
        val start = World.start(sample.first, pack)
        val chat = start.cast.threads.first { start.player in it.members && it.members.size > ONE }
        val sender = chat.members.first { it != start.player }
        val line = Op.Say(sender, Body.Text("A line"))
        val proof =
            InteractionDef(
                Presentation.PROOF,
                null,
                Resolution.PATIENCE,
                "Show a pin",
                Anchor.LastFromContact(chat.id),
                listOf(OptionDef("Show", pins = listOf(pack.pins.first().id))),
            )
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(chat.id)),
                line,
                line,
                line,
                Op.Say(start.player, Body.Text("Reply")),
                Op.Ask(INDEX),
                Op.Lock("End", true),
            )
        val episode = EpisodePack(pack.header, ops, listOf(proof), pins = pack.pins)
        val waiting = CheckedVm.run(episode, start)
        val asked = validStep(episode, waiting.world, Input.Send)
        val view = assertNotNull(asked.world.interactionView(episode, INDEX))
        assertEquals(AnchorView(chat.id, THIRD), view.anchor)
    }

    @Test
    fun publicViewsAndTargetChildrenCarryNoJudgmentsOrEffects() {
        val views = listOf(InteractionView::class.java, AnchorView::class.java, OptionView::class.java)
        val children = Target::class.java.declaredClasses.filter { Target::class.java.isAssignableFrom(it) }
        assertTrue(children.isNotEmpty())
        val privateFacts =
            Regex("result|flag|outcome|resolution|interactiondef|optiondef|effect", RegexOption.IGNORE_CASE)
        for (type in views + Target::class.java + children) {
            for (field in type.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }) {
                assertFalse(privateFacts.containsMatchIn(field.name), field.name)
                assertFalse(privateFacts.containsMatchIn(field.genericType.typeName), field.genericType.typeName)
            }
        }
    }

    @Test
    fun optionalActTargetsAndRetryLabelsFollowTheOpenRecord() {
        val action = pack.interactions.indexOfFirst { it.present == Presentation.ACTION }
        val optional = episodeOneAt { action in it.world.pending.optional }.world
        val actionView = assertNotNull(optional.interactionView(pack, action))
        assertTrue(actionView.actTargets.isNotEmpty())
        assertEquals(optional.actTargets(pack), actionView.actTargets)
        val index = pack.interactions.indexOfFirst { it.resolve == Resolution.RETRY && it.present == Presentation.CARD }
        val open = episodeOneAt { it.block == Block.NeedsChoice(index) }.world
        val def = pack.interactions[index]
        val wrong = def.options.indexOfFirst { it.result == ChoiceResult.WRONG }
        val tried = validStep(pack, open, Input.Choose(index, wrong)).world
        val view = assertNotNull(tried.interactionView(pack, index))
        assertFalse(view.dismissible)
        assertEquals(def.options.map { it.label }, view.options.map { it.label })
        assertEquals(wrong, view.options.single { it.tried }.index)
    }

    @Test
    fun toolFallbackAppearsAtMissCapOrImmediatelyForAPartialBinding() {
        val bound = OptionDef("Select", targets = listOf(Target.Text("needle")))
        val fields = JsonObject(mapOf("missLimit" to JsonPrimitive(ONE)))
        val ops = listOf(Op.Ask(INDEX), Op.Lock("End", true))

        fun program(options: List<OptionDef>): EpisodePack {
            val def = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Find", null, options)
            return EpisodePack(pack.header, ops, listOf(def), direction = mapOf("choice.$INDEX" to fields))
        }
        val tool = program(listOf(bound))
        val start = CheckedVm.run(tool, World.start(sample.first, tool)).world
        val view = assertNotNull(start.interactionView(tool, INDEX))
        assertEquals("search", view.tool)
        assertTrue(view.options.isEmpty())
        val miss = validStep(tool, start, Input.Submit(INDEX, Target.Text("other"))).world
        assertEquals(ONE, assertNotNull(miss.interactionView(tool, INDEX)).options.size)
        val target =
            Target.Message(
                sample.first.cast.threads
                    .first()
                    .id,
                "needle",
            )
        val messages = program(listOf(OptionDef("Hidden", targets = listOf(target))))
        val before = CheckedVm.run(messages, World.start(sample.first, messages)).world
        val after = validStep(messages, before, Input.Submit(INDEX, Target.Text("other"))).world
        assertTrue(assertNotNull(after.interactionView(messages, INDEX)).options.isEmpty())
        val mixed = program(listOf(bound, OptionDef("Other")))
        val open = CheckedVm.run(mixed, World.start(sample.first, mixed)).world
        val fallback = assertNotNull(open.interactionView(mixed, INDEX))
        assertEquals(
            mixed.interactions
                .single()
                .options.size,
            fallback.options.size,
        )
    }

    private companion object {
        const val INDEX = 0
        const val ONE = 1
        const val THIRD = 3
        const val INSPECTOR_FRAGMENT = "0fad770cd8b9a09d770cba49db89b9944bef1cd323dcf1d8cb4173a9e1f5aa92"
    }
}
