package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.ProblemCode
import studio.kernel.ProblemCode.BIND_CLIP_INVALID
import studio.kernel.ProblemCode.BIND_TARGET_NOT_IN_ARTIFACT
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.AssetRecord
import studio.script.compiler.emit.Lack
import studio.script.compiler.emit.Missing
import studio.script.compiler.emit.Need
import studio.script.compiler.emit.Placeholders
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Stretch
import studio.script.model.story.FilmTable
import java.util.Locale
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
                    .single()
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
        assertEquals("id = \"yard\"", bind().lines()[assertNotNull(lie.ref).line - 1])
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
    fun wordsSayWhatIsThereAndNotWhatItProves() {
        val line = "Down, just after the gate, somebody puts a bag."
        val told = title().change("Somebody puts a bag down.", line).faults().map { it.message }
        assertEquals(listOf("film 'yard': \"$line\" gives away \"Just after the gate\""), told)
        val heard = title().change("The gate falls shut.", "It was just after the gate.").faults()
        assertEquals(emptyList(), heard, "what is said is written down as it is said")
    }

    @Test
    fun whatLiesOutsideIsNamed() {
        fun fault(
            old: String,
            new: String,
        ) = title().change(old, new).faults().let { all ->
            all.singleOrNull()
                ?: error("$old: ${all.map { it.message }}")
        }

        assertContains(fault("to = 4.00", "to = 12.0").message, "second 12.0 lies outside the film")
        val shape = fault("coords = [0.5,", "coords = [0.95,")
        assertEquals(
            "film 'yard': 'bag' has no name, no shape, or leaves the film" to 2,
            shape.message to shape.ref?.line,
        )
        for ((old, new, words) in listOf(
            Triple("id = \"yard\"", "id = \"Yard\"", "'Yard' cannot name a file"),
            Triple("frames = 150, fps = 15", "frames = 150, fps = 0", "No film has 150 frames at 0 a second"),
        )) {
            val told = title().change(old, new).faults().map { it.message }
            assertTrue(told.any { words in it }, "$told")
        }
        for (artifact in listOf("film(roof)", "film(yard,yard)", "film(yard,gate,roof)", "yard")) {
            assertContains(fault("\"film(yard)\"", "\"$artifact\"").message, "names a film", message = artifact)
        }
        val strange = fault("\"film(yard)\"", "\"film(gate)\"")
        assertEquals(
            BIND_TARGET_NOT_IN_ARTIFACT to "An option points outside film(gate)",
            strange.code to strange.message,
        )
    }

    @Test
    fun oneFilmCanOpenTheEvening() {
        val pack = title().change("id = \"yard\"", "opening = true\nid = \"yard\"").pack()
        assertEquals(yard, FilmTable.TABLE.of(pack)?.opening)
        val both = FilmTitle(STORY, bind().replace("[[film]]", "[[film]]\nopening = true")).faults().map { it.message }
        assertEquals(listOf("an episode has one opening film"), both)
        val gate = "[[film]]\nid = \"gate\""
        val dumb = title().change(gate, "$gate\nopening = true").faults().single()
        assertEquals("the opening film has no words for somebody who cannot see it", dumb.message)
        assertEquals("id = \"gate\"", bind().lines()[assertNotNull(dumb.ref).line - 1])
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

    private fun needs(title: FilmTitle): List<Need> {
        val shelf = AssetManifest.collect(title.source)
        val season = title.season()
        val packs = assertNotNull(Placeholders.resolve(title.source, season, shelf).getOrNull())
        return Missing(shelf) { good }.needs(listOf(season), packs)
    }

    /** With all its files, which last a second: too short for a fair answer, so its options have none. */
    private fun made(): FilmTitle =
        FilmTitle(STORY, short())
            .film("yard.mp4", "plain.mp4")
            .film("yard.large.mp4", "plain.large.mp4")
            .picture("yard-strip", 640, 270)
            .picture("yard-poster", 960, 540)

    private fun short() = bind(15, 15, 0.1).lines().filterNot { it.startsWith("targets") }.joinToString("\n")

    private fun title(
        frames: Int = 150,
        fps: Int = 15,
        second: Double = 1.0,
    ) = FilmTitle(STORY, bind(frames, fps, second))

    private fun bind(
        frames: Int = 150,
        fps: Int = 15,
        second: Double = 1.0,
    ): String {
        fun at(seconds: Double) = "%.2f".format(Locale.ROOT, seconds * second)
        return """
            |[[film]]
            |id = "yard"
            |size = { frames = $frames, fps = $fps }
            |poster = "yard-poster"
            |strip = { sheet = "yard-strip", columns = 4, rows = 3, count = 12 }
            |[[film.seen]]
            |from = ${at(2.0)}
            |to = ${at(4.0)}
            |text = "Somebody puts a bag down."
            |[[film.heard]]
            |from = ${at(0.5)}
            |to = ${at(1.0)}
            |text = "The gate falls shut."
            |[[film.things]]
            |id = "bag"
            |label = "bag"
            |path = [{ at = ${at(
            3.0,
        )}, coords = [0.5, 0.5, 0.1, 0.1] }, { at = ${at(9.0)}, coords = [0.6, 0.5, 0.1, 0.1] }]
            |$GATE
            |[[choice]]
            |at = "When does the bag appear?"
            |present = "tool"
            |tool = "film"
            |artifact = "film(yard)"
            |[[choice.option]]
            |at = "Just after"
            |targets = ["moment(yard, ${at(8.4)})"]
            |[[choice.option]]
            |at = "While somebody"
            |targets = ["stretch(yard, ${at(2.0)}, ${at(4.0)}, ${at(1.0)})"]
            |[[choice.option]]
            |at = "The bag"
            |targets = ["thing(yard, bag)"]
            |
            """.trimMargin()
    }

    private companion object {
        const val HEAVY = 25 * 1024 * 1024
        const val GATE =
            """[[film]]
id = "gate"
size = { frames = 20, fps = 20 }
poster = "gate-poster"
strip = { sheet = "gate-strip", columns = 4, rows = 3, count = 12 }
[[art]]
at = 'message(brae, 17:14, "[video")'
assets = ["yard"]
[[art]]
at = 'message(brae, 17:16, "[video")'
assets = ["gate"]"""
        const val STORY =
            """* 17:10 · You are at the depot · alone
@ Brae
17:14 Brae: [video, 0.01] The yard.
? When does the bag appear?
- [ok] Just after the gate => Brae: "There."
- [ok] While somebody walks => Brae: "There, too."
- [x] The bag itself => Brae: "That is no time."
17:16 Brae: [video, 0.01] The gate.
"""
    }
}
