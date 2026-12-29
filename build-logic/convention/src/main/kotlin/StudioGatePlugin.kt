import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.logging.Logging
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.testing.Test
import org.gradle.build.event.BuildEventsListenerRegistry
import org.gradle.kotlin.dsl.withType
import org.gradle.tooling.Failure
import org.gradle.tooling.events.FinishEvent
import org.gradle.tooling.events.OperationCompletionListener
import org.gradle.tooling.events.task.TaskFailureResult
import org.gradle.tooling.events.task.TaskFinishEvent
import java.io.File
import javax.inject.Inject
import javax.xml.parsers.DocumentBuilderFactory

class StudioGatePlugin
    @Inject
    constructor(
        private val events: BuildEventsListenerRegistry,
    ) : Plugin<Project> {
        override fun apply(root: Project) {
            root.installComposeCheck()
            root.tasks.register("mountCheck", CheckMountTask::class.java) {
                group = "verification"
                description = "Check that production Kotlin files are referenced outside their own file."
                val checkout =
                    root.fileTree(root.layout.projectDirectory) {
                        exclude(
                            "**/build/**",
                            "**/.git/**",
                            "**/.gradle/**",
                            "**/.kotlin/**",
                            "**/.idea/**",
                            "**/builders/**",
                        )
                    }
                sourceRoot.set(root.layout.projectDirectory)
                allow.set(sourceRoot.file("config/unmounted-allow.txt"))
                sources.from(checkout.matching { include("**/src/main/**/*.kt") })
                wiring.from(
                    checkout.matching {
                        include("**/*.xml", "**/*.kts", "**/META-INF/**")
                        exclude("**/src/test*/**", "**/src/androidTest*/**", "**/src/*Test/**")
                    },
                )
            }
            val requested =
                root.gradle.startParameter.taskNames
                    .map { it.trimStart(':') }
            val fast = requested.singleOrNull() == "gateFast"
            // The keeper of a join names the commit before the merge. The whole gate never reads this.
            val base =
                root.providers
                    .gradleProperty("studio.gate.base")
                    .orNull
                    .takeIf { fast }
            val verifying = requested.any { it == "gate" || it == "gateFast" }
            if (verifying) {
                val service =
                    root.gradle.sharedServices.registerIfAbsent("gateFailure", GateFailure::class.java) {
                        parameters.root.set(root.layout.projectDirectory)
                    }
                events.onTaskCompletion(service)
            }
            val gate = root.tasks.register("gate") { group = "verification" }
            val gateFast = root.tasks.register("gateFast") { group = "verification" }
            root.gradle.projectsEvaluated {
                val modules = root.subprojects.filter { it.plugins.hasPlugin(StudioQualityPlugin::class.java) }
                val change = if (fast) root.change(modules, base) else null
                val scope = modules.filter { change == null || it.path in change.modules }
                if (change != null && !change.rules) {
                    val files = scope.map { it.fileTree("src") { include("**/*.kt", "**/*.kts") } }
                    root.tasks.withType<StudioLintTask>().configureEach { sources.setFrom(files) }
                }
                val joined = change?.takeIf { base != null && it.wide == null }
                val checks = root.orderedChecks(scope, verifying, joined)
                gate.configure { dependsOn(checks) }
                gateFast.configure { dependsOn(checks) }
            }
        }

        private fun Project.buildLogicCheck(): TaskProvider<Task> {
            val tests = gradle.includedBuild("build-logic").task(":convention:test")
            return tasks.register("checkBuildLogic") {
                group = "verification"
                dependsOn(tests)
            }
        }

        private fun Project.orderedChecks(
            modules: List<Project>,
            verifying: Boolean,
            joined: GateScope?,
        ): List<TaskProvider<Task>> {
            val stages = linkedMapOf<String, List<TaskProvider<Task>>>()
            val guards =
                listOf("ktlintCheck", "detekt", "checkModuleGraph", "checkPurity", "checkGenericity")
            for (name in guards) {
                stages[name] = listOf(tasks.named(name))
            }
            if ("checkSecrets" in tasks.names) stages["checkSecrets"] = listOf(tasks.named("checkSecrets"))
            val checkBuildLogic = buildLogicCheck()
            val analysis = stages.getValue("detekt")
            val guard = stages.values.last()
            // Compilation is a prerequisite of tests. Hold it until the source guards
            // have explained invalid imports or edges in terms of the broken rule.
            subprojects.forEach { module ->
                module.tasks.configureEach {
                    if (name == "studioModuleEdges") mustRunAfter(analysis)
                    if (this is Test || name.startsWith("compile")) mustRunAfter(guard)
                    // Android's test task is an aggregate. Gate the actual test workers, too.
                    if (verifying && this is Test && joined?.buildLogic != false) dependsOn(checkBuildLogic)
                }
            }
            // Android unit tests consume the generated asset directory. Compile packs before those tests.
            stages["compileTitles"] =
                if ("compileTitles" in tasks.names) listOf(tasks.named("compileTitles")) else emptyList()
            stages["composeReportCheck"] = listOf(tasks.named("composeReportCheck"))
            stages["apiCheck"] = modules.filter { "apiCheck" in it.tasks.names }.map { it.tasks.named("apiCheck") }
            stages["checkBuildLogic"] = listOf(checkBuildLogic)
            stages["test"] = modules.filter { "test" in it.tasks.names }.map { it.tasks.named("test") }
            stages[CLOCK_TEST] = clockTests(modules, verifying)
            for (name in listOf("verifyShots", "koverVerify")) {
                stages[name] = modules.filter { name in it.tasks.names }.map { it.tasks.named(name) }
            }
            val screenshots = stages.getValue("verifyShots").ifEmpty { stages.getValue(CLOCK_TEST) }
            modules.forEach { module ->
                module.tasks.matching { it.name == "koverCachedVerify" }.configureEach { mustRunAfter(screenshots) }
            }
            for (name in listOf("ledgerCheck", "simTitles")) {
                stages[name] = if (name in tasks.names) listOf(tasks.named(name)) else emptyList()
            }

            // Keep this strict check last, including the separately requested release check on CI.
            val mounts = tasks.named("mountCheck")
            if (findProject(":app") != null) mounts.configure { mustRunAfter(":app:checkNativeLibsRelease") }
            stages["mountCheck"] = listOf(mounts)
            if (joined == null) return planChecks(modules, stages)
            // Fresh results exist only for the modules of this join, so check just the rows and what they stand on.
            tasks.named("ledgerCheck", LedgerCheckTask::class.java).configure { evidence.set(false) }
            val left = joined.leftToTheWholeGate()
            return planChecks(modules, stages.mapValues { (name, checks) -> checks.takeIf { name !in left }.orEmpty() })
        }

        private fun Project.planChecks(
            modules: List<Project>,
            stages: Map<String, List<TaskProvider<Task>>>,
        ): List<TaskProvider<Task>> {
            val plan =
                stages.entries.joinToString(" -> ") { (label, checks) ->
                    if (checks.isEmpty()) "$label (skipped)" else label
                }
            val scope = modules.joinToString { it.path }.ifEmpty { "global checks only" }
            val start =
                tasks.register("gatePlan") {
                    doLast {
                        logger.lifecycle("Studio gate: $plan")
                        logger.lifecycle("Modules: $scope")
                    }
                }
            var previous = listOf(start)
            for (stage in stages.values.filter { it.isNotEmpty() }) {
                val before = previous
                stage.forEach { task -> task.configure { mustRunAfter(before) } }
                previous = stage
            }
            return listOf(start) + stages.values.flatten()
        }

        private fun Project.change(
            modules: List<Project>,
            base: String?,
        ): GateScope {
            val tracked = git("diff", "--name-only", "-z", "--no-renames", base ?: "origin/main", "--")
            val untracked = git("ls-files", "--others", "--exclude-standard", "-z")
            if (tracked == null || untracked == null) {
                if (base != null) throw GradleException("studio.gate.base=$base is no commit of this clone")
                logger.lifecycle("Cannot compare with origin/main. gateFast will run all modules.")
                return GateScope(modules.map { it.path }.toSet())
            }
            val dependencies =
                modules.associate { module ->
                    module.path to
                        module.configurations
                            .flatMap { configuration ->
                                configuration.dependencies.withType<ProjectDependency>().map { it.path }
                            }.toSet()
                }
            val products = modules.associate { it.path to productsRead(it.buildFile.readText()) }
            val change = gateScope(tracked + untracked, dependencies, join = base != null, products)
            change.wide?.let { logger.lifecycle("$it can reach every module. gateFast will run all modules.") }
            if (base != null || "ledgerCheck" !in tasks.names) return change
            return change.copy(modules = change.modules + modules.filter { it.needsResults() }.map { it.path })
        }

        private fun Project.needsResults(): Boolean =
            fileTree("src/test") { include("**/*.kt", "**/*.java") }.files.isNotEmpty() &&
                fileTree(layout.buildDirectory.dir("test-results")) { include("**/TEST-*.xml") }.files.isEmpty()
    }

