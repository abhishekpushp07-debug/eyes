package studio.script.compiler.report

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.CompileOptions
import studio.script.compiler.ast.Item
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.StatusIndicator
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader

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

    /** Whole development title. Only chat notes and explicit stage beds have complete source evidence here. */
    public fun checkedReports(selected: TitleSource, files: Map<String, ByteArray>): Map<Int, String>? {
        val read = ManifestReader.read(selected.titleDir)
        val source = read.getOrNull() ?: return null
        val manifest = source.manifest
        if (manifest != selected.manifest || source.cast != selected.cast ||
            read.problemsOrEmpty().isNotEmpty() || ManifestRules.validate(source).problemsOrEmpty().isNotEmpty()
        ) return null
        val built = Emitter.prepare(source, CompileOptions())
        if (built.compilation.problems.any { it.severity == Severity.ERROR || it.code in unresolved } ||
            built.assets.missing.isNotEmpty() || built.assets.files.any { it.kind != "voice" } ||
            files.keys != built.files.keys || files.size != 1 + manifest.seasons.sumOf { it.episodes.size }
        ) return null
        // Compare complete envelopes before decoding. Header contentHash is not a file digest.
        for ((name, expected) in built.files) if (!expected.contentEquals(files[name])) return null
        val title = PackReader.readTitle(files.getValue("title.pack"), manifest.id).getOrNull() ?: return null
        val phone = manifest.phone
        if (title.manifest != manifest || title.release || title.files != null || title.seeds != null ||
            phone.soundSet != null || phone.hapticSet != null
        ) return null
        // Name matching can resolve a visual reference to a voice file in this voice-only inventory.
        if (manifest.cover != null || manifest.banner != null || phone.wallpaper != null || phone.lockWallpaper != null ||
            source.cast.contacts.any { it.avatar != null } || manifest.apps.any { it.icon != null } ||
            phone.indicators.any { it.icon != StatusIndicator.microphone }
        ) return null
        val reports = mutableMapOf<Int, String>()
        for ((index, season) in manifest.seasons.withIndex()) {
            val tree = built.seasons.single { it.tree.season == season }.tree
            val expected = mutableMapOf<Int, EpisodeMedia>()
            val measured = mutableMapOf<Int, List<MediaBudget.Asset>>()
            val retained = mutableMapOf<Int, Set<MediaBudget.Asset>>()
            val speech = mutableMapOf<Int, List<Speech>>()
            for (entry in season.episodes) {
                val n = entry.number
                val episode = tree.episodes.single { it.entry == entry && it.number == n }
                val notes = sourceNotes(tree, episode, built.assets) ?: return null
                val beds = sourceBeds(episode, built.assets) ?: return null
                expected[n] = EpisodeMedia(notes.mapNotNull { it.second }.toSet() + beds, beds)
                speech[n] = notes.map { it.first }

                val name = "${season.id}/e${n.toString().padStart(2, '0')}.pack"
                val identity = PackExpectation(manifest.id, season.id, n, title.cast)
                val pack = PackReader.read(files.getValue(name), identity).getOrNull() ?: return null
                val actual = packNotes(pack, built.assets) ?: return null
                if (actual != notes) return null
                val selectedBeds = pack.ambientUses(built.assets)
                measured[n] = actual.mapNotNull { it.second } + selectedBeds
                retained[n] = selectedBeds
            }
            val input = Season(MediaBudget(measured), speech)
            reports[index + 1] = report(input, retained, expected) ?: return null
        }
        return reports
    }

    private val unresolved = setOf(
        ProblemCode.BIND_INVALID, ProblemCode.PARSE_KEY_UNKNOWN, ProblemCode.SEMANTIC_MEDIA_TAG_UNKNOWN,
        ProblemCode.SEMANTIC_SPEAKER_UNDECLARED, ProblemCode.SEMANTIC_THREAD_UNDECLARED,
    )

    private fun AssetFile.measured() = MediaBudget.Asset(path, kind, size, sha256)

    private fun note(speaker: String, seconds: Int) =
        Speech(speaker, Kind.VOICE_NOTE, "${seconds / 60}.${(seconds % 60).toString().padStart(2, '0')}")

    private fun sourceNotes(
        tree: SeasonTree,
        episode: SeasonEpisode,
        assets: AssetManifest,
    ): List<Pair<Speech, MediaBudget.Asset?>>? {
        val bindings = episode.bindings.overrides.art
        val notes = mutableListOf<Pair<Speech, MediaBudget.Asset?>>()
        for (item in episode.ast?.items ?: return null) {
            if (item is Item.ThreadSwitch || item is Item.Note || item is Item.Notif ||
                item is Item.BranchOpen || item is Item.BranchClose
            ) {
                continue
            }
            if (item !is Item.Message) return null
            val thread = tree.resolved.contexts[item.ref] as? Context.InThread ?: return null
            if (tree.resolved.threads.threads[thread.id]?.kind != ThreadKind.CHAT) return null
            val media = episode.media[item.ref]?.media ?: return null
            if (media.isEmpty()) continue
            val voice = media.singleOrNull() as? Media.Voice ?: return null
            if (voice.transcript.isNullOrBlank()) return null
            // A development pack keeps the resolved sender even when the chat excludes them.
            val misplaced = tree.resolved.problems.any {
                it.ref == item.ref && it.code == ProblemCode.SEMANTIC_SPEAKER_NOT_IN_THREAD
            }
            if (misplaced) return null
            val speaker = tree.resolved.speakers[item.ref]?.value ?: return null
            val file = bindings[item.ref]?.let { art ->
                if (art.depth != null) return null
                val id = art.assets.singleOrNull() ?: return null
                assets.files.singleOrNull { it.matches(id) }?.measured() ?: return null
            }
            notes.add(note(speaker, voice.seconds) to file)
        }
        return notes
    }

    private fun sourceBeds(episode: SeasonEpisode, assets: AssetManifest): Set<MediaBudget.Asset>? {
        val bindings = episode.bindings.overrides
        val sounds = bindings.sounds
        if (sounds != null && sounds.keys.any { it != "bed" }) return null
        val beds = sounds?.get("bed") as? JsonObject
        val selected = mutableSetOf<MediaBudget.Asset>()
        for (stage in bindings.stage.values) {
            if (stage.cue != null || stage.tension != null) return null
            val name = stage.ambient ?: continue
            if (name == "none") continue
            val bed = beds?.get(name) as? JsonObject
            if (bed == null && (name == "room-tone" || name == "crowd")) continue
            val path = bed?.get("file")?.jsonPrimitive?.content ?: return null
            selected.add(assets.files.singleOrNull { it.path == "assets/$path" }?.measured() ?: return null)
        }
        return selected
    }

    private fun packNotes(pack: EpisodePack, assets: AssetManifest): List<Pair<Speech, MediaBudget.Asset?>>? {
        val refs = pack.header.assetRefs.associateBy { it.op }
        val notes = mutableListOf<Pair<Speech, MediaBudget.Asset?>>()
        for ((pc, op) in pack.ops.withIndex()) {
            if (op !is Op.Say || op.body is Body.Text) continue
            val body = op.body as? Body.Media ?: return null
            val ref = refs[pc] ?: return null
            if (body.kind != "voice" || body.count != 1 || ref.kind != "voice") return null
            val file = if (ref.placeholder) null else {
                assets.files.singleOrNull { it.matches(ref.id) && it.sha256 == ref.hash }?.measured() ?: return null
            }
            notes.add(note(op.from.value, body.seconds ?: return null) to file)
        }
        return notes.takeIf { it.size == pack.header.assetRefs.size }
    }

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
