package studio.script.model.words

/** Phones in turn: leads, hand-overs, the keypad phone. Owner S02. */
public object P52Words {
    /** What a change of phone says to a player who does not see it, a sentence each. */
    public const val TURN_WHOSE: String = "phone.turn.whose"
    public const val TURN_OWN: String = "phone.turn.own"
    public const val TURN_OTHER: String = "phone.turn.other"
    public const val TURN_HOUR: String = "phone.turn.hour"
    public const val TURN_BACK: String = "phone.turn.back"
    public const val TURN_ONE: String = "phone.turn.one"
    public const val TURN_MANY: String = "phone.turn.many"

    /** Over a question that no app asks: the phone it stands on, by its owner's name, or without one that he has not met. */
    public const val NAMED: String = "phone.named"
    public const val UNNAMED: String = "phone.unnamed"

    /** He answers with a tool in his hand, and the story has asked something else in the meantime. */
    public const val ASKS_ELSE: String = "phone.asks.else"

    /** What a writer types in a note to a phone. No page of the game says it, so it has no line below. */
    public object Note {
        public const val TODAY: String = "aaj"
        public const val TOMORROW: String = "kal"
    }

    internal val words =
        PhaseWords(
            "phone.",
            TURN_WHOSE to Line("Yeh {name} ka phone hai.", "यह {name} का फ़ोन है।", "This is {name}'s phone."),
            TURN_OWN to Line("Yeh aapka phone hai.", "यह आपका फ़ोन है।", "This is your own phone."),
            TURN_OTHER to Line("Yeh doosra phone hai.", "यह दूसरा फ़ोन है।", "This is another phone."),
            TURN_HOUR to Line("Time {hour}.", "समय {hour}।", "It is {hour}."),
            TURN_BACK to Line("Time peeche gaya.", "घड़ी पीछे गई।", "The clock went back."),
            TURN_ONE to Line("Ek message aaya.", "एक मैसेज आया।", "One message came."),
            TURN_MANY to Line("{count} message aaye.", "{count} मैसेज आए।", "{count} messages came."),
            NAMED to Line("{name} ka phone", "{name} का फ़ोन", "{name}’s phone"),
            UNNAMED to Line("Phone", "फ़ोन", "Phone"),
            ASKS_ELSE to
                Line(
                    "Baat aage badh gayi. Ab doosra sawaal hai.",
                    "बात आगे बढ़ गई। अब दूसरा सवाल है।",
                    "The story has gone on. It asks something else now.",
                ),
        )
}
