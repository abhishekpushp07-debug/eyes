package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.ProblemCode.BIND_CLIP_INVALID
import studio.kernel.ProblemCode.BIND_TARGET_NOT_IN_ARTIFACT
import studio.script.compiler.FilmText.GATE
import studio.script.compiler.FilmText.GATE_SEEN
import studio.script.compiler.FilmText.STORY
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.AssetRecord
import studio.script.compiler.emit.Lack
import studio.script.compiler.emit.Missing
import studio.script.compiler.emit.Need
import studio.script.compiler.emit.Placeholders
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.story.FilmTable
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Seconds, frames and sizes of the films in this file.
internal class FilmBindingTest {
    private val yard = AssetId("yard")
    private val good = AssetRecord("own work", standIn = false)

    @Test
    fun secondsBecomeTheRightFrames() {
        for ((fps, at, within) in listOf(Triple(24, 201, 12), Triple(25, 210, 13), Triple(30, 252, 15))) {
            val pack = title(300, fps).pack()
            val told = pack.interactions.flatMap { it.options }.flatMap { it.targets }
            assertContains(told, Moment(yard, at, within), "8.4 seconds at $fps")
            assertContains(told, Stretch(yard, 2 * fps, 4 * fps, fps), "2 to 4 seconds at $fps")
            assertContains(told, RegionAt(yard, 3 * fps, "bag", 9 * fps), "the bag at $fps")
            val film = assertNotNull(FilmTable.TABLE.of(pack)?.get(yard))
            assertEquals(listOf(2 * fps to 4 * fps), film.words.seen.map { it.from to it.to })
            assertEquals(listOf(fps / 2 to fps), film.words.heard.map { it.from to it.to })
            assertEquals(
                listOf(3 * fps, 9 * fps),
                film.things
                    .last()
                    .path
                    .map { it.frame },
            )
        }
    }

    @Test
    fun aRowIsHeldAgainstItsFiles() {
        val film = assertNotNull(FilmTable.TABLE.of(made().pack())?.get(yard))
        assertEquals(listOf(15, 15, 640, 360), film.size.run { listOf(frames, fps, width, height) })

        fun fault(title: FilmTitle) = title.faults().single().also { assertEquals(BIND_CLIP_INVALID, it.code) }
        val lie = fault(made().change("frames = 15", "frames = 16"))
        assertEquals("film 'yard': the row says 16 frames at 15 a second, the file has 15 frames at 15", lie.message)
        assertEquals("id = \"yard\"", FilmText.bind().lines()[assertNotNull(lie.ref).line - 1])
        assertContains(
            fault(made().change("fps = 15", "fps = 12")).message,
            "15 frames at 12 a second, the file has 15 frames at 15",
        )
        val sheet = fault(made().picture("yard-strip", 640, 480)).message
        assertContains(sheet, "4 by 3 stills, the sheet has 640 by 480 pixels")
        assertContains(fault(made().picture("yard-strip", 639, 270)).message, "639 by 270")
        val other = made().film("yard.large.mp4", "plain.mp4").faults().map { it.message }
        assertContains(other.single(), "BIND_FILM_SIDE")
        val slow = made().film("yard.mp4", "cut.mp4").faults().joinToString { it.message }
        for (name in listOf(
            "BIND_FILM_CUT",
            "BIND_FILM_PAIR",
            "the file has 40 frames at 20",
        )) {
            assertContains(slow, name)
        }
    }

    @Test
    fun theFileSaysHowLargeItIsAndWhatMayRunLonger() {
        val narrow = made().film("yard.mp4", "narrow.mp4").picture("yard-strip", 640, 360).pack()
        val size =
            FilmTable.TABLE
                .of(narrow)
                ?.get(yard)
                ?.size
        assertEquals(480 to 360, size?.width to size?.height)
        val long = FilmText.bind(200, 2).withoutPlaces()
        val told = FilmTitle(STORY, long).film("yard.mp4", "long.mp4").faults().single()
        assertContains(told.message, "BIND_FILM_LENGTH")
        val opening = FilmTitle(STORY, "[[film]]\nopening = true" + long.removePrefix("[[film]]"))
        assertEquals(emptyList(), opening.film("yard.mp4", "long.mp4").faults())
    }

    @Test
    fun wordsSayWhatIsThereAndNotWhatItProves() {
        val line = "Down, just after the gate, somebody puts a bag."
        val told = title().change("Somebody puts a bag down.", line).faults().map { it.message }
        assertEquals(listOf("film 'yard': \"$line\" gives away \"Just after the gate\""), told)
        val heard = title().change("The gate falls shut.", "It was just after the gate.").faults()
        assertEquals(emptyList(), heard, "what is said is written down as it is said")
        val wrong = title().change("Somebody puts a bag down.", "The bag itself stands there.").faults()
        assertEquals(emptyList(), wrong, "a wrong option is no secret")
        assertEquals(emptyList(), title().change(GATE, GATE_SEEN).faults(), "another film is not asked about")
    }

