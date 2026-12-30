package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.BenchFixture.Companion.opus
import studio.script.compiler.BenchFixture.Companion.put
import studio.script.compiler.BenchFixture.Companion.webp
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.BenchFiles
import studio.script.compiler.emit.Emitter
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.fileSize
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber")
internal class BenchSidecarTest {
    @get:Rule val temporary = TemporaryFolder()
    private val root by lazy { temporary.root.toPath() }

    private fun recording(lengthMs: Long = 14_000) = BenchFixture(root, "attic", lengthMs).write()

    private fun faults(): List<Problem> = BenchFiles(root).check(AssetId("attic"))

    private fun refused(
        file: Path,
        words: String,
    ) {
        val fault = faults().single()
        assertEquals(root.relativize(file).toString(), fault.ref?.file)
        assertContains(fault.message, words)
        assertContains(fault.message, "Run tools/assets/soundprint.py again")
    }

    @Test
    fun aGoodRecordingHasNothingAgainstItAndTellsWhatWasMeasured() {
        for (lengthMs in listOf(14_000L, 40_000L, 40_001L, 600_000L)) {
            recording(lengthMs)
            assertEquals(emptyList(), faults(), "$lengthMs ms")
        }
        val bench = assertNotNull(BenchFiles(root).sidecar(AssetId("attic"))).bench(AssetId("attic"), emptyList())
        assertEquals("attic-layers", bench.file.value)
        assertEquals(listOf("attic-voice", "attic-room", "attic-behind"), bench.layers.map { it.picture.value })
    }

    @Test
    fun theFilesBehindANoteAreInUseAndNoOthers() {
        val source = SoundTitle(root).write(SoundTitle.SCRIPT, SoundTitle.BINDING, breaks = listOf(6_400))
        put(root.resolve("assets/img/e1/attic-cellar.webp"), webp(8, 8))
        val found = AssetManifest.collect(source).problems.filter { it.code == ProblemCode.ASSET_UNUSED }
        assertEquals(listOf("assets/img/e1/attic-cellar.webp"), found.map { it.ref?.file })
    }

    /** Five channels and three pictures lie in every installation, whether somebody can open them or not. */
    @Test
    fun aRecordingThatNoBenchOpensIsNamedWithItsSize() {
        val closed = SoundTitle.BINDING.replace(Regex("""\[\[bench]]\nnote = "porch"[\s\S]*(?=\[\[hour)"""), "")
        val source = SoundTitle(root).write(SoundTitle.SCRIPT, closed, breaks = listOf(6_400))
        val found = AssetManifest.collect(source).problems.filter { it.code == ProblemCode.ASSET_UNUSED }
        val names = found.map { it.ref?.file?.substringAfterLast('/') }
        assertEquals(
            setOf("porch-layers.ogg", "porch-voice.webp", "porch-room.webp", "porch-behind.webp"),
            names.toSet(),
        )
        val layers =
            found.single {
                it.ref
                    ?.file
                    .orEmpty()
                    .endsWith("porch-layers.ogg")
            }
        val size = root.resolve(layers.ref?.file.orEmpty()).fileSize()
        assertEquals("Unused asset, ${(size + 1023) / 1024} KB: no [[bench]] opens this recording", layers.message)
    }

    @Test
    fun aReleaseIsRefusedForARecordingThatNobodyCanOpen() {
        val source = SoundTitle(root).write(SoundTitle.SCRIPT, SoundTitle.BINDING, breaks = listOf(6_400))
        val lost = root.relativize(BenchFixture(root, "lost").write().sound).toString()

        fun told(release: Boolean) =
            Emitter
                .prepare(source, CompileOptions(release = release), AssetManifest.collect(source), root)
                .compilation.problems
                .filter { it.code == ProblemCode.ASSET_UNUSED && "/bench/" in it.ref?.file.orEmpty() }
                .map { it.ref?.file to it.severity }
        assertEquals(listOf<Pair<String?, Severity>>(lost to Severity.WARNING), told(release = false))
        assertEquals(listOf<Pair<String?, Severity>>(lost to Severity.ERROR), told(release = true))
    }

