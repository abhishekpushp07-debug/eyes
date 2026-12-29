package studio.script.cli

import studio.panel.PanelLanguage

/** What the owner passes on, whole. The door finds the code in it by itself. */
internal fun invitationText(
    language: PanelLanguage,
    code: String,
): String =
    when (language) {
        PanelLanguage.ENGLISH -> ENGLISH
        PanelLanguage.HINDI -> HINDI
        PanelLanguage.HINGLISH -> HINGLISH
    }.trimIndent()
        .split(PARAGRAPH)
        .joinToString(PARAGRAPH) { it.replace('\n', ' ') }
        .replace(CODE, code)

private const val CODE = "<code>"
private const val PARAGRAPH = "\n\n"

private const val ENGLISH = """
    This is for you alone: a story that happens inside a phone. It is not finished and not public, and few people have
    it before you.

    Your code:

    <code>

    Install the app I send you, open it and paste this whole message. The code is found by itself.

    Please keep the code and the story to yourself. Every picture of your screen carries your mark. And where the story
    loses you, say so with one tap. That helps more than praise.

    Your phone sends nothing by itself. You see everything first and then decide. If you want to stop, tell me, and all
    I have of yours is deleted.
"""

private const val HINDI = """
    यह सिर्फ़ आपके लिए है: एक कहानी जो फ़ोन के अंदर चलती है। यह अभी अधूरी है और सबके लिए नहीं है।

    आपका कोड:

    <code>

    भेजा हुआ ऐप इंस्टॉल कीजिए, खोलिए और यह पूरा मैसेज पेस्ट कर दीजिए। कोड अपने आप मिल जाएगा।

    कोड और कहानी अपने तक रखिए। आपकी स्क्रीन की हर तस्वीर पर आपका निशान रहता है। और जहाँ कहानी समझ न आए, वहीं एक टैप से
    बता दीजिए। तारीफ़ से ज़्यादा यही काम आता है।

    फ़ोन अपने आप कुछ नहीं भेजता। पहले सब कुछ देखिए, फिर चाहें तो दीजिए। रुकना हो तो बता दीजिए, आपका सब कुछ मिटा दिया जाएगा।
"""

private const val HINGLISH = """
    Sirf aapke liye: phone jaisi dikhne wali story, jise sabse pehle gine-chune log khelenge. Likhna jaari, isliye
    adhoori milegi.

    Aapka code:

    <code>

    Bheja hua app install kijiye, kholiye, phir poora message paste kar dijiye. Code khud mil jayega.

    Code, story, dono apne tak rakhiye. Screen wali har tasveer aapka nishaan saath le jayegi. Jahan story uljhi lage,
    tap karke bata dijiye. Taareef chhodiye, yahi baat sabse zyada kaam aayegi.

    Phone khud sab andar rakhega: pehle dekhiye, phir chahen toh dijiye. Rukna chahen toh bata dijiye, aapka sab mita
    diya jayega.
"""
