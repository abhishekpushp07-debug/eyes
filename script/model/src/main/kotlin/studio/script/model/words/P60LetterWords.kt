package studio.script.model.words

import studio.script.model.Words.form

/**
 * What the owner of a round writes to a player, ready to be pasted into a message. The app never shows it, so it is no
 * part of the table of words. Owner S05.
 */
public enum class P60LetterWords(
    private val line: Line,
) {
    /** The first letter. `{code}` stands alone, so that it is seen, and the door finds it in the whole message. */
    INVITATION(
        Line(
            """
            Yeh sirf tumhare liye hai: ek kahani jo phone ke andar chalti hai. Abhi adhoori hai, sabke liye nahi hai,
            aur tumse pehle bahut kam logon ne dekhi hai.

            Tumhara code:

            {code}

            Jo app mil raha hai, use install karo, kholo, aur yeh poora message paste kar do. Code apne aap mil jaayega.

            Code aur kahani apne tak rakhna. Tumhari screen par ek halka nishaan hai, aur uski tasveer se pata chal
            sakta hai ki phone kiska tha. Aur jahan kahani samajh na aaye, wahin ek tap se bata dena. Taareef se zyada
            yahi kaam aata hai.

            App apne aap kuch nahi bhejta. Pehle sab kuch dekh lo, phir chaho toh khud bhejo. Rukna ho toh bata dena,
            mere paas tumhara jo bhi hai, mita diya jaayega.
            """,
            """
            यह सिर्फ़ तुम्हारे लिए है: एक कहानी जो फ़ोन के अंदर चलती है। अभी अधूरी है, सबके लिए नहीं है, और तुमसे पहले
            बहुत कम लोगों ने देखी है।

            तुम्हारा कोड:

            {code}

            जो ऐप मिल रहा है, उसे इंस्टॉल करो, खोलो, और यह पूरा मैसेज पेस्ट कर दो। कोड अपने आप मिल जाएगा।

            कोड और कहानी अपने तक रखना। तुम्हारी स्क्रीन पर एक हल्का निशान है, और उसकी तस्वीर से पता चल सकता है कि फ़ोन
            किसका था। और जहाँ कहानी समझ न आए, वहीं एक टैप से बता देना। तारीफ़ से ज़्यादा यही काम आता है।

            ऐप अपने आप कुछ नहीं भेजता। पहले सब कुछ देख लो, फिर चाहो तो ख़ुद भेजो। रुकना हो तो बता देना, मेरे पास
            तुम्हारा जो भी है, मिटा दिया जाएगा।
            """,
            """
            This is for you alone: a story that happens inside a phone. It is not finished and not public, and few
            people have seen it before you.

            Your code:

            {code}

            Install the app you are given, open it and paste this whole message. The code is found by itself.

            Please keep the code and the story to yourself. Your screen carries a faint mark, and a picture of it can be
            traced back to you. And where the story loses you, say so with one tap. That helps more than praise.

            The app sends nothing by itself. You see everything first and then decide. If you want to stop, tell me, and
            all I have of yours is deleted.
            """,
        ),
    ),

    /**
     * The next letters begin with this. Whoever removes the old app first loses his place in the story, and whoever is
     * in the middle of a day that was built differently begins that day again.
     */
    BACK(
        Line(
            """
            Kahani ka naya version aa gaya hai. Ise purane ke upar hi install karna, purana mat hatana. Jahan ruke the,
            kahani wahin se aage chalegi, ya zyada se zyada usi din ki shuruaat se.
            """,
            """
            कहानी का नया वर्ज़न आ गया है। इसे पुराने के ऊपर ही इंस्टॉल करना, पुराना मत हटाना। जहाँ रुके थे, कहानी वहीं
            से आगे चलेगी, या ज़्यादा से ज़्यादा उसी दिन की शुरुआत से।
            """,
            """
            There is a new version of the story. Install it over the old one, and do not remove that first. You go on
            where you stopped, or at worst from the start of that day.
            """,
        ),
    ),

    /**
     * Never which places: he may not be there yet, and what another person said is not his to read. It is said of all
     * of them together, because this one may have said nothing.
     */
    CHANGED(
        Line(
            """
            Tum sab ki baaton se kahani badli hai. Ab itni jagah alag hain: {count}. Unmein se koi tumhari thi, toh
            kahani khud bata degi.
            """,
            """
            तुम सब की बातों से कहानी बदली है। अब इतनी जगहें अलग हैं: {count}। उनमें से कोई तुम्हारी थी, तो कहानी ख़ुद
            बता देगी।
            """,
            """
            What all of you said has changed the story. Places that are different now: {count}. If one of them was
            yours, the story itself tells you.
            """,
        ),
    ),

    /** On a new phone, after leaving, and when this phone has lost the key, the app asks for the same code again. */
    SAME_CODE(
        Line(
            "Tumhara code wahi hai. App phir se maange, toh yahi daal dena:\n\n{code}",
            "तुम्हारा कोड वही है। ऐप फिर से माँगे, तो यही डाल देना:\n\n{code}",
            "Your code is still the same. If the app asks for it again, this is the one:\n\n{code}",
        ),
    ),
    LINK(Line("App yahan hai: {link}", "ऐप यहाँ है: {link}", "The app is here: {link}")),
    UNTIL(
        Line(
            """
            Yeh round {day} tak hai. Uske baad bhi kahani tumhare phone par khuli rahegi. Par badlaav usi se hoga jo tum
            tab tak de doge.
            """,
            """
            यह दौर {day} तक है। उसके बाद भी कहानी तुम्हारे फ़ोन पर खुली रहेगी। पर बदलाव उसी से होगा जो तुम तब तक दे
            दोगे।
            """,
            """
            This round lasts until {day}. The story stays open on your phone after that. But only what you hand over by
            then can still change something.
            """,
        ),
    ),

    /** `{page}` and `{leave}` are the words that stand in the app, in whatever language it speaks. */
    LEAVE(
        Line(
            """
            Jo bhi likha gaya, use dekhna ho ya sab mitana ho: settings kholo, "{page}", aur wahan "{leave}".
            """,
            "जो भी लिखा गया, उसे देखना हो या सब मिटाना हो: सेटिंग्स खोलो, \"{page}\", और वहाँ \"{leave}\"।",
            """
            To see everything that was written down, or to delete it all: open the settings, "{page}", and there
            "{leave}".
            """,
        ),
    ),
    ;

    /** In the language of that person. The lines of a paragraph run on, because a message breaks its lines itself. */
    public fun text(language: String): String {
        val paragraphs = line.form(language).trimIndent().split(PARAGRAPH)
        return paragraphs.joinToString(PARAGRAPH) { it.trim().replace('\n', ' ') }
    }
}

private const val PARAGRAPH = "\n\n"