    /** Three misses open the list, and there every option is one line, also one that keeps a proof. */
    @Test
    fun anOptionWithoutAPlaceIsALineOfTheList() {
        val proof =
            STORY
                .replace(
                    "? When",
                    "+ P01 | Key | It fits the gate.\n? When",
                ).replace("[ok] While", "[pin P01] While")
        val question = FilmTitle(proof, short()).pack().interactions.single()
        assertEquals(List(3) { listOf(Target.Pick(it)) }, question.options.map { it.targets })
        assertEquals(1, question.options[1].pins.size)
    }

    @Test
    fun whatLiesOutsideIsNamed() {
        fun fault(
            old: String,
            new: String,
        ) = title().change(old, new).faults().let { all ->
            // A film without a name of its own is also missing at the question that opens it.
            all.singleOrNull { !it.message.startsWith("artifact names") } ?: error("$old: ${all.map { it.message }}")
        }

        for (change in listOf("to = 4.00" to "to = 11.0", "to = 1.00" to "to = 11.0", "at = 9.00" to "at = 11.0")) {
            assertContains(fault(change.first, change.second).message, "second 11.0 lies outside the film")
        }
        val end = assertNotNull(FilmTable.TABLE.of(title().change("to = 4.00", "to = 10.0").pack())?.get(yard))
        assertEquals(listOf(149), end.words.seen.map { it.to }, "the very end is the last frame")
        val shape = fault("coords = [0.5,", "coords = [0.95,")
        assertEquals(
            "film 'yard': 'bag' has no name, no shape, or leaves the film" to 2,
            shape.message to shape.ref?.line,
        )
        for ((old, new, words) in listOf(
            Triple("id = \"yard\"", "id = \"Yard\"", "Expected a name in small letters"),
            Triple("frames = 150, fps = 15", "frames = 150, fps = 0", "No film has 150 frames at 0 a second"),
            Triple("moment(yard, 8.40)", "moment(yard, 8.40, -0.6)", "Such an answer looks like moment(yard, 12.4)"),
            Triple("(yard, 2.00, 4.00, 1.00)", "(yard, 4.00, 2.00, 1.00)", "looks like stretch(yard, 12, 15.5)"),
        )) {
            val told = title().change(old, new).faults().map { it.message }
            assertTrue(told.any { words in it }, "$told")
        }
    }

    @Test
    fun aQuestionOpensOneFilmOrTwoAndAsksForNothingElse() {
        fun fault(artifact: String) = title().change("\"film(yard)\"", "\"$artifact\"").faults().single()

        for (artifact in listOf("film(roof)", "film(yard,yard)", "film(yard,gate,roof)", "yard")) {
            assertContains(fault(artifact).message, "names a film", message = artifact)
        }
        val shed =
            FilmTitle(
                STORY,
                FilmText.bind().replace(
                    GATE,
                    GATE.substringBefore("[[art]]").replace("gate", "shed") + GATE,
                ),
            )
        val three = shed.change("\"film(yard)\"", "\"film(yard,gate,shed)\"").faults().single()
        assertContains(three.message, "names a film")
        val strange = fault("film(gate)")
        assertEquals(
            BIND_TARGET_NOT_IN_ARTIFACT to "An option points outside film(gate)",
            strange.code to strange.message,
        )
    }

    /** The page of two takes stops and marks in the first one. A thing can be touched in either. */
    @Test
    fun aTimeOfTheSecondTakeAloneIsRefused() {
        val gate = "17:16 Brae: [video, 0.01] The gate.\n"
        val story = STORY.replace(gate, "").replace("? When", "$gate? When")

        fun faults(vararg changes: Pair<String, String>): List<Problem> {
            val text = FilmText.bind().replace("frames = 20,", "frames = 200,")
            return FilmTitle(story, changes.fold(text) { all, (old, new) -> all.replace(old, new) }).faults()
        }

        val turned = "\"film(yard)\"" to "\"film(gate,yard)\""
        val moment = "\"moment(yard, 8.40)\"" to "\"moment(yard, 8.40)\", \"moment(gate, 5.0)\""
        val stretch = "\"stretch(yard" to "\"stretch(gate, 2.0, 6.0)\", \"stretch(yard"
        assertEquals(
            "\"Just after the gate\" tells a time of yard alone. He answers in the time of gate, so name it there too",
            faults(turned, stretch).single().message,
        )
        assertContains(faults(turned, moment).single().message, "\"While somebody walks\" tells a time of yard alone")
        assertEquals(emptyList(), faults(turned, moment, stretch))
        assertEquals(emptyList(), faults("\"film(yard)\"" to "\"film(yard,gate)\""))
    }

