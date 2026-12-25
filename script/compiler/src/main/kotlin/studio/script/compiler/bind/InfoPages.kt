package studio.script.compiler.bind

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
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.Cast
import studio.script.model.ir.InfoPage
import studio.script.model.ir.MemberDatePrecision
import studio.script.model.ir.PastMember
import studio.script.model.ir.PinnedEntry
import java.nio.file.Path
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

private const val INITIAL_REVEAL = 0L
private const val MIDNIGHT = 0
private val longMonths =
    Month.entries.associate {
        it.getDisplayName(TextStyle.FULL, Locale.ENGLISH) to it.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    }
private val rowKey = Regex("[a-z0-9]+(-[a-z0-9]+)*")
private val typedKeys = setOf("createdBy", "createdOn", "description", "visibleFrom", "pinnedEntries", "pastMembers")

internal data class InfoStamp(
    val at: StoryInstant,
    val dated: Boolean,
)

/** The block retains names for legacy members until the title cast is available. */
internal data class MemberStamp(
    val row: String,
    val speaker: String,
    val byName: Boolean,
    val added: InfoStamp,
    val removed: InfoStamp,
)

internal data class InfoLayout(
    val creator: ContactId,
    val created: InfoStamp,
    val pinned: List<PinnedEntry>,
    val members: List<MemberStamp>,
    val visibleFrom: Long,
) {
    fun rows(description: String?): Set<String> =
        buildSet {
            add("created")
            if (!description.isNullOrBlank()) add("description")
            pinned.forEach { add(it.row) }
            members.forEach { add(it.row) }
        }
}

/** Only explicit typed metadata opts in. Legacy documents may contain just an undated removal clock. */
internal fun BindingBlock.typedInfo(): Boolean =
    data.keys.any { it in typedKeys } || children("members").any { it["added"] != null || it["row"] != null }

internal fun BindingBlock.infoLayout(): InfoLayout? {
    val creator = this["createdBy"] ?: return null
    if (this["thread"].isNullOrBlank() || conflictingForms()) return null
    val at = (this["createdOn"] ?: this["created"])?.stamp(legacy = "created" in data) ?: return null
    val pinned = pins() ?: return null
    val previous = past() ?: return null
    if (!uniqueRows(pinned, previous)) return null
    val start = this["visibleFrom"]?.toLongOrNull() ?: INITIAL_REVEAL
    return InfoLayout(ContactId(creator), at, pinned, previous, start)
}

private fun uniqueRows(
    pins: List<PinnedEntry>,
    members: List<MemberStamp>,
): Boolean {
    val seen = mutableSetOf("created", "description")
    return pins.all { seen.add(it.row) } && members.all { seen.add(it.row) }
}

private fun BindingBlock.conflictingForms(): Boolean =
    ("createdOn" in data && "created" in data) ||
        ("pinnedEntries" in data && "pinned" in data) ||
        ("pastMembers" in data && "members" in data)

private fun BindingBlock.pins(): List<PinnedEntry>? {
    if ("pinned" in data) {
        return strings("pinned").mapIndexed { index, text -> PinnedEntry("pinned-${index.inc()}", text) }
    }
    return children("pinnedEntries").map { child ->
        val row = child.address() ?: return null
        val text = child["text"] ?: return null
        val pin = child["pin"]?.let { PinId.of(it).getOrNull() ?: return null }
        PinnedEntry(row, text, pin)
    }
}

private fun BindingBlock.past(): List<MemberStamp>? {
    val legacy = "members" in data
    return children(if (legacy) "members" else "pastMembers").mapIndexed { index, child ->
        val fallback = if (legacy) "member-${index.inc()}" else null
        val row = child.address(fallback) ?: return null
        val speaker = child[if (legacy) "name" else "member"] ?: return null
        val added = child["added"]?.stamp(legacy) ?: return null
        val removed = child["removed"]?.stamp(legacy) ?: return null
        if (removed.at < added.at) return null
        MemberStamp(row, speaker, legacy, added, removed)
    }
}

