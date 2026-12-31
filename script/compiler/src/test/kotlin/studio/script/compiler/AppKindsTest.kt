package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.check.appKinds
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.Abilities
import studio.script.compiler.report.NeedKind
import studio.script.compiler.report.NeedState
import studio.script.model.AppDef
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** An app that no phone has is said, and a gallery that is missing too (AUDIT-5, reach-2). */
@Suppress("MagicNumber") // Lines count from one.
internal class AppKindsTest {
    @Test fun aMisspeltKindStopsARelease() {
        for ((typed, meant) in listOf("photo" to "photos", "flies" to "files")) {
            val changed = { text: String -> text.replace("kind = \"$meant\"", "kind = \"$typed\"") }
            val stop = told(release = true, changed).first { it.message.startsWith(NO_PHONE) }
            assertEquals(Severity.ERROR to ProblemCode.STORY_NEED_OPEN, stop.severity to stop.code)
            assertContains(stop.message, "kind \"$typed\"")
            assertContains(stop.message, "Did you mean \"$meant\"?")
            assertContains(line(changed, assertNotNull(stop.ref).line), "\"$typed\"")
        }
    }

    /** The studio knows the word already and has not built it, so the maker hears when it comes and no other word. */
    @Test fun aKindThatIsStillToComeSaysItsPhase() {
        for (row in Abilities.rows.filter { it.kind == NeedKind.SCREEN && it.state is NeedState.Planned }) {
            val app = "[[apps]]\nid = \"later\"\nkind = \"${row.name}\"\nlabel = \"Later\"\n"
            val stop = told(release = true) { it.replace("[phone]\n", "$app[phone]\n") }.single()
            assertEquals(Severity.ERROR to ProblemCode.STORY_NEED_PLANNED, stop.severity to stop.code)
            assertContains(stop.message, "Phase ${(row.state as NeedState.Planned).phase} brings it")
        }
    }

    @Test fun picturesWithoutAGalleryStopARelease() {
        val changed = { text: String -> text.replace(GALLERY, "") }
        val stop = told(release = true, changed).single { "[[photo]]" in it.message }
        assertEquals(Severity.ERROR, stop.severity)
        assertEquals(TITLE, stop.ref?.file)
    }

    /** Only the chapters of this release count. The gallery of a later one may come with it. */
    @Test fun picturesOfAChapterThatIsNotInTheBuildAskForNoGallery() {
        val source = assertNotNull(ManifestReader.read(copy({ it }) { it.replace(GALLERY, "") }).getOrNull())
        val seasons = source.manifest.seasons.map { checkSeason(source, it) }
        assertEquals(emptyList(), appKinds(source, seasons, release = true) { false })
        assertEquals(1, appKinds(source, seasons, release = true) { true }.size)
    }

    @Test fun aDraftIsOnlyWarned() {
        val found = told(release = false) { it.replace(GALLERY, "").replace("\"files\"", "\"flies\"") }
        assertEquals(listOf(Severity.WARNING), found.map { it.severity }.distinct())
        assertEquals(listOf(true, false), found.map { it.message.startsWith(NO_PHONE) })
    }

    /** Without a list the phone has its six apps. What the message prints is read back here, as a writer would paste it. */
    @Test fun whoPastesTheListOfTheMessageKeepsHisPhone() {
        val bare = told(release = true, ::withoutApps).single()
        assertContains(bare.message, "takes the place of the six apps")
        val line = bare.message.substringAfter("title.toml: ")
        assertEquals(emptyList(), told(release = true) { "$line\n${withoutApps(it)}" }.map { it.message })
        val kinds = AppDef.defaults.map { it.kind } + "photos"
        assertEquals(kinds, Regex("kind = \"(\\w+)\"").findAll(line).map { it.groupValues[1] }.toList())
    }

    /** The one block that the message asked for until AUDIT-6: it took the chats and the files away, and nobody said a word. */
    @Test fun aListWithoutTheAppsOfTheStoryIsAnErrorInADraftToo() {
        for (release in listOf(false, true)) {
            val found = told(release) { "${withoutApps(it)}\n$GALLERY" }
            assertEquals(listOf(Severity.ERROR to TITLE), found.map { it.severity to it.ref?.file }.distinct())
            assertEquals(
                listOf("chat", "messages", "files"),
                found.map {
                    it.message.substringAfter("id = \"").substringBefore('"')
                },
            )
        }
    }

    @Test fun aKeptPaperWantsItsApp() {
        val kept = { story: String -> story.replace("10:04 Nell:", "+ P01 | The slip | A slip.\n10:04 Nell:") }
        val lacks = told(release = false, story = kept) { it }.single()
        assertEquals(Severity.ERROR, lacks.severity)
        assertContains(lacks.message, "Add [[apps]] with id = \"evidence\", kind = \"evidence\", label = \"Evidence\"")
        val board = "[[apps]]\nid = \"board\"\nkind = \"evidence\"\nlabel = \"Board\"\n[phone]\n"
        assertEquals(emptyList(), told(release = false, story = kept) { it.replace("[phone]\n", board) })
    }

    @Test fun everyKindThatIsBuiltPasses() {
        assertEquals(emptyList(), told(release = true) { it })
        val more = listOf("external", "casefile", "social", "stream", "recorder", "evidence", "ledger")
        val rows = more.joinToString("") { "[[apps]]\nid = \"x$it\"\nkind = \"$it\"\nlabel = \"$it\"\n" }
        assertEquals(emptyList(), told(release = true) { it.replace("[phone]\n", "$rows[phone]\n") })
        val scene =
            told(
                release = true,
            ) { it.replace("[phone]\n", "[[apps]]\nid = \"s\"\nkind = \"scene\"\nlabel = \"S\"\n[phone]\n") }
        assertEquals(1, scene.size, "a scene has a heading and no icon")
    }

    private fun told(
        release: Boolean,
        change: (String) -> String,
    ) = told(release, { it }, change)

    private fun told(
        release: Boolean,
        story: (String) -> String,
        change: (String) -> String,
    ) = Emitter
        .prepare(assertNotNull(ManifestReader.read(copy(story, change)).getOrNull()), CompileOptions(release = release))
        .compilation.problems
        .filter { it.ref?.file == TITLE && it.code in APPS }

    private fun withoutApps(title: String) =
        title.substringBefore("[[apps]]") + "[phone]" + title.substringAfter("[phone]")

    private fun line(
        change: (String) -> String,
        number: Int,
    ) = change(fixture.resolve(TITLE).readText()).lines()[number - 1]

    private fun copy(
        story: (String) -> String,
        change: (String) -> String,
    ): Path {
        val folder = createTempDirectory("kinds")
        fixture.toFile().copyRecursively(folder.toFile(), overwrite = true)
        val title = folder.resolve(TITLE)
        title.writeText(change(title.readText()))
        val script = folder.resolve("seasons/s1/e1.story")
        script.writeText(story(script.readText()))
        return folder
    }

    private companion object {
        val fixture: Path = Fixtures.repoRoot().resolve("titles/_fixtures/p58")
        const val TITLE = "title.toml"
        val APPS = setOf(ProblemCode.STORY_NEED_OPEN, ProblemCode.STORY_NEED_PLANNED)
        const val NO_PHONE = "No phone has"
        const val GALLERY = "[[apps]]\nid = \"photos\"\nkind = \"photos\"\nlabel = \"Photos\"\n"
    }
}
