package studio.script.model.words

/** The private panel: marked testers, "this lost me". Owner S05. */
public object P57Words {
    public const val LOST_NAME: String = "panel.lost.name"
    public const val LOST_READY: String = "panel.lost.ready"
    public const val LOST_NOTED: String = "panel.lost.noted"
    public const val LOST_ASK: String = "panel.lost.ask"
    public const val LOST_FULL: String = "panel.lost.full"
    public const val LOST_UNDO: String = "panel.lost.undo"
    public const val LOST_WHO: String = "panel.lost.who"
    public const val LOST_WHAT: String = "panel.lost.what"
    public const val LOST_MUCH: String = "panel.lost.much"
    public const val LOST_BELIEF: String = "panel.lost.belief"
    public const val DOOR_HEAD: String = "panel.door.head"
    public const val DOOR_UNFINISHED: String = "panel.door.unfinished"
    public const val DOOR_MARK: String = "panel.door.mark"
    public const val DOOR_STAYS: String = "panel.door.stays"
    public const val DOOR_KEY: String = "panel.door.key"
    public const val DOOR_PROMISE: String = "panel.door.promise"
    public const val DOOR_ENTER: String = "panel.door.enter"
    public const val DOOR_OPENING: String = "panel.door.opening"
    public const val DOOR_OPEN: String = "panel.door.open"
    public const val YES_PROMISE: String = "panel.yes.promise"
    public const val YES_COUNTS: String = "panel.yes.counts"
    public const val YES_COUNTS_MORE: String = "panel.yes.counts.more"
    public const val CODE_NAME: String = "panel.code.name"
    public const val CODE_PASTE: String = "panel.code.paste"
    public const val CODE_MORE: String = "panel.code.more"
    public const val CODE_WHOLE: String = "panel.code.whole"
    public const val CODE_SLIP: String = "panel.code.slip"
    public const val CODE_NONE: String = "panel.code.none"
    public const val CODE_OTHER: String = "panel.code.other"

    /** How he is never addressed, in the letter as little as in the app. */
    internal val TOO_POLITE = listOf("aap", "आप")

    /** What tells him that he needs no other code. */
    internal val SAME = listOf("wahi", "वही", "same")

