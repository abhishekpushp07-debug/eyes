package studio.script.compiler.report

import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.CompileOptions
import studio.script.compiler.bind.SecondWord
import studio.script.compiler.bind.SecondYes
import studio.script.compiler.bind.ask
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackCodec

/** What the page needs to know of one episode. [lines] are the places of its beats in the script. */
internal data class MediaEpisode(
    val pack: EpisodePack,
    val lines: List<SourceRef>,
    val open: List<Proposal>,
)

/**
 * The moving pictures and the rooms of a title. [faults] hold a release back. [page] is for the writer alone, because it
 * quotes. [questions] are the rows for `book/second-look.toml` that nobody has asked yet.
 */
public class MediaReport internal constructor(
    public val faults: List<String>,
    public val page: String,
    public val questions: String,
    private val found: MediaFound,
) {
    /**
     * `media.json` of P75.02 for the title with this `index.json`. [engine] is what `season_reports.py --engine` prints, and
     * [digests] are those of [studio.script.compiler.emit.Look].
     */
    public fun json(
        index: ByteArray,
        engine: String,
        digests: Set<String>,
    ): String = MediaCount.of(found, index, engine, digests).json()

    public companion object {
        public fun of(
            source: TitleSource,
            release: Boolean = false,
        ): Outcome<MediaReport> {
            // An answer that is out of date stops the build. Here it must not, because this is where it is asked again.
            val title = Emitter.prepare(source, CompileOptions(release = release), secondLook = false)
            if (title.compilation.packs.isEmpty()) return Outcome.Err(title.compilation.problems)
            return Outcome.Ok(report(title, SecondYes.of(title.seasons.firstOrNull()?.books)))
        }

        private fun report(
            title: PreparedTitle,
            yes: SecondYes,
        ): MediaReport {
            val lines = title.seasons.flatMap { it.episodes }.associate { it.pack.address to it.sources.refs }
            val episodes =
                title.compilation.packs.mapNotNull { PackCodec.V1.decode(it).getOrNull() }.map { pack ->
                    // With its earlier answers a question still stands on the log it was asked about, so a yes stays a yes.
                    val whole = yes.apply(pack).getOrNull() ?: pack
                    val open = whole.secondLook().filter { yes.isOpen(pack, it.item) }
                    MediaEpisode(pack, lines[pack.address].orEmpty(), open)
                }
            return of(episodes, MediaWeights(title.assets.files), yes)
        }

        internal fun of(
            episodes: List<MediaEpisode>,
            weights: MediaWeights,
            yes: SecondYes,
        ): MediaReport {
            val packs = episodes.map { it.pack }
            val gate = MediaGate(weights)
            val near = gate.warnings(packs).map { it.sentence }
            val found = MediaFound(packs, weights, gate.faults(packs) + packs.flatMap { stale(it, yes) })
            val faults = found.faults.map { it.sentence }
            val unasked =
                episodes.flatMap { (pack, _, open) ->
                    val again = yes.askedAgain(pack)
                    val first =
                        open.map { it.item }.filterNot { item ->
                            yes.wasAsked(pack, item) ||
                                again.any { it.item == item }
                        }
                    (again + first.map(pack::ask)).map(SecondWord::toToml)
                }
            return MediaReport(
                faults,
                MediaPage(weights).html(episodes, faults, near),
                unasked.joinToString("\n"),
                found,
            )
        }

        private fun stale(
            pack: EpisodePack,
            yes: SecondYes,
        ): List<MediaFault> =
            yes.faults(pack).map { (item, why) ->
                MediaThing("look", item).has(Wrong.SECOND_LOOK, "$item $why").copy(episode = pack.header.episode)
            }
    }
}
