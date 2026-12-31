package studio.script.model.words

import studio.script.model.Words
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
            sakta hai ki phone kiska tha.
            """,
            """
            यह सिर्फ़ तुम्हारे लिए है: एक कहानी जो फ़ोन के अंदर चलती है। अभी अधूरी है, सबके लिए नहीं है, और तुमसे पहले
            बहुत कम लोगों ने देखी है।

            तुम्हारा कोड:

            {code}

            जो ऐप मिल रहा है, उसे इंस्टॉल करो, खोलो, और यह पूरा मैसेज पेस्ट कर दो। कोड अपने आप मिल जाएगा।

            कोड और कहानी अपने तक रखना। तुम्हारी स्क्रीन पर एक हल्का निशान है, और उसकी तस्वीर से पता चल सकता है कि फ़ोन
            किसका था।
            """,
            """
            This is for you alone: a story that happens inside a phone. It is not finished and not public, and few
            people have seen it before you.

            Your code:

            {code}

            Install the app, open it and paste this whole message. The app finds the code by itself.

            Please keep the code and the story to yourself. Your screen carries a faint mark, and a picture of it can be
            traced back to you.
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
            There is a new version of the story. Install it over the old one. Do not delete the old one first. You go on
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
            app khud bata dega.
            """,
            """
            तुम सब की बातों से कहानी बदली है। अब इतनी जगहें अलग हैं: {count}। उनमें से कोई तुम्हारी थी, तो ऐप ख़ुद
            बता देगा।
            """,
            """
            What all of you said has changed the story. Places that are different now: {count}. If one of them was
            yours, the app tells you.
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

    /** The ring says its name to a screen reader and to nobody else, and only whoever is counted has it. See [inApp]. */
    LOST(
        Line(
            """
            Jahan kahani samajh na aaye, wahin chhote gole ko tap kar dena: woh screen par sabse upar, beech mein hai. Ek
            tap kaafi hai, aur taareef se zyada yahi kaam aata hai. Gola na dikhe, toh "{page}" par "{counted}" ko haan
            kar do.
            """,
            """
            जहाँ कहानी समझ न आए, वहीं छोटे गोले को टैप कर देना: वह स्क्रीन पर सबसे ऊपर, बीच में है। एक टैप काफ़ी है, और
            तारीफ़ से ज़्यादा यही काम आता है। गोला न दिखे, तो "{page}" पर "{counted}" को हाँ कर दो।
            """,
            """
            Where the story loses you, tap the small ring at the very top of the screen, in the middle. One tap is
            enough, and it helps more than praise. If there is no ring, say yes to "{counted}" on "{page}".
            """,
        ),
    ),

    /** The way to his page, and what to do there: without his file nobody hears of his tap. See [inApp]. */
    SEND(
        Line(
            """
            "{page}" ka raasta: kahani ke andar screen ko upar se neeche kheencho, gear dabao, aur app ki settings mein
            neeche jao. Jo bhi likha gaya, sab wahin hai.

            App apne aap kuch nahi bhejta. Chaho toh "{page}" par "{save}" dabao aur jo file bane, woh mujhe bhej do.
            Tabhi mujhe pata chalega.
            """,
            """
            "{page}" का रास्ता: कहानी के अंदर स्क्रीन को ऊपर से नीचे खींचो, गियर दबाओ, और ऐप की सेटिंग्स में नीचे जाओ। जो
            भी लिखा गया, सब वहीं है।

            ऐप अपने आप कुछ नहीं भेजता। चाहो तो "{page}" पर "{save}" दबाओ और जो फ़ाइल बने, वह मुझे भेज दो। तभी मुझे पता
            चलेगा।
            """,
            """
            The way to "{page}": inside the story, pull down from the top of the screen, tap the gear, and go down in the
            app's settings. Everything that was written down is there.

            The app sends nothing by itself. If you like, tap "{save}" on "{page}" and send me the file. Only then do I
            hear of it.
            """,
        ),
    ),
    UNTIL(
        Line(
            """
            Ho sake toh {day} tak bhej dena. Uske baad bhi kahani tumhare phone par khuli rahegi. Par badlaav usi se
            hoga jo tab tak mujhe mil jaaye.
            """,
            """
            हो सके तो {day} तक भेज देना। उसके बाद भी कहानी तुम्हारे फ़ोन पर खुली रहेगी। पर बदलाव उसी से होगा जो तब तक
            मुझे मिल जाए।
            """,
            """
            Please send it by {day}. The story stays open on your phone after that. But only what reaches me by then can
            still change something.
            """,
        ),
    ),

    /** Whoever leaves takes away what is on his phone. What lies with the owner only the owner can delete. */
    LEAVE(
        Line(
            """
            Rukna ho, toh "{page}" par "{leave}" dabao aur mujhe bata do. Mere paas tumhara jo bhi hai, woh bhi mita
            diya jaayega.
            """,
            """
            रुकना हो, तो "{page}" पर "{leave}" दबाओ और मुझे बता दो। मेरे पास तुम्हारा जो भी है, वह भी मिटा दिया जाएगा।
            """,
            """
            If you want to stop, tap "{leave}" on "{page}" and tell me. All I have of yours is then deleted too.
            """,
        ),
    ),
    ;

    /** In the language of that person. The lines of a paragraph run on, because a message breaks its lines itself. */
    public fun text(language: String): String {
        val paragraphs = line.form(language).trimIndent().split(PARAGRAPH)
        return paragraphs.joinToString(PARAGRAPH) { it.trim().replace('\n', ' ') }
    }

    public companion object {
        /**
         * The words of the app that a letter quotes, by their places. The app speaks the language of its title, [spoken],
         * to everybody. Its settings belong to no title, and what belongs to none is English.
         */
        public fun inApp(spoken: String?): Map<String, String> =
            mapOf(
                "page" to Words.of(null).text(P57PageWords.PAGE_HEAD),
                "save" to Words.of(spoken).text(P57PageWords.PAGE_SAVE),
                "leave" to Words.of(spoken).text(P57PageWords.LEAVE_NAME),
                "counted" to Words.of(spoken).text(P57Words.YES_COUNTS).substringBefore(':'),
            )
    }
}

private const val PARAGRAPH = "\n\n"
