package studio.script.compiler.book

import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.lower.routes
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.compiler.sem.ChoiceContext
import studio.script.compiler.sem.Present
import studio.script.compiler.sem.SayMode

/** The words in the bubble of [item]. A phone draws a tag like [photo] and never shows it as a word. */
internal fun SeasonEpisode.shown(item: Item.Message): String = media[item.ref]?.caption ?: item.text

/**
 * The phone knows a message by its chat and its words, and by nothing else. So whoever says the very same words there again
 * would be taken for it: an older message, another line, an answer of the player or what he hears to it.
 */
internal class SameWords(
    source: TitleSource,
) {
    // A slip in the history is told by the step that packs it.
    private val history =
        SeedBinding
            .compileTitle(source, emptyList())
            .getOrNull()
            ?.entries
            .orEmpty()
    private val vocab = source.manifest.vocab

    /** Where the words of [item] stand a second time. */
    fun of(
        item: Item.Message,
        tree: SeasonTree,
        episode: SeasonEpisode,
    ): String? {
        val words = episode.shown(item)
        val chat = tree.resolved.contexts[item.ref] as? Context.InThread ?: return null
        if (history.any { it.thread == chat.id && it.text == words }) return "A line of seeds.toml"
        val twin = episode.inChat(tree, chat).find { it !== item && episode.repeats(it, chat, words) }
        return twin?.let { "Line ${it.ref.line}" }
    }

    private fun SeasonEpisode.inChat(
        tree: SeasonTree,
        chat: Context,
    ): List<Item> {
        val ast = ast ?: return emptyList()
        val lines = tree.resolved.contexts
        val places = lines + ChoiceContext.resolve(ast, lines) + bindings.overrides.routes(tree)
        return ast.items.filter { places[it.ref] == chat }
    }

    private fun SeasonEpisode.repeats(
        item: Item,
        chat: Context,
        words: String,
    ): Boolean =
        when (item) {
            is Item.Message -> shown(item) == words
            is Item.Choice -> hears(item, chat, words)
            else -> false
        }

    private fun SeasonEpisode.hears(
        question: Item.Choice,
        chat: Context,
        words: String,
    ): Boolean {
        val present = Present.infer(question, chat, vocab)
        return question.options.any { "\"$words\"" in it.outcome || sent(it, present, chat) == words }
    }

    /** What the player's own bubble says when he picks [option]. */
    private fun SeasonEpisode.sent(
        option: Option,
        present: Present,
        chat: Context,
    ): String? {
        val bound = bindings.overrides.options[option.ref]
        if (bound?.overridesSay == true) return bound.say
        return when (val mode = SayMode.infer(option.label, present, chat, vocab)) {
            SayMode.Label -> option.label
            SayMode.None -> null
            is SayMode.Quoted -> mode.text
        }
    }
}
