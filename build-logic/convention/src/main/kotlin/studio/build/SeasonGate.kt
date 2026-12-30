package studio.build

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import javax.inject.Inject

private const val GATE = "seasonGate"
private const val PAGE = "seasonPage"
private const val FIXTURE = "p75"
private const val WAITS = 2
private const val WRONG_USE = 64

/**
 * `./gradlew seasonGate -Pstudio.title=p75`: this computer finds out what it can, then the page says what has passed, what has
 * failed and who is waited for. It is asked for by name and belongs to no other gate: an unfinished story stops nobody's work.
 * [reports] are the tasks that write a report of the season by themselves. Each of them calls [writesSeasonReport].
 */
fun Project.installSeasonGate(vararg reports: String) {
    val page =
        tasks.register<SeasonPage>(PAGE) {
            group = "verification"
            description = "Print where a whole season stands. Red as long as something failed or waits."
            root.set(layout.projectDirectory)
            title.set(providers.gradleProperty("studio.title").orElse(FIXTURE))
            dependsOn("compileTitles")
        }
    tasks.register(GATE) {
        group = "verification"
        description = "Play the season of one title (-Pstudio.title=<folder>), hold every report against season.toml, print the page."
        dependsOn(*reports)
        // Not a dependency: Gradle would leave the page out as soon as one report is red.
        finalizedBy(page)
    }
}

/** Under the gate a red report still brings the page, which names it. Whoever starts the task alone gets no page. */
fun Task.writesSeasonReport() {
    val asked = project.gradle.startParameter.taskNames
    if (asked.any { it.removePrefix(":") == GATE }) finalizedBy(":$PAGE")
}

@DisableCachingByDefault(because = "It reads what is there now and prints it")
abstract class SeasonPage
    @Inject
    constructor(
        private val runner: ExecOperations,
    ) : DefaultTask() {
        @get:Internal
        abstract val root: DirectoryProperty

        @get:Input
        abstract val title: Property<String>

        @TaskAction
        fun print() {
            val debts = root.file("build/reports/season/debt.json").get().asFile
            val command = listOf("python3", "tools/book3/season_report.py", "build/titles/${title.get()}")
            val answer =
                runner.exec {
                    workingDir(root)
                    commandLine(command + listOfNotNull(debts.path.takeIf { debts.isFile }))
                    isIgnoreExitValue = true
                }
            when (answer.exitValue) {
                0 -> return
                WAITS -> throw GradleException("The season waits. The page above says for whom.")
                WRONG_USE -> throw GradleException("There is no compiled title ${title.get()}. Nothing was looked at.")
                else -> throw GradleException("The season is not finished. The page above says what failed.")
            }
        }
    }
