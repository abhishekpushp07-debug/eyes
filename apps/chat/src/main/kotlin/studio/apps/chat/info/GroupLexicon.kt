package studio.apps.chat.info

import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.script.model.LexKeys

internal class GroupLexicon(
    private val lexicon: Lexicon,
    private val stamp: (StoryInstant) -> String,
) : GroupWords {
    override val pins: String = lexicon.text(LexKeys.CHAT_PINNED)
    override val current: String = lexicon.text(LexKeys.CHAT_MEMBERS)
    override val past: String = lexicon.text(LexKeys.CHAT_PAST)
    override val you: String = lexicon.text(LexKeys.CHAT_YOU)

    override fun pin(text: String): String = lexicon.text(LexKeys.CHAT_PIN_ENTRY, "entry" to text)

    override fun admin(name: String): String = lexicon.text(LexKeys.CHAT_ADMIN, "name" to name)

    override fun created(
        name: String,
        at: StoryInstant,
    ): String = lexicon.text(LexKeys.CHAT_GROUP_CREATED, "actor" to name, "date" to stamp(at))

    override fun added(at: StoryInstant): String = lexicon.text(LexKeys.CHAT_ADDED_AT, "when" to stamp(at))

    override fun removed(at: StoryInstant): String = lexicon.text(LexKeys.CHAT_REMOVED_AT, "when" to stamp(at))
}
