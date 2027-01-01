// Projection only. The caller owns parsing, module coverage and resolved classpath collection.
internal data class MediaImport(val path: String, val line: Int, val name: String)
internal data class MediaInventory(
    val module: String,
    val imports: List<MediaImport>,
    val direct: Set<String>,
    val resolved: Set<String>,
)

private const val video = ":media:video"
private val owners = setOf(":media", video)
private val inputs = setOf(":kernel", ":script:model", ":platform", ":media")
private val viewers = setOf(":app", ":apps:evidence")
private val coordinate = Regex("""[\w.-]+:[\w.-]+""")

/** Sorted failures for the proposed checkMediaBoundary task, using versionless group:name coordinates. */
internal fun checkMediaBoundary(expectedModules: Set<String>, inventories: List<MediaInventory>): List<String> {
    val problems = sortedSetOf<String>()
    val modules = inventories.map { it.module }.toSet()
    for (owner in owners - expectedModules) problems += "$owner missing from enrollment"
    for (missing in expectedModules - modules) problems += "$missing missing media inventory"
    for (extra in modules - expectedModules) problems += "$extra unexpected media inventory"
    if (modules.size != inventories.size) problems += "Repeated module inventory"
    for ((module, imports, direct, resolved) in inventories) {
        for ((path, line, name) in imports) {
            require(path.isNotBlank() && line > 0 && name.isNotBlank())
            val media = name == "androidx.media3" || name.startsWith("androidx.media3.")
            val ui = name == "androidx.media3.ui" || name.startsWith("androidx.media3.ui.")
            if (ui || media && module !in owners) problems += "$path:$line $module cannot import $name"
        }
        for (target in direct) {
            if (target.startsWith(":")) {
                if (target !in expectedModules) problems += "$module -> $target missing from enrollment"
                if (module == video && target !in inputs || target == video && module !in viewers) {
                    problems += "$module -> $target is not allowed"
                }
            } else if (target.startsWith("androidx.media3:") && module !in owners) {
                problems += "$module -> $target is not allowed"
            }
        }
        for (target in direct.filterNot { it.startsWith(":") } + resolved) {
            require(coordinate.matches(target)) { "Expected group:name in $module" }
            if (target == "androidx.media3:media3-ui" || target.startsWith("androidx.media3:media3-ui-")) {
                problems += "$module -> $target includes player UI"
            }
        }
    }
    return problems.toList()
}
