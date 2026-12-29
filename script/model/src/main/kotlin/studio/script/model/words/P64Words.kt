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

    internal val words =
        PhaseWords(
            "call.",
            CLOCK_RUNS to Line("Yahan time chalta hai", "यहाँ समय चलता है", "There is a clock here"),
            CLOCK_STANDS to Line("Tumhare liye ghadi ruki hai", "तुम्हारे लिए घड़ी रुकी है", "No clock runs for you"),
            CLOCK_STANDARD to Line("Jaisa kahani mein: {time}", "जैसा कहानी में: {time}", "As in the story: {time}"),
            CLOCK_EXTENDED to Line("Teen guna time: {time}", "तीन गुना समय: {time}", "Three times as long: {time}"),
            CLOCK_UNTIMED to Line("Bina ghadi ke", "बिना घड़ी के", "Without a clock"),
            CLOCK_LATER to
                Line(
                    "Baad mein settings mein badal sakte ho",
                    "बाद में सेटिंग्स में बदल सकते हो",
                    "You can change this later in the settings",
                ),
            CLOCK_SECONDS to Line("{count} second", "{count} सेकंड", "{count} seconds"),
            CLOCK_MINUTES to Line("{count} minute", "{count} मिनट", "{count} minutes"),
        )
}
