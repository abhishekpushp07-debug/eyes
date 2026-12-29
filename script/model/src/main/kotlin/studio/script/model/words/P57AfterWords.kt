package studio.script.model.words

/** What is asked after an episode, his own words, and the reply of a later build. Owner S05. */
public object P57AfterWords {
    public const val AFTER_NEXT: String = "panel.after.next"
    public const val AFTER_YES: String = "panel.after.yes"
    public const val AFTER_MAYBE: String = "panel.after.maybe"
    public const val AFTER_NO: String = "panel.after.no"
    public const val AFTER_HARDEST: String = "panel.after.hardest"
    public const val AFTER_PEOPLE: String = "panel.after.people"
    public const val AFTER_TASK: String = "panel.after.task"
    public const val AFTER_PACE: String = "panel.after.pace"
    public const val AFTER_BELIEF: String = "panel.after.belief"
    public const val AFTER_NOTHING: String = "panel.after.nothing"
    public const val AFTER_REMEMBER: String = "panel.after.remember"
    public const val AFTER_WROTE: String = "panel.after.wrote"
    public const val AFTER_HINT: String = "panel.after.hint"
    public const val AFTER_DONE: String = "panel.after.done"
    public const val AFTER_SKIP: String = "panel.after.skip"
    public const val WORDS_TICK: String = "panel.words.tick"
    public const val WORDS_STAY: String = "panel.words.stay"
    public const val WORDS_GO: String = "panel.words.go"
    public const val REPLY_HEAD: String = "panel.reply.head"
    public const val REPLY_CHANGED: String = "panel.reply.changed"
    public const val REPLY_READ: String = "panel.reply.read"

    internal val lines =
        arrayOf(
            AFTER_NEXT to
                Line(
                    "Kya agla din aaj raat hi chahiye?",
                    "क्या अगला दिन आज रात ही चाहिए?",
                    "Would you open the next day tonight?",
                ),
            AFTER_YES to Line("Haan, abhi", "हाँ, अभी", "Yes, right now"),
            AFTER_MAYBE to Line("Shayad", "शायद", "Maybe"),
            AFTER_NO to Line("Nahi", "नहीं", "No"),
            AFTER_HARDEST to Line("Sabse mushkil kya laga?", "सबसे मुश्किल क्या लगा?", "What was the hardest part?"),
            AFTER_PEOPLE to Line("Kaun kaun hai", "कौन कौन है", "Who is who"),
            AFTER_TASK to Line("Karna kya hai", "करना क्या है", "What to do"),
            AFTER_PACE to Line("Raftaar", "रफ़्तार", "The pace"),
            AFTER_BELIEF to Line("Yakeen karna", "यक़ीन करना", "Believing it"),
            AFTER_NOTHING to Line("Kuch bhi nahi", "कुछ भी नहीं", "Nothing"),
            AFTER_REMEMBER to Line("Ek cheez jo yaad rahegi?", "एक चीज़ जो याद रहेगी?", "One thing you will remember?"),
            AFTER_WROTE to Line("Apne shabdon mein", "अपने शब्दों में", "In your own words"),
            AFTER_HINT to
                Line(
                    "Apne shabdon mein, ya khaali",
                    "अपने शब्दों में, या ख़ाली",
                    "In your own words, or leave it empty",
                ),
            AFTER_DONE to Line("Ho gaya", "हो गया", "Done"),
            AFTER_SKIP to Line("Rehne do", "रहने दो", "Skip"),
            WORDS_TICK to
                Line(
                    "Yeh shabd likhne wale tak bhi jaayein.",
                    "ये शब्द लिखने वाले तक भी जाएँ।",
                    "Let these words reach the writer too.",
                ),
            WORDS_STAY to
                Line(
                    "Abhi yeh isi phone mein rehte hain.",
                    "अभी ये इसी फ़ोन में रहते हैं।",
                    "For now they stay on this phone.",
                ),
            WORDS_GO to
                Line(
                    "Tumhare page ke saath yeh bhi jaayenge.",
                    "तुम्हारे पन्ने के साथ ये भी जाएँगे।",
                    "When you hand over your page, they go with it.",
                ),
            REPLY_HEAD to Line("Din {day}, {clock}", "दिन {day}, {clock}", "Day {day}, {clock}"),
            REPLY_CHANGED to
                Line(
                    "Yahan baat saaf nahi thi. Ab badal di hai.",
                    "यहाँ बात साफ़ नहीं थी। अब बदल दी है।",
                    "This was not clear. We changed it.",
                ),
            REPLY_READ to Line("Theek hai", "ठीक है", "All right"),
        )
}
