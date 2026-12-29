import org.gradle.api.Project

/** What a change asks of the fast gate. Modules are Gradle paths. */
internal data class GateScope(
    val modules: Set<String>,
    val titles: Boolean = false,
    val buildLogic: Boolean = false,
    // The rules of ktlint or detekt changed, so they have to hold in every module.
    val rules: Boolean = false,
    // The first changed file that can reach every module. Then the whole gate runs.
    val wide: String? = null,
)

// Outside a module, and still no reason to test the whole tree: guards read these files on every run.
private val quiet = Regex("""(?:docs|titles)/.*""")
private val quietInAJoin =
    Regex(
        """(?:docs|titles|tools|build-logic|\.agents|\.github)/.*|config/.*\.(?:txt|yml)|[^/]*\.md|""" +
            """settings\.gradle\.kts|\.editorconfig|\.gitattributes|\.gitignore""",
    )

private val rules = listOf(".editorconfig", "config/detekt/", "/StudioRules.kt")

// Files that the tests of a module read from outside it. The code of the module is the same, so its users are left out.
private val readers =
    mapOf(
        "titles/" to setOf(":script:compiler", ":script:cli", ":sim"),
        "tools/reference/" to setOf(":script:compiler"),
        "docs/bindings.md" to setOf(":script:compiler"),
        "docs/dsl-diagnostics.md" to setOf(":script:compiler", ":script:cli"),
        "docs/engine-api.md" to setOf(":engine"),
        "docs/decisions/ADR-0006" to setOf(":engine"),
    )

/** [modules] maps each module to the modules it depends on, tests included. [join] is true for a named base commit. */
internal fun gateScope(
    files: Collection<String>,
    modules: Map<String, Set<String>>,
    join: Boolean,
): GateScope {
    val folders = modules.keys.associateBy { it.drop(1).replace(':', '/') + "/" }
    val calm = if (join) quietInAJoin else quiet
    val touched = mutableSetOf<String>()
    for (file in files) {
        // :media:video lies inside :media, so the longest folder owns the file.
        val owner = folders.keys.filter(file::startsWith).maxByOrNull(String::length)
        if (owner == null && !calm.matches(file)) return GateScope(modules.keys, wide = file)
        owner?.let { touched += folders.getValue(it) }
    }
    do {
        val before = touched.size
        modules.forEach { (path, uses) -> if (uses.any(touched::contains)) touched += path }
    } while (touched.size != before)
    if (join) {
        readers.forEach { (path, tests) -> if (files.any { it.startsWith(path) }) touched += tests }
    }
    return GateScope(
        touched intersect modules.keys,
        titles = files.any { it.startsWith("titles/") },
        buildLogic = files.any { it.startsWith("build-logic/") },
        rules = files.any { file -> rules.any { it in file } },
    )
}

/** Stages that a join does not repeat: campaigns, budgets and reports over the whole tree, and what did not change. */
internal fun GateScope.leftToTheWholeGate(): Set<String> =
    buildSet {
        addAll(listOf("composeReportCheck", CLOCK_TEST, "koverVerify"))
        if (!titles) addAll(listOf("compileTitles", "simTitles"))
        if (!buildLogic) add("checkBuildLogic")
    }

/** The names git prints, or null when it refuses, for instance an unknown commit. */
internal fun Project.git(vararg arguments: String): List<String>? {
    val command =
        providers.exec {
            workingDir(rootDir)
            commandLine("git", *arguments)
            isIgnoreExitValue = true
        }
    if (command.result.get().exitValue != 0) return null
    return command.standardOutput.asText
        .get()
        .split('\u0000')
        .filter(String::isNotEmpty)
}
