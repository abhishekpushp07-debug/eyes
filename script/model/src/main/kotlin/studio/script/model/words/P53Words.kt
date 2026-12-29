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

    /** Words that anybody says on any day, for the check that nobody quotes what he could not have read. Never shown. */
    public const val EVERYDAY: String = """
        aa aaj aao aap aapka aapke aapko aati aaya ab abhi accha acha achha agar aisa aise aur baad baat baba bahut baje bas beta
        bhai bhi bilkul bol bola bolo chal chalo chahiye chai char de dekh dekho der di didi din do dono ek gaya gayi ghar ha
        haan hai hain ham hain hi ho hoga hogi hona hota hoti hu hua hui hum hume humko humne is isko iska itna ja jaa jaana
        jaata jaldi jab jao jaise jo ka kab kaha kahan kal kaam kar karna karo karta karte karti kaun ke ki kisi kitna kiya ko
        koi kuch kya kyu kyun kyunki lekin liya lo log ma maa main mat matlab me mein mera mere meri mil milna milo milte milti milenge mujhe na nahi nahin
        ne ok paisa papa par pata pe phir phone pls raat raha rahe rahi ruk ruko sab sabko sach saath se shaam sirf so subah sun
        suno tab tak tera tere teri theek thik tha the thi to toh tu tujhe tum tumhara tumhare tumhari tumhe tumko tune un us
        usko uska uske usne vo wahan waisa wala wali woh wo yaar yaha yahan ye yeh"""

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
        )
}
