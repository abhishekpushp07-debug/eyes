package studio.script.compiler.bind

import java.util.IdentityHashMap
import studio.kernel.Outcome
import studio.kernel.PlaceId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.model.PlaceDef

/** Anchors have resolved to original AST indices. A null end means context-end only. */
internal data class SceneBinding(
    val from: Int,
    val to: Int?,
    val place: PlaceId,
    val spot: String?,
    val phone: String,
    val attention: String,
    val heading: String,
    val ref: SourceRef,
    private val startNode: Item? = null,
    private val endNode: Item? = null,
    private val fixedItems: List<FixedItem>? = null,
) {
    // A read-only List can still share a mutable backing list with the parser.
    class Question(private val node: Item.Choice) {
        private class Row(private val option: Option) {
            private val pins = option.pins.toList()
            private val tokens = option.tokens.toList()
            // Reuse the AST's flag derivation. The original row may predate an in-place token edit.
            private val flags = option.copy(tokens = tokens).flags

            fun matches(current: Option): Boolean =
                current === option && current.pins == pins && current.tokens == tokens &&
                    current.flags == flags
        }

        private val order = node.options.map(::Row)

        fun unchanged(): Boolean = matches(node)

        fun matches(current: Item.Choice): Boolean =
            node === current && order.size == current.options.size &&
                order.indices.all { order[it].matches(current.options[it]) }
    }

    // Only the resolved explicit span is retained. Context-end follows the live episode.
    class FixedItem(private val item: Item, private val question: Question?) {
        fun matches(current: Item?): Boolean = current === item && question?.unchanged() != false
    }

    data class Run(
        val binding: SceneBinding,
        val span: IntRange,
        val title: String?,
        // A present key with null destination routes that choice to this scene.
        val choices: Map<Int, ThreadId?>,
        private val questions: Map<Int, Question>,
    ) {
        fun owns(index: Int, question: Item.Choice): Boolean = questions[index]?.matches(question) == true
    }

    companion object {
        private val required = setOf("from", "to", "place", "phone", "attention", "heading")
        private val allowed = required + "spot"

        // Anchors.at uses startsWith, so an empty prefix would select any sole message in scope.
        private val emptyMessage = Regex("""message\(\s*[^,]+,\s*(?:\d{1,2}[.:]\d\d,\s*)?""\s*\)""")

        /** Pass the same episode's original items and Anchors::at. Never match by data-class equality. */
        fun decode(
            items: List<Item>,
            fields: Map<String, String?>,
            ref: SourceRef,
            resolve: (String, SourceRef) -> Outcome<Item>,
        ): Outcome<SceneBinding> {
            // Resolver callbacks must not change validated settings or retarget an index.
            val data = fields.toMap()
            val source = items.toList()
            if (!data.keys.containsAll(required) || data.any { (k, v) -> k !in allowed || v.isNullOrBlank() }) {
                return fail(ref, "BIND_SCENE_FIELDS")
            }
            val place = PlaceId.of(data.getValue("place")!!).getOrNull() ?: return fail(ref, "BIND_SCENE_PLACE")
            fun endpoint(value: String): Outcome<Int> {
                if (value == "context-end") return fail(ref, "BIND_SCENE_RANGE")
                // Anchors.at strips optional suffixes. Do not let truncated calls bind a prefix.
                if (emptyMessage.matches(value) ||
                    value.startsWith("event(\"") && (!value.endsWith("\")") || value.length <= 9) ||
                    value.startsWith("pin(") && (!value.endsWith(")") || value.length <= 5)
                ) {
                    return fail(ref, "BIND_SCENE_ANCHOR")
                }
                return resolve(value, ref).flatMap { item ->
                    val index = source.indexOfFirst { it === item }
                    if (index < 0 || index != source.indexOfLast { it === item }) {
                        fail(ref, "BIND_SCENE_ANCHOR")
                    } else {
                        Outcome.Ok(index)
                    }
                }
            }
            // Resolution can change the backing option list without replacing the AST node.
            val questions = if (data["to"] == "context-end") null else source.map {
                (it as? Item.Choice)?.let(::Question)
            }
            return endpoint(data.getValue("from")!!).flatMap { start ->
                val to = data.getValue("to")!!
                val end = if (to == "context-end") Outcome.Ok(null) else endpoint(to)
                end.flatMap finish@{ last ->
                    if (!sameItems(items, source)) {
                        return@finish fail(ref, "BIND_SCENE_ANCHOR")
                    }
                    val fixed = questions?.let { snapshot ->
                        (start..last!!).map { index ->
                            val question = snapshot[index]
                            if (question?.unchanged() == false) return@finish fail(ref, "BIND_SCENE_ANCHOR")
                            FixedItem(source[index], question)
                        }
                    }
                    Outcome.Ok(SceneBinding(
                        start, last, place, data["spot"], data.getValue("phone")!!,
                        data.getValue("attention")!!, data.getValue("heading")!!, ref,
                        source[start], last?.let(source::get), fixed,
                    ))
                }
            }
        }

        private fun sameItems(items: List<Item>, source: List<Item>): Boolean {
            if (items.size != source.size) return false
            val current = items.iterator()
            return source.all { current.next() === it }
        }

        fun bind(
            items: List<Item>,
            places: Map<PlaceId, PlaceDef>,
            scenes: List<SceneBinding>,
            threads: Map<Int, ThreadId>,
            toolChoices: Set<Int> = emptySet(),
            firstBeat: (Item.Event) -> String?,
        ): Outcome<List<Run>> {
            // A heading callback can change the inputs of a later scene.
            val source = items.toList()
            val routes = threads.toMap()
            val tools = toolChoices.toSet()
            // A reused tool node cannot establish an independent, phone-free occurrence.
            val toolNodes = IdentityHashMap<Item, Boolean>()
            for (index in tools) source.getOrNull(index)?.let { toolNodes[it] = true }
            val definitions = places.toMap()
            val original = mutableMapOf<Int, Question>()
            val stack = ArrayDeque<Int>()
            val boundary = IntArray(source.size + 1) { -1 }
            for ((i, item) in source.withIndex()) {
                when (item) {
                    is Item.Choice -> original[i] = Question(item)
                    is Item.BranchOpen -> stack.addLast(i)
                    is Item.BranchClose -> if (stack.removeLastOrNull() == null) {
                        return fail(item.ref, "BIND_SCENE_BRANCH")
                    }
                    else -> Unit
                }
                boundary[i + 1] = stack.lastOrNull() ?: -1
            }
            if (stack.isNotEmpty()) return fail(source[stack.last()].ref, "BIND_SCENE_BRANCH")

            val result = mutableListOf<Run>()
            val ordered = scenes.sortedBy { it.from }
            if (ordered.isNotEmpty()) {
                // Decode requires a unique occurrence. An edit can repeat the node without moving it.
                val endpoints = IdentityHashMap<Item, SourceRef>()
                for (scene in ordered) {
                    scene.startNode?.let { endpoints[it] = scene.ref }
                    scene.endNode?.let { endpoints[it] = scene.ref }
                }
                if (endpoints.isNotEmpty()) {
                    val seen = IdentityHashMap<Item, Boolean>()
                    for (item in source) {
                        val ref = endpoints[item] ?: continue
                        if (seen.put(item, true) != null) return fail(ref, "BIND_SCENE_ANCHOR")
                    }
                }
                // A later edit can leave valid indices pointing at different items.
                for (scene in ordered) {
                    if (scene.startNode == null) continue
                    if (source.getOrNull(scene.from) !== scene.startNode ||
                        scene.to?.let(source::getOrNull) !== scene.endNode
                    ) {
                        return fail(scene.ref, "BIND_SCENE_ANCHOR")
                    }
                    val fixed = scene.fixedItems ?: continue
                    for ((offset, expected) in fixed.withIndex()) {
                        if (!expected.matches(source.getOrNull(scene.from + offset))) {
                            return fail(scene.ref, "BIND_SCENE_ANCHOR")
                        }
                    }
                }
                // A stale offset can otherwise silently move a tool onto an event.
                val invalid = tools.asSequence().filter { source.getOrNull(it) !is Item.Choice }.minOrNull()
                if (invalid != null) {
                    return fail(source.getOrNull(invalid)?.ref ?: ordered.first().ref, "BIND_SCENE_TOOL_INDEX")
                }
                // Losing a thread route would silently turn its question into a scene choice.
                val stale = routes.keys.asSequence().filter { source.getOrNull(it) !is Item.Choice }.minOrNull()
                if (stale != null) {
                    return fail(source.getOrNull(stale)?.ref ?: ordered.first().ref, "BIND_SCENE_THREAD_INDEX")
                }
            }
            for (scene in ordered) {
                val start = scene.from
                val ref = scene.ref
                if (start !in source.indices) return fail(ref, "BIND_SCENE_RANGE")
                val end = scene.to ?: ((start until source.size).firstOrNull {
                    source[it] is Item.ThreadSwitch
                } ?: source.size) - 1
                if (end !in start until source.size) return fail(ref, "BIND_SCENE_RANGE")
                if (boundary[start] != boundary[end + 1]) return fail(ref, "BIND_SCENE_BRANCH")
                if (start <= (result.lastOrNull()?.span?.last ?: -1)) return fail(ref, "BIND_SCENE_OVERLAP")
                val place = definitions[scene.place]
                if (place == null || place.id != scene.place) return fail(ref, "BIND_PLACE_UNKNOWN")
                if (scene.spot != null && place.spots.none { it.id == scene.spot }) {
                    return fail(ref, "BIND_SCENE_SPOT")
                }
                if (scene.phone !in setOf("away", "in-hand") || scene.attention !in setOf("follow", "free")) {
                    return fail(ref, "BIND_SCENE_MODE")
                }

                val span = start..end
                val choices = buildMap<Int, ThreadId?> {
                    for (i in span) {
                        when (source[i]) {
                            is Item.Message, is Item.Notif, is Item.LedgerLine -> if (scene.phone == "away") {
                                return fail(ref, "BIND_SCENE_AWAY_HAS_MESSAGE")
                            }
                            is Item.Choice -> {
                                if (scene.phone == "away" && toolNodes.containsKey(source[i])) {
                                    return fail(source[i].ref, "BIND_SCENE_AWAY_TOOL")
                                }
                                if (scene.startNode != null && !original.getValue(i).unchanged()) {
                                    return fail(ref, "BIND_SCENE_ANCHOR")
                                }
                                put(i, routes[i])
                            }
                            else -> Unit
                        }
                    }
                }
                val questions = buildMap {
                    for (index in choices.keys) put(index, original.getValue(index))
                }
                val title = when (scene.heading) {
                    "place" -> place.name
                    "none" -> null
                    "first-beat" -> span.firstNotNullOfOrNull { index ->
                        val beat = (source[index] as? Item.Event)?.let(firstBeat)
                        if (beat != null && boundary[index] != boundary[start]) {
                            return fail(ref, "BIND_SCENE_CONDITIONAL_BEAT")
                        }
                        beat
                    }
                        ?.takeIf { it.isNotBlank() } ?: return fail(ref, "BIND_SCENE_BEAT")
                    else -> return fail(ref, "BIND_SCENE_HEADING")
                }
                result.add(Run(scene, span, title, choices, questions))
            }
            // Context-end follows live items up to bind entry. No heading may retarget a decoded run.
            val decoded = ordered.firstOrNull { it.startNode != null }
            if (decoded != null && !sameItems(items, source)) return fail(decoded.ref, "BIND_SCENE_ANCHOR")
            for (run in result) {
                if (run.binding.startNode != null && run.choices.keys.any { !original.getValue(it).unchanged() }) {
                    return fail(run.binding.ref, "BIND_SCENE_ANCHOR")
                }
            }
            return Outcome.Ok(buildList { addAll(result) })
        }

        private fun fail(ref: SourceRef, code: String) =
            Outcome.Err(listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, code, ref)))
    }
}
