package studio.script.model.story

import kotlinx.serialization.Serializable

/**
 * What the player is about to say when a question asks only for the way: the same words whichever way he takes. Key is
 * the number of the question in its episode. They are the words of the line that follows, so nobody writes them twice.
 */
@Serializable
public data class ChannelWords(
    val words: Map<Int, String> = emptyMap(),
) {
    public companion object {
        public val TABLE: StoryTable<ChannelWords> = StoryTable("channel", serializer(), picture = true)
    }
}