private fun BindingBlock.address(fallback: String? = null): String? =
    (this["row"] ?: fallback)?.takeIf { rowKey.matches(it) && !it.startsWith("event-") }

private fun String.stamp(legacy: Boolean): InfoStamp? {
    val raw = trim()
    val day = raw.substringBefore(" · ")
    val month = day.substringAfter(' ').substringBefore(' ')
    val short = if (legacy) longMonths[month] else null
    val date =
        StoryDate.parse(if (short == null) day else day.replace(" $month ", " $short ")).getOrNull() ?: return null
    val dated = " · " !in raw
    val clock =
        if (dated) {
            StoryClock(MIDNIGHT)
        } else {
            StoryClock.parse(raw.substringAfter(" · ")).getOrNull() ?: return null
        }
    return InfoStamp(StoryInstant(date, clock), dated)
}

/** Project validated document blocks. Each episode owns its own thread map and diagnostics. */
internal class InfoPages(
    private val cast: Cast,
    private val pinDescriptions: Map<PinId, String>,
    private val threads: Set<ThreadId> = cast.threads.mapTo(mutableSetOf()) { it.id },
) {
    private val contacts = cast.contacts.mapTo(mutableSetOf()) { it.id }

    fun read(file: Path): Outcome<Map<ThreadId, InfoPage>> =
        BindingFile.infoBlocks(file).flatMap { blocks ->
            project(blocks.map { DocBinding("info", it["thread"].orEmpty(), it) })
        }

    private fun project(documents: List<DocBinding>): Outcome<Map<ThreadId, InfoPage>> {
        val pages = mutableMapOf<ThreadId, InfoPage>()
        val issues = mutableListOf<Problem>()
        val seen = mutableSetOf<String>()
        for (document in documents) {
            val ref = document.block.ref
            val page = resolve(document)
            when {
                !document.validInfo(threads) -> {
                    issues.add(invalid(ref, "Check info thread, dates and unique row keys"))
                }

                !seen.add(document.id) -> {
                    issues.add(document.duplicateIssue())
                }

                document.info == null -> {
                    continue
                }

                page == null -> {
                    issues.add(invalid(ref, "Check the info creator and previous members against the cast"))
                }

                else -> {
                    pages[page.thread] = page
                    verifyPins(page, issues, ref)
                }
            }
        }
        if (issues.any { it.severity == Severity.ERROR }) return Outcome.Err(issues)
        return Outcome.Ok(pages.toMap(), issues)
    }

    private fun resolve(document: DocBinding): InfoPage? {
        val layout = document.info ?: return null
        val thread = ThreadId(document.id)
        if (layout.creator !in contacts) return null
        val previous =
            layout.members.map { entry ->
                val id = if (entry.byName) cast.resolve(entry.speaker)?.id else ContactId(entry.speaker)
                if (id == null || id !in contacts) return null
                PastMember(
                    entry.row,
                    id,
                    entry.added.at,
                    entry.removed.at,
                    MemberDatePrecision(added = entry.added.dated, removed = entry.removed.dated),
                )
            }
        return InfoPage(
            thread,
            layout.creator,
            layout.created.at,
            document.block["description"].orEmpty(),
            layout.pinned,
            previous,
            layout.visibleFrom,
            layout.created.dated,
        )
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

    companion object {
        /** Only authored rows can be referenced before the director reveals future membership events. */
        fun rows(block: BindingBlock): Set<String> = block.infoLayout()?.rows(block["description"]).orEmpty()

        fun forEpisode(
            cast: Cast,
            tree: SeasonTree,
            episode: SeasonEpisode,
        ): Outcome<Map<ThreadId, InfoPage>> {
            val documents =
                episode.bindings.overrides.documents
                    .filter { it.kind == "info" }
            if (documents.isEmpty()) return Outcome.Ok(emptyMap())
            val pins = tree.pins.pins.mapValues { (_, record) -> record.pin.description }
            val resolved = tree.resolved.threads.threads.keys
            return InfoPages(cast, pins, resolved).project(documents)
        }
    }
}
