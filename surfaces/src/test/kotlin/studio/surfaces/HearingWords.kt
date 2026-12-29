package studio.surfaces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import studio.kernel.Lexicon
import studio.script.model.Lexicons
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import java.io.File

/** The words of the hearing as they stand in the table for the writers. */
internal enum class HearingWords { HINGLISH, HINDI, ENGLISH }

internal val HearingWords.lexicon: Lexicon
    get() {
        val rows = File("../docs/book3/lex/p70.md").readLines().filter { it.startsWith("| hearing.") }
        val cells = rows.map { row -> row.trim('|').split('|').map(String::trim) }
        return Lexicon.layered(
            Lexicons.defaults,
            Lexicon(
                cells.associate { (key, hinglish, hindi, english) ->
                    key to listOf(hinglish, hindi, english)[ordinal]
                },
            ),
        )
    }

/** The dark of the room around a sheet of paper. */
@Composable
internal fun hearingDesk(
    words: HearingWords = HearingWords.ENGLISH,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalStudioLexicon provides words.lexicon) {
        Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) { content() }
    }
}
