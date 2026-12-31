package studio.script.cli

import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.time.LocalDate
import java.util.concurrent.CancellationException

/** Read-only. The caller pins the requested occurrence independently of the inventory provider. */
internal class Handoff(private val revision: Revision, private val enroll: (Audience) -> Inputs?) {
    companion object {
        const val signature = "Season break, writer signature required"
    }

    enum class Audience { WRITER, BUILDER }
    enum class Kind(val audience: Audience) {
        WRITING(Audience.WRITER),
        ART(Audience.WRITER),
        VOICE_AND_SOUND(Audience.WRITER),
        TRANSLATION(Audience.WRITER),
        MODELS(Audience.WRITER),
        STORE_TEXTS(Audience.WRITER),
        PACE(Audience.WRITER),
        STORYBOARDS(Audience.WRITER),
        CHANGED_SCRIPTS(Audience.BUILDER),
        ANSWERS(Audience.BUILDER),
        DIFF(Audience.BUILDER),
    }

    data class Tag(val id: String, val revision: Revision)

    class Revision(val lastTag: Tag? = null) {
        var active = true
            private set

        fun retire() {
            active = false
        }
    }

    data class Destination(val checkout: Path, val build: Path, val target: Path, val day: LocalDate) {
        // Compare directory identities across collection. This snapshot never grants permission to write.
        fun inspect(audience: Audience): List<Any> {
            require(target == build.resolve("handoff-${audience.name.lowercase()}-$day.zip"))
            require(!build.startsWith(checkout) && !checkout.startsWith(build))
            val keys = listOf(checkout, build).map { dir ->
                require(dir.fileSystem == FileSystems.getDefault() && dir.isAbsolute && dir == dir.normalize())
                require(dir == dir.toRealPath())
                val attrs = Files.readAttributes(dir, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
                require(attrs.isDirectory)
                requireNotNull(attrs.fileKey())
            }
            require(keys[0] != keys[1] && Files.notExists(target, NOFOLLOW_LINKS))
            return keys
        }
    }

    class Ids(
        val revision: Revision,
        val kind: Kind,
        val values: List<String>,
        val since: Tag? = null,
        val removedScripts: List<String>? = null,
    )
    private data class CheckedIds(val ids: Set<String>, val removed: Set<String>?)
    class Diff(
        val revision: Revision,
        val tag: String,
        val seasonBreak: Boolean,
        val baseline: Revision? = null,
        val changedScripts: Ids? = null,
    )
    class Inventory<T>(val revision: Revision, val rows: List<T>)
    enum class Supply { PRESENT, MISSING, PLACEHOLDER }
    data class Image(val episode: Int, val id: String, val supply: Supply, val scan: Boolean = false)
    data class OwedPaper(val episode: Int, val id: String, val scan: String? = null, val writing: String? = null)

    interface Inputs {
        val revision: Revision
        fun expected(kind: Kind): Ids?
        fun listed(kind: Kind): Ids?
        fun artLedger(): Inventory<Image>?
        fun owedPapers(): Inventory<OwedPaper>?
        fun paperWriting(): Ids?
        fun paperScans(): Ids?
        fun diff(): Diff?
        fun current(): Boolean
    }

    class Index(
        val audience: Audience,
        val lists: Map<Kind, List<String>>,
        val seasonBreak: Boolean?,
        removed: Set<String>?,
    ) {
        val signatureWarning = if (seasonBreak == true) signature else null
        val counts = buildMap { for ((kind, ids) in lists) put(kind, ids.size) }
        // A legacy inventory can identify changes without establishing any current payloads.
        val removedScripts = removed?.let { buildList { addAll(it.sorted()) } }
        val payloadScripts = removed?.let { deleted ->
            buildList { lists.getValue(Kind.CHANGED_SCRIPTS).filterNotTo(this) { it in deleted } }
        }
    }

