package studio.surfaces.bench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import studio.engine.bench.Bench
import studio.kernel.AssetId
import studio.script.model.story.SoundTable
import kotlin.random.Random

/**
 * What stays while the episode is played: every recording as it was left, and what was shown and asked. One for each playback.
 * A phone that ends the app while the player is away keeps the open page, place, faders, head and pin, but no hour that was laid
 * and no answer that was tried. A [sitting] begins when he opens the title, and counts its own playbacks.
 */
@Stable
public class BenchMemory internal constructor(
    private val sitting: Long,
) {
    public constructor() : this(Random.nextLong())

    /** He begins the same evening again without leaving the title. */
    public fun again(): BenchMemory = BenchMemory(sitting)

    /** The recording whose page lies over the phone, opened from its note in the chat. */
    internal var open: AssetId? by mutableStateOf(null)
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

    /** Only who goes on with what he has [played] gets it back. A recording that he has in his hands already is left alone. */
    @Composable
    internal fun keep(played: () -> Played) {
        rememberSaveable(this, saver = saver(played)) { this }
    }

    private fun saver(played: () -> Played) =
        listSaver<BenchMemory, String>(
            save = {
                val now = left + desks.mapValues { it.value.left() }
                val run = with(played()) { listOf(episode, "$sitting $playback $inputs") }
                run + begun.joinToString(" ") + open?.value.orEmpty() + now.map(::line)
            },
            restore = { lines -> takeIf { goesOn(lines, played()) }?.apply { take(lines.drop(RUN)) } },
        )

    /** In one sitting he plays the same playback. In another one only the save knows him: who began anew has given fewer answers. */
    private fun goesOn(
        lines: List<String>,
        now: Played,
    ): Boolean {
        val told = lines.getOrElse(NEXT) { "" }.split(' ').mapNotNull(String::toLongOrNull)
        if (told.size != COUNTS) return false
        val (sitting, playback, inputs) = told
        return lines.first() == now.episode &&
            if (sitting == this.sitting) playback == now.playback else inputs <= now.inputs
    }

    private fun line(desk: Map.Entry<AssetId, List<Long>>) = "${desk.key.value} ${desk.value.joinToString(" ")}"

    private fun take(lines: List<String>) {
        begun += lines.first().split(' ').mapNotNull(String::toIntOrNull)
        open = open ?: lines.getOrNull(NEXT)?.let { AssetId.of(it).getOrNull() }
        for (line in lines.drop(NEXT + NEXT)) {
            val words = line.split(' ')
            left[AssetId(words.first())] = words.drop(NEXT).mapNotNull(String::toLongOrNull)
        }
    }
}

/** An evening, how often it was begun in this sitting, and how many answers of it lie in the save. */
internal data class Played(
    val episode: String,
    val playback: Long,
    val inputs: Int,
)

/** Lines that tell whose it is, before what was left. */
private const val RUN = 2
private const val COUNTS = 3
