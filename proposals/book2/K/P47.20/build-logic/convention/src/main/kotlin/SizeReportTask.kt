// Add to the pinned task. Keep bundletool downloads distinct from compressed APK member costs.
internal data class CostOwner(val module: String, val library: String? = null)

internal data class CostShare(val entry: SizeEntry, val owner: CostOwner, val bytes: Long)

internal data class Arm64Trial(
    val abi: String,
    val baseCsv: String,
    val withMediaCsv: String,
    val without3dCsv: String,
    val firstScript: String,
    val entries: List<SizeEntry>,
    val expectedOwners: Set<CostOwner>,
    val storeLibraries: Set<String>,
    val shares: List<CostShare>,
    val removalCsv: Map<String, String>,
)

private val costLabel = Regex("""[A-Za-z0-9_:.+/-]+""")

private fun Arm64Trial.verifyShares() {
    require(entries.isNotEmpty() && entries.distinctBy { it.split to it.name }.size == entries.size)
    require(entries.all { it.bytes >= 0 && it.name.isNotBlank() && it.split.isNotBlank() })
    val title = entries.filter { it.name.startsWith("assets/titles/") }.singleOrNull()
    require(title != null && title.name == firstScript && title.bytes in 1..60_000L) {
        "Expected only the selected first script in the title payload, within 60 KB"
    }
    require(expectedOwners.all { owner ->
        costLabel.matches(owner.module) && (owner.library == null || costLabel.matches(owner.library))
    })
    require(storeLibraries.size == 3 && expectedOwners.mapNotNull { it.library }.containsAll(storeLibraries))
    require(shares.map { it.owner }.toSet() == expectedOwners) { "Incomplete release ownership" }
    require(shares.all { it.bytes >= 0 } && shares.distinctBy { it.entry to it.owner }.size == shares.size)
    val assigned = shares.groupBy { it.entry }
    require(assigned.keys == entries.toSet()) { "Missing or unknown APK member" }
    for ((entry, parts) in assigned) {
        require(parts.totalCost() == entry.bytes) { "Cost mismatch for ${entry.split}/${entry.name}" }
    }
}

private fun List<CostShare>.totalCost(): Long = fold(0L) { total, row -> Math.addExact(total, row.bytes) }

private fun trialBytes(csv: String): Long {
    val lines = csv.trim().lines()
    val columns = lines.first().split(',')
    require(lines.size == 2 && columns.count { it == "MAX" } == 1) { "Missing or ambiguous size measurement" }
    val index = columns.indexOf("MAX")
    require(lines.drop(1).all { line ->
        val fields = line.split(',')
        fields.size == columns.size && (fields[index].toLongOrNull() ?: 0L) > 0
    }) { "Incomplete release measurements" }
    return maximumDownload(csv)
}

internal fun Arm64Trial.sizeReport(): String {
    require(abi == "arm64-v8a")
    val base = trialBytes(baseCsv)
    val media = trialBytes(withMediaCsv) - base
    val stack = base - trialBytes(without3dCsv)
    require(base <= 15_000_000L) { "Arm64 base $base exceeds 15000000 bytes" }
    require(stack in 0..6_500_000L) { "Invalid 3D increase of $stack bytes" }
    require(media >= 0) { "Media comparison smaller than base" }
    verifyShares()
    val savings = removalCsv.map { (name, csv) ->
        val saved = base - trialBytes(csv)
        require(costLabel.matches(name) && saved > 0) { "Invalid removal trial" }
        name to saved
    }.sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
    require(savings.size >= 3) { "Need three measured removal candidates" }
    return buildString {
        appendLine("Arm64 download with first script (bytes) | $base")
        appendLine("Media increase (bytes) | $media")
        appendLine("3D increase (bytes) | $stack")
        appendLine()
        appendLine("| Module including libraries | Compressed APK bytes |")
        appendLine("| --- | ---: |")
        val modules = shares.groupBy { it.owner.module }
        for ((name, rows) in modules.toSortedMap()) appendLine("| $name | ${rows.totalCost()} |")
        appendLine()
        appendLine("| Library within those modules | Compressed APK bytes |")
        appendLine("| --- | ---: |")
        val libraries = shares.filter { it.owner.library != null }.groupBy { checkNotNull(it.owner.library) }
        for ((name, rows) in libraries.toSortedMap()) appendLine("| $name | ${rows.totalCost()} |")
        appendLine()
        appendLine("| Removal trial | Download bytes saved |")
        appendLine("| --- | ---: |")
        for ((name, bytes) in savings.take(3)) appendLine("| $name | $bytes |")
    }
}
