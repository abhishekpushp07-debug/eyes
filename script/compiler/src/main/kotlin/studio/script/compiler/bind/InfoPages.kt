package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.compiler.read.TomlSource
import studio.script.model.Cast
import studio.script.model.ir.InfoPage
import studio.script.model.ir.PastMember
import studio.script.model.ir.PinnedEntry
import java.nio.file.Path

private const val INITIAL_REVEAL = 0L
private const val MIDNIGHT = 0
private val rowKey = Regex("[a-z0-9]+(-[a-z0-9]+)*")

/** Read only the info tables. Other binding kinds belong to their own readers. */
internal class InfoPages(
    cast: Cast,
    private val pinDescriptions: Map<PinId, String>,
) {
    private val contacts = cast.contacts.mapTo(mutableSetOf()) { it.id }
    private val threads = cast.threads.mapTo(mutableSetOf()) { it.id }

    fun read(file: Path): Outcome<Map<ThreadId, InfoPage>> =
        TomlSource.read(file).flatMap { source ->
            val name = file.fileName.toString()
            if ("info" !in source.keys) return@flatMap Outcome.Ok(emptyMap())
            val tables =
                source.data["info"] as? JsonArray
                    ?: return@flatMap Outcome.Err(listOf(invalid(SourceRef(name, source.line("info")))))
            val pages = mutableMapOf<ThreadId, InfoPage>()
            val issues = mutableListOf<Problem>()
            tables.forEachIndexed { index, raw ->
                val ref = SourceRef(name, source.line("info[$index]"))
                val page = (raw as? JsonObject)?.let(::decode)
                if (page == null || page.thread in pages) {
                    issues.add(invalid(ref))
                } else {
                    pages[page.thread] = page
                    verifyPins(page, issues, ref)
                }
            }
            if (issues.any { it.severity == Severity.ERROR }) Outcome.Err(issues) else Outcome.Ok(pages.toMap(), issues)
        }

    private fun decode(row: JsonObject): InfoPage? {
        val thread = row.thread() ?: return null
        val author = row.contact("createdBy") ?: return null
        val at = row.stamp("createdOn") ?: return null
        val reveal = row.revealSequence() ?: return null
        val pinned = row.rows("pinnedEntries", ::pinnedEntry) ?: return null
        val members = row.rows("pastMembers", ::pastMember) ?: return null
        if (!uniqueKeys(pinned, members)) return null
        val description = if ("description" in row) row.text("description") ?: return null else ""
        return InfoPage(thread, author, at, description, pinned, members, reveal)
    }

    private fun JsonObject.revealSequence(): Long? {
        val start = this["visibleFrom"] ?: return INITIAL_REVEAL
        return (start as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull?.takeIf { it >= INITIAL_REVEAL }
    }

    private fun uniqueKeys(
        pinned: List<PinnedEntry>,
        members: List<PastMember>,
    ): Boolean {
        val keys = mutableSetOf("created", "description")
        return pinned.all { keys.add(it.row) } && members.all { keys.add(it.row) }
    }

    private fun pinnedEntry(row: JsonObject): PinnedEntry? {
        val id = row.address() ?: return null
        val text = row.text("text")?.takeIf { it.isNotBlank() } ?: return null
        if ("pin" !in row) return PinnedEntry(id, text)
        val pin = PinId.of(row.text("pin") ?: return null).getOrNull() ?: return null
        return PinnedEntry(id, text, pin)
    }

    private fun pastMember(row: JsonObject): PastMember? {
        val id = row.address() ?: return null
        val member = row.contact("member") ?: return null
        val added = row.stamp("added") ?: return null
        val removed = row.stamp("removed") ?: return null
        return if (removed >= added) PastMember(id, member, added, removed) else null
    }

    private fun verifyPins(
        page: InfoPage,
        issues: MutableList<Problem>,
        ref: SourceRef,
    ) {
        for (entry in page.pinnedEntries) {
            val id = entry.pin ?: continue
            val expected = pinDescriptions[id]
            if (expected == null) {
                issues.add(Problem(ProblemCode.SEMANTIC_PIN_UNDEFINED, Severity.ERROR, "Unknown info pin", ref))
            } else if (entry.text != expected) {
                issues.add(
                    Problem(ProblemCode.BIND_INFO_PIN_MISMATCH, Severity.WARNING, "Check the repeated pin text", ref),
                )
            }
        }
    }

    private fun invalid(ref: SourceRef): Problem =
        Problem(
            ProblemCode.PARSE_VALUE_INVALID,
            Severity.ERROR,
            "Check info thread, creator, dates and unique row keys",
            ref,
        )

    private fun JsonObject.thread(): ThreadId? = text("thread")?.let(::ThreadId)?.takeIf { it in threads }

    private fun JsonObject.contact(key: String): ContactId? = text(key)?.let(::ContactId)?.takeIf { it in contacts }
}

private fun JsonObject.address(): String? = text("row")?.takeIf { rowKey.matches(it) && !it.startsWith("event-") }

private fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonObject.stamp(key: String): StoryInstant? {
    val raw = text(key)?.trim() ?: return null
    val date = StoryDate.parse(raw.substringBefore(" · ")).getOrNull() ?: return null
    val clock =
        if (" · " in raw) {
            StoryClock.parse(raw.substringAfter(" · ")).getOrNull() ?: return null
        } else {
            StoryClock(MIDNIGHT)
        }
    return StoryInstant(date, clock)
}

private fun <T> JsonObject.rows(
    key: String,
    parse: (JsonObject) -> T?,
): List<T>? {
    if (key !in this) return emptyList()
    val array = get(key) as? JsonArray ?: return null
    return array.map { raw -> parse(raw as? JsonObject ?: return null) ?: return null }
}
