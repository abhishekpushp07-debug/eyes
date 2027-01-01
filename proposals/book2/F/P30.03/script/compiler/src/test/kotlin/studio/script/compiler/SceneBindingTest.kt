package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import studio.kernel.FlagExpr
import studio.kernel.PlaceId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.bind.SceneBinding
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.model.PlaceDef
import studio.script.model.SpotDef

class SceneBindingTest {
    private val ref = SourceRef("scene", 1)
    private val id = PlaceId("hall")
    private val places = mapOf(id to PlaceDef(id, "Hall", spots = listOf(SpotDef("east", "East"))))
    private val scene = SceneBinding(0, null, id, "east", "away", "follow", "first-beat", ref)
    private val beat = Item.Event("First. Second.", ref)
    private val ask = Item.Choice("?", emptyList(), ref)
    private val open = Item.BranchOpen(FlagExpr.parse("A").getOrNull()!!, "", ref)
    private val close = Item.BranchClose(ref)

    private fun bind(items: List<Item>, vararg blocks: SceneBinding, routes: Map<Int, ThreadId> = emptyMap()) =
        SceneBinding.bind(items, places, blocks.toList(), routes) {
            it.text.substringBefore('.')
        }

    @Test
    fun contextEndAndChoiceRoutingPreserveItems() {
        val items = mutableListOf<Item>(beat, ask, ask, Item.ThreadSwitch("Other", ref), Item.Notif("N", ref))
        val before = items.toList()
        val run = bind(items, scene, routes = mapOf(2 to ThreadId("chat"))).getOrNull()!!.single()
        assertEquals(0..2, run.span)
        assertEquals("First", run.title)
        assertEquals(mapOf(1 to null, 2 to ThreadId("chat")), run.choices)
        assertEquals(before, items)
    }

    @Test
    fun questionIdentitySurvivesReplacementOfTheSourceListEntries() {
        val twin = ask.copy()
        val items = mutableListOf<Item>(beat, ask, twin)
        val run = bind(items, scene).getOrNull()!!.single()
        items[1] = twin
        assertEquals(true, run.owns(1, ask))
        assertEquals(false, run.owns(1, twin))
        assertEquals(true, run.owns(2, twin))
        assertEquals(false, run.owns(0, ask))
    }

    @Test
    fun headingCannotRetargetAnOptionOnTheSameQuestion() {
        val left = Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "left", "", emptyList(), ref)
        val right = left.copy(label = "right")
        val rows = mutableListOf(left, right)
        val question = ask.copy(options = rows)
        val run = SceneBinding.bind(listOf(beat, question), places, listOf(scene), emptyMap()) {
            rows.reverse()
            "First"
        }.getOrNull()!!.single()

