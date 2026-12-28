package studio.script.compiler.report

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import studio.script.model.Skill
import studio.script.model.guidance.Interaction
import studio.script.model.of

data class Site(val episode: Int, val line: Int) : Comparable<Site> {
    override fun compareTo(other: Site) = compareValuesBy(this, other, Site::episode, Site::line)
    override fun toString() = "e$episode L$line"
}

data class Question(
    val site: Site,
    val interaction: Interaction,
    val realtime: Boolean = false,
    val once: Boolean = false
)

data class SkillRow(val first: Site?, val everyRoad: Site?, val uses: List<Int>, val primary: List<Int>)
data class Warning(val code: String, val skill: Skill, val site: Site, val buildsOn: Skill? = null)
data class SkillTable(val rows: Map<Skill, SkillRow>, val warnings: List<Warning>) {
    /** Both outputs are generated files. Writer decisions belong in a separate review record. */
    fun write(build: Path, writer: Path) {
        val columns = listOf("Skill", "First", "Every road") +
            rows.getValue(Skill.Choose).uses.indices.flatMap { listOf("E${it + 1} uses", "E${it + 1} primary") }
        val body = rows.map { (skill, row) ->
            listOf(skill.name, row.first?.toString() ?: "-", row.everyRoad?.toString() ?: "-") +
                row.uses.zip(row.primary).flatMap { (all, main) -> listOf("$all", "$main") }
        }
        val tsv = (listOf(columns) + body).joinToString("\n", postfix = "\n") { it.joinToString("\t") }
        val markdown = buildString {
            appendLine("# Skill table\n")
            appendLine("Each source question counts once per skill. Primary marks its single demonstration.\n")
            for (row in listOf(columns, columns.map { "---" }) + body) {
                appendLine(row.joinToString(" | ", "| ", " |"))
            }
            appendLine("\n## Warnings for review\n")
            if (warnings.isEmpty()) appendLine("None.")
            for (w in warnings) {
                val reason = w.buildsOn?.let { " requires $it by its second use" } ?: ""
                appendLine("- [ ] ${w.code} · ${w.site} · ${w.skill}$reason")
            }
        }
        val machine = build.resolve("skills.tsv").toAbsolutePath().normalize()
        val document = writer.toAbsolutePath().normalize()
        require(machine != document)
        for ((file, text) in listOf(machine to tsv, document to markdown)) {
            Files.createDirectories(file.parent)
            val temp = Files.createTempFile(file.parent, "skills", ".tmp")
            try {
                Files.writeString(temp, text)
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } finally {
                Files.deleteIfExists(temp)
            }
        }
    }
}

/** Roads are complete, forward-only compiler paths. The key skill builds on its prerequisite set. */
fun skillTable(
    episodes: Int,
    roads: List<List<Question>>,
    prerequisites: Map<Skill, Set<Skill>>
): SkillTable {
    require(episodes > 0 && roads.isNotEmpty())
    val questions = sortedMapOf<Site, Question>()
    val skills = mutableMapOf<Site, List<Skill>>()
    val visits = mutableMapOf<Site, Int>()
    val warnings = mutableSetOf<Warning>()
    for (road in roads) {
        val counts = mutableMapOf<Skill, Int>()
        var last = Site(0, 0)
        for (q in road) {
            val at = q.site
            require(at.episode in 1..episodes && at.line > 0 && at > last)
            last = at
            require(questions.getOrPut(at) { q } == q) { "Conflicting question at $at" }
            visits[at] = visits.getOrDefault(at, 0) + 1
            val mapped = skills.getOrPut(at) { Skill.of(q.interaction) }
            for (skill in mapped) counts[skill] = counts.getOrDefault(skill, 0) + 1
            for (skill in mapped) {
                if (counts[skill] == 1) {
                    if (q.realtime || Skill.Deadline in mapped) warnings += Warning("TEACH_FIRST_USE_TIMED", skill, at)
                    if (q.once) warnings += Warning("TEACH_FIRST_USE_ONCE", skill, at)
                }
                if (counts[skill] == 2) for (needed in prerequisites[skill].orEmpty()) {
                    if (needed !in counts) warnings += Warning("TEACH_PREREQUISITE_LATE", skill, at, needed)
                }
            }
        }
    }
    val rows = Skill.entries.associateWith { skill ->
        val sites = questions.keys.filter { skill in skills.getValue(it) }
        val all = MutableList(episodes) { 0 }
        val main = MutableList(episodes) { 0 }
        for (site in sites) {
            all[site.episode - 1]++
            if (skills.getValue(site).first() == skill) main[site.episode - 1]++
        }
        SkillRow(sites.firstOrNull(), sites.firstOrNull { visits[it] == roads.size }, all, main)
    }
    return SkillTable(rows, warnings.sortedWith(compareBy({ it.site }, { it.skill }, { it.code }, { it.buildsOn })))
}
