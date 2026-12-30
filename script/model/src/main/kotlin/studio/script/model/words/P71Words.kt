package studio.script.model.words

/** Statement composer: confessions, speeches, typed answers. Owner S14. */
public object P71Words {
    internal val words =
        PhaseWords(
            "statement.",
            "statement.line" to Line("Line {number}. {words}", "पंक्ति {number}। {words}", "Line {number}. {words}"),
            "statement.line.empty" to
                Line(
                    "Line {number}. Khaali.",
                    "पंक्ति {number}। ख़ाली।",
                    "Line {number}. Empty.",
                ),
            "statement.line.struck" to Line("Kaata hua: {words}", "काटा हुआ: {words}", "Struck out: {words}"),
            "statement.line.open" to Line("Is line par likho", "इस पंक्ति पर लिखें", "Write on this line"),
            "statement.choose" to Line("Line {number} ke liye", "पंक्ति {number} के लिए", "For line {number}"),
            "statement.write" to Line("Likho", "लिखें", "Write this"),
            "statement.none" to Line("Yeh line chhod do", "यह पंक्ति छोड़ दें", "Leave this line out"),
            "statement.back" to Line("Yeh line waapas lo", "यह पंक्ति वापस लें", "Take this line back"),
            "statement.empty" to
                Line("Yahan abhi kuch nahi likha.", "यहाँ अभी कुछ नहीं लिखा है।", "Nothing is written here yet."),
            "statement.sign" to Line("Sign karo", "हस्ताक्षर करें", "Sign"),
            "statement.sign.hold" to Line("Sign ke liye dabaaye rakho", "हस्ताक्षर के लिए दबाए रखें", "Hold to sign"),
            "statement.sign.sure" to Line("Haan, sign karo", "हाँ, हस्ताक्षर करें", "Yes, sign"),
            "statement.signed" to
                Line("Sign ho gaya: {name}, {time}", "हस्ताक्षर: {name}, {time}", "Signed: {name}, {time}"),
        )
}
