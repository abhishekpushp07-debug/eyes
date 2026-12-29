package studio.script.model.words

/** Calls, live rooms and every countdown. Owner S10. */
public object P64Words {
    public const val CLOCK_RUNS: String = "call.clock.runs"
    public const val CLOCK_STANDS: String = "call.clock.stands"
    public const val CLOCK_STANDARD: String = "call.clock.standard"
    public const val CLOCK_EXTENDED: String = "call.clock.extended"
    public const val CLOCK_UNTIMED: String = "call.clock.untimed"
    public const val CLOCK_LATER: String = "call.clock.later"
    public const val CLOCK_SECONDS: String = "call.clock.seconds"
    public const val CLOCK_MINUTES: String = "call.clock.minutes"
    public const val VOICE: String = "call.kind.voice"
    public const val VIDEO: String = "call.kind.video"
    public const val ANSWER: String = "call.ring.answer"
    public const val DECLINE: String = "call.ring.decline"
    public const val MESSAGE: String = "call.ring.message"
    public const val RINGS_FOR_A_WHILE: String = "call.a11y.while"
    public const val NOT_NOW: String = "call.a11y.refused"
    public const val MAKE_SMALL: String = "call.a11y.small"
    public const val KEPT: String = "call.kept"
    public const val KEPT_LINE: String = "call.kept.line"

    internal val words =
        PhaseWords(
            "call.",
            CLOCK_RUNS to Line("Yahan time chalta hai", "यहाँ समय चलता है", "There is a clock here"),
            CLOCK_STANDS to Line("Tumhare liye time ruka hai", "तुम्हारे लिए समय रुका है", "No clock runs for you"),
            CLOCK_STANDARD to Line("Jaisa kahani mein: {time}", "जैसा कहानी में: {time}", "As in the story: {time}"),
            CLOCK_EXTENDED to Line("Teen guna time: {time}", "तीन गुना समय: {time}", "Three times as long: {time}"),
            CLOCK_UNTIMED to Line("Bina timer ke", "बिना टाइमर के", "Without a clock"),
            CLOCK_LATER to
                Line(
                    "Baad mein settings mein badal sakte ho",
                    "बाद में सेटिंग्स में बदल सकते हो",
                    "You can change this later in the settings",
                ),
            CLOCK_SECONDS to Line("{count} second", "{count} सेकंड", "{count} seconds"),
            CLOCK_MINUTES to Line("{count} minute", "{count} मिनट", "{count} minutes"),
            VOICE to Line("Voice call", "वॉइस कॉल", "Voice call"),
            VIDEO to Line("Video call", "वीडियो कॉल", "Video call"),
            ANSWER to Line("Uthao", "उठाओ", "Answer"),
            DECLINE to Line("Kaat do", "काट दो", "Decline"),
            MESSAGE to Line("Message bhejo", "मैसेज भेजो", "Message"),
            RINGS_FOR_A_WHILE to Line("Thodi der bajega", "थोड़ी देर बजेगा", "It rings for a while"),
            NOT_NOW to Line("Abhi nahi", "अभी नहीं", "Not now"),
            KEPT to Line("Recording", "रिकॉर्डिंग", "Recording"),
            KEPT_LINE to Line("{who}, {time}. {text}", "{who}, {time}। {text}", "{who}, {time}. {text}"),
            MAKE_SMALL to Line("Chhota karo", "छोटा करो", "Make it small"),
        )
}
