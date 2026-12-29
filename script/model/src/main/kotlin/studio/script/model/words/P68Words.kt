package studio.script.model.words

/** A 3D place the player can turn. Owner S13. */
public object P68Words {
    public const val LENGTH: String = "place.tape.length"
    public const val TAPE_START: String = "place.tape.start"
    public const val TAPE_HELD: String = "place.tape.held"
    public const val TAPE_READS: String = "place.tape.reads"
    public const val LAID_LONG: String = "place.tape.long"
    public const val LAID_SHORT: String = "place.tape.short"
    public const val LAID_EVEN: String = "place.tape.even"
    public const val KEEP: String = "place.tape.keep"
    public const val DROP: String = "place.tape.drop"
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
        )
}
