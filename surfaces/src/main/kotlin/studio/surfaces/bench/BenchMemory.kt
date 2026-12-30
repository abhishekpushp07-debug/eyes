package studio.surfaces.bench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import studio.engine.bench.Bench
import studio.kernel.AssetId
import studio.script.model.story.SoundTable

/**
 * What stays while the episode is played: every recording as it was left, and what was shown and asked. One for each playback.
 * A phone that ends the app while the player is away keeps it too.
 */
@Stable
public class BenchMemory {
    private val desks = mutableMapOf<AssetId, BenchDesk>()
    private val rooms = mutableMapOf<AssetId, RoomsDesk>()
    private val forms = mutableMapOf<Int, Bench.Form>()
    private val begun = mutableSetOf<Int>()
    private val left = mutableMapOf<AssetId, List<Long>>()
    private var shown = SoundTable(emptyList(), emptyList())

    /** A locked or paused phone shows nothing new and takes nothing away. */
    internal fun shown(now: SoundTable?): SoundTable = (now ?: shown).also { shown = it }

    internal fun desk(note: AssetId): BenchDesk? =
        desks[note] ?: shown.benches
            .firstOrNull { it.note == note }
            ?.let(::BenchDesk)
            ?.apply { left[note]?.let(::leave) }
            ?.also { desks[note] = it }

    internal fun rooms(here: BenchDesk): RoomsDesk = rooms.getOrPut(here.bench.note) { RoomsDesk(here) }

    internal fun beside(here: BenchDesk): List<BenchDesk> =
        here.bench.beside(shown.benches).mapNotNull { desk(it.note) }

    /** A question keeps its kind of answer, whatever the frame says while it is on its way. */
    internal fun form(
        question: Int,
        now: Bench.Form?,
    ): Bench.Form? = forms[question] ?: now?.also { forms[question] = it }

    /** What the last question had turned down may be what this one asks for. The same question again finds all as it was left. */
    internal fun begin(
        question: Int,
        desk: BenchDesk,
    ) {
        if (begun.add(question)) desk.whole()
    }

    /** Only the same [playback] gets it back, and a recording that somebody has in his hands already is left alone. */
    @Composable
    internal fun keep(playback: String) {
        rememberSaveable(this, saver = saver(playback)) { this }
    }

    private fun saver(playback: String) =
        listSaver<BenchMemory, String>(
            save = {
                val now = left + desks.mapValues { it.value.left() }
                listOf(playback, begun.joinToString(" ")) + now.map(::line)
            },
            restore = { lines -> takeIf { lines.first() == playback }?.apply { take(lines.drop(NEXT)) } },
        )

    private fun line(desk: Map.Entry<AssetId, List<Long>>) = "${desk.key.value} ${desk.value.joinToString(" ")}"

    private fun take(lines: List<String>) {
        begun += lines.first().split(' ').mapNotNull(String::toIntOrNull)
        for (line in lines.drop(NEXT)) {
            val words = line.split(' ')
            left[AssetId(words.first())] = words.drop(NEXT).mapNotNull(String::toLongOrNull)
        }
    }
}
