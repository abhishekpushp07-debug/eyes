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
        "titles/_fixtures/branches.tsv" to setOf(":engine"),
        "titles/_fixtures/exprs.txt" to setOf(":kernel"),
        "titles/_fixtures/golden/" to setOf(":kernel", ":script:model", ":engine", ":surfaces", ":app"),
        "titles/_fixtures/mini/assets/models/" to setOf(":render:scene3d", ":apps:evidence", ":app"),
        "titles/_fixtures/split-cases.jsonl" to setOf(":kernel"),
        "titles/_fixtures/valid-thread-id" to setOf(":kernel"),
        "titles/_template/" to setOf(":app"),
        "tools/reference/" to setOf(":script:compiler"),
        "docs/bindings" to setOf(":script:compiler"),
        "docs/book1/pacing-tune.md" to setOf(":engine"),
        "docs/book1/screens/" to setOf(":ui:testkit"),
        "docs/chat-motion.md" to setOf(":apps:chat"),
        "docs/dsl-diagnostics.md" to setOf(":script:compiler", ":script:cli"),
        "docs/engine-api.md" to setOf(":engine"),
        "docs/decisions/ADR-0006" to setOf(":engine"),
    )

// A compiled title. The loose files beside the fixtures belong to one test each and stand above.
private val aTitle = Regex("""titles/(?:_fixtures/)?(?!_|golden/)[^/]+/.+""")
private const val COMPILER = ":script:compiler"

private val dependsOn = Regex("""dependsOn\(([^)]*)\)""")
private val foreignTask = Regex(""""(:[\w:-]+):[\w-]+"|":compileTitles"""")

/** The modules whose products a module reads through a task, not through a dependency: `dependsOn(":a:b:task")`. */
internal fun productsRead(buildFile: String): Set<String> =
    dependsOn.findAll(buildFile).flatMap { foreignTask.findAll(it.groupValues[1]) }
        .map { it.groupValues[1].ifEmpty { COMPILER } }
        .toSet()

/**
 * [modules] maps each module to the modules it depends on, tests included. [products] maps it to those whose products
 * its tests read, compiled titles for instance. [join] is true for a named base commit.
 */
internal fun gateScope(
    files: Collection<String>,
    modules: Map<String, Set<String>>,
    join: Boolean,
    products: Map<String, Set<String>> = emptyMap(),
): GateScope {
    val calm = if (join) quietInAJoin else quiet
    val touched = mutableSetOf<String>()
    for (file in files) {
        val owner = owningModule(file, modules.keys)
        if (owner == null && !calm.matches(file)) return GateScope(modules.keys, wide = file)
        owner?.let { touched += it }
    }
    touched += usersOf(touched, modules)
    // Only the tests of these read something new, so their users are left out. A new title is a new product, too.
    val made = if (join && files.any(aTitle::matches)) touched + COMPILER else touched
    touched += products.filterValues { makers -> makers.any(made::contains) }.keys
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

private fun usersOf(changed: Set<String>, modules: Map<String, Set<String>>): Set<String> {
    val users = changed.toMutableSet()
    do {
        val before = users.size
        modules.forEach { (path, uses) -> if (uses.any(users::contains)) users += path }
    } while (users.size != before)
    return users
}

/** Stages that a join does not repeat: campaigns, budgets and reports over the whole tree, and what did not change. */
internal fun GateScope.leftToTheWholeGate(): Set<String> =
    buildSet {
        addAll(listOf("composeReportCheck", CLOCK_TEST, "koverVerify"))
        // The robot plays the titles again when their text changed, or anything it is made of.
        if (!titles && ":sim" !in modules) addAll(listOf("compileTitles", "simTitles"))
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
