package studio.script.compiler

import org.junit.Rule
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.PhoneProfile
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhonesTable
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A player knows a phone by its lock screen and by the edge of its case. What the writer is told of them has to help him. */
internal class PhoneGlanceTest {
    @get:Rule
    val rig = PhoneRig()

    /**
     * A picture for the lock in title.toml goes to every phone and covers what a phone has at home. So a wallpaper of its own,
     * which the warning asks for, changes nothing that the player sees.
     */
    @Test
    fun whoDoesWhatTheWarningAsksIsNotAskedForItAgain() {
        val title = "lockWallpaper = 'night'"
        val (before) = compiled(title, "battery = 64", "battery = 31")
        assertTrue("'wallpaper' of its own" in before.single() || "lockWallpaper" in before.single(), "$before")
        val (after, looks) = compiled(title, "wallpaper = 'sea'", "wallpaper = 'hill'")
        val locks = looks.map { it.lockWallpaper ?: it.wallpaper }
        if (after.isEmpty()) {
            assertEquals(locks.distinct(), locks, "Nobody is told that both phones show the same lock screen")
        } else {
            assertTrue(
                "lockWallpaper" in after.single(),
                "He has given each its wallpaper and is asked for it again: $after",
            )
        }
    }

    /** The edge at the side of the screen stays when the lock screen has gone, so two of one colour are told like two walls. */
    @Test
    fun twoPhonesWithTheSameEdgeAreToldTheWriter() {
        val sea = "wallpaper = 'sea'"
        val hill = "wallpaper = 'hill'"
        val blue = "case = '#3F7CB8'"
        assertEquals(emptyList(), compiled("", "$sea\n$blue", "$hill\ncase = '#B8683C'").first)
        for ((title, ash, kit) in listOf(
            Triple("", "$sea\n$blue", "$hill\n$blue"),
            // What title.toml says of the case goes to both.
            Triple(blue, sea, hill),
        )) {
            val (told, looks) = compiled(title, ash, kit)
            val cases = looks.map { it.case }
            val apart = cases.distinct() == cases
            assertTrue(
                apart || told.any { "case" in it },
                "Both phones have the edge $cases, and nobody is told: $told",
            )
        }
    }

    /** Letters that nobody can read are written once, in title.toml. The writer is sent there, and not to each phone that has them too. */
    @Test
    fun aFaultOfTheTitleIsNotToldAgainForEachPhone() {
        val pale = "[phone.tokens]\nsurface0 = '#FFFFFF'\nonSurfaceHigh = '#FFFFFF'"
        val phones =
            listOf("ash", "kit").joinToString("\n") {
                "[[phone]]\nid = '$it'\nowner = '$it'\n[phone.profile]\ncase = '#8A3324'\n"
            }
        val root = rig.source(PhoneRig.HOUR, phones).titleDir
        val file = root.resolve("title.toml")
        Files.writeString(file, Files.readString(file) + "\n$pale\n")
        val read = ManifestReader.read(root)
        val problems =
            read.problemsOrEmpty() +
                read.getOrNull()?.let { Emitter.prepare(it, CompileOptions()).compilation.problems }.orEmpty()
        val pairs = problems.filter { "contrast" in it.message.lowercase() }.distinct()
        assertTrue(pairs.isNotEmpty(), "Nobody is told: $problems")
        assertEquals(
            emptyList(),
            pairs.filter {
                it.ref
                    ?.file
                    .orEmpty()
                    .endsWith("phones.toml")
            },
            "Told again for a phone",
        )
    }

    /** Every warning about phones that look alike, and how Ash's and Kit's phone look in the pack. */

    private fun compiled(
        title: String,
        ash: String,
        kit: String,
    ): Pair<List<String>, List<PhoneProfile>> {
        val phones =
            listOf("ash" to ash, "kit" to kit).joinToString("\n") { (id, look) ->
                "[[phone]]\nid = '$id'\nowner = '$id'\n[phone.profile]\n$look"
            }
        val root = rig.source(PhoneRig.HOUR, phones).titleDir
        val file = root.resolve("title.toml")
        Files.writeString(file, Files.readString(file) + "\n[phone]\n$title\n")
        val result = Emitter.prepare(assertNotNull(ManifestReader.read(root).getOrNull()), CompileOptions())
        val problems = result.compilation.problems
        assertEquals(emptyList(), problems.filter { it.severity == Severity.ERROR })
        val pack = assertNotNull(TitlePack.decode(result.files.getValue("title.pack")).getOrNull())
        val told = problems.filter { it.code == ProblemCode.STORY_PHONE_UNSURE }.map { it.message }
        return told to checkNotNull(PhonesTable.TABLE.of(pack)).devices.map { assertNotNull(it.profile) }
    }
}
