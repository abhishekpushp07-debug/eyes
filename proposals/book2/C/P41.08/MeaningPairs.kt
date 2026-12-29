package studio.ui.kit.color

import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt

internal data class MeaningPair(val site: String, val firstToken: String, val secondToken: String)

// Final opaque sRGB (0xRRGGBB) for the two states in one capture configuration.
internal data class MeaningSample(val pair: MeaningPair, val firstRgb: Int, val secondRgb: Int)

// A fresh sample per capture keeps old cue reviews from approving a different layout with identical colours.
internal class VisibleCues(val sample: MeaningSample, val ids: Pair<String, String>)

internal object MeaningPairs {
    private const val MIN_DELTA_OK = 0.25
    private val cues = mapOf(
        MeaningPair("delivery", "onSurfaceMedium", "accent") to ("Check" to "DoubleCheck"),
        MeaningPair("clockLanes", "accent", "danger") to ("laneA" to "laneB"),
        MeaningPair("pinKinds", "pin", "accent") to ("Pin" to "PinFilled"),
        MeaningPair("placement", "proofRight", "proofWrong") to ("Check" to "Close"),
        MeaningPair("inbox", "onSurfaceHigh", "onSurfaceMedium") to ("unread" to "read"),
        MeaningPair("call", "accent", "onSurfaceMedium") to ("live" to "ended"),
        MeaningPair("captions", "accent", "onSurfaceHigh") to ("speakerA" to "speakerB")
    )

    // Run once per theme. The host supplies independently observed uses and reviewed visible cue IDs.
    fun audit(
        samples: List<MeaningSample>,
        tokenNames: Set<String>,
        golden: (MeaningSample) -> VisibleCues? = { null }
    ): List<String> = buildList {
        val known = tokenNames.toSet()
        val seen = mutableSetOf<MeaningPair>()
        for (sample in samples.toList()) {
            val (pair, first, second) = sample
            val expected = cues[pair]
            when {
                !seen.add(pair) -> add("${pair.site} duplicate")
                expected == null -> add("${pair.site} unlisted pair")
                pair.firstToken !in known || pair.secondToken !in known -> add("${pair.site} unknown token")
                first !in 0..0xffffff || second !in 0..0xffffff -> add("${pair.site} invalid RGB")
                expected.first != expected.second &&
                    golden(sample)?.let { it.sample === sample && it.ids == expected } == true -> Unit
                else -> for (vision in Vision.entries) {
                    if (vision.distance(first, second) < MIN_DELTA_OK) add("${pair.site} ${vision.name}")
                }
            }
        }
        for (missing in cues.keys - seen) add("${missing.site} missing")
    }
}

// Machado, Oliveira and Fernandes (2009), severity 1.0. Tritan is an approximation.
internal enum class Vision(private vararg val matrix: Double) {
    Protan(
        0.152286, 1.052583, -0.204868,
        0.114503, 0.786281, 0.099216,
        -0.003882, -0.048116, 1.051998
    ),
    Deutan(
        0.367322, 0.860646, -0.227968,
        0.280085, 0.672501, 0.047413,
        -0.011820, 0.042940, 0.968881
    ),
    Tritan(
        1.255528, -0.076749, -0.178779,
        -0.078411, 0.930809, 0.147602,
        0.004733, 0.691367, 0.303900
    );

    fun distance(first: Int, second: Int): Double {
        val a = simulate(first)
        val b = simulate(second)
        return sqrt(a.indices.sumOf { (a[it] - b[it]).pow(2) })
    }

    private fun simulate(rgb: Int): DoubleArray {
        fun linear(shift: Int): Double {
            val v = ((rgb shr shift) and 255) / 255.0
            return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        val red = linear(16)
        val green = linear(8)
        val blue = linear(0)
        fun row(i: Int) = (matrix[i] * red + matrix[i + 1] * green + matrix[i + 2] * blue).coerceIn(0.0, 1.0)
        val r = row(0)
        val g = row(3)
        val b = row(6)
        // Ottosson's linear sRGB to Oklab transform (2021).
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        return doubleArrayOf(
            0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
            1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
            0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        )
    }
}
