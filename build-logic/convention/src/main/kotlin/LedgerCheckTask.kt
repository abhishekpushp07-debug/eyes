import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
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
            ledger.set(root.file("docs/ledger.csv"))
            index.set(root.file("docs/book1/pockets.json"))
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

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val ledger: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val index: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val reports: ConfigurableFileCollection

    @TaskAction
    fun verify() {
        val definitions = pockets(index.get().asFile)
        val rows = ledgerRows(ledger.get().asFile)
        val evidence = testEvidence(reports.files, root.get().asFile)
        val problems = sortedSetOf<String>()
        for ((id, status) in rows) {
            val pocket = definitions[id]
            if (pocket == null) {
                problems.add("$id is not in pockets.json")
                continue
            }
            if (status != "done") continue
            for (dependency in pocket.dependencies) {
                if (rows[dependency] !in setOf("done", "pending-device")) {
                    problems.add("$id needs $dependency to be done or pending-device")
                }
            }
            for (test in pocket.tests) {
                val results = evidence[test].orEmpty().filter {
                    !pocket.module.startsWith(':') || it.module == pocket.module
                }
                when {
                    results.any { it.failed } -> problems.add("$id: $test failed")
                    results.none { it.ran } -> problems.add("$id: missing JUnit result for $test in ${pocket.module}")
                }
            }
        }
        if (problems.isNotEmpty()) throw GradleException(problems.joinToString("\n"))
        logger.lifecycle("Ledger verified: ${rows.size} rows")
    }
}

private data class Pocket(val module: String, val dependencies: List<String>, val tests: List<String>)

private fun pockets(index: File): Map<String, Pocket> {
    val entries = JsonSlurper().parse(index, "UTF-8") as List<*>
    return entries.associate { item ->
        val fields = item as Map<*, *>
        fun strings(key: String) = (fields[key] as List<*>).map { it as String }
        fields["id"] as String to Pocket(fields["module"] as String, strings("deps"), strings("tests"))
    }
}

private fun ledgerRows(file: File): Map<String, String> {
    val columns = listOf("id", "status", "commit", "date", "checks", "notes")
    val records = readCsv(file.readText())
    require(records.firstOrNull() == columns) { "ledger.csv must start with ${columns.joinToString(",")}" }
    val rows = mutableMapOf<String, String>()
    for (fields in records.drop(1)) {
        val id = fields.first()
        require(fields.size == columns.size) { "$id: expected six ledger fields" }
        val status = fields[1]
        require(status in setOf("done", "pending-device", "blocked", "waiting")) { "$id: invalid ledger status" }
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
    require(!quoted) { "Unterminated quoted field in ledger.csv" }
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
        val module = ":" + path.substringBefore("/build/test-results/").replace('/', ':')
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
