package studio.script.cli

import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import java.io.IOException

/** Resolve two complete, enrolled snapshots together. No path access or build dispatch. */
internal class DiffSince(
    private val resolve: (String) -> Pair<Revision, Revision>?,
) {
    // The extractor supplies explicit one-to-one matches against this exact baseline.
    data class Text(val previousKey: String? = null, val staleIn: Set<String> = emptySet())

    // Script identity and content evidence are independent of the compiled episode.
    data class Script(val id: String, val version: String)

    data class Episode(val pack: EpisodePack, val keys: Map<String, Text>, val script: Script? = null)

    data class Revision(
        val episodes: List<Episode>,
        val titleKeys: Map<String, Text>,
        val assetBytes: Map<String, Long>,
        val occurrence: Any? = null,
        val tag: String? = null,
    )

    class Projection<T : Any>(
        val tag: String,
        val baseline: T,
        val current: T,
        val changedScripts: List<String>,
        val removedScripts: List<String>,
        val seasonBreak: Boolean,
        val lines: List<String>,
    )

    fun run(args: List<String>, write: (String) -> Unit): Int {
        if (args.size != 2 || args.first() != "--since" || !revision.matches(args.last())) return 2
        val result = read(args.last(), ::report) ?: return 1
        result.lines.forEach(write)
        return 0
    }

    /** The serialized host checks liveness on both sides of this single read. */
    fun <T : Any> project(tag: String, baseline: T, current: T): Projection<T>? {
        if (!scriptId.matches(tag) || baseline === current) return null
        return read(tag) { before, after ->
            require(before.tag == tag && before.occurrence === baseline && after.occurrence === current)
            val base = before.copy(episodes = before.rows())
            val latest = after.copy(episodes = after.rows())
            val old = base.scripts()
            val now = latest.scripts()
            val removed = (old.keys - now.keys).sorted()
            val changed = (old.keys + now.keys).filter { old[it] != now[it] }.sorted()
            val result = report(base, latest)
            require(base.episodes == before.rows() && latest.episodes == after.rows())
            Projection(tag, baseline, current, changed, removed, result.seasonBreak, result.lines)
        }
    }

    private fun Revision.scripts() = episodes.associate { episode ->
        val script = requireNotNull(episode.script)
        require(scriptId.matches(script.id) && script.version.isNotBlank())
        val header = episode.pack.header
        script.id to Triple(header.season.value, header.episode, script.version)
    }.also { require(it.size == episodes.size) }

    // Never let script selection and pack comparison iterate different episode inventories.
    private fun Revision.rows(): List<Episode> = buildList {
        val count = episodes.size
        for (row in episodes) {
            require(size < count)
            add(row)
        }
        require(size == count && episodes.size == count)
    }

    private fun <T> read(name: String, compare: (Revision, Revision) -> T): T? {
        return try {
            val (before, after) = resolve(name) ?: return null
            compare(before, after)
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IOException) {
            null
        } catch (_: ConcurrentModificationException) {
            null
        }
    }

    private class Report(val lines: List<String>, val seasonBreak: Boolean)

    private fun report(before: Revision, after: Revision): Report {
        val title = requireNotNull(before.episodes.firstOrNull()?.pack?.header?.title)
        fun index(input: Revision): Map<Pair<String, Int>, Episode> {
            require(input.episodes.isNotEmpty())
            require(input.assetBytes.all { (id, size) -> token.matches(id) && size >= 0 })
            return input.episodes.associateBy { episode ->
                val header = episode.pack.header
                require(header.title == title && token.matches(header.season.value) && header.episode > 0)
                header.season.value to header.episode
            }.also { require(it.size == input.episodes.size) }
        }
        val old = index(before)
        val now = index(after)
        val order = (old.keys + now.keys).sortedWith(compareBy({ it.first }, { it.second }))
        val notes = mutableListOf<String>()
        val lines = mutableListOf<String>()
        var seasonBreak = false
        for (key in order) {
            val name = "${key.first}/e${key.second}"
            val a = old[key]?.pack
            val b = now[key]?.pack
            // A simultaneous rename of the producer and reader must not hide the old carry.
            val readers = order.filter { it.first == key.first && it.second > key.second }
                .flatMap { listOfNotNull(old[it]?.pack, now[it]?.pack) }
            val kind = Diff.compare(a, b, readers)
            val effect = when {
                kind == DiffKind.BREAKING -> "season break, writer signature required"
                a == null -> "episode added"
                b == null -> "episode removed"
                else -> kind.saveEffect
            }
            val row = "$name ${kind.name} · $effect"
            lines += row
            if (kind != DiffKind.SAME) notes += row
            if (kind == DiffKind.BREAKING) {
                seasonBreak = true
                if (b == null) notes += "$name episode removed"
                val flags = a.flags() - b.flags()
                val pins = a.pins() - b.pins()
                for (reader in readers) {
                    val at = "$name to ${key.first}/e${reader.header.episode}"
                    val reads = reader.ops.filterIsInstance<Op.JumpUnless>().flatMap { it.expr.flags }
                    val proof = reader.interactions.flatMap { ask -> ask.options.flatMap { it.pins } }
                    for (flag in flags.intersect(reads).map { it.value }.sorted()) {
                        require(token.matches(flag))
                        notes += "$at removed flag $flag"
                    }
                    for (pin in pins.intersect(proof).map { it.value }.sorted()) {
                        require(token.matches(pin))
                        notes += "$at removed pin $pin"
                    }
                }
            }
            notes += textChanges(name, old[key]?.keys.orEmpty(), now[key]?.keys.orEmpty())
        }
        notes += textChanges("title", before.titleKeys, after.titleKeys)
        val previousAssets = before.assetBytes.toMap()
        for ((id, size) in after.assetBytes.toSortedMap()) {
            val was = previousAssets[id]
            when {
                was == null -> notes += "asset $id added ($size bytes)"
                size > was -> notes += "asset $id grew from $was to $size bytes"
            }
        }
        lines += "Change notes"
        lines += notes.distinct().ifEmpty { listOf("No changes reported") }.map { "- $it" }
        return Report(lines, seasonBreak)
    }

    private fun EpisodePack?.flags() = this?.interactions.orEmpty().flatMap { it.options }.flatMap { it.flags }.toSet()

    private fun EpisodePack?.pins() = this?.ops.orEmpty().filterIsInstance<Op.Grant>().map { it.pin }.toSet()

    private fun textChanges(
        scope: String,
        old: Map<String, Text>,
        now: Map<String, Text>,
    ): List<String> = buildList {
        require((old.keys + now.keys).all(token::matches))
        // Compare exact key spellings even if an input map uses a different ordering.
        val baseline = old.toMap()
        val current = now.toSortedMap()
        val removed = (baseline.keys - current.keys).toSortedSet()
        for ((key, text) in current) {
            val previous = text.previousKey
            if (previous != null) {
                require(key !in baseline && removed.remove(previous))
                add("$scope text key $previous -> $key")
            } else if (key !in baseline) {
                add("$scope added text key $key")
            }
            val alreadyStale = baseline[previous ?: key]?.staleIn.orEmpty().toSet()
            for (locale in (text.staleIn - alreadyStale).sorted()) {
                require(token.matches(locale))
                add("$scope stale translation $locale $key")
            }
        }
        for (key in removed) add("$scope removed text key $key")
    }

    private val revision = Regex("[A-Za-z0-9][A-Za-z0-9._/~-]*")
    private val scriptId = Regex("[a-z0-9][a-z0-9-]{0,47}")
    private val token = Regex("[A-Za-z0-9_./:#@+-]+")
}
