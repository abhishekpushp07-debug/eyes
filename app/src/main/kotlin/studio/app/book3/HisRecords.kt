package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.apps.files.play.PaperRow
import studio.apps.files.play.PaperShelf
import studio.apps.files.play.PlayPapers
import studio.engine.paper.WrittenPaper
import studio.engine.paper.WrittenPapers
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.kernel.Lexicon
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.words.P70Words
import studio.surfaces.hearing.printed
import studio.surfaces.hearing.writtenRecord
import studio.ui.kit.Studio

/**
 * The records of his hearings, for his Files app: tonight's while it is being written, and those of every evening before. What he
 * signed is laid beside them with the pages of Phase 71.
 */
@Stable
internal class HisRecords(
    private val at: PlayingTitle,
) : PlayPapers {
    private val written = WrittenPapers(at.owner)

    /** Null until the save has been read. */
    private var earlier by mutableStateOf<PersistentList<WrittenPaper>?>(null)

    @Composable
    override fun shelf(frame: SessionState): PaperShelf {
        LaunchedEffect(frame.playback) { earlier = written.earlier(at.owner.state.value) }
        val lexicon = Studio.lexicon
        val old = earlier
        // They stay as they are while tonight's grows line by line.
        val before = remember(this, old, lexicon) { old.orEmpty().rows(lexicon) }
        return remember(this, frame, before, old, lexicon) {
            if (at.isInHisHand(frame)) {
                PaperShelf((written.now(frame).rows(lexicon) + before).toPersistentList(), whole = old != null)
            } else {
                PaperShelf(persistentListOf())
            }
        }
    }

    private fun List<WrittenPaper>.rows(lexicon: Lexicon) = filter { it.isRecord }.map { it.row(at.cast, lexicon) }

    @Composable
    override fun Page(
        key: String,
        line: Int?,
        modifier: Modifier,
    ) {
        val frame by at.owner.state.collectAsState()
        val paper =
            remember(frame, earlier, key) { (written.now(frame) + earlier.orEmpty()).find { it.key == key } } ?: return
        writtenRecord(paper, at.cast, open = paper.episode == frame.episode, modifier, found = line)
    }
}

private val WrittenPaper.isRecord: Boolean get() = kind == WrittenPaper.Kind.RECORD

/** Every evening may have a sitting of the same name. */
private val WrittenPaper.key: String get() = "${episode.season.value}/${episode.episode}/${id.value}"

private fun WrittenPaper.row(
    cast: Cast,
    lexicon: Lexicon,
): PaperRow {
    val kind = lexicon.text(P70Words.RECORD)
    val day = lines.firstNotNullOfOrNull { it.at }?.date
    val note = if (day == null) kind else lexicon.text(LexKeys.FILES_META, "kind" to kind, "date" to day.format())
    return PaperRow(key, title, note, printed(cast).toPersistentList())
}

/** Nobody carries the records of his own hearings on the phone of somebody else. */
private fun PlayingTitle.isInHisHand(frame: SessionState): Boolean {
    val phone = Phones.inHand(frame)?.phone ?: return true
    val owner = Phones.all(title).firstOrNull { it.id == phone }?.owner
    return title.cast.contacts.any { it.id == owner && it.kind == ContactKind.ME }
}
