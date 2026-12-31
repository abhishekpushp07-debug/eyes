package studio.surfaces.hearing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import studio.engine.paper.WrittenPaper
import studio.script.model.Cast

/**
 * A record as it lies among his papers. It is the page of the room, and here he only reads it. While its evening goes on it is
 * [open]: it grows under his eyes and shows the newest line. Whoever has looked for something is led to the line where he [found]
 * it.
 */
@Composable
public fun writtenRecord(
    paper: WrittenPaper,
    cast: Cast,
    open: Boolean,
    modifier: Modifier = Modifier,
    found: Int? = null,
) {
    val sheet = remember(paper, cast) { paper.sheet(cast) }
    val pen = remember(paper.episode, paper.id) { RecordPen(sheet.rows.size, cursor = false) }
    recordPage(sheet, pen, found, take = null, modifier, open = open)
}

/** What stands on each of its lines, for a search: who, the words, and what is stamped beside them. */
public fun WrittenPaper.printed(cast: Cast): List<String> =
    sheet(cast).rows.map { row -> listOf(row.who, row.words, row.stamp).filter(String::isNotEmpty).joinToString(" ") }
