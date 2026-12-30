package studio.app.book3

import android.view.View
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import org.robolectric.RuntimeEnvironment
import studio.script.model.ir.EpisodePack
import studio.ui.testkit.audit.JourneyAudit
import studio.ui.testkit.audit.readAloud
import kotlin.test.assertTrue

private const val LARGE = 1.5f
private const val LARGEST = 2f
private const val PAGES = 20
private const val HERE = 0f
private const val PART = 200f

/** Where the story stands, and what is open there. */
internal class Place(
    val question: Int,
    val thread: String? = "chat",
    val app: String = "talk",
    val evening: Evening = Evening(),
    val change: (EpisodePack) -> EpisodePack = { it },
)

/** One screen: its place, the words that say what the eye sees there, and the taps that lead to it. */
internal class Page(
    val name: String,
    val place: Place,
    vararg val spoken: String,
    val open: EveningPhone.() -> Unit = {},
)

/** What the eye sees of [nodes] and the reader does not find. What has left its list by scrolling is seen by neither. */
internal fun View.silent(nodes: List<SemanticsNode>): List<String> =
    nodes.filterNot { it.boundsInRoot.isEmpty }.map(SemanticsNode::said).filter(String::isNotEmpty) -
        readAloud().toSet()

/** Draws [page] and says which of its words are missing, and which name of ours a player would see. */
private fun JourneyAudit.look(
    page: Page,
    language: String,
    dark: Boolean,
    scale: Float,
): List<String> =
    EveningPhone(language, page.place.evening, page.place.change).use { phone ->
        phone.until(page.place.question)
        phone.show(page.place.thread, dark, page.place.app)
        page.open(phone)
        observe(page.name, phone.screen, dark)
        phone.save("${page.name}-$language-${if (dark) "night" else "day"}-$scale")
        val said = phone.said()
        val names = said.filter { it in phone.kinds }.map { "shows our own name \"$it\"" }
        val words =
            page.spoken.map {
                phone.words
                    .text(it)
                    .substringAfterLast('}')
                    .trim()
            }
        val missing = words.filter { word -> said.none { word in it } }.map { "does not say \"$it\": $said" }
        val silent = phone.screen.silent(phone.nodes()).map { "shows \"$it\" and never reads it out" }
        (names + missing + silent).map { "${page.name} $language $it" }
    }

/** Nothing cut, nothing silent, every target large enough and named, at the two largest sizes. */
internal fun inspect(page: Page) {
    val before = RuntimeEnvironment.getFontScale()
    try {
        for (scale in listOf(LARGE, LARGEST)) {
            RuntimeEnvironment.setFontScale(scale)
            val audit = JourneyAudit(setOf(page.name), scale)
            val missing =
                listOf("en", "hi", "hi-Latn").flatMap { language ->
                    listOf(false, true).flatMap { dark -> audit.look(page, language, dark, scale) }
                }
            assertTrue(missing.isEmpty(), missing.joinToString("\n"))
            audit.verify(emptyMap())
        }
    } finally {
        RuntimeEnvironment.setFontScale(before)
    }
}

/** Puts away what lies over the page without answering it. */
internal fun EveningPhone.leave() {
    val ways = nodes().mapNotNull { it.config.getOrNull(SemanticsActions.Dismiss)?.action }
    check(ways.isNotEmpty() && ways.all { it() }) { "Nothing lies over the page: ${said()}" }
    settle()
}

/** Goes on along a long page, in a chat back to what is older, until somebody reads out [words]. Returns all he says. */
internal fun EveningPhone.reach(words: String): String {
    repeat(PAGES) {
        said().firstOrNull { words in it }?.let { return it }
        along(nodes().last(SemanticsNode::scrolls))
    }
    error("Nowhere \"$words\": ${said()}")
}

/** Down to the end of the first page there is, for what stands under the fold. */
internal fun EveningPhone.down() = repeat(PAGES) { along(nodes().first(SemanticsNode::scrolls)) }

private fun SemanticsNode.scrolls() = SemanticsActions.ScrollBy in config

private fun EveningPhone.along(page: SemanticsNode) {
    check(page.config[SemanticsActions.ScrollBy].action?.invoke(HERE, PART) == true)
    settle()
}
