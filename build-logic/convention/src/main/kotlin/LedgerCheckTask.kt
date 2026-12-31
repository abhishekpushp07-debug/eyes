import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.testing.Test
import org.gradle.work.DisableCachingByDefault
import org.w3c.dom.Element
import java.io.File
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

class StudioLedgerPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.tasks.register("ledgerCheck", LedgerCheckTask::class.java) {
            group = "verification"
            description = "Verify completed pockets against dependencies and actual JUnit XML."
            root.set(project.layout.projectDirectory)
            ledgers.from(root.file("docs/ledger.csv"))
            ledgers.from(project.fileTree("docs/book3/ledger") { include("*.csv") })
            indexes.from(project.fileTree("docs") { include("book*/pockets.json") })
            marks.set(root.file("docs/book3/marks.csv"))
            reports.from(project.fileTree("build-logic/convention/build/test-results") { include("**/TEST-*.xml") })
            project.subprojects.forEach { module ->
                mustRunAfter(module.tasks.withType(Test::class.java))
                reports.from(module.fileTree(module.layout.buildDirectory.dir("test-results")).matching {
                    include("**/TEST-*.xml")
                })
            }
        }
    }
}

@DisableCachingByDefault(because = "Ledger verification has no generated output")
abstract class LedgerCheckTask : DefaultTask() {
    @get:Internal
    abstract val root: DirectoryProperty

    /** docs/ledger.csv, and one file for each crew of Book 3, named after the crew. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val ledgers: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val indexes: ConfigurableFileCollection

    /** What a row may say. tools/book3/handoff.py reads the same file, so a new mark is known to both or to none. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val marks: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val reports: ConfigurableFileCollection

    /** False where only a part of the tests ran: then the rows and what they stand on are checked, not the reports. */
    @get:Input
    abstract val evidence: Property<Boolean>

    init {
        evidence.convention(true)
    }

    @TaskAction
    fun verify() {
        val problems = sortedSetOf<String>()
        val definitions = indexes.files.map(::pockets).fold(emptyMap<String, Pocket>()) { all, book -> all + book }
        val marks = readMarks(marks.get().asFile)
        val rows = joinedRows(ledgers.files, marks.keys, problems)
        unconfirmed(rows).forEach { logger.warn(it) }
        val results = if (evidence.get()) testEvidence(reports.files, root.get().asFile) else null
        for ((id, status) in rows) {
            val pocket = definitions[id]
            if (pocket == null) {
                problems.add("$id is not in pockets.json")
                continue
            }
            problems += pocket.contradictions(id, status, marks)
            if (status != "done") continue
            for (dependency in pocket.dependencies) {
                val ground = rows[dependency] ?: "missing"
                if (marks[ground]?.ground != true) problems.add("$id needs $dependency, which is $ground")
            }
            if (results != null) problems += pocket.unproven(id, results)
        }
        if (problems.isNotEmpty()) throw GradleException(problems.joinToString("\n"))
        logger.lifecycle("Ledger verified: ${rows.size} rows")
    }
}

private const val LAST_OF_BOOK_1 = "25"
private val firstMarks = setOf("done", "pending-device", "blocked", "waiting")
private val columnsOfMarks = listOf("mark", "check", "ground", "needs")

/** [check] is the kind of check that the mark leaves open. On a mark that is [ground] a done pocket may stand. */
private class Mark(val check: String, val ground: Boolean)

private fun readMarks(file: File): Map<String, Mark> {
    val rows = readCsv(file.readText())
    require(rows.first() == columnsOfMarks) { "${file.name} must start with ${columnsOfMarks.joinToString(",")}" }
    val marks = mutableMapOf<String, Mark>()
    for (fields in rows.drop(1)) {
        val mark = fields.first()
        require(fields.size == columnsOfMarks.size && fields[2] in listOf("yes", "no")) {
            "${file.name}: $mark needs four fields, and yes or no in the third"
        }
        require(marks.put(mark, Mark(fields[1], fields[2] == "yes")) == null) { "${file.name}: $mark stands there twice" }
    }
    return marks
}