    internal val words =
        PhaseWords(
            "panel.",
            LOST_NAME to Line("Yahan samajh nahi aaya", "यहाँ समझ नहीं आया", "This lost me"),
            LOST_READY to Line("Tayyar", "तैयार", "Ready"),
            LOST_NOTED to Line("Likh liya", "लिख लिया", "Noted"),
            LOST_ASK to Line("Likh liya. Kya hua?", "लिख लिया। क्या हुआ?", "Noted. What was it?"),
            LOST_FULL to
                Line(
                    "Abhi likha nahi gaya: phone mein jagah nahi hai. Thodi jagah khaali karke wapas aao.",
                    "अभी लिखा नहीं गया: फ़ोन में जगह नहीं है। थोड़ी जगह ख़ाली करके वापस आओ।",
                    "Not noted yet: your phone is full. Make some room and come back.",
                ),
            LOST_UNDO to Line("Hata do", "हटा दो", "Undo"),
            LOST_WHO to Line("Yeh kaun hai?", "यह कौन है?", "Who is this?"),
            LOST_WHAT to Line("Karna kya hai?", "करना क्या है?", "What do I do?"),
            LOST_MUCH to Line("Ek saath bahut kuch", "एक साथ बहुत कुछ", "Too much at once"),
            LOST_BELIEF to Line("Yakeen nahi hota", "यक़ीन नहीं होता", "I do not believe it"),
            DOOR_HEAD to
                Line(
                    "Kisi ne tumhe apni adhoori kahani di hai.",
                    "किसी ने तुम्हें अपनी अधूरी कहानी सौंपी है।",
                    "Someone is trusting you with an unfinished story.",
                ),
            DOOR_UNFINISHED to
                Line(
                    "Yeh kahani abhi ban rahi hai, aur abhi sabke liye nahi hai.",
                    "यह कहानी अभी बन रही है, और अभी सबके लिए नहीं है।",
                    "It is not finished, and it is not out yet.",
                ),
            DOOR_MARK to
                Line(
                    "Tumhari screen par ek halka nishaan hai. Uski tasveer se pata chal sakta hai ki phone kiska tha.",
                    "तुम्हारी स्क्रीन पर एक हल्का निशान है। उसकी तस्वीर से पता चल सकता है कि फ़ोन किसका था।",
                    "Your screen carries a faint mark. A picture of it can be traced back to you.",
                ),
            DOOR_STAYS to
                Line(
                    "Yahan jo bhi hota hai, isi phone mein rehta hai, jab tak tum khud kuch na bhejo.",
                    "यहाँ जो भी होता है, इसी फ़ोन में रहता है, जब तक तुम ख़ुद कुछ न भेजो।",
                    "What happens here stays on this phone until you hand something over yourself.",
                ),
            DOOR_KEY to
                Line(
                    "Yeh phone tumhari chaabi ab nahi padh paata. Wahi code ek baar phir likh do.",
                    "यह फ़ोन तुम्हारी चाबी अब नहीं पढ़ पाता। वही कोड एक बार फिर लिख दो।",
                    "This phone can no longer read your key. Enter the same code once more.",
                ),
            DOOR_PROMISE to
                Line(
                    "Pehle yeh vaada, phir darwaza.",
                    "पहले यह वादा, फिर दरवाज़ा।",
                    "The promise first, then the door opens.",
                ),
            DOOR_ENTER to Line("Andar aao", "अंदर आओ", "Come in"),
            DOOR_OPENING to Line("Seal khul rahi hai…", "सील खुल रही है…", "Opening the seal…"),
            DOOR_OPEN to Line("Khul gayi.", "खुल गई।", "It is open."),
            YES_PROMISE to
                Line(
                    "Yeh baat mujh tak rahegi: na kahani, na tasveer.",
                    "यह बात मुझ तक रहेगी: न कहानी, न तस्वीर।",
                    "I will keep it to myself: not the story, not a picture of it.",
                ),
            YES_COUNTS to
                Line(
                    "Mujhe bhi gin lo: kahan rukna pada, kya mushkil laga.",
                    "मुझे भी गिन लो: कहाँ रुकना पड़ा, क्या मुश्किल लगा।",
                    "Count me in: where I stopped, and what was hard.",
                ),
            YES_COUNTS_MORE to
                Line(
                    "Paanch se kam log hon to kuch nahi dikhta. Kahani iske bina bhi wahi hai.",
                    "पाँच से कम लोग हों तो कुछ नहीं दिखता। कहानी इसके बिना भी वही है।",
                    "Nothing is shown for fewer than five people. The story is the same without it.",
                ),
            CODE_NAME to Line("Tumhara code", "तुम्हारा कोड", "Your code"),
            CODE_PASTE to
                Line(
                    "Poora message paste kar do. Code usmein se mil jaayega.",
                    "पूरा मैसेज पेस्ट कर दो। कोड उसमें से मिल जाएगा।",
                    "Paste the whole message. The code is found in it.",
                ),
            CODE_MORE to Line("{count} akshar aur", "{count} अक्षर और", "{count} more to go"),
            CODE_WHOLE to Line("Code poora hai.", "कोड पूरा है।", "The code is complete."),
            CODE_SLIP to
                Line(
                    "Ek akshar galat lagta hai. Message se mila kar dekho.",
                    "एक अक्षर ग़लत लगता है। मैसेज से मिला कर देखो।",
                    "One sign looks wrong. Compare it with the message.",
                ),
            CODE_NONE to
                Line(
                    "Ismein ek saaf code nahi mila.",
                    "इसमें एक साफ़ कोड नहीं मिला।",
                    "There is no single clear code in this.",
                ),
            CODE_OTHER to
                Line(
                    "Is code se yeh version nahi khulta. App aur code, dono sabse naye message se lo.",
                    "इस कोड से यह वर्ज़न नहीं खुलता। ऐप और कोड, दोनों सबसे नए मैसेज से लो।",
                    "This code does not open this version. Take both the app and the code from the newest message.",
                ),
            *P57AfterWords.lines,
            *P57PageWords.lines,
        )
}
