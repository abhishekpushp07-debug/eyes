package studio.script.model.words

/** Channels and watchers: who reads what. Owner S03. */
public object P53Words {
    /** One row of the chat list, spoken: its unread messages were opened on another device. */
    public const val ROW_OPENED: String = "watch.row.opened"
    public const val ROW_OPENED_ONE: String = "watch.row.opened.one"
    public const val ROW_PARTLY_OPENED: String = "watch.row.opened.some"

    /** The word under a name that stands there twice, spoken. */
    public const val ONLINE_AGAIN: String = "watch.online.again"

    /** The two buttons beside words that can go more than one way, spoken. */
    public const val SEND_HERE: String = "watch.send.here"
    public const val SEND_ANOTHER: String = "watch.send.another"

    /** The last line of the way that needs no phone. The other ways name their app there. */
    public const val IN_PERSON: String = "watch.in.person"

    /** Spoken at the end of a row that somebody else never had before his eyes. */
    public const val NOT_READ: String = "watch.not.read"

    internal val words =
        PhaseWords(
            "watch.",
            ROW_OPENED to
                Line(
                    "{title}, {preview}, {count} naye, khul chuke hain",
                    "{title}, {preview}, {count} नए, खुल चुके हैं",
                    "{title}, {preview}, {count} new, already opened",
                ),
            ROW_OPENED_ONE to
                Line(
                    "{title}, {preview}, {count} naya, khul chuka hai",
                    "{title}, {preview}, {count} नया, खुल चुका है",
                    "{title}, {preview}, {count} new, already opened",
                ),
            ROW_PARTLY_OPENED to
                Line(
                    "{title}, {preview}, {count} naye, {opened} khul chuke hain",
                    "{title}, {preview}, {count} नए, {opened} खुल चुके हैं",
                    "{title}, {preview}, {count} new, {opened} already opened",
                ),
            ONLINE_AGAIN to
                Line("online, aur phir se online", "ऑनलाइन, और फिर से ऑनलाइन", "online, and online again"),
            SEND_HERE to Line("{name} ko yahin bhejein", "{name} को यहीं भेजें", "Send here to {name}"),
            SEND_ANOTHER to
                Line(
                    "Kisi aur tarah bhejein, {count} aur",
                    "किसी और तरह भेजें, {count} और",
                    "Send another way, {count} more",
                ),
            IN_PERSON to Line("Aamne-saamne", "आमने-सामने", "In person"),
            NOT_READ to Line("nahin padha", "नहीं पढ़ा", "not read"),
        )
}
