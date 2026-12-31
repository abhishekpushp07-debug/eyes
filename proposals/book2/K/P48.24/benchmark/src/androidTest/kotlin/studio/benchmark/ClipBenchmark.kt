package studio.benchmark

import java.util.Random

/** Offline P48.24 projection. Values are staged inputs, never device evidence. */
internal object ClipBenchmark {
    enum class Tier(val first: Long?, val seek: Long?, val step: Long?) {
        Lite(null, null, null),
        Floor(600, 300, 200),
        Mid(null, null, null),
        Reference(300, 150, 100),
    }

    data class Seek(val requested: Int, val printed: Int?, val elapsedNs: Long)

    enum class Exit { BEGIN_EPISODE, RETURN_TO_TITLE }

    /** Times are offsets from cold launch. Only an accepted skip sets skipAtNs. */
    data class Opening(
        val phone: Int, val run: Int, val build: Int, val replay: Boolean,
        val skipAtNs: Long?, val exit: Exit?, val exitAtNs: Long?, val lockAtNs: Long?,
    )

    data class Run(
        val phone: Int, val run: Int, val build: Int, val tier: Tier,
        val firstMovingNs: Long, val seeks: List<Seek>,
        val stepFrom: Int, val stepPrinted: Int?, val stepNs: Long,
        val playbackSeconds: Int, val dropped: Int,
        val beforePssKiB: Long, val openPssKiB: Long, val closedPssKiB: Long,
        val playAndStepSeconds: Int, val startChargePermille: Int, val endChargePermille: Int,
        val startDeciC: Int, val peakDeciC: Int,
        val coldToFilmNs: Long, val skipToLockNs: Long,
    )

    data class Reading(val value: Long?, val maximum: Long? = null) {
        val withinTarget: Boolean? get() = if (value == null || maximum == null) null else value <= maximum
    }

    data class Report(
        val trace: Run, val rows: Map<String, Reading>,
        val frameCount: Int, val seed: Long, val keyFrame: Int, val opening: Opening,
    )

    // Fixed Java RNG, partial Fisher-Yates. Bound storage by the P48.05 and P48.06 limits.
    fun requests(frameCount: Int, seed: Long): List<Int> {
        require(frameCount in 50..90_000)
        val frames = IntArray(frameCount) { it }
        val random = Random(seed)
        return List(50) { i ->
            val j = i + random.nextInt(frameCount - i)
            val next = frames[j]
            frames[j] = frames[i]
            next
        }
    }

    fun compare(
        frameCount: Int, seed: Long, keyFrame: Int, entry: Run, everyday: Run,
        entryOpening: Opening, everydayOpening: Opening,
    ): Map<String, Report> {
        val targets = requests(frameCount, seed)
        require(keyFrame in 0 until frameCount - 1)
        require(entry.build == everyday.build && entry.phone != everyday.phone && entry.run != everyday.run)
        fun capture(run: Run, opening: Opening) =
            report(run.copy(seeks = run.seeks.toList()), opening, targets, keyFrame, frameCount, seed)
        return mapOf("Entry" to capture(entry, entryOpening), "Everyday" to capture(everyday, everydayOpening))
    }

    private fun millis(ns: Long): Long {
        require(ns > 0)
        return 1 + (ns - 1) / 1_000_000
    }

    private fun report(
        trace: Run, opening: Opening, targets: List<Int>, keyFrame: Int, frameCount: Int, seed: Long,
    ): Report = with(trace) {
        require(opening.phone == phone && opening.run == run && opening.build == build)
        require(!opening.replay && opening.exit == Exit.BEGIN_EPISODE)
        val skip = requireNotNull(opening.skipAtNs)
        val exit = requireNotNull(opening.exitAtNs)
        val lock = requireNotNull(opening.lockAtNs)
        require(coldToFilmNs > 0 && coldToFilmNs <= skip && skip <= exit && exit <= lock)
        require(lock - skip == skipToLockNs)
        require(phone > 0 && run > 0 && build > 0)
        require(seeks.size == 50 && seeks.map { it.requested } == targets)
        require(stepFrom == keyFrame + 1)
        require(playbackSeconds == 60 && dropped >= 0)
        require(beforePssKiB > 0 && openPssKiB > 0 && closedPssKiB > 0)
        require(playAndStepSeconds == 600 && peakDeciC >= startDeciC)
        require(startChargePermille in 0..1000 && endChargePermille in 0..startChargePermille)

        val wrong = seeks.count { it.printed != it.requested }.toLong()
        val seekMs = seeks.maxOf { millis(it.elapsedNs) }.takeIf { wrong == 0L }
        val stepMs = millis(stepNs).takeIf { stepPrinted == keyFrame }
        Report(trace, mapOf(
            "firstFrameMs" to Reading(millis(firstMovingNs), tier.first),
            "seekMs" to Reading(seekMs, tier.seek),
            "stepBackMs" to Reading(stepMs, tier.step),
            "droppedPerMin" to Reading(dropped.toLong(), 3),
            "wrongSeeksOf50" to Reading(wrong, 0),
            "openDeltaKiB" to Reading(openPssKiB - beforePssKiB),
            "closedDeltaKiB" to Reading(closedPssKiB - beforePssKiB),
            "chargeDropPermille" to Reading((startChargePermille - endChargePermille).toLong()),
            "peakRiseDeciC" to Reading(peakDeciC.toLong() - startDeciC),
            "coldToFilmMs" to Reading(millis(coldToFilmNs)),
            "skipToLockMs" to Reading(millis(skipToLockNs)),
        ), frameCount, seed, keyFrame, opening)
    }
}
