package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.model.ir.*
import studio.script.model.ir.Annotation

internal class PaperInput(
    private val id: String,
    private val template: String,
    private val pages: List<List<Block>>,
    private val meta: Map<String, String>,
    private val stub: Int,
    private val locations: List<List<SourceRef>>,
    private val ref: SourceRef,
    private val unknownFactRef: SourceRef?,
) {
    fun bind(templates: Map<String, DocBindingV2.Template>): Outcome<Document> =
        when (val result = DocBindingV2.bind(id, template, templates, pages, meta, stub)) {
            is DocBindingV2.Bound -> Outcome.Ok(result.document)
            is DocBindingV2.Error -> {
                val at = locations.getOrNull((result.page ?: 0) - 1)?.getOrNull((result.block ?: 0) - 1)
                val source = if (result.code == "BIND_DOC_META_KEY") unknownFactRef else at
                Outcome.Err(listOf(invalid(source ?: ref, result.code)))
            }
        }
}

private fun JsonElement?.text() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonElement?.integer() = (this as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull

/** TOML stores annotations separately. Restore declaration order before assigning addresses. */
internal fun readPaper(data: JsonObject, ref: SourceRef, line: (String) -> Int): Outcome<PaperInput> {
    fun fail(code: String, at: SourceRef = ref) = Outcome.Err(listOf(invalid(at, code)))
    val allowed = setOf("id", "template", "pin", "block", "annotation", "meta", "stub")
    if (!allowed.containsAll(data.keys)) return fail("BIND_DOC_KEY")
    val id = data["id"].text()?.takeIf { it.isNotBlank() } ?: return fail("BIND_DOC_ID")
    val template = data["template"].text()?.takeIf { it.isNotBlank() } ?: return fail("BIND_DOC_TEMPLATE")
    if ("pin" in data && data["pin"].text().isNullOrBlank()) return fail("BIND_DOC_PIN")
    val stub = if ("stub" in data) data["stub"].integer() ?: return fail("BIND_DOC_PAGES") else 0
    fun factRef(key: String): SourceRef {
        val at = line("meta.$key")
        return if (at >= ref.line) ref.copy(line = at) else ref
    }
    val meta = if ("meta" in data) {
        val facts = data["meta"] as? JsonObject ?: return fail("BIND_DOC_META_KEY")
        facts.mapValues { it.value.text() ?: return fail("BIND_DOC_META_KEY", factRef(it.key)) }
    } else emptyMap()

    val entries = sortedMapOf<Int, Pair<Boolean, JsonObject>>()
    for (key in listOf("block", "annotation")) {
        if (key !in data) continue
        val items = data[key] as? JsonArray ?: return fail("BIND_DOC_BLOCK")
        for ((index, item) in items.withIndex()) {
            if (item !is JsonObject) return fail("BIND_DOC_BLOCK")
            val at = line("$key[$index]")
            if (at <= ref.line || entries.put(at, (key == "annotation") to item) != null) {
                return fail("BIND_DOC_ORDER")
            }
        }
    }
    val pages = mutableListOf<MutableList<Block>>()
    val locations = mutableListOf<MutableList<SourceRef>>()
    for ((at, entry) in entries) {
        val (note, item) = entry
        val here = ref.copy(line = at)
        val page = if ("page" in item) item["page"].integer() else maxOf(1, pages.size)
        if (page == null || page < 1 || page !in pages.size..pages.size + 1) return fail("BIND_DOC_PAGES", here)
        if (page > pages.size) {
            pages.add(mutableListOf())
            locations.add(mutableListOf())
        }
        val kind = if (note) "annotation" else item["kind"].text()
        val keys = mutableSetOf("hand", "ink")
        if (!note) keys.addAll(listOf("kind", "page"))
        val hand = when {
            "hand" !in item -> if (note) Hand.HAND_B else Hand.TYPED
            else -> Hand.entries.find { it.name.lowercase() == item["hand"].text() }
                ?: return fail("BIND_DOC_HAND", here)
        }
        val ink = item["ink"].text()
        if ("ink" in item && ink.isNullOrBlank()) return fail("BIND_DOC_INK", here)
        fun strings(key: String): List<String>? {
            keys.add(key)
            return (item[key] as? JsonArray)?.map { it.text() ?: return null }
        }
        val block = when (kind) {
            "field" -> {
                keys.addAll(listOf("label", "value"))
                val label = item["label"].text()?.takeIf { it.isNotBlank() } ?: return fail("BIND_DOC_FIELD", here)
                Field(label, item["value"].text() ?: return fail("BIND_DOC_FIELD", here), hand, ink)
            }
            "row" -> {
                val cells = strings("cells")
                if (cells.isNullOrEmpty()) return fail("BIND_DOC_ROW_CELLS", here)
                Row(cells, hand, ink)
            }
            "rule" -> Rule(hand, ink)
            else -> {
                val words = strings("words") ?: return fail("BIND_DOC_WORDS", here)
                when (kind) {
                    "heading" -> Heading(words, hand, ink)
                    "para" -> {
                        keys.add("number")
                        val number = item["number"].text()
                        if ("number" in item && number.isNullOrBlank()) return fail("BIND_DOC_NUMBER", here)
                        Para(words, number, hand, ink)
                    }
                    "stamp" -> Stamp(words, hand, ink)
                    "signature" -> Signature(words, hand, ink)
                    "annotation" if note -> Annotation(words, hand, ink)
                    else -> return fail("BIND_DOC_KIND", here)
                }
            }
        }
        if (!keys.containsAll(item.keys)) return fail("BIND_DOC_KEY", here)
        pages.last().add(block)
        locations.last().add(here)
    }
    val unknown = DocBindingV2.unknownFact(meta)?.let(::factRef)
    return Outcome.Ok(PaperInput(id, template, pages, meta, stub, locations, ref, unknown))
}
