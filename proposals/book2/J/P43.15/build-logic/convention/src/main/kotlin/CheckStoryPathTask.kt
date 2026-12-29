import java.io.File

/** Run after H's module inventory has been collected. Enforce policy and actual resolved edges independently. */
internal fun checkStoryPath(policy: File, modules: Set<String>, inventory: List<String>) {
    val rules = modulePolicy(policy)
    require(rules.keys == modules && ":services:core" in modules && ":app" in modules)
    val problems = inventoryProblems(rules, inventory).toMutableSet()
    for ((source, targets) in rules) {
        val queue = ArrayDeque(targets.filter { it.startsWith(':') })
        val visited = mutableSetOf<String>()
        while (queue.isNotEmpty()) {
            val target = queue.removeFirst()
            if (!visited.add(target)) continue
            if (target !in modules) problems += "$source -> $target is unknown"
            if (target.startsWith(":services:") && source != ":app" &&
                !(source == ":ui:hub" && target == ":services:core")) {
                problems += "$source reaches $target"
            }
            queue.addAll(rules[target].orEmpty().filter { it.startsWith(':') })
        }
    }
    require(problems.isEmpty()) { problems.sorted().joinToString("\n") }
}
