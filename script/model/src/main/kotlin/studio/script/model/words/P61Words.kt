package studio.script.model.words

/** Ledgers: who knows, who touched, who watched. Owner S03. */
public object P61Words {
    /** What opens the page: he looks at what he wrote himself. */
    public const val LEAK_OPEN: String = "knows.leak.open"

    /** Under his own message, when the question asks which one it was. */
    public const val LEAK_MINE: String = "knows.leak.mine"

    /** Spoken for a message that the sentence lies on: the line, then the words that stand in both. */
    public const val LEAK_LAID: String = "knows.leak.laid"
    public const val LEAK_BOTH: String = "knows.leak.both"
    public const val LEAK_NOTHING: String = "knows.leak.nothing"

    /** What a touch does, for a screen reader. */
    public const val LEAK_LAY: String = "knows.leak.lay"
    public const val LEAK_LIFT: String = "knows.leak.lift"

    /** What the coach shows once with a finger, in words for whoever has turned movement off. One line at every size. */
    public const val LEAK_COACH: String = "knows.leak.coach"

    /** One line of a chat, spoken: with whom, when, what. */
    public const val LEAK_LINE: String = "knows.leak.line"

    /** Spoken for the space between two lines of a paper. */
    public const val PAPER_BETWEEN: String = "knows.paper.between"

    /** Spoken for a name that he cannot read yet. The number is that of the hand, for an ear that sees no scrawl. */
    public const val PAPER_UNREAD: String = "knows.paper.unread"

    /** On the page of his own message, above his other messages about the same thing. */
    public const val ALSO_TOLD: String = "knows.also"

    internal val words =
        PhaseWords(
            "knows.",
            LEAK_OPEN to Line("Mere messages", "मेरे मैसेज", "My messages"),
            LEAK_MINE to Line("Ye mere shabd hain.", "ये मेरे शब्द हैं।", "These are my words."),
            LEAK_LAID to Line("{line}\n{both}", "{line}\n{both}", "{line}\n{both}"),
            LEAK_BOTH to Line("Dono mein: {words}", "दोनों में: {words}", "In both: {words}"),
            LEAK_NOTHING to
                Line("Dono mein ek bhi shabd same nahi", "दोनों में एक भी शब्द एक सा नहीं", "Not one word in both"),
            LEAK_LAY to Line("Patti yahan rakho", "पट्टी यहाँ रखें", "Lay the strip here"),
            LEAK_LIFT to Line("Patti utha lo", "पट्टी उठा लें", "Take the strip off"),
            LEAK_COACH to
                Line("Apne message par rakho.", "अपने मैसेज पर रखें।", "Lay it on your messages."),
            LEAK_LINE to Line("{name}, {time}: {words}", "{name}, {time}: {words}", "{name}, {time}: {words}"),
            PAPER_BETWEEN to
                Line("{start} aur {end} ke beech", "{start} और {end} के बीच", "Between {start} and {end}"),
            PAPER_UNREAD to
                Line(
                    "Signature {hand}, abhi padha nahi jaata",
                    "हस्ताक्षर {hand}, अभी पढ़ा नहीं जाता",
                    "Signature {hand}, you cannot read it yet",
                ),
            ALSO_TOLD to Line("Ye inhe bhi likha", "यह इन्हें भी लिखा", "Also written to"),
        )
}
