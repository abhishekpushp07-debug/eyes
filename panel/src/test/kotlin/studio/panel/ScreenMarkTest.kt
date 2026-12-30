@file:Suppress("MagicNumber")

package studio.panel

import studio.script.model.PhoneColors
import studio.script.model.seal.BuildMark
import java.util.Random
import java.util.stream.IntStream
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Of the mark `0000-0000`, in the first version. */
private const val TILE_OF_NOUGHTS = 996588335

internal class ScreenMarkTest {
    private val random = Random(57)
    private val panel = List(30) { mark(random) }

    private val ways: List<(ScreenPicture, Int) -> ScreenPicture> =
        listOf(
            { picture, _ -> picture.jpeg(60) },
            { picture, _ -> picture.smaller(0.6f).jpeg(60) },
            { picture, tester -> picture.lessAThird(tester).jpeg(60) },
            { picture, tester -> picture.lessAThird(tester).smaller(0.6f).jpeg(60) },
        )

    @Test
    fun thirtyTestersAreNamedAfterJpegScalingAndACut() {
        val seen =
            together(panel.size * 2) { at ->
                val tester = at % panel.size
                val shot = chat(Random(at.toLong()), dark = at < panel.size).under(ScreenMark.tile(panel[tester]))
                ways.minOf { way ->
                    val found = ScreenMark.find(way(shot, tester), panel)
                    assertEquals(panel[tester], found?.mark, "picture $at, way ${ways.indexOf(way)}: $found")
                    found?.sure ?: 0.0
                }
            }
        report("the right name, weakest of ${seen.size * ways.size}: ${seen.min()}")
    }

    @Test
    fun twoHundredForeignPicturesNameNobody() {
        val seen =
            together(200) { at ->
                val picture = foreign(Random(at.toLong()), at % 8)
                ScreenMark.strongest(picture, panel)?.sure ?: 0.0
            }
        assertTrue(seen.max() < SURE - 1.5, "the margin to $SURE shrank to ${seen.max()}")
        for (kind in 0..<8) assertNull(ScreenMark.find(foreign(Random(kind.toLong()), kind), panel), "kind $kind")
        report("nobody, strongest of ${seen.size}: ${seen.max()}")
    }

    @Test
    fun noValueMovesByMoreThanThreeSteps() {
        val ramp = ScreenPicture(1024, 512, IntArray(1024 * 512) { it % 256 * 0x010101 })
        for (mark in panel) {
            val marked = ramp.under(ScreenMark.tile(mark))
            val moved =
                ramp.points.indices.maxOf { at ->
                    listOf(
                        16,
                        8,
                        0,
                    ).maxOf { abs((ramp.points[at] shr it and 0xff) - (marked.points[at] shr it and 0xff)) }
                }
            assertEquals(ScreenMark.DEEPEST - 1, moved, "one step is left to the rounding of a phone")
        }
    }

    @Test
    fun aMarkIsOneSmallTileAndTheSameEveryTime() {
        val (one, other) = panel
        assertEquals(256, ScreenMark.tile(one).size)
        assertEquals(ScreenMark.tile(one).toList(), ScreenMark.tile(one).toList())
        assertNotEquals(ScreenMark.tile(one).toList(), ScreenMark.tile(other).toList())
    }

    /** A picture may leak from a build that is a year old. Whoever changes the tile has to keep the old one readable too. */
    @Test
    fun theTileOfAMarkIsTheSameInEveryVersion() {
        val mark = checkNotNull(BuildMark.of("0000-0000"))
        assertEquals(TILE_OF_NOUGHTS, ScreenMark.tile(mark).contentHashCode())
    }

    @Test
    fun nothingToReadNamesNobody() {
        assertNull(ScreenMark.find(ScreenPicture(1, 1, IntArray(1)), panel))
        assertNull(ScreenMark.find(ScreenPicture(600, 900, IntArray(600 * 900) { 0xffffff }), panel))
        assertNull(ScreenMark.find(chat(random, dark = true).under(ScreenMark.tile(panel.first())), emptyList()))
    }

    private fun mark(random: Random): BuildMark = BuildMark.create(ByteArray(BuildMark.LENGTH).also(random::nextBytes))

