package studio.script.compiler

import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.emit.Emitter
import studio.script.compiler.lower.lowerMessage
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.MediaMessage
import studio.script.compiler.resolve.MediaTags
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MediaTagsTest {
    @Test
    fun matchesTheMediaInventoryAndPreservesTheForwardedCaption() {
        val episodes = AstFixture.load().episodes
        val rows = mutableListOf<List<String>>()
        val durations = mutableListOf<Int>()
        for (episode in episodes) record(episode, rows, durations)
        val expected =
            Files
                .readAllLines(Fixtures.repoRoot().resolve("titles/_fixtures/golden/tareekh/media.tsv"))
                .drop(HEADER_ROWS)
                .map { it.split('\t').take(FIELDS) }
        assertEquals(expected, rows)
        assertEquals(VOICE_SECONDS, durations)
    }

    @Test
    fun readsMediaFormsAndPreservesOrdinaryAndUnknownBrackets() {
        val content = "[2 photos] [screenshots] [2 scans] [video loop stage] [location pin] [audio] [ordinary]"
        val result =
            MediaTags.extract(
                Item.Message("09:00", "ME", content, true, SourceRef("fixture.story", MEDIA_LINE)),
            )

        assertEquals("[audio] [ordinary]", result.value.caption)
        assertEquals(
            listOf(
                Media.Photo(PAIR),
                Media.Screenshot(SINGLE),
                Media.Scan(PAIR),
                Media.VideoLoop("stage"),
                Media.LocationPin,
            ),
            result.value.media,
        )
        assertEquals(ProblemCode.SEMANTIC_MEDIA_TAG_UNKNOWN, result.warnings.single().code)
        assertContains(result.warnings.single().message, "voice note")
    }

    @Test
    fun aFilmHasItsLengthAndKeepsItsCaption() {
        val film = read("[video, 1.24] the gate")
        assertEquals(MediaMessage("the gate", listOf(Media.Video(FILM_SECONDS))), film.value)
        assertEquals(emptyList(), film.warnings)
        val body = Body.Media("video", seconds = FILM_SECONDS, caption = "the gate")
        val from = ContactId("guest")
        assertEquals(
            listOf(body),
            lowerMessage(message("[video, 1.24] the gate"), from, film.value, null).map {
                (it as Op.Say).body
            },
        )
        assertEquals(listOf(Media.VideoLoop("")), read("[video loop]").value.media)
        for (wrong in listOf("[video, 1.75]", "[video, 1.5]", "[video,1.24]", "[Videos, 1.24]", "[video]")) {
            val result = read(wrong)
            assertEquals(MediaMessage(wrong, emptyList()), result.value)
            assertEquals(ProblemCode.SEMANTIC_MEDIA_TAG_UNKNOWN, result.warnings.single().code)
        }
    }

    /** As long as `tools/video/intake.py` lets a film in. */
    @Test
    fun aFilmOverNinetySecondsIsNamedAtItsLine() {
        assertEquals(emptyList(), read("[video, 1.30]").warnings)
        val long = read("[video, 1.31] the gate").warnings.single()
        assertEquals(ProblemCode.BIND_CLIP_INVALID to Severity.WARNING, long.code to long.severity)
        assertEquals(
            "[video, 1.31] runs 91 seconds and may run 90. Cut the film, or send it in two messages",
            long.message,
        )
        assertEquals(emptyList(), read("[voice note, 1.31]").warnings)
    }

    @Test
    fun aFilmThatRunsTooLongStandsInADraftAndStopsARelease() {
        val copy = createTempDirectory()
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        mini.toFile().copyRecursively(copy.toFile())
        val script = copy.resolve("seasons/s1/e1.story")
        val lines = Files.readAllLines(script)
        val place = lines.indexOf("23:50 Nell: Someone just returned the book we lost last year.")
        Files.write(script, lines.take(place) + "23:50 Nell: [video, 1.31] The gate." + lines.drop(place))
        val source = assertNotNull(ManifestReader.read(copy).getOrNull())

        fun told(done: Outcome<Path>): List<Pair<Severity, Int?>> {
            val films = done.problemsOrEmpty().filter { it.code == ProblemCode.BIND_CLIP_INVALID }
            return films.map { it.severity to it.ref?.line }
        }
        val draft = Emitter.emit(source, createTempDirectory())
        assertNotNull(draft.getOrNull(), "a draft is built")
        assertEquals(listOf(Severity.WARNING to place.inc()), told(draft))
        val release = Emitter.emit(source, createTempDirectory(), CompileOptions(release = true))
        assertNull(release.getOrNull())
        assertEquals(listOf(Severity.ERROR to place.inc()), told(release))
    }

    /** The first two would send an empty message. The last two only begin like a tag, and nobody wants to read a warning there. */
    @Test
    fun aNumberNobodyMeansIsNamedAndAnOrdinaryWordIsNot() {
        for (tag in listOf(
            "[voice note, 99999999.00]",
            "[0 photos]",
            "[voice note, 0.00]",
            "[video, 0.00]",
            "[forwarded: ]",
        )) {
            val result = read("$tag Look.")
            assertEquals("$tag Look." to emptyList<Media>(), result.value.run { caption to media })
            assertEquals(listOf(ProblemCode.SEMANTIC_MEDIA_TAG_UNKNOWN), result.warnings.map { it.code }, tag)
        }
        for (words in listOf("[photographer unknown]", "[filed]")) {
            val result = read(words)
            assertEquals(words to emptyList<Media>(), result.value.run { caption to media })
            assertEquals(emptyList(), result.warnings, words)
        }
    }

    /** Somebody who writes stories puts a colon into a time and a capital at the start. */
    @Test
    fun aTagThatIsNearlyRightIsShownAsItShouldBe() {
        val near =
            mapOf(
                "[video, 1:24]" to "[video, 1.24]",
                "[Voice note,0.38]" to "[voice note, 0.38]",
                "[ Photo ]" to "[photo]",
                "[2 PHOTOS]" to "[2 photos]",
            )
        for ((typed, right) in near) {
            val says = read("$typed Look.").warnings.single().message
            assertContains(says, "Unsupported media tag '$typed'. Did you mean '$right'? Supported tags are [photo]")
        }
        for (typed in listOf("[two photos]", "[a photo]", "[selfie]", "[picture of the gate]", "[२ photos]")) {
            assertEquals("$typed Look.", read("$typed Look.").value.caption)
            assertContains(read("$typed Look.").warnings.single().message, "tag '$typed'. Supported tags are")
        }
    }

    /** The bracket that closes a tag is lost easily, and the player would read the rest of it. */
    @Test
    fun aTagWithoutItsEndIsNamed() {
        val result = read("See [photo of the gate")
        assertEquals("See [photo of the gate" to emptyList<Media>(), result.value.run { caption to media })
        assertContains(result.warnings.single().message, "Unsupported media tag '[photo of the gate'.")
        assertContains(read("[photo").warnings.single().message, "Did you mean '[photo]'?")
        assertEquals(emptyList(), read("See [the gate").warnings)
        assertEquals("See [the gate", read("See [the gate").value.caption)
    }

    private fun read(text: String) = MediaTags.extract(message(text))

    private fun message(text: String) = Item.Message("09:00", "ME", text, true, SourceRef("fixture.story", MEDIA_LINE))

    private fun record(
        episode: EpisodeAst,
        rows: MutableList<List<String>>,
        durations: MutableList<Int>,
    ) {
        val extracted = MediaTags.extract(episode)
        assertEquals(emptyList(), extracted.warnings)
        for (item in episode.items.filterIsInstance<Item.Message>()) {
            val message = extracted.value.getValue(item.ref)
            for (tag in message.media) {
                rows.add(listOf(episode.number.toString(), item.ref.line.toString(), item.who, kind(tag)))
                if (tag is Media.Voice) durations.add(tag.seconds)
            }
            if (episode.number == FIRST_EPISODE && Media.ForwardedLabel in message.media) {
                assertEquals(item.text.removePrefix("[forwarded]").trim(), message.caption)
            }
        }
    }

    private fun kind(media: Media): String =
        when (media) {
            is Media.Photo -> "photo"
            is Media.Screenshot -> "screenshot"
            is Media.Scan -> "scan"
            is Media.VideoLoop -> "loop"
            is Media.Video -> "video"
            Media.LocationPin -> "pin"
            is Media.Voice -> "voice"
            is Media.ForwardBundle -> "forward.bundle"
            Media.ForwardedLabel -> "forward.label"
        }

    private companion object {
        const val FIRST_EPISODE = 1
        const val FIELDS = 4
        const val HEADER_ROWS = 1
        const val MEDIA_LINE = 2
        const val SINGLE = 1
        const val PAIR = 2
        const val FILM_SECONDS = 84
        const val SHORT_VOICE_SECONDS = 38
        const val MEDIUM_VOICE_SECONDS = 72
        const val LONG_VOICE_SECONDS = 130
        val VOICE_SECONDS = listOf(SHORT_VOICE_SECONDS, MEDIUM_VOICE_SECONDS, LONG_VOICE_SECONDS)
    }
}
