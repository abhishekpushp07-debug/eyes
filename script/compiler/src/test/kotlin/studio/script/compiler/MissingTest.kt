package studio.script.compiler

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.AssetRecord
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.Lack
import studio.script.compiler.emit.Missing
import studio.script.compiler.emit.Need
import studio.script.compiler.emit.Placeholders
import studio.script.compiler.emit.stops
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleWalker
import studio.script.compiler.report.MissingPage
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PictureMetadata
import studio.script.model.ir.SayMeta
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Lines and episodes count from one.
internal class MissingTest {
    private val source =
        assertNotNull(ManifestReader.read(withMedia()).getOrNull())
    private val seasons = source.manifest.seasons.map { checkSeason(source, it) }
    private val good = AssetRecord("CC0", standIn = false, speaker = "nell")

    @Test
    fun oneOfEachIsFoundInTheOrderThePlayerMeetsThem() {
        val collected = AssetManifest.collect(source)
        val names = needs(collected) { good }.filter { it.episode > 0 }.map { it.id }
        assertTrue(names.size >= KINDS, "mini names only $names")
        val files = names.map { name -> collected.files.firstOrNull { it.matches(name) } ?: made(name, collected) }
        val bad = files.first { it.kind == "image" || it.kind == "voice" }
        val full = AssetManifest(files, emptySet(), emptyList())
        val silent = full.lacking { good }
        assertEquals(listOf(Lack.WORDS), silent.flatMap { it.lacks }.distinct())
        assertEquals(
            listOf("image", "voice"),
            silent.map { it.kind },
            "the photo without alt and the note without transcript",
        )

        assertEquals(setOf(Lack.STAND_IN), full.lacksOf(bad) { good.copy(standIn = it == bad) })
        assertEquals(
            setOf(Lack.LICENCE),
            full.lacksOf(bad) { good.copy(licence = if (it == bad) " " else "CC0") },
        )
        assertEquals(setOf(Lack.RECORD), full.lacksOf(bad) { record -> good.takeUnless { record == bad } })
        assertEquals(setOf(Lack.FILE), full.copy(files = files - bad).lacksOf(bad) { good })
        val heavy = Problem(ProblemCode.ASSET_TOO_LARGE, Severity.ERROR, "", SourceRef(bad.path, 1))
        assertEquals(setOf(Lack.LIMIT), full.copy(problems = listOf(heavy)).lacksOf(bad) { good })

        val nothing = needs(AssetManifest(emptyList(), setOf("ringtone"), emptyList())) { null }
        assertEquals("ringtone", nothing.first().id)
        assertEquals(nothing.map { it.episode }.sorted(), nothing.map { it.episode })
        val first = nothing.filter { it.episode == 1 }.map { it.place.line }
        assertEquals(first.sorted(), first)
    }

    /** Both notes are Nell's, and one of the files is not. */
    @Test
    fun aForeignVoiceIsOneFindingWithItsLine() {
        val notes = needs(AssetManifest(emptyList(), emptySet(), emptyList())) { good }.filter { it.kind == "voice" }
        val files = notes.map { file("assets/audio/voice/e1/${it.id}.ogg", "voice") }
        val shelf = AssetManifest(files, emptySet(), emptyList())

        fun told(speaker: String?) =
            needs(shelf) { if (it.id == notes[1].id) good.copy(speaker = speaker) else good }
                .filter { it.lacks.any { lack -> lack == Lack.VOICE || lack == Lack.SPEAKER } }
        assertEquals(2 to emptyList(), notes.size to told("nell"))
        val foreign = told("ivo").single()
        assertEquals(notes[1].id to notes[1].place, foreign.id to foreign.place)
        val script = Files.readAllLines(source.titleDir.resolve(foreign.place.file))
        assertContains(script[foreign.place.line - 1], "[voice note, 0.04]")
        assertContains(listOf(foreign).stops().map { it.message }, "is spoken by somebody else: voice ${foreign.id}")
        for (nobody in listOf(null, " ")) assertContains(told(nobody).single().lacks, Lack.SPEAKER)
        assertTrue(needs(shelf) { null }.none { Lack.SPEAKER in it.lacks }, "no record at all is one lack")
    }

