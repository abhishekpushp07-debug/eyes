package studio.script.model.lexicon

import studio.kernel.Lexicon

public enum class KindWord(public val key: String, public val english: String) {
    WrittenOption("hint.kind.option", "Choose one of the written options."),
    WrittenLine("hint.kind.line", "Look for a line of text."),
    File("hint.kind.file", "Look for a file."),
    Pin("hint.kind.pin", "Look for a pin."),
    PictureSpot("hint.kind.spot", "Look for a place in a picture."),
    Time("hint.kind.time", "Look for a time."),
    Pair("hint.kind.pair", "Find two things that go together."),
    Words("hint.kind.words", "Mark words in a document."),
    Group("hint.kind.group", "Gather {count} things that go together."),
    Details("hint.kind.details", "Check the details of an item."),
    Control("hint.kind.control", "Look for a control you can use."),
    Sequence("hint.kind.sequence", "Put the items in order."),
}

public enum class PlaceWord(public val key: String, public val english: String) {
    Conversation("hint.place.conversation", "Look in the conversation called {name}."),
    Paper("hint.place.paper", "Look in the document called {name}."),
    Pin("hint.place.pin", "Look at the pin called {name}."),
}

/** Validate at authoring time, before any of the title's substitutions reach the phone. */
public class HintWords(overrides: Map<String, String> = emptyMap()) {
    public companion object {
        /** Merge these into Lexicons.presentation so stock UI words stay out of story state. */
        public val presentation: Map<String, String>
            get() = KindWord.entries.associate { it.key to it.english } +
                PlaceWord.entries.associate { it.key to it.english }
    }

    private val lexicon: Lexicon

    /** Optional writing-brief entries in stable declaration order. */
    public val optionalKeys: List<String>

    init {
        val defaults = presentation
        val selected = overrides.filterKeys { it in defaults }
        for ((key, text) in selected) {
            val expected = defaults.getValue(key)
            val slot = when {
                "{count}" in expected -> "{count}"
                "{name}" in expected -> "{name}"
                else -> ""
            }
            val plain = text.replaceFirst(slot, "")
            require(slot in text && plain.isNotBlank() && '{' !in plain && '}' !in plain) {
                "Invalid hint template for $key"
            }
        }
        optionalKeys = defaults.keys.filter { selected[it] == null || selected[it] == defaults[it] }
        lexicon = Lexicon.layered(Lexicon(defaults), Lexicon(selected))
    }

    public fun kind(word: KindWord, count: Int? = null): String {
        require(if (word == KindWord.Group) count != null && count >= 2 else count == null)
        return if (count == null) lexicon.text(word.key) else lexicon.text(word.key, "count" to count.toString())
    }

    public fun place(word: PlaceWord, name: String): String {
        require(name.isNotBlank())
        return lexicon.text(word.key, "name" to name)
    }
}
