package studio.apps.files.play

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.ImmutableList
import studio.engine.session.SessionState

/**
 * What came out of play, such as the record of a hearing. No file of the title is one of these: whoever knows them hands them in
 * and draws them. This app gives them a heading, a row, the search and the way back.
 */
@Stable
public interface PlayPapers {
    /** As they stand at this [frame]. There are none on a phone that is not his. */
    @Composable
    public fun shelf(frame: SessionState): PaperShelf

    /** Only the paper itself. The way out stands over it. He was looking for something and found it on this [line], from one on. */
    @Composable
    public fun Page(
        key: String,
        line: Int?,
        modifier: Modifier,
    )
}

/** The newest first. It is not [whole] while the phone still reads what was written on the evenings before. */
@Immutable
public data class PaperShelf(
    val rows: ImmutableList<PaperRow>,
    val whole: Boolean = true,
)

/** [note] says what it is and from which day. A search finds it by its [title] and by what stands on its [lines]. */
@Immutable
public data class PaperRow(
    val key: String,
    val title: String,
    val note: String,
    val lines: ImmutableList<String>,
)

/** Null: the files of the title are all there is. */
public val LocalPlayPapers: ProvidableCompositionLocal<PlayPapers?> = staticCompositionLocalOf { null }