    @Test
    fun whoeverSpeaksInAForwardedNoteDoesNotSendIt() {
        fun lacks(
            forwarded: Boolean,
            kind: String = "voice",
        ) = packs(AssetManifest(emptyList(), emptySet(), emptyList())).first().let { pack ->
            val say = Op.Say(ContactId("nell"), Body.Media("voice"), meta = SayMeta(forwarded = forwarded))
            val one =
                EpisodePack(
                    pack.header,
                    listOf(say),
                ).withAssets(false, listOf(AssetRef("note", kind, false, op = 0)))
            val shelf = AssetManifest(listOf(file("assets/any/note", kind)), emptySet(), emptyList())
            val needs = Missing(shelf) { good.copy(speaker = "ivo") }.needs(seasons, listOf(one))
            needs.single { it.id == "note" }.lacks
        }
        assertTrue(Lack.VOICE in lacks(forwarded = false) && Lack.VOICE !in lacks(forwarded = true))
        assertTrue(Lack.VOICE !in lacks(forwarded = false, kind = "image"), "in a picture nobody speaks")
    }

    @Test
    fun aReleaseStopsAtTheFirstWithItsPlaceInTheScript() {
        val assets = AssetManifest(emptyList(), emptySet(), emptyList())
        val problem = Missing(assets) { null }.needs(seasons, packs(assets)).stops().first()
        assertEquals(ProblemCode.ASSET_MISSING to Severity.ERROR, problem.code to problem.severity)
        val place = assertNotNull(problem.ref)
        val script = Files.readAllLines(source.titleDir.resolve(place.file))
        assertTrue(place.line in 1..script.size && script[place.line - 1].isNotBlank())
    }

    @Test
    fun aReleaseNamesEverythingAtOnceAndEachThingOnce() {
        val slot = source.titleDir.resolve("assets/img/e1/return-gate.webp")
        Files.createDirectories(slot.parent)
        Files.copy(Fixtures.repoRoot().resolve(PICTURE), slot)
        val done = Emitter.emit(source, createTempDirectory(), CompileOptions(release = true))
        val missing = done.problemsOrEmpty().filter { it.code == ProblemCode.ASSET_MISSING }
        val photo = "image image-e1-l18-1"
        val first =
            listOf(
                "has no file: image return-slip",
                "has no file: $photo",
                "has no words for somebody who cannot see or hear it: $photo",
            )
        assertEquals(first, missing.map { it.message }.take(first.size))
        assertEquals(1, missing.count { "return-slip" in it.message })
        assertEquals(missing, missing.distinct())
        val open = missing.single { "return-gate" in it.message }
        assertEquals("has no record of where it comes from: image return-gate", open.message)
        val place = assertNotNull(open.ref)
        assertTrue("P02" in Files.readAllLines(source.titleDir.resolve(place.file))[place.line - 1], "$place")
    }

    @Test
    fun whatIsShownTwiceIsDescribedTwice() {
        val told = AssetRef("gate", "image", false, op = 3, picture = PictureMetadata("A gate.", emptyList()))
        val untold = told.copy(picture = null, op = 5)
        val shelf = AssetManifest(listOf(file("assets/img/e1/gate.webp", "image")), emptySet(), emptyList())

        fun lacks(vararg refs: AssetRef) =
            packs(shelf).map { it.withAssets(false, refs.toList()) }.let { packs ->
                Missing(shelf) { good }.needs(seasons, packs).filter { it.id == "gate" }.map { it.lacks }
            }
        assertEquals(listOf(emptySet()), lacks(told, told.copy(op = 5)))
        assertEquals(listOf(setOf(Lack.WORDS)), lacks(told, untold))
        assertEquals(listOf(setOf(Lack.WORDS)), lacks(untold, told))
    }

    @Test
    fun aFileOfTheTitleItselfIsPlacedWhereItIsAskedFor() {
        val cast = source.titleDir.resolve("cast.toml")
        val lines = Files.readAllLines(cast) + "# avatar = \"night-porter\""
        Files.write(cast, lines)
        val asked = Missing.lines(source)
        assertEquals(SourceRef("cast.toml", lines.size), asked("night-porter"))
        assertEquals(SourceRef("title.toml", 1), asked("nobody asks for this"))
        val need = Need(0, "file", "ring", setOf(Lack.FILE), SourceRef("cast.toml", 7))
        assertEquals("cast.toml:7 · file ring has no file", "$need")
    }

