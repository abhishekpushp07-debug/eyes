package studio.app.audit

internal object GoldenCensus {
    enum class Theme { LIGHT, DARK }
    enum class AuditKind { LARGE_TEXT, SCRIPT }

    data class Screen(val module: String, val name: String)
    data class Registration(val screen: Screen, val components: Set<String>, val added: Boolean)
    data class Change(val component: String, val revision: Long)
    data class Profile(
        val screen: Screen,
        val scene: String,
        val theme: Theme,
        val fontPercent: Int,
        val language: String
    )
    data class Golden(val id: String, val profile: Profile, val recorded: Long)
    data class Problem(val kind: String, val screen: Screen, val detail: String)
    class Report(rows: List<Problem>, val table: String?) {
        val problems: List<Problem> = java.util.List.copyOf(rows)
        init {
            require(problems.isEmpty() == (table != null))
        }
    }

    // The producer issues a new identity on every change, even at the same numeric revision.
    class Snapshot(val revision: Long)
    data class Source<T>(val snapshot: Snapshot, val rows: T)
    data class Audit(val snapshot: Snapshot, val kind: AuditKind, val screens: Set<Screen>)
    data class Inventory(
        val registry: Source<List<Registration>>,
        val changes: Source<List<Change>>,
        val captures: Source<List<Golden>>,
        val largeText: Audit,
        val script: Audit
    )

    private val moduleName = Regex(""":?[A-Za-z0-9_-]+(?::[A-Za-z0-9_-]+)*""")
    private val languageTag = Regex("[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*")

    fun inspect(expected: Snapshot, input: Inventory): Report {
        val (registry, changes, captures, largeText, script) = input
        val sources = listOf(
            registry.snapshot, changes.snapshot, captures.snapshot, largeText.snapshot, script.snapshot
        )
        require(sources.all { it === expected }) { "Wrong census snapshot" }
        require(largeText.kind == AuditKind.LARGE_TEXT && script.kind == AuditKind.SCRIPT) { "Wrong audit kind" }
        require(expected.revision >= 0 && registry.rows.isNotEmpty()) { "Invalid revision or empty matrix" }

        val problems = mutableListOf<Problem>()
        val changed = mutableMapOf<String, Long>()
        for ((component, revision) in changes.rows) {
            require(component.isNotBlank() && revision in 0..expected.revision) { "Invalid component history" }
            require(changed.put(component, revision) == null) { "Duplicate component history" }
        }
        val screens = mutableMapOf<Screen, Registration>()
        for (entry in registry.rows) {
            val (screen, components) = entry
            require(moduleName.matches(screen.module) && screen.name.isNotBlank()) { "Invalid screen" }
            require(components.isNotEmpty() && components.none { it.isBlank() }) { "Invalid dependencies" }
            if (screens.putIfAbsent(screen, entry) != null) {
                problems.add(Problem("duplicate registration", screen, screen.name))
            }
            for (component in components) {
                if (component !in changed) problems.add(Problem("unknown revision", screen, component))
            }
        }
        val profiles = checkCaptures(captures.rows, screens, expected.revision, changed, problems)
        // A producer's sorted set may compare only screen names and ignore the module.
        val largeScreens = largeText.screens.toHashSet()
        val scriptScreens = script.screens.toHashSet()
        checkCoverage(screens, profiles, largeScreens, scriptScreens, problems)
        return if (problems.isEmpty()) Report(emptyList(), table(screens.values, profiles, largeScreens, scriptScreens))
        else Report(problems, null)
    }

    private fun checkCaptures(
        captures: List<Golden>,
        screens: Map<Screen, Registration>,
        now: Long,
        changed: Map<String, Long>,
        problems: MutableList<Problem>
    ): Set<Profile> {
        val ids = mutableSetOf<String>()
        val profiles = mutableSetOf<Profile>()
        for ((id, profile, recorded) in captures) {
            val screen = profile.screen
            require(id.isNotBlank() && profile.scene.isNotBlank()) { "Empty capture id or scene" }
            require(languageTag.matches(profile.language) && profile.fontPercent > 0) { "Invalid language or scale" }
            val entry = screens[screen]
            if (entry == null) {
                problems.add(Problem("unregistered screen", screen, id))
                continue
            }
            if (!ids.add(id)) problems.add(Problem("reused capture", screen, id))
            if (recorded !in 0..now) {
                problems.add(Problem("invalid recording revision", screen, id))
                continue
            }
            if (!profiles.add(profile)) problems.add(Problem("duplicate profile", screen, id))
            for (component in entry.components) {
                val revision = changed[component] ?: continue
                if (revision > recorded) problems.add(Problem("stale", screen, "$id/$component"))
            }
        }
        return profiles
    }

    private fun checkCoverage(
        screens: Map<Screen, Registration>,
        profiles: Set<Profile>,
        largeText: Set<Screen>,
        script: Set<Screen>,
        problems: MutableList<Problem>
    ) {
        val coverage = profiles.groupBy { it.screen }
        for ((screen, entry) in screens) {
            val present = coverage[screen].orEmpty().map { it.theme }.toSet()
            for (theme in Theme.entries) {
                if (theme !in present) problems.add(Problem("missing theme", screen, theme.name))
            }
            if (entry.added) {
                if (screen !in largeText) problems.add(Problem("missing audit", screen, "large text"))
                if (screen !in script) problems.add(Problem("missing audit", screen, "script"))
            }
        }
        for (screen in (largeText + script) - screens.keys) {
            problems.add(Problem("unregistered audit", screen, screen.name))
        }
    }

    private fun table(
        screens: Collection<Registration>,
        profiles: Set<Profile>,
        largeText: Set<Screen>,
        script: Set<Screen>
    ) = buildString {
        fun counts(values: List<String>) = values.groupingBy { it }.eachCount().toSortedMap()
            .entries.joinToString(", ") { (label, n) -> "$label=$n" }
        val byModule = profiles.groupBy { it.screen.module }
        appendLine("| Module | Screens | Scenes | Goldens | Themes | Font scales | Languages | Large text | Script |")
        appendLine("| --- | ---: | ---: | ---: | --- | --- | --- | ---: | ---: |")
        for ((module, entries) in screens.groupBy { it.screen.module }.toSortedMap()) {
            val captures = byModule.getValue(module)
            val scenes = captures.map { it.screen to it.scene }.distinct().size
            val added = entries.filter { it.added }.map { it.screen }
            fun fraction(audit: Set<Screen>) = if (added.isEmpty()) "n/a"
                else "${added.count { it in audit }}/${added.size}"
            val themes = counts(captures.map { it.theme.name })
            val scales = counts(captures.map { "${it.fontPercent}%" })
            val languages = counts(captures.map { it.language })
            append("| $module | ${entries.size} | $scenes | ${captures.size} | $themes | $scales | $languages |")
            appendLine(" ${fraction(largeText)} | ${fraction(script)} |")
        }
    }
}
