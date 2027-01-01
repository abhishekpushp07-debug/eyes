package check

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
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
    fun emptyMessagePrefixCannotSelectTheOnlyMessage() {
        for (anchor in listOf("message(box, \"\")", "message(box, 08:00, \"\")")) {
            val failure = decode(fields + ("to" to anchor)).problemsOrEmpty().single()
            assertEquals("BIND_SCENE_ANCHOR", failure.message)
            assertEquals(ref, failure.ref)
        }
        assertEquals(2, decode(fields + ("to" to "message(box, \"N\")")).getOrNull()!!.to)
    }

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
    fun repeatedEndAfterDecodeCannotShareTheSameAnchor() {
        val scene = decode(fields + ("heading" to "first-beat")).getOrNull()!!
        val id = PlaceId("room")
        var calls = 0
        fun bind(extra: Item) =
            SceneBinding.bind(items + extra, mapOf(id to PlaceDef(id, "Room")), listOf(scene), emptyMap()) {
                calls++
                "Entry"
            }
        assertEquals("BIND_SCENE_ANCHOR", bind(msg).problemsOrEmpty().singleOrNull()?.message)
        assertEquals(0, calls)
        assertEquals(0..2, bind(msg.copy()).getOrNull()!!.single().span)
        assertEquals(1, calls)
    }

    @Test
    fun contextEndCannotReuseItsStartAfterTheSwitch() {
        val scene = decode(fields + ("to" to "context-end")).getOrNull()!!
        val id = PlaceId("room")
        val source = items + items.first()
        val result = SceneBinding.bind(source, mapOf(id to PlaceDef(id, "Room")), listOf(scene), emptyMap()) { null }
        assertEquals("BIND_SCENE_ANCHOR", result.problemsOrEmpty().singleOrNull()?.message)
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

    @Test
    fun insertionAfterDecodeCannotShortenAwayToExcludeTheMessage() {
        val old = decode(fields + ("phone" to "away")).getOrNull()!!
        val shifted = items.toMutableList().apply {
            add(2, Item.Choice("Later", emptyList(), SourceRef("input", 8)))
        }
        val id = PlaceId("room")
        val places = mapOf(id to PlaceDef(id, "Room"))
        fun bind(scene: SceneBinding) =
            SceneBinding.bind(shifted, places, listOf(scene), mapOf(2 to ThreadId("box"))) { null }
        assertEquals("BIND_SCENE_ANCHOR", bind(old).problemsOrEmpty().singleOrNull()?.message)

        val episode = SeasonEpisode(EpisodeAst(1, "", StoryDate(2025, 1, 1), "", shifted))
        val current = Anchors(anchors.tree, episode)
        fun fresh(phone: String) =
            SceneBinding.decode(shifted, fields + ("phone" to phone), ref, current::at).getOrNull()!!
        assertEquals("BIND_SCENE_AWAY_HAS_MESSAGE", bind(fresh("away")).problemsOrEmpty().single().message)
        val run = bind(fresh("in-hand")).getOrNull()!!.single()
        assertEquals(0..3, run.span)
        assertEquals(ThreadId("box"), run.choices[2])
    }

    @Test
    fun contextEndStillRequiresItsOriginalStart() {
        val old = decode(fields + ("to" to "context-end")).getOrNull()!!
        val id = PlaceId("room")
        fun bind(source: List<Item>) =
            SceneBinding.bind(source, mapOf(id to PlaceDef(id, "Room")), listOf(old), emptyMap()) { null }
        assertEquals(0..2, bind(items.toMutableList()).getOrNull()!!.single().span)
        val replacement = items.toMutableList().apply { this[0] = (first() as Item.Event).copy() }
        assertEquals("BIND_SCENE_ANCHOR", bind(replacement).problemsOrEmpty().singleOrNull()?.message)
    }

    @Test
    fun equalInteriorQuestionCannotInheritTheOldThread() {
        val old = decode(fields + ("heading" to "first-beat")).getOrNull()!!
        val source = items.toMutableList()
        source[1] = (items[1] as Item.Choice).copy()
        val place = PlaceId("room")
        var calls = 0
        fun bind(scene: SceneBinding) = SceneBinding.bind(
            source, mapOf(place to PlaceDef(place, "Room")), listOf(scene), mapOf(1 to ThreadId("box")),
        ) { calls++; "Entry" }
        assertEquals("BIND_SCENE_ANCHOR", bind(old).problemsOrEmpty().singleOrNull()?.message)
        assertEquals(0, calls)

        val current = Anchors(anchors.tree, SeasonEpisode(EpisodeAst(1, "", StoryDate(2025, 1, 1), "", source)))
        val fresh = SceneBinding.decode(source, fields, ref, current::at).getOrNull()!!
        val run = bind(fresh).getOrNull()!!.single()
        assertEquals(ThreadId("box"), run.choices[1])
        assertEquals(true, run.owns(1, source[1] as Item.Choice))
    }

    @Test
    fun optionReorderingBeforeBindInvalidatesTheDecodedQuestion() {
        val left = Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "left", "", emptyList(), ref)
        val options = mutableListOf(left, left.copy(label = "right"))
        val source = listOf(items.first(), Item.Choice("Pick", options, ref), msg)
        val episode = SeasonEpisode(EpisodeAst(1, "", StoryDate(2025, 1, 1), "", source))
        val old = SceneBinding.decode(source, fields, ref, Anchors(anchors.tree, episode)::at).getOrNull()!!
        options.reverse()
        val id = PlaceId("room")
        val result = SceneBinding.bind(source, mapOf(id to PlaceDef(id, "Room")), listOf(old), emptyMap()) { null }
        assertEquals("BIND_SCENE_ANCHOR", result.problemsOrEmpty().singleOrNull()?.message)
    }

    @Test
    fun resolverCannotSwapOptionsBeforeTheRangeIsRecorded() {
        val left = Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "left", "", emptyList(), ref)
        val options = mutableListOf(left, left.copy(label = "right"))
        val source = listOf(items.first(), Item.Choice("Pick", options, ref), msg)
        for (endpoint in listOf("from", "to")) {
            val result = SceneBinding.decode(source, fields, ref) { key, at ->
                if (key == fields[endpoint]) options.reverse()
                anchors.at(key, at)
            }
            assertEquals("BIND_SCENE_ANCHOR", result.problemsOrEmpty().singleOrNull()?.message)
        }
    }

    @Test
    fun laterHeadingCannotChangeAnAlreadyBoundQuestion() {
        val left = Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "left", "", emptyList(), ref)
        val options = mutableListOf(left)
        val source = listOf(items.first(), Item.Choice("Pick", options, ref), msg, Item.Event("Next", ref))
        val first = SceneBinding.decode(source, fields, ref, anchors::at).getOrNull()!!
        val id = PlaceId("room")
        val next = SceneBinding(3, 3, id, null, "in-hand", "free", "first-beat", ref)
        fun bind(lookup: (Item.Event) -> String?) = SceneBinding.bind(
            source, mapOf(id to PlaceDef(id, "Room")), listOf(first, next), emptyMap(), firstBeat = lookup,
        )
        assertEquals(2, bind { "Next" }.getOrNull()?.size)
        val changed = bind {
            options[0] = left.copy()
            "Next"
        }
        assertEquals("BIND_SCENE_ANCHOR", changed.problemsOrEmpty().singleOrNull()?.message)
    }

    @Test
    fun contextEndUsesLiveChoicesUntilBindingThenProtectsTheirOrder() {
        val scene = decode(fields + mapOf("to" to "context-end", "heading" to "first-beat")).getOrNull()!!
        val left = Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "left", "", emptyList(), ref)
        val rows = mutableListOf(left, left.copy(label = "right"))
        val current = Item.Choice("Pick", rows, ref)
        val source = listOf(items.first(), current, items.last())
        val id = PlaceId("room")
        fun bind(lookup: (Item.Event) -> String?) = SceneBinding.bind(
            source, mapOf(id to PlaceDef(id, "Room")), listOf(scene), emptyMap(), firstBeat = lookup,
        )

        val run = bind { "Entry" }.getOrNull()!!.single()
        assertEquals(0..1, run.span)
        assertEquals(true, run.owns(1, current))
        val changed = bind {
            rows.reverse()
            "Entry"
        }
        assertEquals("BIND_SCENE_ANCHOR", changed.problemsOrEmpty().singleOrNull()?.message)
    }

    @Test
    fun sameOptionCannotChangeItsPinDuringHeadingLookup() {
        val pins = mutableListOf(PinId("left"))
        val option = Option(OptionKind.PIN, pins, OptionResult.RIGHT, "show", "", emptyList(), ref)
        val question = Item.Choice("Pick", listOf(option), ref)
        val source = listOf(items.first(), question, msg)
        val scene = SceneBinding.decode(source, fields + ("heading" to "first-beat"), ref, anchors::at)
            .getOrNull()!!
        val id = PlaceId("room")
        val changed = SceneBinding.bind(source, mapOf(id to PlaceDef(id, "Room")), listOf(scene), emptyMap()) {
            pins[0] = PinId("right")
            "Entry"
        }
        assertEquals("BIND_SCENE_ANCHOR", changed.problemsOrEmpty().singleOrNull()?.message)
    }

    @Test
    fun tokenEditsRetireOnlyTheOldQuestionSnapshot() {
        val tokens = mutableListOf("FIRST")
        val option = Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "go", "", tokens, ref)
        val question = Item.Choice("Pick", listOf(option), ref)
        val source = listOf(items.first(), question, msg)
        val id = PlaceId("room")
        val scene = SceneBinding.decode(source, fields, ref, anchors::at).getOrNull()!!
        fun bind() = SceneBinding.bind(source, mapOf(id to PlaceDef(id, "Room")), listOf(scene), emptyMap()) { null }
        val run = bind().getOrNull()!!.single()
        assertEquals(true, run.owns(1, question))
        tokens[0] = "SECOND"
        assertEquals(false, run.owns(1, question))
        assertEquals("BIND_SCENE_ANCHOR", bind().problemsOrEmpty().singleOrNull()?.message)
    }

    @Test
    fun redecodingAnEditedOptionCannotReviveStaleFlags() {
        val tokens = mutableListOf("FOUND", "SEEN")
        val row = Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "go", "", tokens, ref)
        fun decodeRow(option: Option) = SceneBinding.decode(
            listOf(items.first(), Item.Choice("Pick", listOf(option), ref), msg), fields, ref, anchors::at,
        )
        tokens.reverse()
        assertEquals("BIND_SCENE_ANCHOR", decodeRow(row).problemsOrEmpty().singleOrNull()?.message)
        assertEquals(true, decodeRow(row.copy()).getOrNull() != null)
    }

    @Test
    fun liveContextRejectsStaleFlagsBeforeLookingUpTheHeading() {
        val scene = decode(fields + mapOf("to" to "context-end", "heading" to "first-beat")).getOrNull()!!
        val tokens = mutableListOf("SEEN")
        val row = Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "go", "", tokens, ref)
        val id = PlaceId("room")
        var lookups = 0
        fun bind(option: Option) = SceneBinding.bind(
            listOf(items.first(), Item.Choice("Pick", listOf(option), ref), items.last()),
            mapOf(id to PlaceDef(id, "Room")), listOf(scene), emptyMap(),
        ) {
            lookups++
            "Entry"
        }
        tokens.add("FOUND")
        assertEquals("BIND_SCENE_ANCHOR", bind(row).problemsOrEmpty().singleOrNull()?.message)
        assertEquals(0, lookups)
        assertEquals("Entry", bind(row.copy()).getOrNull()?.single()?.title)
        assertEquals(1, lookups)
    }

    @Test
    fun headingCannotLeaveADecodedAwaySpanPointingAtAMessage() {
        val source = items.take(2).toMutableList()
        val scene = decode(fields + mapOf("to" to "Pick", "heading" to "first-beat", "phone" to "away"))
            .getOrNull()!!
        val id = PlaceId("room")
        val result = SceneBinding.bind(source, mapOf(id to PlaceDef(id, "Room")), listOf(scene), emptyMap()) {
            source[0] = msg
            it.text
        }
        assertEquals("BIND_SCENE_ANCHOR", result.problemsOrEmpty().singleOrNull()?.message)
    }

    @Test
    fun contextEndCannotLoseItsThreadSwitchDuringHeadingLookup() {
        val source = items.toMutableList()
        val scene = decode(fields + mapOf("to" to "context-end", "heading" to "first-beat")).getOrNull()!!
        val id = PlaceId("room")
        fun bind(remove: Boolean) = SceneBinding.bind(source, mapOf(id to PlaceDef(id, "Room")),
            listOf(scene), emptyMap()) {
            if (remove) source.removeAt(3)
            it.text
        }
        assertEquals(0..2, bind(false).getOrNull()!!.single().span)
        assertEquals("BIND_SCENE_ANCHOR", bind(true).problemsOrEmpty().singleOrNull()?.message)
    }

    @Test
    fun removingPhoneContentRequiresFreshAwayDecoding() {
        val source = mutableListOf(items.first(), msg, Item.Event("Exit", ref))
        val table = fields + mapOf("to" to """event("Exit")""", "phone" to "away", "heading" to "first-beat")
        fun current(): SceneBinding {
            val input = SeasonEpisode(episode.ast!!.copy(items = source))
            return SceneBinding.decode(source, table, ref, Anchors(anchors.tree, input)::at).getOrNull()!!
        }
        val id = PlaceId("room")
        val calls = mutableListOf<String>()
        fun bind(scene: SceneBinding) =
            SceneBinding.bind(source, mapOf(id to PlaceDef(id, "Room")), listOf(scene), emptyMap()) {
                calls.add(it.text)
                it.text
            }
        val old = current()
        assertEquals("BIND_SCENE_AWAY_HAS_MESSAGE", bind(old).problemsOrEmpty().single().message)
        source[1] = Item.Event("Quiet", msg.ref)
        assertEquals("BIND_SCENE_ANCHOR", bind(old).problemsOrEmpty().singleOrNull()?.message)
        assertEquals(emptyList(), calls)
        assertEquals(0..2, bind(current()).getOrNull()!!.single().span)
        assertEquals(listOf("Entry"), calls)
    }

    @Test
    fun swappingInteriorEventsCannotChangeTheFirstNarration() {
        val source = mutableListOf(items.first(), Item.Event("North", ref), Item.Event("South", ref), msg)
        val input = SeasonEpisode(episode.ast!!.copy(items = source))
        val table = fields + ("heading" to "first-beat")
        val scene = SceneBinding.decode(source, table, ref, Anchors(anchors.tree, input)::at).getOrNull()!!
        val id = PlaceId("room")
        fun bind() = SceneBinding.bind(source, mapOf(id to PlaceDef(id, "Room")), listOf(scene), emptyMap()) {
            it.text.takeUnless { text -> text == "Entry" }
        }
        assertEquals("North", bind().getOrNull()!!.single().title)
        java.util.Collections.swap(source, 1, 2)
        assertEquals("BIND_SCENE_ANCHOR", bind().problemsOrEmpty().singleOrNull()?.message)
    }
}
