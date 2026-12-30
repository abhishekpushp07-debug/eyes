package studio.apps.photos.bin

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import studio.apps.photos.GridRow
import studio.apps.photos.PhotoRows
import studio.apps.photos.Picture
import studio.kernel.Lexicon
import studio.script.model.words.P58Words

private const val TODAY = 0
private const val TOMORROW = 1

/** What was thrown away last stands first. It is a record: nothing here can be brought back, and nothing hurried. */
internal fun thrownAway(pictures: List<Picture>): PhotoRows =
    PhotoRows(pictures.sortedByDescending { it.held.daysLeft }) { GridRow.Left(it.held.daysLeft ?: TODAY) }

/** Whole days until the phone forgets a picture. */
internal fun daysLeft(
    days: Int,
    words: Lexicon,
): String =
    when (days) {
        TODAY -> words.text(P58Words.LEFT_TODAY)
        TOMORROW -> words.text(P58Words.LEFT_ONE)
        else -> words.text(P58Words.LEFT, "count" to "$days")
    }
