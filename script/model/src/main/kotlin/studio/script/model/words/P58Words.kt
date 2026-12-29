package studio.script.model.words

/** The gallery, picture facts, a seized phone. No line judges what the player found or how. Owner S06. */
public object P58Words {
    public const val PAD_PRICE: String = "photos.pad.price"
    public const val PAD_KNOWN: String = "photos.pad.known"
    public const val PAD_DOTS: String = "photos.pad.dots"
    public const val PAD_TRY: String = "photos.pad.try"
    public const val PAD_DELETE: String = "photos.pad.delete"
    public const val PAD_CLEAR: String = "photos.pad.clear"
    public const val PAD_ENTERED: String = "photos.pad.entered"
    public const val KEY_MARKED: String = "photos.key.marked"
    public const val KEY_WORN: String = "photos.key.worn"
    public const val DOT: String = "photos.dot"
    public const val DOT_MARKED: String = "photos.dot.marked"

    internal val words =
        PhaseWords(
            "photos.",
            PAD_PRICE to
                Line(
                    "Galat code = {minutes} min kam",
                    "गलत कोड = {minutes} मिनट कम",
                    "A wrong code takes {minutes} min",
                ),
            PAD_KNOWN to
                Line(
                    "Pehle try kiya tha. Time nahi gaya",
                    "पहले आज़माया था। समय नहीं गया",
                    "Tried before. No time lost",
                ),
            PAD_DOTS to
                Line(
                    "Kam se kam {count} dots. Time nahi gaya",
                    "कम से कम {count} बिंदु। समय नहीं गया",
                    "At least {count} dots. No time lost",
                ),
            PAD_TRY to Line("Try karo", "आज़माओ", "Try"),
            PAD_DELETE to Line("Hatao", "हटाओ", "Delete"),
            PAD_CLEAR to Line("Mitao", "मिटाओ", "Clear"),
            PAD_ENTERED to Line("{length} mein se {count}", "{length} में से {count}", "{count} of {length}"),
            KEY_MARKED to Line("{key}, nishaan hai", "{key}, निशान है", "{key}, with a mark"),
            KEY_WORN to Line("{key}, gehra nishaan hai", "{key}, गहरा निशान है", "{key}, with a heavy mark"),
            DOT to Line("Dot {key}", "बिंदु {key}", "Dot {key}"),
            DOT_MARKED to Line("Dot {key}, nishaan hai", "बिंदु {key}, निशान है", "Dot {key}, with a mark"),
        )
}