// What a done pocket may stand on: code that is confirmed, with something open that does not stop the next one.
// pending-device   its tests ran, a phone has to confirm them
// pending-live     its tests ran against the fake, an account or a server is missing
// pending-story    the machine ran on a practice title, only the content is missing
// pending-build    whatever a check of the done pocket ran through did compile, and the rest stays marked open
// Blocked, waiting, open and missing pockets have nothing to stand on. On `built` nothing is done either: nobody but its
// builder has seen it hold (decision 23 of docs/book3/DECISIONS.md). On `back` somebody has seen that it does not.

// docs/book3/CREWS.md: the phase and the crew whose ledger holds it. Books 1 and 2 share docs/ledger.csv.
private val crews =
    (
        "51 s01, 52 s02, 53 s03, 54 s04, 55 s01, 56 s04, 57 s05, 58 s06, 59 s07, 60 s05, 61 s03, 62 s08, 63 s09, " +
            "64 s10, 65 s11, 66 s06, 67 s12, 68 s13, 69 s13, 70 s14, 71 s14, 72 s15, 73 s15, 74 s12, 75 s11"
    ).split(", ").associate { it.substringBefore(' ') to it.substringAfter(' ') }

/** With more `built` pockets than this a crew stops building and checks: decision 16 of docs/book3/DECISIONS.md. */
internal const val MOST_BUILT = 5

internal fun unconfirmed(rows: Map<String, String>): List<String> =
    rows.filterValues { it == "built" }.keys.mapNotNull { crews[it.phase()] }.groupingBy { it }.eachCount()
        .filterValues { it > MOST_BUILT }
        .map { (crew, built) -> "$crew.csv holds $built built, more than $MOST_BUILT: stop building and check" }

private fun String.phase(): String = removePrefix("P").substringBefore('.')

private data class Pocket(
    val head: String,
    // Where its tests may lie. Empty when the head names no module, as in `titles`: then they may lie anywhere.
    val modules: Set<String>,
    val dependencies: List<String>,
    val tests: List<String>,
    val kinds: Set<Any?>,
)

/** What a row says and its order does not bear out. The orders of Book 1 are older than these two rules. */
private fun Pocket.contradictions(id: String, status: String, marks: Map<String, Mark>): List<String> {
    if (id.phase() <= LAST_OF_BOOK_1) return emptyList()
    val open = marks.getValue(status).check
    return buildList {
        if (open.isNotEmpty() && open !in kinds) add("$id is $status, but no check of it is [$open]")
        // Nobody here can run these. What they would show is still unknown, however well the rest holds (decision 152).
        if (status == "done") {
            marks.filterValues { it.check in kinds }.forEach { (mark, it) -> add("$id is done with a check [${it.check}]: write $mark") }
        }
        val tested = kinds.filter { it == "JVM" || it == "SIM" }
        if (status == "done" && tested.isNotEmpty() && tests.isEmpty()) {
            add("$id is done, but its order names no test for $tested")
        }
    }
}

private fun Pocket.unproven(id: String, results: Map<String, List<Evidence>>): List<String> =
    tests.mapNotNull { test ->
        val runs = results[test].orEmpty().filter { modules.isEmpty() || it.module in modules }
        when {
            runs.any { it.failed } -> "$id: $test failed"
            runs.none { it.ran } -> "$id: missing JUnit result for $test in $head"
            else -> null
        }
    }

private fun pockets(index: File): Map<String, Pocket> {
    val entries = JsonSlurper().parse(index, "UTF-8") as List<*>
    return entries.associate { item ->
        val fields = item as Map<*, *>
        fun list(key: String) = (fields[key] as? List<*>).orEmpty()
        fun strings(key: String) = list(key).map { it as String }
        // `## P66.20 [STORY] ...`: what the heading waits for is open, whatever kinds its checks are (decision 175).
        val kinds = list("checks").map { (it as Map<*, *>)["kind"] }.toSet() + fields["tier"]
        val head = fields["module"] as String
        val modules = modules(head, strings("files"))
        fields["id"] as String to Pocket(head, modules, strings("deps"), strings("tests"), kinds)
    }
}

