package check

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import studio.kernel.Outcome
import studio.kernel.PlaceId
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.SceneBinding
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.Resolved
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.PlaceDef

class SceneAnchorsTest {
    private val ref = SourceRef("binding", 7)
    private val msg = Item.Message("08:00", "A", "Note", false, SourceRef("input", 4))
    private val items = listOf(
        Item.Event("Entry", SourceRef("input", 2)),
        Item.Choice("Pick", emptyList(), SourceRef("input", 3)), msg,
        Item.ThreadSwitch("Other", SourceRef("input", 5)),
    )
    private val episode = SeasonEpisode(EpisodeAst(1, "", StoryDate(2025, 1, 1), "", items))
    private val anchors = Anchors(SeasonTree(Resolved(mapOf(msg.ref to Context.InThread(ThreadId("box"))))), episode)
    private val fields = mapOf(
        "from" to """event("Entry")""", "to" to """message(box, 08:00, "No")""", "place" to "room",
        "phone" to "in-hand", "attention" to "free", "heading" to "place",
    )
    private fun decode(data: Map<String, String?>) = SceneBinding.decode(items, data, ref, anchors::at)

    @Test
    fun eventThroughThreadMessageUsesInclusiveOriginalIndices() {
        val scene = decode(fields).getOrNull()!!
        val id = PlaceId("room")
        val runs = SceneBinding.bind(items, mapOf(id to PlaceDef(id, "Room")), listOf(scene), emptyMap()) { null }
        val run = runs.getOrNull()!!.single()
        assertEquals(0..2, run.span)
        assertEquals(setOf(1), run.choices.keys)
        assertEquals("Room", run.title)
        assertEquals(1, decode(fields + ("to" to "Pick")).getOrNull()!!.to)
        assertNull(decode(fields + ("to" to "context-end")).getOrNull()!!.to)
    }

    @Test
    fun missingOrMalformedEndCannotBecomeContextEnd() {
        for (bad in listOf(fields - "to", fields + ("to" to null), fields + ("spot" to ""),
            fields + ("other" to "x"), fields + ("place" to "bad id"), fields + ("from" to "context-end"))) {
            assertNull(decode(bad).getOrNull())
        }
        val failure = decode(fields + ("to" to "Unknown")).problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_ANCHOR_NOT_FOUND, failure.code)
        assertEquals(ref, failure.ref)
    }

    @Test
    fun truncatedOrEmptyCallsNeverResolveByPrefix() {
        for (bad in listOf("event(\"Entry", "event(\"\")", "pin(token", "pin()")) {
            val result = decode(fields + ("from" to bad))
            assertEquals("BIND_SCENE_ANCHOR", result.problemsOrEmpty().single().message)
        }
    }

    @Test
    fun detachedOrRepeatedObjectCannotSelectAnEqualOccurrence() {
        for (source in listOf(items, items + msg)) {
            val result = SceneBinding.decode(source, fields, ref) { _, _ ->
                Outcome.Ok(if (source === items) msg.copy() else msg)
            }
            assertEquals("BIND_SCENE_ANCHOR", result.problemsOrEmpty().single().message)
        }
    }

    @Test
    fun resolvingStartCannotRewriteEndOrDisableAway() {
        val input = (fields + ("phone" to "away")).toMutableMap()
        val scene = SceneBinding.decode(items, input, ref) { value, at ->
            input["to"] = "Pick"
            input["phone"] = "in-hand"
            anchors.at(value, at)
        }.getOrNull()!!
        assertEquals(2, scene.to)
        assertEquals("away", scene.phone)
        val id = PlaceId("room")
        val result = SceneBinding.bind(items, mapOf(id to PlaceDef(id, "Room")), listOf(scene), emptyMap()) { null }
        assertEquals("BIND_SCENE_AWAY_HAS_MESSAGE", result.problemsOrEmpty().single().message)
    }

    @Test
    fun insertedItemCannotShiftResolvedIndices() {
        val source = items.toMutableList()
        val scene = SceneBinding.decode(source, fields, ref) { value, at ->
            if (source.size == items.size) source.add(0, msg.copy())
            anchors.at(value, at)
        }
        assertEquals("BIND_SCENE_ANCHOR", scene.problemsOrEmpty().single().message)
    }
}
