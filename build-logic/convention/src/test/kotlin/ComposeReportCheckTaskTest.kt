import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ComposeReportCheckTaskTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun acceptsStableParametersIncludingUnusedAndDefaults() {
        inspect(
            report(
                "stable item: String",
                "unused stable label: String = @static \"mutable items: List<String>\"",
                "stable onClick: (Int, String) -> Unit = @static { _, _ -> }",
            ),
        )
    }

    @Test
    fun rejectsUnstable() {
        rejects(report("unstable items: List<String>"), "kit.demo.Row unstable parameter items")
    }

    @Test
    fun rejectsMissingLabel() {
        rejects(report("items: List<String>"), "kit.demo.Row unstable parameter items")
    }

    @Test
    fun rejectsUnusedUnstable() {
        rejects(report("unused unstable items: List<String>"), "kit.demo.Row unstable parameter items")
    }

    @Test
    fun rejectsGenericList() {
        rejects(report("unstable entries: List<T>"), "kit.demo.Row unstable parameter entries")
    }

    @Test
    fun rejectsNonSkippableFunction() {
        rejects("restartable fun demo.Row(\n  stable item: String\n)", "kit.demo.Row cannot be skipped")
    }

    @Test
    fun rejectsEmptyMainReport() {
        rejects("", "kit has no composable report")
    }

    @Test
    fun rejectsUnknownLabel() {
        rejects(report("mutable items: List<String>"), "kit.demo.Row unstable parameter items")
    }

    @Test
    fun acceptsOnlyExplicitStableLabels() {
        rejects(
            report("runtime first: A", "uncertain second: B", "unused third: C", "unused mutable stable fourth: D"),
            listOf("first", "fourth", "second", "third").joinToString("\n") { "kit.demo.Row unstable parameter $it" },
        )
    }

    @Test
    fun acceptsAnExplicitlyNamedValueProvider() {
        inspect("fun demo.current(\n  stable id: Int\n): Boolean", PROVIDER)
    }

    @Test
    fun aProviderExceptionCannotHideUnstableInputsOrAnotherFunction() {
        val report =
            """
            fun demo.current(
              unstable items: List<String>
              future stable token: String
            ): Boolean
            fun demo.other()
            """.trimIndent()
        val failure = assertThrows(GradleException::class.java) { inspect(report, PROVIDER) }
        assertEquals(
            """
            kit.demo.current cannot be skipped
            kit.demo.current unstable parameter items
            kit.demo.current unstable parameter token
            kit.demo.other cannot be skipped
            """.trimIndent(),
            failure.message,
        )
    }

    private fun report(vararg parameters: String) =
        parameters.joinToString("\n  ", "restartable skippable fun demo.Row(\n  ", "\n)")

    private fun rejects(
        text: String,
        expected: String,
    ) {
        val failure = assertThrows(GradleException::class.java) { inspect(text) }
        assertEquals(expected, failure.message)
    }

    private fun inspect(
        text: String,
        exception: String = "",
    ) {
        val project = ProjectBuilder.builder().withProjectDir(temporary.root).build()
        val task = project.tasks.create("composeReportCheck", ComposeReportCheckTask::class.java)
        val reports = temporary.newFolder("kit", "build", "compose-reports")
        reports.resolve("kit-composables.txt").writeText(text)
        val source = temporary.newFile("kit/Row.kt")
        source.writeText("package demo\n@Composable\nfun Row() {}")
        task.sources.from(source)
        task.directories.from(reports)
        task.exceptions.set(temporary.newFile("compose-allow.txt").apply { writeText(exception) })
        task.inspect()
    }

    private companion object {
        const val PROVIDER = "kit.demo.current | Returns the current selection for this ID."
    }
}
