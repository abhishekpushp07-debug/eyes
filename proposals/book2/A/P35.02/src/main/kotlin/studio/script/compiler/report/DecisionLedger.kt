package studio.script.compiler.report

import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.BranchBlocks
import studio.script.compiler.resolve.FlagRegistry
import studio.script.model.MeterDef
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** Compiler only. Each invocation covers the complete parsed title, including unreached branches. */
internal class DecisionLedger private constructor(
    val flags: Map<FlagId, Row>,
    val nearNames: List<Pair<FlagId, FlagId>>,
    val meters: List<MeterTotal>,
    val problems: List<Problem>,
) {
    enum class Kind { LOCAL, CARRIED, PROMISE, ORPHAN }
    data class Setter(val episode: Int, val choiceLine: Int, val line: Int, val option: Int)
    data class Read(val episode: Int, val line: Int, val negated: Boolean)
    data class MeterTotal(val episode: Int, val meter: MeterId, val token: String, val total: Long)

    data class Row(val setters: List<Setter>, val reads: List<Read>) {
        val kind: Kind? = when {
            setters.isEmpty() -> Kind.ORPHAN
            reads.isEmpty() -> Kind.PROMISE
            reads.first().episode < setters.first().episode -> null
            reads.first().episode == setters.first().episode && reads.first().line <= setters.first().line -> null
            reads.last().episode > setters.first().episode -> Kind.CARRIED
            else -> Kind.LOCAL
        }
    }

    companion object {
        fun build(episodes: List<EpisodeAst>, meters: List<MeterDef> = emptyList()): DecisionLedger {
            val ordered = episodes.sortedBy { it.number }
            val registry = FlagRegistry.build(ordered, meters)
            val problems = registry.problems.toMutableList()
            val controls = meters.flatMap { listOf(it.up, it.down) }
            if (controls.distinct().size != controls.size || meters.distinctBy { it.id }.size != meters.size) {
                problems += Problem(ProblemCode.SEMANTIC_DUPLICATE_ID, Severity.ERROR, "Ambiguous meter or token")
            }
            if (ordered.isEmpty() || ordered.withIndex().any { (i, e) -> e.number != i + 1 }) {
                problems += Problem(ProblemCode.SEMANTIC_EPISODE_SEQUENCE, Severity.ERROR, "Expected episodes 1 to N")
            }
            val setters = mutableMapOf<FlagId, MutableList<Setter>>()
            val reads = mutableMapOf<FlagId, MutableList<Read>>()
            val totals = mutableListOf<MeterTotal>()
            for (episode in ordered) {
                problems += BranchBlocks.build(episode, registry).problems
                val counts = mutableMapOf<String, Long>()
                for (item in episode.items) {
                    if (item is Item.Choice) collect(episode.number, item, registry, setters, counts)
                    if (item is Item.BranchOpen) {
                        for ((id, negated) in item.expr.terms.distinct()) {
                            reads.getOrPut(id) { mutableListOf() }.add(Read(episode.number, item.ref.line, negated))
                        }
                    }
                }
                for (meter in meters.sortedBy { it.id.value }) {
                    totals += MeterTotal(episode.number, meter.id, meter.up, counts[meter.up] ?: 0L)
                    totals += MeterTotal(episode.number, meter.id, meter.down, counts[meter.down] ?: 0L)
                }
            }
            val names = (registry.flags.keys + registry.uses.keys).sortedBy { it.value }
            val rows = buildMap {
                for (id in names) {
                    val sites = java.util.List.copyOf(setters[id].orEmpty())
                    put(id, Row(sites, java.util.List.copyOf(reads[id].orEmpty())))
                }
            }
            return DecisionLedger(rows, slips(names), java.util.List.copyOf(totals), java.util.List.copyOf(problems))
        }

        private fun collect(
            episode: Int,
            choice: Item.Choice,
            registry: FlagRegistry,
            setters: MutableMap<FlagId, MutableList<Setter>>,
            counts: MutableMap<String, Long>,
        ) {
            for ((index, option) in choice.options.withIndex()) {
                val site = Setter(episode, choice.ref.line, option.ref.line, index + 1)
                val seen = mutableSetOf<FlagId>()
                for (token in option.tokens) {
                    val control = registry.meters[token]
                    if (control != null) {
                        counts[token] = (counts[token] ?: 0L) + control.delta
                    } else {
                        val id = FlagId(token)
                        if (id in registry.flags && seen.add(id)) setters.getOrPut(id) { mutableListOf() }.add(site)
                    }
                }
            }
        }

        private fun slips(names: List<FlagId>) = buildList {
            for ((index, first) in names.withIndex()) {
                for (j in index + 1 until names.size) {
                    val second = names[j]
                    val a = first.value
                    val b = second.value
                    if (kotlin.math.abs(a.length - b.length) > 1) continue
                    val prefix = a.commonPrefixWith(b).length
                    val suffix = maxOf(a.length, b.length) - prefix - 1
                    if (a.regionMatches(a.length - suffix, b, b.length - suffix, suffix)) add(first to second)
                }
            }
        }
    }

    /** Write only to the private build directory supplied by the compiler task. */
    fun write(build: Path) {
        require(build.fileName?.toString() == "build" && Files.isDirectory(build, NOFOLLOW_LINKS))
        val header = listOf("type", "name", "class", "episode", "line", "choiceLine", "option", "detail", "total")
        val csv = StringBuilder().appendLine(header.joinToString(","))
        val json = StringBuilder("[")
        fun row(vararg values: Any?) {
            csv.appendLine(values.joinToString(",") { value ->
                value?.toString()?.replace("\"", "\"\"")?.let { "\"$it\"" } ?: ""
            })
            if (json.length > 1) json.append(',')
            json.append(header.indices.joinToString(",", "{", "}") { i -> "\"${header[i]}\":${literal(values[i])}" })
        }
        for ((flag, entry) in flags) {
            val kind = entry.kind?.name?.lowercase()
            for (s in entry.setters) row("set", flag, kind, s.episode, s.line, s.choiceLine, s.option, null, null)
            for (r in entry.reads) {
                val detail = if (r.negated) "negated" else "required"
                row("read", flag, kind, r.episode, r.line, null, null, detail, null)
            }
        }
        for ((a, b) in nearNames) row("near", a, null, null, null, null, null, b, null)
        for (m in meters) row("meter", m.meter, null, m.episode, null, null, null, m.token, m.total)
        replace(build, "csv", csv)
        replace(build, "json", json.appendLine("]"))
    }

    private fun literal(value: Any?): String = when (value) {
        null, is Number -> value.toString()
        else -> buildString {
            append('"')
            for (ch in value.toString()) {
                when {
                    ch == '"' || ch == '\\' -> append('\\').append(ch)
                    ch < ' ' || ch.isSurrogate() -> append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                    else -> append(ch)
                }
            }
            append('"')
        }
    }

    private fun replace(build: Path, suffix: String, content: CharSequence) {
        val file = Files.createTempFile(build, ".decision-", ".tmp")
        try {
            Files.writeString(file, content)
            Files.move(file, build.resolve("decision-ledger.$suffix"), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(file)
        }
    }
}