        assertEquals(false, run.owns(1, question))
        rows.reverse()
        assertEquals(true, run.owns(1, question))
        rows[0] = left.copy()
        assertEquals(false, run.owns(1, question))
        rows.clear()
        assertEquals(false, run.owns(1, question))
    }

    @Test
    fun awayForbidsIncomingOutgoingAndNotices() {
        for (item in listOf(Item.Message("08:00", "A", "x", true, ref),
            Item.Message("08:00", "B", "x", false, ref), Item.Notif("n", ref), Item.LedgerLine("a", listOf(), ref))) {
            val items = listOf(beat, item)
            assertEquals("BIND_SCENE_AWAY_HAS_MESSAGE", bind(items, scene).problemsOrEmpty().single().message)
            assertEquals(0..1, bind(items, scene.copy(phone = "in-hand")).getOrNull()!!.single().span)
        }
    }

    @Test
    fun awayRejectsToolsOnlyInsideItsSpanEvenWhenRoutedToAThread() {
        val question = ask.copy(ref = ref.copy(line = 12))
        val items = listOf(beat, ask, question)
        fun resolve(block: SceneBinding) = SceneBinding.bind(
            items, places, listOf(block), mapOf(2 to ThreadId("chat")), setOf(2),
        ) { it.text }
        val failure = resolve(scene).problemsOrEmpty().single()
        assertEquals("BIND_SCENE_AWAY_TOOL", failure.message)
        assertEquals(question.ref, failure.ref)
        assertEquals(mapOf(1 to null), resolve(scene.copy(to = 1)).getOrNull()!!.single().choices)
        assertEquals(ThreadId("chat"), resolve(scene.copy(phone = "in-hand")).getOrNull()!!.single().choices[2])
    }

    @Test
    fun toolAliasAcrossTwoScenesCannotAuthorizeAnAwayQuestion() {
        val shared = ask.copy(ref = ref.copy(line = 9))
        val first = scene.copy(to = 1)
        val second = scene.copy(from = 2, to = 2, phone = "in-hand", heading = "none")
        var headings = 0
        fun resolve(other: Item.Choice) = SceneBinding.bind(
            listOf(beat, shared, other), places, listOf(second, first),
            mapOf(1 to ThreadId("left"), 2 to ThreadId("right")), setOf(2),
        ) {
            headings++
            it.text
        }

        val error = resolve(shared).problemsOrEmpty().singleOrNull()
        assertEquals("BIND_SCENE_AWAY_TOOL", error?.message)
        assertEquals(shared.ref, error?.ref)
        assertEquals(0, headings)
        val runs = resolve(shared.copy()).getOrNull()!!
        assertEquals(ThreadId("left"), runs[0].choices[1])
        assertEquals(ThreadId("right"), runs[1].choices[2])
        assertEquals(1, headings)
    }

    @Test
    fun movingAToolPastAnEventInvalidatesTheOldIndex() {
        val clock = ask.copy(ref = ref.copy(line = 12))
        val speech = scene.copy(from = 0, to = 1)
        for (index in 3..4) {
            val items = listOf(beat, ask) + List(index - 2) { beat } + clock
            val tool = scene.copy(from = index, to = index, heading = "none")
            for (reverse in listOf(false, true)) {
                fun resolve(position: Int, block: SceneBinding = tool) = SceneBinding.bind(
                    items, places, listOf(speech, block).let { if (reverse) it.reversed() else it },
                    emptyMap(), setOf(position),
                ) { it.text }
                val problem = resolve(index).problemsOrEmpty().single()
                assertEquals("BIND_SCENE_AWAY_TOOL", problem.message)
                assertEquals(clock.ref, problem.ref)
                val runs = resolve(index, tool.copy(phone = "in-hand")).getOrNull()!!
                assertEquals(listOf(setOf(1), setOf(index)), runs.map { it.choices.keys })
                for (bad in listOf(index - 1, -1, items.size)) {
                    assertEquals("BIND_SCENE_TOOL_INDEX", resolve(bad).problemsOrEmpty().singleOrNull()?.message)
                }
            }
        }
    }

    @Test
    fun inclusiveOverlapInReversedOrder() {
        val items = listOf(beat, beat, beat)
        val error = bind(items, scene.copy(from = 1), scene.copy(to = 1)).problemsOrEmpty().single()
        assertEquals("BIND_SCENE_OVERLAP", error.message)
        assertEquals(listOf(0..0, 1..2), bind(items, scene.copy(from = 1), scene.copy(to = 0))
            .getOrNull()!!.map { it.span })
    }

    @Test
    fun equalDepthInSiblingBranchesIsNotTheSameBranch() {
        val items = listOf(beat, open, beat, close, open, beat, close, beat)
        assertEquals("BIND_SCENE_BRANCH", bind(items, scene.copy(from = 2, to = 5)).problemsOrEmpty().single().message)
        assertEquals(0..7, bind(items, scene).getOrNull()!!.single().span)
        assertEquals(2..2, bind(items, scene.copy(from = 2, to = 2)).getOrNull()!!.single().span)
    }

    @Test
    fun invalidEndpointsAndUnbalancedBranches() {
        for (block in listOf(scene.copy(from = -1), scene.copy(to = Int.MAX_VALUE), scene.copy(from = 1, to = 0))) {
            assertNull(bind(listOf(beat, beat), block).getOrNull())
        }
        assertNull(bind(listOf(open, beat), scene).getOrNull())
        assertNull(bind(listOf(close, beat), scene).getOrNull())
    }

    @Test
    fun strictPlaceAndHeading() {
        assertEquals("Hall", bind(listOf(ask), scene.copy(heading = "place")).getOrNull()!!.single().title)
        assertNull(bind(listOf(ask), scene.copy(heading = "none")).getOrNull()!!.single().title)
        for (block in listOf(scene, scene.copy(spot = "west"), scene.copy(phone = "other"),
            scene.copy(place = PlaceId("absent")), scene.copy(heading = "literal"), scene.copy(attention = ""))) {
            assertNull(bind(listOf(ask), block).getOrNull())
        }
    }

    @Test
    fun conditionalBeatCannotBecomeSharedHeading() {
        val items = listOf(ask, open, beat, close, beat)
        assertEquals("BIND_SCENE_CONDITIONAL_BEAT", bind(items, scene).problemsOrEmpty().single().message)
        assertEquals("First", bind(items, scene.copy(from = 2, to = 2)).getOrNull()!!.single().title)
    }

    @Test
    fun firstHeadingCannotReplaceTheNextScenesQuestionOrEraseItsTool() {
        val items = mutableListOf<Item>(beat, ask)
        val twin = ask.copy()
        val tools = mutableSetOf(1)
        val routes = mutableMapOf(1 to ThreadId("chat"))
        val first = scene.copy(to = 0)
        val second = scene.copy(from = 1, heading = "none")
        fun resolve(phone: String) = SceneBinding.bind(
            items, places, listOf(second.copy(phone = phone), first), routes, tools,
        ) {
            items[1] = twin
            tools.clear()
            routes.clear()
            it.text
        }

        val last = resolve("in-hand").getOrNull()!!.last()
        assertEquals(false, last.owns(1, twin))
        assertEquals(true, last.owns(1, ask))
        assertEquals(ThreadId("chat"), last.choices[1])
        items[1] = ask
        tools.add(1)
        assertEquals("BIND_SCENE_AWAY_TOOL", resolve("away").problemsOrEmpty().single().message)
    }

    @Test
    fun shiftedThreadRouteCannotSilentlyBecomeSceneLocal() {
        val inserted = beat.copy(ref = ref.copy(line = 8))
        val items = listOf(beat, inserted, ask)
        val chat = ThreadId("chat")
        val error = bind(items, scene, routes = mapOf(1 to chat)).problemsOrEmpty().single()
        assertEquals("BIND_SCENE_THREAD_INDEX", error.message)
        assertEquals(inserted.ref, error.ref)
        assertEquals(mapOf(2 to chat), bind(items, scene, routes = mapOf(2 to chat)).getOrNull()!!.single().choices)
        assertEquals(mapOf(2 to null), bind(items, scene).getOrNull()!!.single().choices)
    }

    @Test
    fun placeHeadingCannotComeFromAnotherDefinitionAtTheSameIndex() {
        val wrong = PlaceDef(PlaceId("yard"), "Yard", spots = listOf(SpotDef("east", "East")))
        fun resolve(place: PlaceDef) = SceneBinding.bind(
            listOf(beat), mapOf(id to place), listOf(scene.copy(heading = "place")), emptyMap(),
        ) { error("place heading must not read beats") }
        assertEquals("Hall", resolve(places.getValue(id)).getOrNull()!!.single().title)
        assertEquals("BIND_PLACE_UNKNOWN", resolve(wrong).problemsOrEmpty().singleOrNull()?.message)
    }
}