    @Test
    fun thePageLeadsToTheLastFileAndSaysWhereItGoes() {
        fun need(
            episode: Int,
            kind: String,
            id: String,
            vararg lacks: Lack,
        ) = Need(episode, kind, id, lacks.toSet(), SourceRef("e$episode.story", 7))
        val gone =
            listOf(
                need(1, "image", "gate", Lack.FILE),
                need(2, "voice", "call", Lack.FILE),
                need(3, "clip", "yard", Lack.FILE),
            )
        val page =
            MissingPage.of(
                listOf(need(1, "image", "slip")) + gone + need(3, "image", "roof", Lack.STAND_IN, Lack.WORDS),
            )
        assertTrue("4 of 5 are not ready" in page && "3 without a file" in page)
        assertTrue("the last is <a href=#\"clip-yard\">" in page && "<li id=\"clip-yard\">" in page)
        assertTrue("<tr><td>image<td>1 of 3<td>1<td>1<td>1<tr>" in page, page)
        assertTrue("too big" !in page && "no licence" !in page, "a column of nothing says nothing")
        val homes = Regex("goes to ([^<]+)<").findAll(page).map { it.groupValues[1] }.toList()
        assertEquals(gone.size, homes.size)
        val dir = createTempDirectory()
        for (home in homes) {
            Files.write(
                Files.createDirectories(dir.resolve(home).parent).resolve(home.substringAfterLast('/')),
                byteArrayOf(1),
            )
        }
        assertEquals(homes.sorted(), TitleWalker.files(dir).map { "${dir.relativize(it)}" }.sorted())
        assertEquals(Lack.entries.toSet(), MissingPage.short.keys)
        assertTrue("All 1 are ready" in MissingPage.of(listOf(need(1, "image", "slip"))))
    }

    @Test
    fun filesOfOneThingShareOneRecord() {
        val dir = createTempDirectory()
        val folder = Files.createDirectories(dir.resolve("assets/clip/e1"))
        folder.resolve("yard.asset.toml").writeText("licence = \"CC0\"\nstand_in = true\nspeaker = \"nell\"\n")
        folder.resolve("gate.asset.toml").writeText("licence = \n")
        val records = Missing.records(dir)
        assertEquals(good.copy(standIn = true), records(file("assets/clip/e1/yard.large.mp4", "clip")))
        assertNull(records(file("assets/clip/e1/gate.large.mp4", "clip")), "a broken record is no record")
        assertNull(records(file("assets/img/e1/roof.strip.webp", "image")))
    }

    /** The small fixture with a photo nobody described, a voice note with its words and one without. */
    private fun withMedia(): Path {
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val copy = createTempDirectory()
        mini.toFile().copyRecursively(copy.toFile())
        val script = copy.resolve("seasons/s1/e1.story")
        val line = "23:50 Nell: Someone just returned the book we lost last year.\n"
        val media =
            listOf("[photo] The slot.", "[voice note, 0.03]", "\"Lock the slot now.\"", "[voice note, 0.04]", "Hello?")
        val text = script.readText()
        assertTrue(line in text)
        script.writeText(text.replace(line, line + media.joinToString("") { "23:50 Nell: $it\n" }))
        return copy
    }

    private fun AssetManifest.lacking(record: (AssetFile) -> AssetRecord?) =
        needs(this, record).filter {
            it.lacks.isNotEmpty()
        }

    private fun AssetManifest.lacksOf(
        file: AssetFile,
        record: (AssetFile) -> AssetRecord?,
    ): Set<Lack> {
        val before =
            needs(copy(files = (files + file).distinct(), problems = emptyList())) { good }.associate {
                it.id to
                    it.lacks
            }
        val changed = needs(this, record).filter { it.lacks != before[it.id] }
        assertEquals(file.kind, changed.single().kind, "only the one that was spoiled")
        return changed.single().lacks - before.getValue(changed.single().id)
    }

    private fun needs(
        assets: AssetManifest,
        record: (AssetFile) -> AssetRecord?,
    ): List<Need> = Missing(assets, record = record).needs(seasons, packs(assets))

    private fun packs(assets: AssetManifest) =
        seasons.flatMap { assertNotNull(Placeholders.resolve(source, it, assets).getOrNull()) }

    private fun made(
        name: String,
        collected: AssetManifest,
    ): AssetFile {
        val kind = needs(collected) { good }.first { it.id == name }.kind
        return file("assets/made/$name.bin", kind)
    }

    private fun file(
        path: String,
        kind: String,
    ) = AssetFile(path, kind, 1L, path, AssetFacts())

    private companion object {
        const val KINDS = 3
        const val PICTURE = "script/compiler/src/test/resources/media/square.webp"
    }
}