// A Gradle build service receives task failures even if the gate itself never executes.
// The listener carries no Project or Task references across configuration-cache reuse.
abstract class GateFailure :
    BuildService<GateFailure.Parameters>,
    OperationCompletionListener {
    interface Parameters : BuildServiceParameters {
        val root: org.gradle.api.file.DirectoryProperty
    }

    private var reported = false

    @Synchronized
    override fun onFinish(event: FinishEvent) {
        if (reported || event !is TaskFinishEvent) return
        val failure = event.result as? TaskFailureResult ?: return
        reported = true
        val task = event.descriptor.taskPath
        val step = task.substringAfterLast(':')
        val directory = task.substringBeforeLast(':').drop(1).replace(':', '/')
        val reports =
            parameters.root
                .get()
                .asFile
                .resolve(directory)
                .resolve("build/test-results/$step")
        val cause =
            failure.failures
                .firstOrNull()
                ?.detail()
                .orEmpty()
                .lineSequence()
                .firstOrNull { it.isNotBlank() }
        val test = if (step.startsWith("test")) failingTest(reports) else null
        val module = directory.ifEmpty { cause?.moduleFromPath().orEmpty() }
        val summary =
            listOf(
                "---------- Studio gate failed ----------",
                "Step: $step",
                "Module: ${if (module.isEmpty()) "root" else ":" + module.replace('/', ':')}",
                "Task: $task",
                "First failure: ${test ?: cause ?: "See task output"}",
                "Details: ${if (test != null) reports else "See $task output above"}",
                "Retry step: ./gradlew $task",
                "Check changes: ./gradlew gateFast",
                "Check all: ./gradlew gate",
                "----------------------------------------",
            )
        Logging.getLogger(GateFailure::class.java).error(summary.joinToString("\n"))
    }

    private fun Failure.detail(): String? = causes.firstOrNull()?.detail() ?: message

    private fun String.moduleFromPath(): String? {
        if ("/src/" !in this) return null
        val root =
            parameters.root
                .get()
                .asFile.absolutePath + "/"
        return substringBefore("/src/").substringAfterLast(root).substringAfterLast(' ')
    }

    private fun failingTest(reports: File): String? {
        val factory =
            DocumentBuilderFactory.newInstance().apply {
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            }
        val parser = factory.newDocumentBuilder()
        for (report in reports.listFiles().orEmpty().sortedBy { it.name }) {
            if (!report.name.startsWith("TEST-") || report.extension != "xml") continue
            val suite = runCatching { parser.parse(report) }.getOrNull() ?: continue
            for (tag in listOf("failure", "error")) {
                val test =
                    suite
                        .getElementsByTagName(tag)
                        .item(0)
                        ?.parentNode
                        ?.attributes ?: continue
                val name = test.getNamedItem("classname")?.nodeValue ?: continue
                return "$name.${test.getNamedItem("name")?.nodeValue}"
            }
        }
        return null
    }
}