    /** A recording may do without its room, but not when a question asks where it was made. */
    @Test
    fun twoRoomsAreComparedOnlyWhenBothAreInWords() {
        val marks = Regex("""\[\[bench\.mark]]\n(?:[^\[].*\n)*?layer = "ROOM"\n.*\n""")
        for (name in listOf("attic", "stair")) {
            val title = root.resolve(name)
            val rows = SoundTitle.BINDING.split("[[bench]]\n")
            val silent = rows.map { if (it.startsWith("note = \"$name\"")) it.replace(marks, "") else it }
            val source = SoundTitle(title).write(SoundTitle.SCRIPT, silent.joinToString("[[bench]]\n"), emptyList())
            val sheet = BenchFixture(title, name).sheet
            sheet.writeText(sheet.readText().replace(Regex("""\{"kind":"ROOM"[^}]*},"""), ""))
            val fault = SoundTitle.season(source).problems.single { it.code == ProblemCode.BIND_BENCH_INVALID }
            assertContains(fault.message, "No mark tells how the room of '$name' sounds")
        }
    }

    @Test
    fun aFileThatIsNoBenchSaysWhatItIs() {
        val made = recording()
        val sounds =
            mapOf(
                "has 1 of 5 channels" to opus(1, 14_000),
                "has 7 channels" to opus(7, 14_000),
                "runs for 601 s" to opus(5, 601_000),
                "has more than 96 kbps" to opus(5, 14_000, body = 168_000),
                "is not a whole Opus file" to opus(5, 14_000).copyOf(60),
                "is not the file that was measured" to opus(5, 13_980),
            )
        for ((words, bytes) in sounds) {
            Files.write(made.sound, bytes)
            refused(made.sound, words)
        }
        Files.delete(made.sound)
        assertContains(faults().single().message, "attic-layers.ogg is not there")
    }

    /** Both lengths take two rows of picture, so only the file itself can tell that the strip would run on without a sound. */
    @Test
    fun aRecordingIsAsLongAsItWasMeasured() {
        val made = recording(70_000)
        val whole = made.sheet.readText()
        for (told in listOf(79_000, 70_001, 69_999)) {
            made.sheet.writeText(whole.replace("70000", "$told"))
            refused(made.sound, "attic-layers.ogg runs for 70000 ms, and its measurements say $told ms")
        }
    }

    @Test
    fun aPictureBelongsToItsLayerAndHasAColumnForEach20Milliseconds() {
        val made = recording(40_001)
        val room = made.picture("room")
        put(room, webp(2000, 128))
        refused(room, "is 2000 x 128, and this length takes 2000 x 256")
        put(room, webp(1999, 256))
        refused(room, "is 1999 x 256")
        put(room, webp(2000, 256, shade = 9))
        refused(room, "is not the picture of this recording")
        Files.delete(room)
        refused(made.sound, "has lost attic-room.webp")
    }

    @Test
    fun theNoteAndTheBenchAreOneRecording() {
        val made = recording()
        put(made.note, opus(1, 14_000, body = 9))
        refused(made.note, "attic.ogg is not the note of these layers")
        Files.delete(made.note)
        assertContains(faults().single().message, "attic.ogg is not there")
    }

    @Test
    fun measurementsThatSomebodyChangedAreNotBelieved() {
        val made = recording()
        val whole = made.sheet.readText()
        val broken =
            listOf(
                "",
                "{}",
                whole.replace("14000", "-1"),
                whole.replace(""""left":2,"right":2""", """"left":1,"right":1"""),
                whole.replace("ROOM", "CELLAR"),
            )
        for (text in broken) {
            made.sheet.writeText(text)
            refused(made.sound, "has no measurements beside it")
            assertNull(BenchFiles(root).sidecar(AssetId("attic")))
        }
    }
}
