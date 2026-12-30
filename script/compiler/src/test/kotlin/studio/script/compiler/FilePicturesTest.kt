package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.pack.PackCodec
import studio.testkit.Fixtures
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Files looks its photos up in the pack of the evening that is played, so one stands there from its evening on and never before. */
internal class FilePicturesTest {
    @get:Rule val temporary = TemporaryFolder()

    private val fixtures = Fixtures.repoRoot().resolve("titles/_fixtures")

    @Test
    fun aPhotoStandsInThePackOfItsEveningAndOfEveryLaterOne() {
        val root = temporary.newFolder().toPath()
        check(fixtures.resolve("p75").toFile().copyRecursively(root.toFile(), true))
        val second = root.resolve("seasons/s1/e2.story")
        second.writeText(
            second.readText().replaceFirst("? What happens", "+ P04 | The oar | It is dry.\n? What happens"),
        )
        val gates =
            mapOf(
                "start" to "'always'",
                "hook" to "'P01'",
                "boat" to "{ episode = 2, anchor = 'What happens to the bell?' }",
                "oar" to "'P04'",
                "spring" to "{ episode = 3, anchor = 'message(tern,\"The bell has a new clapper.\")' }",
            )
        val images = root.resolve("assets/img/e1").createDirectories()
        val rows =
            gates.map { (name, gate) ->
                fixtures.resolve("box/box-front.webp").copyTo(images.resolve("$name.webp"))
                "[[file]]\nid = '$name-file'\nfolder = 'desk'\nname = 'Photo'\nkind = 'image'\n" +
                    "date = '1 Mar 2028'\nimage = '$name'\nvisibleFrom = $gate\n"
            }
        root.resolve("files.toml").writeText("[[folder]]\nid = 'desk'\nname = 'Desk'\n" + rows.joinToString(""))

        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val draft = Emitter.draft(source)
        val files = assertNotNull(draft.getOrNull(), "${draft.problemsOrEmpty()}").files
        val packs = files.filterKeys { it.startsWith("s1/") }.toSortedMap().values
        val shown = packs.map { pack -> assertNotNull(PackCodec.V1.decode(pack).getOrNull()).header.assetRefs }
        val named = shown.map { refs -> refs.map { it.id }.filter(gates::contains) }
        val early = listOf("start", "hook")
        val later = early + listOf("boat", "oar")
        assertEquals(listOf(early, later, later + "spring"), named)
    }

    /** The words of a paper lie in the pack of the episode whose bindings hold them. */
    @Test
    fun wordsThatCouldBeReadTooSoonAreToldAndStopARelease() {
        val root = temporary.newFolder().toPath()
        check(fixtures.resolve("mini").toFile().copyRecursively(root.toFile(), true))
        val file = "id = 'note'\nfolder = 'desk'\nname = 'Note'\nkind = 'document'\ndate = '29 Feb 2024'\ndoc = 'n'\n"
        root.resolve("files.toml").writeText(
            "[[folder]]\nid = 'desk'\nname = 'Desk'\n[[file]]\n${file}visibleFrom = 'P04'\n",
        )
        val words = "\n[[doc]]\nid = 'n'\ntemplate = 'typed'\npages = ['The key is under the step.']\n"
        val first = root.resolve("seasons/s1/e1.bind.toml")
        val before = first.readText()
        first.writeText(before + words)
        val early = "Its words stand in an earlier episode than the one that opens it, so they could be read too soon"

        fun said(release: Boolean): List<Problem> {
            val source = assertNotNull(ManifestReader.read(root).getOrNull())
            val done = Emitter.emit(source, temporary.newFolder().toPath(), CompileOptions(release = release))
            return done.problemsOrEmpty().filter { it.message.startsWith(early) }
        }
        assertEquals("$early. Move its block into e2.bind.toml", said(release = false).single().message)
        assertEquals(listOf(Severity.WARNING, Severity.ERROR), listOf(false, true).map { said(it).single().severity })
        first.writeText(before)
        val second = root.resolve("seasons/s1/e2.bind.toml")
        second.writeText(second.readText() + words)
        assertEquals(emptyList(), said(release = false) + said(release = true))
    }
}
