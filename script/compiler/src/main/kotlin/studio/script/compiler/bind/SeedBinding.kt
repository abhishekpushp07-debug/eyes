package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.ResolvedEpisodes
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.Cast
import studio.script.model.ThreadKind
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import java.nio.file.Path

private const val ZERO = 0

/** The lowerer excludes these archive source lines from live delivery and can resolve their anchors by sequence. */
internal data class CompiledSeeds(
    val history: SeedHistory,
    val archives: Map<SourceRef, Long>,
)

private data class EarlierMessage(
    val thread: ThreadId,
    val at: StoryInstant,
    val sender: ContactId,
    val text: String,
    val archive: SourceRef? = null,
)

internal object SeedBinding {
    /** Read the shared title file once and sort all seasons on one stable history timeline. */
    fun compileTitle(
        source: TitleSource,
        seasons: List<SeasonTree>,
    ): Outcome<SeedHistory> =
        collect(source.seeds, source.cast) { reader ->
            for (season in seasons) {
                for (episode in season.episodes.sortedBy { it.number }) {
                    episode.ast?.let { reader.archive(it, season.resolved) }
                }
            }
        }.map { it.history }

    fun compile(
        file: Path?,
        cast: Cast,
        episodes: List<EpisodeAst>,
        resolved: ResolvedEpisodes,
    ): Outcome<CompiledSeeds> =
        collect(file, cast) { reader ->
            episodes.sortedBy { it.number }.forEach { reader.archive(it, resolved) }
        }

    private fun collect(
        file: Path?,
        cast: Cast,
        archives: (SeedReader) -> Unit,
    ): Outcome<CompiledSeeds> {
        val reader = SeedReader(cast)
        if (file != null) {
            when (val source = TomlSource.read(file)) {
                is Outcome.Err -> return source
                is Outcome.Ok -> reader.read(source.value)
            }
        }
        archives(reader)
        return reader.finish()
    }
}

private class SeedReader(
    private val cast: Cast,
) {
    private val declared = cast.threads.associateBy { it.id }
    private val contacts = cast.contacts.associateBy { it.id }
    private val seen = mutableSetOf<ThreadId>()
    private val problems = mutableListOf<Problem>()
    private val messages = mutableListOf<EarlierMessage>()
    private val counts = mutableMapOf<ThreadId, Int>()

    fun read(source: TomlSource) {
        val seeds = source.data["seed"] as? JsonArray
        if (seeds == null || source.keys != setOf("seed")) {
            invalid(source.ref("seed"), "Expected a list of seed tables")
            return
        }
        seeds.forEachIndexed { index, raw ->
            val path = "seed[$index]"
            val row = raw as? JsonObject
            val id = row?.string("thread")?.let { ThreadId.of(it).getOrNull() }
            val thread = declared[id]
            val ref = source.ref("$path.thread")
            when {
                thread == null || row == null -> {
                    invalid(
                        ref,
                        "Declare the seed thread in the cast",
                        ProblemCode.BIND_SEED_THREAD_UNKNOWN,
                    )
                }

                !thread.preexisting -> {
                    invalid(ref, "Only a preexisting thread can have seed messages")
                }

                !seen.add(thread.id) -> {
                    invalid(ref, "Combine the seed tables for this thread")
                }

                else -> {
                    readThread(thread.id, row, source, path)
                }
            }
        }
    }

    private fun readThread(
        id: ThreadId,
        row: JsonObject,
        source: TomlSource,
        path: String,
    ) {
        val count = (row["count"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
        val entries = row["messages"] as? JsonArray
        when {
            row.keys == setOf("thread", "count") && count != null && count > ZERO -> {
                counts[id] = count
            }

            row.keys == setOf("thread", "messages") && !entries.isNullOrEmpty() -> {
                entries.forEachIndexed { index, raw ->
                    val entry = (raw as? JsonObject)?.let { message(id, it) }
                    if (entry == null) {
                        invalid(
                            source.ref("$path.messages[$index]"),
                            "Expected a valid date, time, cast sender and text",
                        )
                    } else {
                        messages.add(entry)
                    }
                }
            }

            else -> {
                invalid(source.ref(path), "Supply either a positive count or a nonempty message list")
            }
        }
    }

    private fun message(
        thread: ThreadId,
        row: JsonObject,
    ): EarlierMessage? {
        if (row.keys != fields) return null
        val date = StoryDate.parse(row.string("date") ?: return null).getOrNull() ?: return null
        val time = StoryClock.parse(row.string("time") ?: return null).getOrNull() ?: return null
        val who = row.string("sender") ?: return null
        val sender = contacts[ContactId(who)] ?: cast.resolve(who) ?: return null
        val text = row.string("text")?.takeIf { it.isNotBlank() } ?: return null
        return EarlierMessage(thread, StoryInstant(date, time), sender.id, text)
    }

    fun archive(
        episode: EpisodeAst,
        resolved: ResolvedEpisodes,
    ) {
        var depth = ZERO
        for (item in episode.items) {
            if (item is Item.BranchOpen) depth++
            if (item is Item.BranchClose) depth--
            if (item !is Item.Message) continue
            val id = (resolved.contexts[item.ref] as? Context.InThread)?.id ?: continue
            if (resolved.threads.threads[id]?.kind != ThreadKind.ARCHIVE) continue
            addArchiveMessage(id, item, resolved, depth != ZERO)
        }
    }

    private fun addArchiveMessage(
        id: ThreadId,
        item: Item.Message,
        resolved: ResolvedEpisodes,
        conditional: Boolean,
    ) {
        val at = resolved.times[item.ref]
        val sender = resolved.speakers[item.ref]?.takeIf { it in contacts }
        if (id !in declared) {
            invalid(item.ref, "Declare the archive thread in the cast", ProblemCode.BIND_SEED_THREAD_UNKNOWN)
            return
        }
        if (conditional || at == null || sender == null || StoryDate.parse(item.time).getOrNull() == null) {
            invalid(item.ref, "Archive history requires an unconditional dated message with a resolved sender")
        } else {
            messages.add(EarlierMessage(id, at, sender, item.text, item.ref))
        }
    }

    fun finish(): Outcome<CompiledSeeds> {
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        val source = mutableMapOf<SourceRef, Long>()
        // Stable sort preserves author order for equal timestamps, including messages dated only to the day.
        val entries =
            messages.sortedBy { it.at }.mapIndexed { index, item ->
                val seq = index.toLong() - messages.size
                item.archive?.let { source[it] = seq }
                SeedEntry(seq, item.thread, item.at, item.sender, item.text)
            }
        return Outcome.Ok(CompiledSeeds(SeedHistory(entries, counts), source.toMap()))
    }

    private fun invalid(
        ref: SourceRef,
        detail: String,
        code: ProblemCode = ProblemCode.BIND_SEED_INVALID,
    ) {
        problems.add(Problem(code, Severity.ERROR, detail, ref))
    }

    private fun TomlSource.ref(key: String): SourceRef = SourceRef("seeds.toml", line(key))

    private fun JsonObject.string(key: String): String? = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

    private companion object {
        val fields = setOf("date", "time", "sender", "text")
    }
}
