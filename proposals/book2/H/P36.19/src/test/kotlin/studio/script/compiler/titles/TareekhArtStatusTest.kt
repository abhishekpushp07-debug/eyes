package studio.script.compiler.titles

import org.junit.Test

/** Test-only projection of resolved references, validated outlines and missing-art inventory. */
internal object ArtOwed {
    data class Key(val episode: Int, val id: String)
    enum class Kind { PHOTO, PIN, PAIR, SCAN, BACKDROP, AVATAR, WALLPAPER, COVER }
    enum class Supply { PRESENT, MISSING, PLACEHOLDER }
    data class Use(val key: Key, val kind: Kind, val targets: Set<String> = emptySet())
    data class Role(val pair: String, val earlier: Boolean)
    data class Block(
        val width: Int,
        val height: Int,
        val depth: Boolean,
        val brief: String,
        val outlines: Set<String> = emptySet(),
        val role: Role? = null,
    )

    data class Row(val key: Key, val uses: Set<Kind>, val art: Block, val supply: Supply) {
        fun approved(by: Set<Key>) = supply == Supply.PLACEHOLDER && key in by
        fun blocked(by: Set<Key>) = supply != Supply.PRESENT && !approved(by)
        fun card(release: Boolean): String? {
            if (release || supply != Supply.PLACEHOLDER) return null
            val words = art.brief.splitToSequence(Regex("""[\s\p{Z}]+""")).filter { it.isNotEmpty() }.take(5)
            return "${key.id} ${art.width}:${art.height} ${words.joinToString(" ")}"
        }
    }

    private val safeId = Regex("[a-z0-9]+(?:[-_][a-z0-9]+)*+")
    private val order = compareBy<Key> { it.episode }.thenBy { it.id }

    // Validate all joins before returning anything that could replace an existing report.
    fun resolve(uses: List<Use>, blocks: Map<Key, Block>, ledger: Map<Key, Supply>): List<Row> {
        val groups = uses.groupBy { it.key }
        require(groups.keys.map { it.episode }.toSet() == (1..6).toSet()) { "Incomplete episode inventory" }
        require(groups.keys == ledger.keys) { "Stale or incomplete ledger" }
        val rows = groups.toSortedMap(order).map { (key, refs) ->
            val art = requireNotNull(blocks[key]) { "Missing art block for $key" }
            require(safeId.matches(key.id) && art.width > 0 && art.height > 0) { "Invalid image $key" }
            require(refs.all { art.outlines.containsAll(it.targets) }) { "Missing target for $key" }
            val kinds = refs.mapTo(sortedSetOf()) { it.kind }
            require((Kind.PAIR in kinds) == (art.role != null)) { "Missing or unused pair role for $key" }
            val state = ledger.getValue(key)
            require(state != Supply.PLACEHOLDER || art.brief.isNotBlank()) { "Empty card for $key" }
            Row(key, kinds, art, state)
        }
        val pairs = rows.filter { it.art.role != null }.groupBy { it.key.episode to it.art.role!!.pair }
        for ((pair, members) in pairs) {
            require(safeId.matches(pair.second) && members.size == 2) { "Incomplete pair $pair" }
            val (a, b) = members.map { it.art }
            require(a.role!!.earlier != b.role!!.earlier) { "Duplicate role in $pair" }
            require(a.width.toLong() * b.height == b.width.toLong() * a.height) { "Aspect mismatch in $pair" }
        }
        return rows
    }

    fun markdown(rows: List<Row>): String = buildString {
        appendLine("| Episode | Asset | Uses | Aspect | Depth | Pair |")
        appendLine("| --- | --- | --- | --- | --- | --- |")
        for ((key, uses, art, supply) in rows) {
            if (supply == Supply.PRESENT) continue
            val kinds = uses.joinToString(", ") { it.name.lowercase() }
            val role = art.role?.let { it.pair + if (it.earlier) " earlier" else " later" }.orEmpty()
            val ratio = "${art.width}:${art.height}"
            appendLine("| ${key.episode} | ${key.id} | $kinds | $ratio | ${art.depth} | $role |")
        }
    }
}

