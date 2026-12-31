package studio.script.model.words

/** Channels and watchers: who reads what. Owner S03. */
public object P53Words {
    /** One row of the chat list, spoken: its unread messages were opened on another device. */
    public const val ROW_OPENED: String = "watch.row.opened"
    public const val ROW_WAITS: String = "watch.row.waits"
    public const val ROW_OPENED_ONE: String = "watch.row.opened.one"
    public const val ROW_PARTLY_OPENED: String = "watch.row.opened.some"

    /** The line below the one that says how she is: her account is in use, and where. {online} is the word of the title. */
    public const val ONLINE_ELSEWHERE: String = "watch.online.elsewhere"

    /** Both lines while she is there herself, spoken. */
    public const val ONLINE_AGAIN: String = "watch.online.again"

    /** The two buttons beside words that can go more than one way, spoken. */
    public const val SEND_HERE: String = "watch.send.here"
    public const val SEND_ANOTHER: String = "watch.send.another"

    /** The words in the composer while somebody reads along, spoken. */
    public const val NOT_SENT: String = "watch.not.sent"

    /** The button that leads back to the words from anywhere else on the phone. */
    public const val WAYS: String = "watch.ways"

    /** The last line of the way that needs no phone. The other ways name their app there. */
    public const val IN_PERSON: String = "watch.in.person"

    /** Spoken at the end of a row that somebody else never had before his eyes. */
    public const val NOT_READ: String = "watch.not.read"

    /** What the three dots over the list of chats say, and what is behind them. */
    public const val LIST_OPTIONS: String = "watch.list.options"

    /** The page of devices: its name, its rows and what one can do with a row. */
    public const val DEVICES: String = "watch.devices"
    public const val THIS_PHONE: String = "watch.device.here"
    public const val ACTIVE_NOW: String = "watch.device.now"
    public const val LAST_ACTIVE: String = "watch.device.last"
    public const val LOG_OUT: String = "watch.device.shut"
    public const val LOGGED_OUT: String = "watch.device.gone"
    public const val TAKE_BACK: String = "watch.app.shut"
    public const val NOT_ALLOWED: String = "watch.app.gone"

    /** An app wants more than it has. The words of its request follow as they were written. */
    public const val ASKS: String = "watch.app.asks"

    /** What a press on a notice does that comes from an app and not from a person, spoken. */
    public const val OPENS_APP: String = "watch.app.opens"

    /** The second tap that makes sure of the first. */
    public const val TAP_AGAIN: String = "watch.device.sure"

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
            ROW_WAITS to
                Line(
                    "{title}, {preview}, aapka intezaar hai",
                    "{title}, {preview}, आपका इंतज़ार है",
                    "{title}, {preview}, waiting for you",
                ),
            ONLINE_ELSEWHERE to
                Line("{online}, doosre device par", "{online}, दूसरे डिवाइस पर", "{online}, on another device"),
            ONLINE_AGAIN to
                Line(
                    "online, aur doosre device par bhi online",
                    "ऑनलाइन, और दूसरे डिवाइस पर भी ऑनलाइन",
                    "online, and online on another device",
                ),
            SEND_HERE to Line("{name} ko yahin bhejein", "{name} को यहीं भेजें", "Send here to {name}"),
            SEND_ANOTHER to
                Line(
                    "Kisi aur tarah bhejein, {count} aur",
                    "किसी और तरह भेजें, {count} और",
                    "Send another way, {count} more",
                ),
            NOT_SENT to
                Line(
                    "Aapka message, abhi bheja nahi hai: {body}",
                    "आपका मैसेज, अभी भेजा नहीं है: {body}",
                    "Your message, not sent yet: {body}",
                ),
            WAYS to Line("Kaise batayein", "कैसे बताएँ", "How to tell it"),
            IN_PERSON to Line("Aamne-saamne", "आमने-सामने", "In person"),
            NOT_READ to Line("nahin padha", "नहीं पढ़ा", "not read"),
            LIST_OPTIONS to Line("Aur vikalp", "और विकल्प", "More options"),
            DEVICES to
                Line("Aapka account kahan khula hai", "आपका अकाउंट कहाँ खुला है", "Where your account is open"),
            THIS_PHONE to Line("Yeh phone", "यह फ़ोन", "This phone"),
            ACTIVE_NOW to Line("abhi active", "अभी सक्रिय", "active now"),
            LAST_ACTIVE to Line("aakhri baar active {time}", "आख़िरी बार सक्रिय {time}", "last active {time}"),
            LOG_OUT to Line("Log out karein", "लॉग आउट करें", "Log out"),
            LOGGED_OUT to Line("log out ho chuka hai", "लॉग आउट हो चुका है", "logged out"),
            TAKE_BACK to Line("Wapas lein", "वापस लें", "Take back"),
            NOT_ALLOWED to Line("ab ijazat nahin", "अब इजाज़त नहीं", "no longer allowed"),
            ASKS to Line("Ijazat chahiye: {what}", "इजाज़त चाहिए: {what}", "Wants permission: {what}"),
            OPENS_APP to Line("app kholta hai", "ऐप खोलता है", "opens the app"),
            TAP_AGAIN to Line("Phir se dabayein", "फिर से दबाएँ", "Tap again"),
        )
}
