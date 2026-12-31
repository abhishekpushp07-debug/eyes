package studio.script.compiler

import org.junit.Rule
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** A folder that nobody gives a phone would lie on the first one, and the player would read its papers too early. */
internal class FolderPhonesTest {
    @get:Rule
    val rig = PhoneRig()

    private fun told(
        phones: String?,
        release: Boolean = false,
        script: String = PhoneRig.HOUR,
        papers: String = PAPERS,
    ) = Emitter
        .prepare(rig.source(script, phones, papers = papers), CompileOptions(release = release))
        .compilation.problems
        .filter { it.ref?.file == "files.toml" }

    /** The bag lies on Kit's phone. The desk lies nowhere, and the writer reads what to write and between which phones to choose. */
    @Test
    fun withSeveralPhonesEveryFolderNamesItsOwn() {
        val phones = phones("ash" to "", "kit" to "folders = [\"bag\"]", "nana" to "")
        for ((release, severity) in listOf(false to Severity.WARNING, true to Severity.ERROR)) {
            val problem = told(phones, release).single()
            assertEquals(ProblemCode.BIND_PHONE_INVALID to severity, problem.code to problem.severity)
            assertEquals(DESK, problem.ref?.line)
            assertContains(problem.message, "folder 'desk'")
            assertContains(problem.message, "folders = [\"desk\"]")
            assertContains(problem.message, "ash, kit, nana")
        }
        assertEquals(
            emptyList(),
            told(
                phones(
                    "ash" to "folders = [\"desk\"]",
                    "kit" to "folders = [\"bag\"]",
                    "nana" to "",
                ),
                true,
            ),
        )
    }

    /** The phones may follow from the notes alone. Then the file that names the folders is not there yet. */
    @Test
    fun phonesThatOnlyTheScriptKnowsAreAskedToo() {
        assertEquals(listOf("bag", "desk"), told(null).map { it.message.substringAfter('\'').substringBefore('\'') })
        assertEquals(setOf(Severity.ERROR), told(null, release = true).map { it.severity }.toSet())
    }

    /** Such a title compiles, or its silence would say nothing. */
    @Test
    fun aTitleOfOnePhoneIsNotAsked() {
        val plain = "@ Kit\n09:01 Kit: Where?\n09:04 ME: At the gate.\n! 09:06 \u00b7 Later"
        val one = phones("ash" to "")
        for ((phones, script) in listOf(null to plain, one to "# PHONE: Ash, from 09:00\n$plain")) {
            assertEquals(emptyList(), rig.errors(script, phones))
            for (release in listOf(false, true)) assertEquals(emptyList(), told(phones, release, script))
        }
    }

    /** What is wrong in the file of the phones is said there. The folders in it may be right. */
    @Test
    fun aFileOfPhonesThatCannotBeReadIsNoForgottenFolder() {
        assertEquals(
            emptyList(),
            told(
                phones(
                    "ash" to "folders = [\"bag\", \"desk\"]\nskin = \"ROUND\"",
                    "kit" to "",
                    "nana" to "",
                ),
            ),
        )
    }

    private fun phones(vararg rows: Pair<String, String>) =
        rows.joinToString("\n") { (id, more) -> "[[phone]]\nid = \"$id\"\nowner = \"$id\"\n$more" }

    private companion object {
        const val PAPERS = "[[folder]]\nid = \"bag\"\nname = \"Bag\"\n[[folder]]\nid = \"desk\"\nname = \"Desk\"\n"
        const val DESK = 5
    }
}
