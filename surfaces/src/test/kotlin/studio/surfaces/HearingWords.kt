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
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import java.io.File

/** The words of the hearing as they stand in the table for the writers. */
internal enum class HearingWords { HINGLISH, HINDI, ENGLISH }

internal val HearingWords.lexicon: Lexicon
    get() {
        val rows = listOf("p70", "p71").flatMap { File("../docs/book3/lex/$it.md").readLines() }.filter { KEY in it }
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

internal val hearingSizes = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)

/** 360 dp and tall, dark and light, normal and large letters. A list that is scrolled cuts its first row, which [Shot.matrix] would refuse. */
internal fun everyWay(
    name: String,
    words: HearingWords = HearingWords.ENGLISH,
    content: @Composable () -> Unit,
) {
    for (size in hearingSizes) {
        for (scale in listOf(NORMAL, ShotConfig.ACCESSIBLE_FONT)) {
            for (dark in listOf(true, false)) {
                val config = size.copy(dark = dark, fontScale = scale)
                Shot.capture(
                    name,
                    config,
                ) { StudioTheme(dark = dark, reduceMotion = true) { hearingDesk(words, content) } }
            }
        }
    }
}

private const val NORMAL = 1f
private val KEY = Regex("""^\| (hearing|statement)\.""")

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
