package studio.script.model.words

/** The private panel: marked testers, "this lost me". Owner S05. */
public object P57Words {
    public const val LOST_NAME: String = "panel.lost.name"
    public const val LOST_READY: String = "panel.lost.ready"
    public const val LOST_NOTED: String = "panel.lost.noted"
    public const val LOST_ASK: String = "panel.lost.ask"
    public const val LOST_UNDO: String = "panel.lost.undo"
    public const val LOST_WHO: String = "panel.lost.who"
    public const val LOST_WHAT: String = "panel.lost.what"
    public const val LOST_MUCH: String = "panel.lost.much"
    public const val LOST_BELIEF: String = "panel.lost.belief"

    internal val words =
        PhaseWords(
            "panel.",
            LOST_NAME to Line("Yahan samajh nahi aaya", "यहाँ समझ नहीं आया", "This lost me"),
            LOST_READY to Line("Tayyar", "तैयार", "Ready"),
            LOST_NOTED to Line("Likh liya", "लिख लिया", "Noted"),
            LOST_ASK to Line("Likh liya. Kya hua?", "लिख लिया। क्या हुआ?", "Noted. What was it?"),
            LOST_UNDO to Line("Hata do", "हटा दो", "Undo"),
            LOST_WHO to Line("Yeh kaun hai?", "यह कौन है?", "Who is this?"),
            LOST_WHAT to Line("Karna kya hai?", "करना क्या है?", "What do I do?"),
            LOST_MUCH to Line("Ek saath bahut kuch", "एक साथ बहुत कुछ", "Too much at once"),
            LOST_BELIEF to Line("Yakeen nahi hota", "यक़ीन नहीं होता", "I do not believe it"),
        )
}