    fun index(
        args: List<String>,
        destination: Destination? = null,
        witness: (() -> Boolean)? = null,
    ): Index? {
        val audience = when (args) {
            listOf("--to", "writer") -> Audience.WRITER
            listOf("--to", "builder") -> Audience.BUILDER
            else -> return null
        }
        return try {
            val tag = if (audience == Audience.BUILDER) requireNotNull(revision.lastTag) else null
            fun live() = revision.active && tag?.revision?.active != false
            if (!live()) return null
            val directories = destination?.inspect(audience)

            // Check immediately. Even a revision getter could restore a directory changed by the preceding read.
            fun <T> pinned(read: () -> T): T {
                try {
                    val value = read()
                    check(live() && destination?.inspect(audience) == directories)
                    return value
                } catch (failure: Throwable) {
                    // Preserve cancellation and interruption even if the destination also disappeared.
                    revision.retire()
                    throw failure
                }
            }
            val input = pinned { enroll(audience) } ?: return null

            fun stable(valid: Boolean) {
                if (!valid) revision.retire()
                check(valid)
            }

            fun verify() {
                fun matches() = live() && pinned { input.revision } === revision
                stable(matches() && pinned(input::current) && matches() && (witness == null || pinned(witness)))
            }

            fun <T> observed(read: () -> T): T {
                val result = pinned(read)
                verify()
                return result
            }

            // Compare shared lists by identity. Calling provider equals or hashCode would bypass observed.
            val snapshots = mutableListOf<Pair<List<*>, List<*>>>()
            fun <T> collect(rows: List<T>, accept: (T) -> Unit) {
                val saved = snapshots.firstOrNull { it.first === rows }?.second
                val size = observed { rows.size }
                stable(size >= 0 && (saved == null || saved.size == size))
                val copy = if (saved == null) mutableListOf<T>() else null
                val cursor = observed(rows::iterator)
                var count = 0
                while (observed(cursor::hasNext)) {
                    stable(count < size)
                    val item = observed(cursor::next)
                    if (saved != null) stable(saved[count] == item)
                    copy?.add(item)
                    accept(item)
                    count++
                }
                stable(count == size && observed { rows.size } == size)
                if (copy != null) snapshots.add(rows to copy)
            }

            fun idsFor(kind: Kind, batch: Ids?): CheckedIds {
                require(batch != null && batch.revision === revision && batch.kind == kind)
                if (kind == Kind.CHANGED_SCRIPTS) require(batch.since == tag)
                val ids = mutableSetOf<String>()
                val pattern = if (kind == Kind.ART) artToken else token
                collect(batch.values) { id -> require(pattern.matches(id) && ids.add(id)) }
                val removed = batch.removedScripts?.let { rows ->
                    require(kind == Kind.CHANGED_SCRIPTS)
                    val deleted = mutableSetOf<String>()
                    collect(rows) { id -> require(id in ids && deleted.add(id)) }
                    deleted
                }
                return CheckedIds(ids, removed)
            }

            fun checked(kind: Kind, read: () -> Ids?): CheckedIds {
                verify()
                return idsFor(kind, observed(read))
            }

            fun <T> inventory(read: () -> Inventory<T>?): List<T> {
                verify()
                val batch = requireNotNull(observed(read))
                require(batch.revision === revision)
                return batch.rows
            }

            var changes: CheckedIds? = null
            val lists = buildMap {
                for (kind in Kind.entries) {
                    if (kind.audience != audience) continue
                    val expected = checked(kind) { input.expected(kind) }
                    val rows = checked(kind) { input.listed(kind) }
                    require(rows == expected)
                    if (kind == Kind.CHANGED_SCRIPTS) changes = rows
                    put(kind, buildList { addAll(rows.ids.sorted()) })
                }
            }
            val seasonBreak = when (audience) {
                Audience.WRITER -> {
                    val episodes = lists.getValue(Kind.PACE)
                    require(episodes.isNotEmpty() && episodes == lists.getValue(Kind.STORYBOARDS))
                    fun key(episode: Int, id: String): String {
                        require(episode > 0 && "e$episode" in episodes && artToken.matches(id))
                        return "e$episode-$id"
                    }
                    val images = mutableSetOf<String>()
                    val missing = mutableSetOf<String>()
                    val missingScans = mutableSetOf<String>()
                    collect(inventory(input::artLedger)) { image ->
                        val id = key(image.episode, image.id)
                        require(images.add(id))
                        // Release exceptions do not remove placeholders from the writer's list.
                        if (image.supply != Supply.PRESENT) {
                            missing.add(id)
                            if (image.scan) missingScans.add(id)
                        }
                    }
                    require(lists.getValue(Kind.ART) == missing.sorted())

                    val papers = mutableSetOf<String>()
                    val scans = mutableSetOf<String>()
                    val writing = mutableSetOf<String>()
                    collect(inventory(input::owedPapers)) { paper ->
                        require(papers.add(key(paper.episode, paper.id)))
                        require(paper.scan != null || paper.writing != null)
                        // Different papers can reference the same missing scan.
                        if (paper.scan != null) scans.add(key(paper.episode, paper.scan))
                        if (paper.writing != null) require(writing.add(paper.writing))
                    }
                    require(scans == checked(Kind.ART, input::paperScans).ids && missingScans.containsAll(scans))
                    require(writing == checked(Kind.WRITING, input::paperWriting).ids)
                    require(lists.getValue(Kind.WRITING).containsAll(writing))
                    null
                }
                Audience.BUILDER -> {
                    require(tag != null && lists.getValue(Kind.DIFF) == listOf(tag.id))
                    verify()
                    val diff = observed(input::diff) ?: return null
                    require(diff.revision === revision && diff.baseline === tag.revision && diff.tag == tag.id)
                    require(changes == idsFor(Kind.CHANGED_SCRIPTS, diff.changedScripts))
                    diff.seasonBreak
                }
            }
            val index = Index(audience, lists, seasonBreak, changes?.removed)
            // A later producer can change an earlier list through an alias, even at the same size.
            for ((rows, _) in snapshots) collect(rows) {}
            verify()
            index
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
            throw interrupted
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    // Opaque synthetic IDs only. Never interpret an ID as a path.
    private val token = Regex("[a-z0-9][a-z0-9-]{0,47}")
    private val artToken = Regex("[a-z0-9]+(?:[-_][a-z0-9]+)*+")
}