/** A head may name several modules, `:engine :surfaces`. The files of the pocket name the rest. */
private fun modules(head: String, files: List<String>): Set<String> {
    val named = head.split(' ', ',').filter { it.startsWith(':') || it == "build-logic" }
    if (named.isEmpty()) return emptySet()
    return (named + files.filter { "/src/" in it }.map { it.substringBefore("/src/") }).map(::modulePath).toSet()
}

/** `:engine` for `:engine`, `:engine:` and `engine`, and one name for the build inside build-logic. */
private fun modulePath(text: String): String {
    val path = ":" + text.replace('/', ':').trim(':')
    return if (path.startsWith(":build-logic")) ":build-logic" else path
}

private fun joinedRows(ledgers: Set<File>, marks: Set<String>, problems: MutableSet<String>): Map<String, String> {
    val rows = mutableMapOf<String, String>()
    val holders = mutableMapOf<String, String>()
    for (file in ledgers.sorted()) {
        for ((id, status) in ledgerRows(file, marks)) {
            val home = (crews[id.phase()] ?: "ledger") + ".csv"
            if (file.name != home) problems.add("$id belongs in $home, not in ${file.name}")
            holders.put(id, file.name)?.let { problems.add("$id is in $it and in ${file.name}") }
            rows[id] = status
        }
    }
    return rows
}

private fun ledgerRows(file: File, later: Set<String>): Map<String, String> {
    val columns = listOf("id", "status", "commit", "date", "checks", "notes")
    val records = readCsv(file.readText())
    require(records.firstOrNull() == columns) { "${file.name} must start with ${columns.joinToString(",")}" }
    val rows = mutableMapOf<String, String>()
    for (fields in records.drop(1)) {
        val id = fields.first()
        require(fields.size == columns.size) { "$id: expected six ledger fields" }
        val status = fields[1]
        val marks = if (id.phase() > LAST_OF_BOOK_1) later else firstMarks
        require(status != "pending-check" || "built" !in marks) { "$id: pending-check is no mark, write built" }
        require(status in marks) { "$id: invalid ledger status" }
        require(fields[4].isNotBlank()) { "$id: checks may not be empty" }
        require(rows.put(id, status) == null) { "$id: duplicate ledger entry" }
    }
    return rows
}

// Preserve quoted commas, escaped double quotes and embedded newlines in the evidence.
private fun readCsv(text: String): List<List<String>> {
    val input = text.replace("\r\n", "\n").trimEnd('\n') + '\n'
    val records = mutableListOf<List<String>>()
    val row = mutableListOf<String>()
    val field = StringBuilder()
    var quoted = false
    var i = 0
    while (i < input.length) {
        val c = input[i++]
        when {
            c == '"' && quoted && input.getOrNull(i) == '"' -> {
                field.append('"')
                i++
            }
            c == '"' -> quoted = !quoted
            !quoted && (c == ',' || c == '\n') -> {
                row.add(field.toString())
                field.clear()
                if (c == '\n') {
                    records.add(row.toList())
                    row.clear()
                }
            }
            else -> field.append(c)
        }
    }
    require(!quoted) { "Unterminated quoted field in a ledger" }
    return records
}

private data class Evidence(val module: String, val ran: Boolean, val failed: Boolean)

private fun testEvidence(reports: Set<File>, root: File): Map<String, List<Evidence>> {
    val builder = DocumentBuilderFactory.newInstance().apply {
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
        setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
    }.newDocumentBuilder()
    val results = mutableMapOf<String, MutableList<Evidence>>()
    for (report in reports) {
        val path = report.relativeTo(root).invariantSeparatorsPath
        val module = modulePath(path.substringBefore("/build/test-results/"))
        val document = builder.parse(report)
        val cases = document.getElementsByTagName("testcase")
        for (index in 0 until cases.length) {
            val case = cases.item(index) as Element
            val name = case.getAttribute("classname").substringAfterLast('.')
            val ran = case.getElementsByTagName("skipped").length == 0
            val failed = case.getElementsByTagName("failure").length > 0 ||
                case.getElementsByTagName("error").length > 0
            results.getOrPut(name) { mutableListOf() }.add(Evidence(module, ran, failed))
        }
    }
    return results
}
