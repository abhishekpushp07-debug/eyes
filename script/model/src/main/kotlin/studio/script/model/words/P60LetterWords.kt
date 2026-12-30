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
            Yeh sirf aapke liye hai: ek kahani jo phone ke andar chalti hai. Abhi adhoori hai, sabke liye nahi hai, aur
            aapse pehle bahut kam logon ne dekhi hai.

            Aapka code:

            {code}

            Jo app mil raha hai, use install kijiye, kholiye, aur yeh poora message paste kar dijiye. Code apne aap mil
            jaayega.

            Code aur kahani apne tak rakhiye. Aapki screen par ek halka nishaan hai, aur uski tasveer se pata chal sakta
            hai ki phone kiska tha. Aur jahan kahani samajh na aaye, wahin ek tap se bata dijiye. Taareef se zyada yahi
            kaam aata hai.

            Phone apne aap kuch nahi bhejta. Pehle sab kuch dekhiye, phir chahen toh dijiye. Rukna ho toh bata dijiye,
            mere paas aapka jo bhi hai, mita diya jaayega.
            """,
            """
            यह सिर्फ़ आपके लिए है: एक कहानी जो फ़ोन के अंदर चलती है। अभी अधूरी है, सबके लिए नहीं है, और आपसे पहले बहुत कम लोगों ने
            देखी है।

            आपका कोड:

            {code}

            जो ऐप मिल रहा है, उसे इंस्टॉल कीजिए, खोलिए, और यह पूरा मैसेज पेस्ट कर दीजिए। कोड अपने आप मिल जाएगा।

            कोड और कहानी अपने तक रखिए। आपकी स्क्रीन पर एक हल्का निशान है, और उसकी तस्वीर से पता चल सकता है कि फ़ोन किसका था।
            और जहाँ कहानी समझ न आए, वहीं एक टैप से बता दीजिए। तारीफ़ से ज़्यादा यही काम आता है।

            फ़ोन अपने आप कुछ नहीं भेजता। पहले सब कुछ देखिए, फिर चाहें तो दीजिए। रुकना हो तो बता दीजिए, मेरे पास आपका जो भी है,
            मिटा दिया जाएगा।
            """,
            """
            This is for you alone: a story that happens inside a phone. It is not finished and not public, and few people
            have seen it before you.

            Your code:

            {code}

            Install the app you are given, open it and paste this whole message. The code is found by itself.

            Please keep the code and the story to yourself. Your screen carries a faint mark, and a picture of it can be
            traced back to you. And where the story loses you, say so with one tap. That helps more than praise.

            Your phone sends nothing by itself. You see everything first and then decide. If you want to stop, tell me, and
            all I have of yours is deleted.
            """,
        ),
    ),

    /** The next letters begin with this. */
    BACK(
        Line(
            """
            Kahani ka naya build aa gaya hai. Ise purane ke upar hi install kijiye. Jahan ruke the, kahani wahin se aage
            chalegi.
            """,
            "कहानी का नया बिल्ड आ गया है। इसे पुराने के ऊपर ही इंस्टॉल कीजिए। जहाँ रुके थे, कहानी वहीं से आगे चलेगी।",
            "There is a new build of the story. Install it over the old one. You go on where you stopped.",
        ),
    ),

    /** Never which places: he may not be there yet, and what another person said is not his to read. */
    CHANGED(
        Line(
            """
            Aapki aur baaki logon ki baaton se kahani badli hai. Ab itni jagah alag hain: {count}. Unmein se koi aapki
            thi, toh kahani khud bata degi.
            """,
            """
            आपकी और बाक़ी लोगों की बातों से कहानी बदली है। अब इतनी जगहें अलग हैं: {count}। उनमें से कोई आपकी थी, तो कहानी ख़ुद बता
            देगी।
            """,
            """
            What you and the others said has changed the story. Places that are different now: {count}. If one of them was
            yours, the story itself tells you.
            """,
        ),
    ),
    SAME_CODE(
        Line(
            "Aapka code wahi hai. Woh sirf doosre phone par chahiye hoga:\n\n{code}",
            "आपका कोड वही है। वह सिर्फ़ दूसरे फ़ोन पर चाहिए होगा:\n\n{code}",
            "Your code is still the same. You need it only on another phone:\n\n{code}",
        ),
    ),
    LINK(Line("App yahan hai: {link}", "ऐप यहाँ है: {link}", "The app is here: {link}")),
    UNTIL(
        Line(
            """
            Yeh round {day} tak hai. Uske baad bhi kahani aapke phone par khuli rahegi. Par badlaav usi se hoga jo aap tab
            tak de denge.
            """,
            "यह दौर {day} तक है। उसके बाद भी कहानी आपके फ़ोन पर खुली रहेगी। पर बदलाव उसी से होगा जो आप तब तक दे देंगे।",
            """
            This round lasts until {day}. The story stays open on your phone after that. But only what you hand over by then
            can still change something.
            """,
        ),
    ),

    /** `{page}` and `{leave}` are the words that stand in the app. */
    LEAVE(
        Line(
            """
            Jo bhi likha gaya, use dekhna ho ya sab mitana ho: settings kholiye, "{page}", aur wahan "{leave}".
            """,
            "जो भी लिखा गया, उसे देखना हो या सब मिटाना हो: सेटिंग्स खोलिए, \"{page}\", और वहाँ \"{leave}\"।",
            """
            To see everything that was written down, or to delete it all: open the settings, "{page}", and there "{leave}".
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
