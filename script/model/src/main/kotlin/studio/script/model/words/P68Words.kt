package studio.script.model.words

/** A 3D place the player can turn. Owner S13. */
public object P68Words {
    public const val LENGTH: String = "place.tape.length"
    public const val TAPE_START: String = "place.tape.start"
    public const val TAPE_HELD: String = "place.tape.held"
    public const val TAPE_READS: String = "place.tape.reads"
    public const val TAPE_ENDS: String = "place.tape.ends"
    public const val LAID_LONG: String = "place.tape.long"
    public const val LAID_SHORT: String = "place.tape.short"
    public const val LAID_EVEN: String = "place.tape.even"
    public const val KEEP: String = "place.tape.keep"
    public const val DROP: String = "place.tape.drop"
    public const val FULL: String = "place.tape.full"
    public const val CARRY: String = "place.tape.carry"
    public const val PUT_DOWN: String = "place.tape.put"
    public const val NOTHING: String = "place.touch.nothing"
    public const val TOUCH_START: String = "place.touch.start"
    public const val STAND_START: String = "place.stand.start"
    public const val MEASURE: String = "place.tape.out"
    public const val PUT_AWAY: String = "place.tape.away"
    public const val OPEN: String = "place.thing.open"
    public const val CLOSE: String = "place.thing.close"
    public const val MODEL: String = "place.show.model"
    public const val PLAN: String = "place.show.plan"
    public const val LEVEL: String = "place.show.level"
    public const val CAME: String = "place.show.came"
    public const val LIST: String = "place.list.open"
    public const val LIST_THING: String = "place.list.thing"
    public const val LIST_ENDS: String = "place.list.ends"
    public const val HERE: String = "place.list.here"
    public const val OUTSIDE: String = "place.list.outside"
    public const val AHEAD: String = "place.side.ahead"
    public const val RIGHT: String = "place.side.right"
    public const val BEHIND: String = "place.side.behind"
    public const val LEFT: String = "place.side.left"
    public const val HIGH: String = "place.side.high"
    public const val LOW: String = "place.side.low"
    public const val NEAR: String = "place.side.near"
    public const val TURN_LEFT: String = "place.turn.left"
    public const val TURN_RIGHT: String = "place.turn.right"

    /** In the room, when the question went away while he had his answer in his hand. */
    public const val ASK_OVER: String = "place.ask.over"

    /** He gives a wrong answer once more. */
    public const val ANSWERED: String = "place.ask.answered"

    internal val words =
        PhaseWords(
            "place.",
            LENGTH to Line("{count} cm", "{count} सेमी", "{count} cm"),
            TAPE_START to Line("Do nishaan chhuo", "दो निशान छुओ", "Touch two crosses"),
            TAPE_HELD to Line("{first} se kahan tak?", "{first} से कहाँ तक?", "From {first} to where?"),
            TAPE_READS to
                Line(
                    "{count} cm, {first} se {second}",
                    "{count} सेमी, {first} से {second}",
                    "{count} cm, {first} to {second}",
                ),
            TAPE_ENDS to Line("{first} se {second}", "{first} से {second}", "{first} to {second}"),
            LAID_LONG to
                Line(
                    "Purana {old} cm hai, {count} cm zyada",
                    "पुराना {old} सेमी है, {count} सेमी ज़्यादा",
                    "The old one is {old} cm, {count} cm too long",
                ),
            LAID_SHORT to
                Line(
                    "Purana {old} cm hai, {count} cm kam",
                    "पुराना {old} सेमी है, {count} सेमी कम",
                    "The old one is {old} cm, {count} cm short",
                ),
            LAID_EVEN to Line("Purana bhi {old} cm hai", "पुराना भी {old} सेमी है", "The old one is {old} cm too"),
            KEEP to Line("Rakh lo", "रख लो", "Keep"),
            DROP to Line("Hatao", "हटाओ", "Remove"),
            FULL to
                Line(
                    "Jagah nahi bachi. Rakhi hui koi cheez hatao",
                    "जगह नहीं बची। रखी हुई कोई चीज़ हटाओ",
                    "No place left. Remove something you kept",
                ),
            CARRY to Line("Yahan rakho", "यहाँ रखो", "Lay it here"),
            PUT_DOWN to Line("Utha lo", "उठा लो", "Take it off"),
            NOTHING to Line("Khaali", "खाली", "Nothing"),
            TOUCH_START to Line("Tasveer mein chhuo", "तस्वीर में छुओ", "Touch it in the picture"),
            STAND_START to Line("Chuno kahan khade hona hai", "चुनो कहाँ खड़े होना है", "Choose where to stand"),
            MEASURE to Line("Naapo", "नापो", "Measure"),
            PUT_AWAY to Line("Naapna band karo", "नापना बंद करो", "Stop measuring"),
            OPEN to Line("Kholo", "खोलो", "Open"),
            CLOSE to Line("Band karo", "बंद करो", "Close"),
            MODEL to Line("Model", "मॉडल", "Model"),
            PLAN to Line("Naksha", "नक्शा", "Plan"),
            LEVEL to Line("Manzil {count}", "मंज़िल {count}", "Floor {count}"),
            CAME to Line("Pichhli jagah: {name}", "पिछली जगह: {name}", "You came from {name}"),
            LIST to Line("Suchi", "सूची", "List"),
            LIST_THING to Line("Suchi mein chuno", "सूची में चुनो", "Choose it in the list"),
            LIST_ENDS to Line("Suchi mein do jagah chuno", "सूची में दो जगह चुनो", "Choose two points in the list"),
            HERE to Line("Tum yahan ho: {name}", "तुम यहाँ हो: {name}", "You are here: {name}"),
            OUTSIDE to Line("{name}, bahar se", "{name}, बाहर से", "{name}, from outside"),
            AHEAD to Line("saamne", "सामने", "ahead"),
            RIGHT to Line("daayein", "दाएँ", "right"),
            BEHIND to Line("peeche", "पीछे", "behind you"),
            LEFT to Line("baayein", "बाएँ", "left"),
            HIGH to Line("upar", "ऊपर", "high"),
            LOW to Line("neeche", "नीचे", "low"),
            NEAR to Line("paas", "पास", "near"),
            TURN_LEFT to Line("Baayein ghoomo", "बाएँ घूमो", "Turn left"),
            TURN_RIGHT to Line("Daayein ghoomo", "दाएँ घूमो", "Turn right"),
            ASK_OVER to Line("Ab yeh sawaal nahi raha", "अब यह सवाल नहीं रहा", "This is not asked any more"),
            ANSWERED to
                Line(
                    "Iska jawab mil chuka hai",
                    "इसका जवाब मिल चुका है",
                    "You have had your reply to that",
                ),
        )
}
