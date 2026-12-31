package studio.script.compiler.bind

import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.model.lettersApart
import studio.script.model.nearestKey

private const val PAIR = 2
private const val OUTSIDE = 0
private const val SHOWN = 8
private val AMOUNT = Regex("""^\d{1,3} of """)

/** An answer is not found because of one thing in it. In `set(pin(P01), contact(anna))` that is anna, and no other word. */
internal tailrec fun TargetScope.culprit(
    raw: String,
    ref: SourceRef,
): String {
    val parts = TargetCall(raw, ref, this, OUTSIDE).parts.map { it.replace(AMOUNT, "") }
    val wrong = parts.find { it != raw && it.substringBefore('(', "") in TargetHeads.all && target(it, ref) == null }
    return if (wrong == null) raw else culprit(wrong, ref)
}

/** What to say of an answer whose form is right while the thing it names is nowhere. Null when the form itself is wrong. */
internal fun TargetScope.namesNothing(
    raw: String,
    ref: SourceRef,
): String? {
    val call = TargetCall(raw, ref, this, OUTSIDE)
    if (!raw.endsWith(')') || call.arg.isEmpty()) return null
    val first = call.parts.first()
    return when (val head = raw.substringBefore('(')) {
        "hotspot" -> nobody("No place in a picture is", call.parts.joinToString(), places())
        "message" -> message(raw, first, ref)
        "phrase" -> phrase(call)
        else -> named(head)?.let { (who, known) -> nobody(who, first, known) }
    }
}

/** The heads that hold one name and nothing else, and every name there is for them. */
private fun TargetScope.named(head: String): Pair<String, List<String>>? =
    when (head) {
        "contact" -> "Nobody in the cast is" to anchors.tree.contacts.map { it.value }
        "thread" -> "No chat is" to chats()
        "app" -> "No app of this phone is" to apps.map { it.value }
        "pin" -> "No paper is" to pins.keys.map { it.value }
        "file" -> "No file is" to papers { true }
        "line" -> "No file with pages is" to papers { it == "doc" }
        "row" -> "No file with rows is" to papers { it == "log" }
        else -> null
    }

private fun nobody(
    who: String,
    name: String,
    known: List<String>,
): String? {
    if (name in known) return null
    val near = nearestKey(name, known)
    val help =
        when {
            near == null -> "There is none here yet."
            lettersApart(name.lowercase(), near.lowercase()) <= name.length / PAIR -> "Did you mean '$near'?"
            else -> "Known here: ${known.take(SHOWN).joinToString()}${if (known.size > SHOWN) " and more" else ""}."
        }
    return "$who called '$name'. $help"
}

private fun TargetScope.chats() =
    anchors.tree.resolved.threads.threads.keys
        .map { it.value }

private fun TargetScope.papers(holds: (String) -> Boolean): List<String> {
    val directory = anchors.directory ?: return listOf("doc", "log").filter(holds).flatMap { file.ids(it) }
    return directory.byId
        .filterValues { holds(it.link.key) }
        .keys
        .map { it.value }
}

private fun BindingFile.ids(kind: String) = blocks(kind).mapNotNull { it["id"] }

private fun TargetScope.places(): List<String> =
    file.blocks("art").flatMap { art ->
        art.strings("assets").flatMap { asset -> art.children("regions").map { "$asset, ${it["id"]}" } }
    } +
        file.blocks("model").flatMap { model ->
            model.children("hotspots").map { "${model["asset"]}, ${it["region"]}" }
        }

/** The chat is there and the words are not, or the chat itself is not. */
private fun TargetScope.message(
    raw: String,
    chat: String,
    ref: SourceRef,
): String? {
    if (anchors.threads(chat).isEmpty()) return nobody("No chat is", chat, chats())
    val problem = anchors.at(raw, ref).problemsOrEmpty().singleOrNull { it.message.lines().size == PAIR }
    return problem?.message?.replace("\n", ": ")?.plus(".")
}

/** The message is there, and what he shall mark in it is not. */
private fun phrase(call: TargetCall): String? {
    if (call.parts.size != PAIR || call.anchored(call.parts.first()) == null) return null
    val words = call.parts.last()
    if (words == words.removeSurrounding("\"")) return "The words to mark stand in straight quotes."
    return "The words $words do not stand in that message, letter by letter and whole."
}

private fun TargetCall.anchored(raw: String): Item.Message? = scope.anchors.at(raw, ref).getOrNull() as? Item.Message