    @Test
    fun oneFilmCanOpenTheEvening() {
        val pack = title().change("id = \"yard\"", "opening = true\nid = \"yard\"").pack()
        assertEquals(yard, FilmTable.TABLE.of(pack)?.opening)
        val both =
            FilmTitle(
                STORY,
                FilmText.bind().replace("[[film]]", "[[film]]\nopening = true"),
            ).faults().map { it.message }
        assertEquals(listOf("an episode has one opening film"), both)
        val gate = "[[film]]\nid = \"gate\""
        val dumb = title().change(gate, "$gate\nopening = true").faults().single()
        assertEquals("the opening film has no words for somebody who cannot see it", dumb.message)
        assertEquals("id = \"gate\"", FilmText.bind().lines()[assertNotNull(dumb.ref).line - 1])
        val late = title().change(GATE, GATE_SEEN.replaceFirst("[[film]]", "[[film]]\nopening = true"))
        assertEquals("gate", needs(late).first().id, "it comes before the first line, whatever shows it later")
    }

    @Test
    fun aReleaseAsksForEveryFileAndForWords() {
        val names = listOf("yard" to "clip", "yard-poster" to "image", "yard-strip" to "image", "gate" to "clip")
        val empty = needs(title())
        assertEquals(names, empty.take(names.size).map { it.id to it.kind })
        assertTrue(empty.all { Lack.FILE in it.lacks }, "$empty")
        assertEquals("e1.story" to 4, empty.first().place.run { file.substringAfterLast('/') to line })

        val ready = needs(made())
        assertEquals(listOf("yard", "yard-poster", "yard-strip"), ready.filter { it.lacks.isEmpty() }.map { it.id })
        assertEquals(
            names.map { it.first },
            ready.take(names.size).map { it.id },
            "the large film is no thing of its own",
        )
        val heavy = made().put("assets/clip/e1/yard.large.mp4", FilmTitle.film("plain.large.mp4").copyOf(HEAVY))
        assertContains(needs(heavy).first().lacks, Lack.LIMIT)
        for (words in listOf("[[film.seen]]", "[[film.heard]]")) {
            val block = words + short().substringAfter(words).substringBefore("[[")
            assertEquals(setOf(Lack.WORDS), needs(made().change(block, "")).first().lacks, words)
        }
        val unused = AssetManifest.collect(made().source).problems.filter { it.code == ProblemCode.ASSET_UNUSED }
        assertEquals(emptyList(), unused)
    }

    @Test
    fun aFilmWithItsRowIsAskedForOnce() {
        assertEquals(listOf("yard", "gate"), needs(title()).filter { it.kind == "clip" }.map { it.id })
        val named = packs(title()).single().header.assetRefs
        assertEquals(listOf("yard", "gate"), named.filter { it.kind == "clip" }.map { it.id })
    }

    /** The phone plays a film only by its row. Without one the bubble says "Unavailable", whatever lies in the folder. */
    @Test
    fun aFilmWithoutItsRowIsNotReadyWhateverLiesInTheFolder() {
        val row = GATE.substringBefore("[[art]]")
        val rowless = made().film("gate.mp4", "plain.mp4").change(row, "")
        val gate = needs(rowless).filter { it.id == "gate" }
        assertEquals(listOf("clip"), gate.map { it.kind }, "it is a film and no picture")
        assertEquals(setOf(Lack.ROW), gate.single().lacks)
        assertEquals("e1.story" to 9, gate.single().place.run { file.substringAfterLast('/') to line })

        val art = GATE.substringAfterLast("[[art]]")
        val nameless = made().film("clip-e1-l9-1.mp4", "plain.mp4").change(row, "").change("[[art]]$art", "")
        assertEquals(setOf(Lack.ROW), needs(nameless).single { it.id == "clip-e1-l9-1" }.lacks)
    }

    private fun needs(title: FilmTitle): List<Need> {
        val shelf = AssetManifest.collect(title.source)
        return Missing(shelf) { good }.needs(listOf(title.season()), packs(title))
    }

    private fun packs(title: FilmTitle): List<EpisodePack> {
        val shelf = AssetManifest.collect(title.source)
        return assertNotNull(Placeholders.resolve(title.source, title.season(), shelf).getOrNull())
    }

    /** With all its files, which last a second: too short for a fair answer, so its options have none. */
    private fun made(): FilmTitle =
        FilmTitle(STORY, short())
            .film("yard.mp4", "plain.mp4")
            .film("yard.large.mp4", "plain.large.mp4")
            .picture("yard-strip", 640, 270)
            .picture("yard-poster", 960, 540)

    private fun short() = FilmText.bind(15, 15, 0.1).withoutPlaces()

    private fun String.withoutPlaces() = lines().filterNot { it.startsWith("targets") }.joinToString("\n")

    private fun title(
        frames: Int = 150,
        fps: Int = 15,
        second: Double = 1.0,
    ) = FilmTitle(STORY, FilmText.bind(frames, fps, second))

    private companion object {
        const val HEAVY = 25 * 1024 * 1024
    }
}