internal class TareekhArtStatusTest {
    private val keys = listOf("1a", "1b", "2c", "2d", "3e", "4f", "5g", "6h", "6a").map {
        ArtOwed.Key(it.first().digitToInt(), it.drop(1))
    }
    private val kinds = ArtOwed.Kind.entries.toMutableList().apply { add(3, ArtOwed.Kind.PAIR) }
    private val uses = keys.zip(kinds) { key, kind -> ArtOwed.Use(key, kind) } +
        ArtOwed.Use(keys[2], ArtOwed.Kind.PIN, setOf("r1")) + ArtOwed.Use(keys[0], ArtOwed.Kind.PHOTO)
    private val base = ArtOwed.Block(4, 3, false, "  k1  k2\nk3  k4\tk5 k6")
    private val blocks = keys.associateWith { base } + mapOf(
        keys[2] to base.copy(role = ArtOwed.Role("ab", true), outlines = setOf("r1"), depth = true),
        keys[3] to base.copy(role = ArtOwed.Role("ab", false), width = 8, height = 6),
    )
    private val ledger = keys.associateWith { ArtOwed.Supply.PLACEHOLDER } + mapOf(
        keys[0] to ArtOwed.Supply.PRESENT, keys[4] to ArtOwed.Supply.MISSING,
    )

    @Test fun everyUseResolvesAndOwedMatchesTheIndependentInventory() {
        val rows = ArtOwed.resolve(uses.reversed(), blocks, ledger)
        check(rows.size == 9 && rows.flatMap { it.uses }.toSet() == kinds.toSet())
        val report = ArtOwed.markdown(rows)
        val actual = report.lines().drop(2).filter { it.isNotEmpty() }.map {
            val cells = it.split('|').map(String::trim)
            ArtOwed.Key(cells[1].toInt(), cells[2])
        }
        val owed = ledger.filterValues { it != ArtOwed.Supply.PRESENT }.keys
        check(actual == owed.sortedBy { "${it.episode}/${it.id}" })
        check("| 2 | c | pin, pair | 4:3 | true | ab earlier |" in report && "k1" !in report)
        check(report == ArtOwed.markdown(ArtOwed.resolve(uses, blocks, ledger)))
    }

    @Test fun developmentOnlyCardsAndScopedApprovals() {
        val rows = ArtOwed.resolve(uses, blocks, ledger)
        check(rows.mapNotNull { it.card(false) }.size == 7)
        check(rows.first { it.key == keys[3] }.card(false) == "d 8:6 k1 k2 k3 k4 k5")
        check(rows.all { it.card(true) == null })
        val approvals = setOf(keys[1], keys[0], keys[4])
        check(rows.filter { it.blocked(approvals) }.map { it.key }.toSet() == keys.drop(2).toSet())
    }

    @Test fun incompleteOrStaleInventoryAndInvalidBindingsStopTheReport() {
        fun rejects(action: () -> Unit) = check(runCatching(action).exceptionOrNull() is IllegalArgumentException)
        rejects { ArtOwed.resolve(uses, blocks - keys[8], ledger) }
        rejects { ArtOwed.resolve(uses, blocks, ledger - keys[8]) }
        rejects { ArtOwed.resolve(uses, blocks, ledger + (ArtOwed.Key(1, "old") to ArtOwed.Supply.PRESENT)) }
        rejects { ArtOwed.resolve(uses.filter { it.key.episode != 5 }, blocks, ledger - keys[6]) }
        val k = keys[2]
        val a = blocks.getValue(k)
        for (bad in listOf(
            a.copy(width = 0), a.copy(height = Int.MAX_VALUE), a.copy(outlines = emptySet()),
            a.copy(role = null), a.copy(role = ArtOwed.Role("ab", false)), a.copy(brief = " "),
        )) rejects { ArtOwed.resolve(uses, blocks + (k to bad), ledger) }
    }
}
