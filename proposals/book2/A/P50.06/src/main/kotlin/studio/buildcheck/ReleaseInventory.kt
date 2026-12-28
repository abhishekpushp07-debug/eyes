package studio.buildcheck

enum class Delivery { MODULE, ON_DEMAND }

data class Part(val delivery: Delivery, val name: String)
data class Entry(val path: String, val bytes: Long, val classes: List<String> = emptyList())
data class Component(val name: String, val exported: Boolean?)
data class Manifest(val permissions: List<String>, val components: List<Component>)
data class Archive(val part: Part, val entries: List<Entry>, val manifest: Manifest)

private val excluded = setOf(
    "dev", "debug", "fake", "test", "tests", "androidtest", "testfixtures", "fixture", "fixtures",
    "demo", "demonstration", "stress", "rehearsal", "rehearsalstrip", "inspector", "jumplink",
    "sidecar", "sidecars", "brief", "briefs", "owed", "storyboard", "storyboards", "report", "reports"
)
private val resourceMarker = Regex(
    """(?:^|[/.\-_])(?:en-(?:r)?xa|ar-(?:r)?xb|b\+en\+xa|b\+ar\+xb|jump[-_]link)(?:$|[/.\-_])"""
)
private val partName = Regex("[A-Za-z0-9][A-Za-z0-9._-]*")
private val className = Regex("""[A-Za-z_$][A-Za-z0-9_$]*(?:\.[A-Za-z_$][A-Za-z0-9_$]*)*""")

private fun excludedResource(path: String): Boolean {
    val lower = path.lowercase()
    val tokens = if (lower.endsWith(".class")) lower.split('/', '.', '$') else lower.split('/', '.', '-', '_')
    return tokens.any { it in excluded } || resourceMarker.containsMatchIn(lower) ||
        lower.endsWith(".map") || lower.endsWith(".smap")
}

/** Summarize supplied release metadata. The expected parts must come from a separate build plan. */
fun releaseContents(
    expected: Set<Part>,
    archives: List<Archive>,
    permissionLedger: Set<String>,
    allowedExports: Set<String>
): String {
    require(expected.any { it.delivery == Delivery.MODULE }) { "Missing module plan" }
    val seen = mutableSetOf<Part>()
    val rows = archives.map { (part, entries, manifest) ->
        val name = part.name
        require(partName.matches(name) && part in expected) { "Unexpected part $part" }
        require(!excludedResource(name)) { "Excluded part $part" }
        require(seen.add(part)) { "Duplicate part $part" }
        require(entries.isNotEmpty()) { "Empty part $part" }
        val paths = mutableSetOf<String>()
        var size = 0L
        for ((path, bytes, classes) in entries) {
            require(path.split('/').none { it.isBlank() || it == "." || it == ".." } && '\\' !in path) {
                "$name invalid path $path"
            }
            require(paths.add(path)) { "$name duplicate $path" }
            require(bytes in 0..Long.MAX_VALUE - size) { "$name invalid size for $path" }
            size += bytes
            require(!excludedResource(path)) { "$name excluded entry $path" }
            require(!path.endsWith(".dex", ignoreCase = true) || classes.isNotEmpty()) {
                "$name missing class index for $path"
            }
            for (type in classes) {
                require(className.matches(type) && type.lowercase().split('.', '$').none { it in excluded }) {
                    "$name excluded or invalid class $type in $path"
                }
            }
        }
        for (permission in manifest.permissions) {
            require(permission.isNotBlank() && permission in permissionLedger) { "$name unlisted permission $permission" }
        }
        for ((component, exported) in manifest.components) {
            require(className.matches(component) && exported != null) { "$name unresolved component $component" }
            require(!exported || component in allowedExports) { "$name unlisted export $component" }
        }
        val delivery = if (part.delivery == Delivery.MODULE) "Module" else "On-demand pack"
        "| $delivery | `$name` | ${entries.size} | $size |"
    }
    require(seen == expected) { "Missing parts ${expected - seen}" }
    return listOf(
        "| Delivery | Name | Files | Uncompressed bytes |",
        "| --- | --- | ---: | ---: |",
        *rows.sorted().toTypedArray()
    ).joinToString("\n", postfix = "\n")
}
