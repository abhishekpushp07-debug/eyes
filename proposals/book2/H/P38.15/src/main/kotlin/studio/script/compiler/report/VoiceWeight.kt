package studio.script.compiler.report

/** Build-only voicing alternatives for one season. Supply each distinct spoken line once across branches. */
public object VoiceWeight {
    public enum class Kind { VOICE_NOTE, RECORDING, CALL, SCENE, STREAM }

    /** One whole written note with its transcript line count, or one resolved speech-profile line. */
    public data class Speech(
        val speaker: String,
        val kind: Kind,
        val noteTag: String? = null,
        val profileMs: Int? = null,
        val lines: Int = 1,
    )

    public data class Season(
        val media: MediaBudget,
        val episodes: Map<Int, List<Speech>>,
        val kbps: List<Int> = listOf(24, 32, 40),
    )

    /** All measured paths and the audio paths explicitly used outside speech in one source episode. */
    public data class EpisodeMedia(
        val uses: Set<MediaBudget.Asset>,
        val retainedAudio: Set<MediaBudget.Asset>,
    )

    private enum class Level(val basis: String) {
        NOTES("script"), EVERYTHING("estimated (profile + script)"), NOTHING("no speech"),
    }

    private val tag = Regex("([0-9]{1,8})[.]([0-5][0-9])")
    private data class Part(val speech: Speech, val ms: Long)

    private fun Speech.resolve(): Part? {
        if (speaker.isBlank() || speaker.any { it.isISOControl() || it == '\u2028' || it == '\u2029' }) return null
        if (kind != Kind.VOICE_NOTE) {
            if (noteTag != null || profileMs == null || profileMs <= 0 || lines != 1) return null
            return Part(this, profileMs.toLong())
        }
        if (profileMs != null || lines <= 0) return null
        val (minutes, seconds) = tag.matchEntire(noteTag ?: return null)?.destructured ?: return null
        val duration = minutes.toLong() * 60 + seconds.toLong()
        if (duration == 0L) return null
        return Part(this, duration * 1000)
    }

    private data class Total(val ms: Long, val lines: Long) {
        override fun toString(): String =
            "${ms.toBigDecimal().movePointLeft(3).stripTrailingZeros().toPlainString()}\t$lines"

        // Decimal kbps is bits per millisecond. Round up once per episode.
        fun bytes(rate: Int): Long = Math.addExact(Math.multiplyExact(ms, rate.toLong()), 7L) / 8
    }

    private fun List<Part>.total(): Total = Total(
        fold(0L) { sum, part -> Math.addExact(sum, part.ms) },
        fold(0L) { sum, part -> Math.addExact(sum, part.speech.lines.toLong()) },
    )

    /** Compatibility path for callers that treat every measured voice path as speech only. */
    public fun report(season: Season): String? = project(season, emptyMap())

    /** Compare checked pack selections with an independent source roster from the same season and edition. */
    public fun report(
        season: Season,
        retainedAudio: Map<Int, Set<MediaBudget.Asset>>,
        expected: Map<Int, EpisodeMedia>,
    ): String? {
        val rows = season.media.rows
        if (retainedAudio.size != rows.size || expected.size != rows.size) return null
        val retained = rows.associate { row ->
            val selected = retainedAudio[row.number]?.toSet() ?: return null
            val source = expected[row.number] ?: return null
            if (row.uses != source.uses || selected != source.retainedAudio) return null
            if (selected.any { it !in row.uses || it.kind !in audioKinds }) return null
            row.number to selected
        }
        return project(season, retained)
    }

    private val audioKinds = setOf("voice", "cue", "audio")

    private fun project(season: Season, retained: Map<Int, Set<MediaBudget.Asset>>): String? {
        val rates = season.kbps.sorted()
        if (rates.distinct().size != 3 || rates.size != 3 || rates.first() <= 0) return null
        val rows = season.media.rows
        if (season.episodes.keys != rows.map { it.number }.toSet()) return null
        val parts = rows.associate { row ->
            row.number to season.episodes.getValue(row.number).map { it.resolve() ?: return null }
        }
        val base = rows.associate { row ->
            val keep = retained[row.number].orEmpty()
            row.number to row.uses.asSequence().filter { it.kind != "voice" || it in keep }
                .distinctBy { it.sha256 }.sumOf { it.size }
        }
        return try {
            buildString {
                appendLine("episode\tkind\tseconds\tlines\tbasis")
                for ((episode, items) in parts) for (kind in Kind.entries) {
                    val total = items.filter { it.speech.kind == kind }.total()
                    val basis = if (kind == Kind.VOICE_NOTE) "script" else "estimated (profile)"
                    appendLine("$episode\t$kind\t$total\t$basis")
                }
                appendLine("scope\tlevel\tseconds\tlines\tbasis\tkbps\testimatedVoiceBytes\tmeasuredOtherBytes" +
                    "\testimatedTotalBytes\tlimitBytes\tstatus")
                for (level in Level.entries) costs(level, parts, rates, base)
                appendLine("speaker\tlevel\tseconds\tlines\tbasis")
                for ((speaker, items) in parts.values.flatten().groupBy { it.speech.speaker }.toSortedMap()) {
                    for (level in Level.entries) {
                        val selected = items.at(level)
                        if (level == Level.NOTES && selected.isEmpty()) continue
                        appendLine("$speaker\t$level\t${selected.total()}\t${level.basis}")
                    }
                }
            }
        } catch (_: ArithmeticException) {
            null
        }
    }

    private fun List<Part>.at(level: Level): List<Part> = when (level) {
        Level.NOTES -> filter { it.speech.kind == Kind.VOICE_NOTE }
        Level.EVERYTHING -> this
        Level.NOTHING -> emptyList()
    }

    private fun StringBuilder.costs(
        level: Level,
        parts: Map<Int, List<Part>>,
        rates: List<Int>,
        base: Map<Int, Long>,
    ) {
        val totals = parts.mapValues { it.value.at(level).total() }
        val season = parts.values.flatten().at(level).total()
        for (rate in rates) {
            fun row(scope: String, time: Total, voice: Long, other: Long, limit: Long) {
                val combined = Math.addExact(voice, other)
                val status = if (combined > limit) "OVER" else "OK"
                appendLine("$scope\t$level\t$time\t${level.basis}\t$rate\t$voice\t$other\t$combined\t$limit\t$status")
            }
            var sum = 0L
            for ((episode, total) in totals) {
                val bytes = total.bytes(rate)
                sum = Math.addExact(sum, bytes)
                row("episode $episode", total, bytes, base.getValue(episode), MediaBudget.EPISODE_BYTES)
            }
            row("season", season, sum, base.values.sum(), MediaBudget.AVERAGE_BYTES * totals.size)
        }
    }
}
