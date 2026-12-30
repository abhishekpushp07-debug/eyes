package studio.apps.photos.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.apps.photos.length
import studio.kernel.AssetId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmTable
import studio.script.model.story.FrameClock
import studio.script.model.words.P54Words
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.minimumTouchTarget
import studio.ui.phone.plugin.PhoneClip
import studio.ui.phone.plugin.VideoSlot

private const val SECOND = 1_000L
private const val SHORTEST = 1
private const val WORDS = 200
private const val FILL = 1f

/** A film of the gallery. Null [player]: nothing moves on this phone, and the words say what the film shows. */
@Immutable
internal class Clip(
    private val def: FilmDef,
    private val clock: FrameClock,
    val film: PhoneClip,
    player: VideoSlot?,
) {
    val player: VideoSlot? = player?.takeUnless { film.film.placeholder }
    val seconds: Int = second(clock.durationMs).coerceAtLeast(SHORTEST)

    /** For somebody who cannot see it move, while it moves for the others. */
    val seen: String? =
        def.words.seen
            .takeIf { this.player != null }
            ?.joinToString(" ") { it.text }
            ?.ifBlank { null }

    /** In the order of the film. What is seen is written out only where it cannot be seen. */
    val lines: List<Line> =
        (
            def.words.heard.map { Line(it.from, second(clock.millisAt(it.from)), it.text, it.who) } +
                def.words.seen.filter { this.player == null }.map {
                    Line(it.from, second(clock.millisAt(it.from)), it.text)
                }
        ).sortedBy(Line::frame)

    class Line(
        val frame: Int,
        val second: Int,
        val text: String,
        val who: String? = null,
    )

    private companion object {
        fun second(millis: Long) = (millis / SECOND).toInt()
    }
}

/** Every film of an episode. A damaged table has none, and its clips lie in the grid without a picture. */
internal fun EpisodePack.clips(player: VideoSlot?): Map<AssetId, Clip> {
    val films =
        FilmTable.TABLE
            .of(this)
            ?.films
            .orEmpty()
    val files = if (films.isEmpty()) emptyMap() else header.assetRefs.associateBy { it.id }

    fun file(
        id: AssetId,
        kind: String,
    ) = files[id.value] ?: AssetRef(id.value, kind, placeholder = true)
    return films
        .mapNotNull { def ->
            val clock = def.size.clock ?: return@mapNotNull null
            val film = PhoneClip(file(def.id, "clip"), file(def.stills.poster, "image"), def.size.frames, def.size.fps)
            def.id to Clip(def, clock, film, player)
        }.toMap()
}

/** Under the film: whether it runs, how long it is, and its words. [run] is what the open picture is told. */
@Composable
internal fun clipFoot(
    clip: Clip,
    running: Boolean,
    modifier: Modifier,
    run: (Boolean) -> Unit,
) {
    val words = Studio.lexicon
    val dimens = Studio.dimens
    val read = key(clip.film.film.id) { rememberScrollState() }
    Column(modifier.fillMaxWidth().padding(horizontal = dimens.space16).padding(bottom = dimens.space16)) {
        Row(Modifier.fillMaxWidth().minimumTouchTarget(), verticalAlignment = Alignment.CenterVertically) {
            Text(length(clip.seconds), Modifier.weight(FILL), Studio.type.label, Studio.colors.onSurfaceMedium)
            if (clip.player != null) {
                QuietButton(words.text(if (running) P58Words.STOP else P54Words.PLAY), { run(!running) })
            }
        }
        Column(
            Modifier.heightIn(max = WORDS.dp).verticalScroll(read),
            Arrangement.spacedBy(dimens.space8),
        ) {
            for (line in clip.lines) clipLine(line)
        }
    }
}

@Composable
private fun clipLine(line: Clip.Line) {
    val said = line.who?.let { Studio.lexicon.text(P58Words.LINE, "label" to it, "value" to line.text) } ?: line.text
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        Text(length(line.second), Modifier.alignByBaseline(), Studio.type.meta, Studio.colors.onSurfaceMedium)
        Text(said, Modifier.weight(FILL).alignByBaseline())
    }
}
