package studio.script.compiler.bind

import studio.kernel.AppId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.film.FilmTargets
import studio.script.compiler.film.WallTargets
import studio.script.compiler.paper.PaperHeads
import studio.script.compiler.resolve.PinRecord
import studio.script.model.ir.Target
import studio.script.model.nearestKey

private const val TOP = 0
private const val MAX_DEPTH = 16
private const val ONE = 1

/** Whoever asks for advice has the line already. */
private val NOWHERE = SourceRef("", ONE)
private const val WITH_ROW = " for a film with its [[film]]"

/** One form of answer: what a writer reads when he misses it, and how it is read. Null for words it cannot use. */
internal class TargetHead(
    val example: String,
    val read: (TargetCall) -> Target?,
    /** What else has to be there, said behind the example. */
    val hint: String = "",
)

/**
 * Every answer a binding can name, by the word before its bracket. A new answer is one entry here, its row in
 * docs/bindings/targets.md, and one function from [TargetCall] to its target in a file of its own.
 */
internal object TargetHeads {
    val all: Map<String, TargetHead> =
        listOf(
            TargetHead("sequence(pin(P01), file(receipt), *)", PhoneTargets::sequence),
            TargetHead("against(arrival, pin(P01))", PhoneTargets::against),
            TargetHead("""message(contact, 06:05, "I found it")""", PhoneTargets::message),
            TargetHead("""text("early")""", PhoneTargets::text),
            TargetHead("hotspot(note-photo, folder)", PhoneTargets::hotspot),
            TargetHead("time(06:00, 06:05)", PhoneTargets::time),
            TargetHead("pin(P01)", PhoneTargets::pin),
            TargetHead("info(contact, notice)", PhoneTargets::info),
            TargetHead("thread(contact)", PhoneTargets::thread),
            TargetHead("app(files)", PhoneTargets::app),
            TargetHead("file(receipt)", PhoneTargets::file),
            TargetHead("line(receipt, 2)", PhoneTargets::line),
            TargetHead("row(calls, 2)", PhoneTargets::row),
            TargetHead("""phrase(message(contact, "I found"), "found it")""", ReadingHeads::phrase),
            TargetHead("set(2 of pin(P01), pin(P02), file(receipt))", ReadingHeads::set),
            TargetHead("nothing()", ReadingHeads::nothing),
            TargetHead("details(file(receipt))", ReadingHeads::details),
            TargetHead("detail(receipt, made)", ReadingHeads::detail),
            TargetHead("control(recorder-stop)", ReadingHeads::control),
            TargetHead("clauses(came, ~alone, left)", ReadingHeads::clauses),
            TargetHead("contact(anna)", ReadingHeads::contact),
            TargetHead("post(beach)", ReadingHeads::post),
            TargetHead("comment(beach-3)", ReadingHeads::comment),
            TargetHead("moment(yard, 12.4)", FilmTargets::moment, WITH_ROW),
            TargetHead("stretch(yard, 12, 15.5)", FilmTargets::stretch, WITH_ROW),
            TargetHead("thing(yard, door)", FilmTargets::thing, WITH_ROW),
            TargetHead("camera(depot-wall, gate)", WallTargets::camera),
            TargetHead("""span("28 Feb 2028, 23.49", "29 Feb 2028, 00.10", anna)""", TimeHeads::span),
            TargetHead("heard(attic, 8.2, 0.5)", SoundTargets::heard),
            TargetHead("side(attic, left)", SoundTargets::side),
            TargetHead("recording(stair)", SoundTargets::recording),
            TargetHead("order(gate: one, yard: two)", FieldTargets::order),
            TargetHead("same(note, letter, 3)", PaperHeads::same),
            TargetHead("apart(note, letter, 3)", PaperHeads::apart),
            TargetHead("paper(pad, number)", PaperHeads::paper),
            TargetHead("spot(storeroom, crate)", PlaceHeads::spot),
            TargetHead("length(storeroom, hatch-a, hatch-b)", PlaceHeads::length),
        ).associateBy { it.example.substringBefore('(') }
}

/** What the season and this episode declare, for a head to look its words up in. */
internal class TargetScope(
    val anchors: Anchors,
    val file: BindingFile,
    val apps: Set<AppId>,
    /** The papers a player can hold here. */
    val pins: Map<PinId, PinRecord> = anchors.tree.pins.upTo(anchors.episode.number),
) {
    fun target(
        raw: String,
        ref: SourceRef,
        depth: Int = TOP,
    ): Target? {
        if (depth > MAX_DEPTH || !raw.endsWith(')')) return null
        val head = TargetHeads.all[raw.substringBefore('(')] ?: return null
        return head.read(TargetCall(raw, ref, this, depth))
    }

    /** What to say about [raw] when it names nothing: the right form, or the nearest word that has one. */
    fun advice(raw: String): String {
        val later = (anchors.tree.pins.pins - pins.keys).entries.find { (id) -> "pin(${id.value})" in raw }
        if (later != null) {
            return "${later.key.value} is first found in episode ${later.value.episode}, nobody can show it here"
        }
        val phones = anchors.threads(raw.removePrefix("thread(").removeSuffix(")"))
        if (phones.size > ONE) return "Several phones have this conversation. Say which: ${phones.joinToString()}"
        val wrong = culprit(raw, NOWHERE)
        val word = wrong.substringBefore('(').trim()
        val head = TargetHeads.all[word]
        if (head != null) {
            val missing = namesNothing(wrong, NOWHERE)?.let { "$it " }.orEmpty()
            return "Unknown or malformed target $raw. ${missing}Such an answer looks like ${head.example}${head.hint}"
        }
        val near = TargetHeads.all[nearestKey(word, TargetHeads.all.keys)]?.example
        return "Unknown or malformed target $raw. The nearest form is $near"
    }
}

/** One written `head(arg)` with the line it stands on. */
internal class TargetCall(
    val raw: String,
    val ref: SourceRef,
    val scope: TargetScope,
    private val depth: Int,
) {
    val arg: String = raw.substringAfter('(').removeSuffix(")").trim()

    /** The arguments between top-level commas. Commas in quotes and inner brackets belong to their argument. */
    val parts: List<String> by lazy { splitArguments(arg) }

    fun nested(raw: String): Target? = scope.target(raw, ref, depth.inc())

    /** All of them, or null as soon as one names nothing. */
    fun nested(raws: List<String>): List<Target>? = raws.mapNotNull(::nested).takeIf { it.size == raws.size }
}

private fun splitArguments(input: String): List<String> {
    var depth = TOP
    var start = input.indices.first
    var quote = false
    val parts = mutableListOf<String>()
    for ((i, c) in input.withIndex()) {
        if (c == '"') quote = !quote
        if (quote) continue
        when (c) {
            '(' -> {
                depth++
            }

            ')' -> {
                depth--
            }

            ',' -> {
                if (depth == TOP) {
                    parts.add(input.substring(start, i).trim())
                    start = i.inc()
                }
            }
        }
    }
    parts.add(input.substring(start).trim())
    return parts
}
