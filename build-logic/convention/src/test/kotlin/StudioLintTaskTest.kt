import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.tools.ToolProvider

class StudioLintTaskTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun detektReceivesTwoThousandLongPathsAndBothClasspaths() {
        val project = ProjectBuilder.builder().withProjectDir(temporary.root).build()
        val task = project.tasks.register("detekt", StudioLintTask::class.java).get()
        val src = temporary.newFolder("a module with spaces #1", "src", "main", "kotlin", "studio", "screens")
        val files = List(2_000) { src.resolve("LongSourceNameForTheArgumentLimit$it.kt").apply { createNewFile() } }
        val input = files.map { it.absolutePath }.sorted().joinToString(",")
        assertTrue(input.toByteArray().size > 131_072)
        val cli = recordingCli()
        val rules = temporary.newFile("rules.jar")
        val library = temporary.newFile("library.jar")
        val config = temporary.newFile("detekt.yml")
        task.detekt.set(true)
        task.sources.from(files)
        task.toolClasspath.from(cli)
        task.ruleClasspath.from(rules)
        task.libraries.from(library)
        task.jvmTarget.set("17")
        task.config.set(config)
        task.receipt.set(temporary.newFile("receipt.txt"))

        task.analyze()

        val heap = temporary.root.resolve("heap.txt").readText().toLong()
        assertTrue("Type resolution needs more than 1 GiB on the joined sources", heap > 1_073_741_824L)
        val received =
            temporary.root
                .resolve("received.txt")
                .readLines()
                .chunked(2)
        assertEquals(5, received.size)
        assertEquals(listOf("--input", input), received[0])
        assertEquals(listOf("--config", config.absolutePath), received[1])
        assertEquals(listOf("--jvm-target", "17"), received[2])
        assertEquals(listOf("--plugins", rules.absolutePath), received[3])
        val classpath = listOf(cli, library).joinToString(File.pathSeparator)
        assertEquals(listOf("--classpath", classpath), received[4])
    }

    private fun recordingCli(): File {
        val classes = temporary.newFolder("cli")
        val source = temporary.newFile("Main.java")
        source.writeText(
            """
            package io.gitlab.arturbosch.detekt.cli;
            import java.nio.file.Files;
            import java.nio.file.Path;
            public class Main {
                public static void main(String[] args) throws Exception {
                    Path config = Path.of(args[3]);
                    Files.writeString(config.resolveSibling("heap.txt"), "" + Runtime.getRuntime().maxMemory());
                    Files.write(config.resolveSibling("received.txt"), java.util.List.of(args));
                }
            }
            """.trimIndent(),
        )
        val javac = ToolProvider.getSystemJavaCompiler()
        assertEquals(0, javac.run(null, null, null, "-d", classes.absolutePath, source.absolutePath))
        return classes
    }
}