    private fun ScreenPicture.lessAThird(tester: Int): ScreenPicture =
        when (tester % 4) {
            0 -> cut(top = 0.34f)
            1 -> cut(bottom = 0.66f)
            2 -> cut(left = 0.34f)
            else -> cut(top = 0.1f, bottom = 0.9f, left = 0.08f, right = 0.9f)
        }

    /** Everything a stranger might hand in, the mark of somebody outside the panel among it. */
    private fun foreign(
        random: Random,
        kind: Int,
    ): ScreenPicture =
        when (kind) {
            0, 1 -> chat(random, dark = kind == 0).jpeg(60)
            2, 3 -> chat(random, dark = kind == 2).under(ScreenMark.tile(mark(random))).jpeg(80)
            4 -> scene(random) { x, y -> 120f + 100f * sin(x * 5 + random.nextFloat() / 9) * sin(y * 7) }
            5 -> scene(random) { x, y -> 40f + 90f * x + 100f * y }
            6 -> scene(random) { x, y -> 250f - ((x * 16).toInt() + (y * 34).toInt()) % 2 * 2 }
            else -> scene(random) { _, _ -> 230f + random.nextInt(3) }
        }

    /** A slow wash of light, waves of a random length over it, and what JPEG leaves of them. */
    private fun scene(
        random: Random,
        light: (Float, Float) -> Float,
    ): ScreenPicture {
        val width = 480 + random.nextInt(400)
        val height = width * (1 + random.nextInt(2)) + random.nextInt(300)
        val waves = 3 + random.nextFloat() * 60
        val depth = random.nextInt(4)
        return ScreenPicture(
            width,
            height,
            IntArray(width * height) {
                val x = (it % width).toFloat() / width
                val y = (it / width).toFloat() / height
                (light(x, y) + depth * sin(waves * x) * sin(waves * y * 2)).toInt().coerceIn(0, 255) * 0x010101
            },
        ).jpeg(60)
    }

    private fun together(
        count: Int,
        one: (Int) -> Double,
    ): List<Double> =
        IntStream
            .range(0, count)
            .parallel()
            .mapToObj(one)
            .toList()

    private fun report(line: String) = System.err.appendLine("ScreenMark: $line")
}

/** A conversation in the phone's own colours: a head, bubbles on both sides and strokes where letters would stand. */
private fun chat(
    random: Random,
    dark: Boolean,
    width: Int = 720,
    height: Int = 1600,
): ScreenPicture {
    val colours = PhoneColors.defaults(dark).mapValues { it.value.toInt() and 0xffffff }
    val dp = width / 360
    val shot = ScreenPicture(width, height, IntArray(width * height))
    shot.box(0, 0, width to height, colours.getValue("surface0"))
    shot.box(0, 24 * dp, width to 56 * dp, colours.getValue("surface1"))
    shot.letters(random, 60 * dp, 44 * dp, 12, colours.getValue("onSurfaceHigh"))
    var top = 90 * dp
    while (top < height) {
        val mine = random.nextInt(9) < 4
        val lines = 1 + random.nextInt(3)
        val wide = (60 + random.nextInt(200)) * dp
        val left = if (mine) width - wide - 10 * dp else 10 * dp
        shot.box(left, top, wide to (20 * lines + 22) * dp, colours.getValue(if (mine) "bubbleOut" else "bubbleIn"))
        val ink = colours.getValue(if (mine) "onBubbleOut" else "onBubbleIn")
        repeat(lines) { shot.letters(random, left + 12 * dp, top + (8 + 20 * it) * dp, wide / dp / 8 - 3, ink) }
        top += (20 * lines + 26 + random.nextInt(10)) * dp
    }
    return shot
}

private fun ScreenPicture.letters(
    random: Random,
    left: Int,
    top: Int,
    count: Int,
    ink: Int,
) {
    val dp = width / 360
    repeat(count) {
        if (random.nextInt(6) == 0) return@repeat
        val x = left + it * 8 * dp
        box(x + random.nextInt(4) * dp, top, 3 * dp / 2 to 11 * dp, ink)
        box(x, top + random.nextInt(10) * dp, 6 * dp to 3 * dp / 2, ink)
    }
}
