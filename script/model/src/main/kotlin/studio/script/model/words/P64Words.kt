package studio.script.model.words

/** Calls, live rooms and every countdown. Owner S10. */
public object P64Words {
    public const val CLOCK_RUNS: String = "call.clock.runs"
    public const val CLOCK_STANDS: String = "call.clock.stands"
    public const val CLOCK_STANDARD: String = "call.clock.standard"
    public const val CLOCK_EXTENDED: String = "call.clock.extended"
    public const val CLOCK_UNTIMED: String = "call.clock.untimed"
    public const val CLOCK_LATER: String = "call.clock.later"
    public const val CLOCK_TITLE: String = "call.clock.title"
    public const val CLOCK_ABOUT: String = "call.clock.about"
    public const val CLOCK_AS_TOLD: String = "call.clock.asTold"
    public const val CLOCK_THREEFOLD: String = "call.clock.threefold"
    public const val CLOCK_SECONDS: String = "call.clock.seconds"
    public const val CLOCK_MINUTES: String = "call.clock.minutes"
    public const val CLOCK_PASS: String = "call.clock.pass"
    public const val VOICE: String = "call.kind.voice"
    public const val VIDEO: String = "call.kind.video"
    public const val ANSWER: String = "call.ring.answer"
    public const val DECLINE: String = "call.ring.decline"
    public const val MESSAGE: String = "call.ring.message"
    public const val NOT_NOW: String = "call.a11y.refused"
    public const val MAKE_SMALL: String = "call.a11y.small"
    public const val SHOW_IT: String = "call.show.it"
    public const val SHOW_WHAT: String = "call.show.what"
    public const val TELL_IT: String = "call.tell.it"
    public const val TELL_WHAT: String = "call.tell.what"
    public const val SHOW_NOTHING: String = "call.show.nothing"
    public const val SHOWN_BEFORE: String = "call.show.before"
    public const val KEPT: String = "call.kept"
    public const val KEPT_LINE: String = "call.kept.line"
    public const val BACK_TO_CALL: String = "call.a11y.back"
    public const val CALL_NOW: String = "call.a11y.place"
    public const val CALLING: String = "call.open.calling"
    public const val ENDED: String = "call.open.ended"
    public const val TAP_TO_SAY: String = "call.open.say"
    public const val EARLIER: String = "call.open.earlier"
    public const val LOOK: String = "call.open.look"
    public const val MUTE: String = "call.key.mute"
    public const val KEYPAD: String = "call.key.keypad"
    public const val SPEAKER: String = "call.key.speaker"
    public const val END: String = "call.key.end"
    public const val GO_ON: String = "call.a11y.on"
    public const val YOU: String = "call.a11y.you"
    public const val ON_HOLD: String = "call.open.hold"
    public const val WAITS: String = "call.open.waits"
    public const val TURN: String = "call.a11y.turn"
    public const val TURN_ANSWERS: String = "call.a11y.answers"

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
            CLOCK_TITLE to Line("Jawab ka time", "जवाब का समय", "Time to answer"),
            CLOCK_ABOUT to
                Line(
                    "Kuch sawaal aur calls ruk kar nahi rehte.",
                    "कुछ सवाल और कॉल रुक कर नहीं रहते।",
                    "Some questions and calls do not wait.",
                ),
            CLOCK_AS_TOLD to Line("Jaisa kahani mein", "जैसा कहानी में", "As in the story"),
            CLOCK_THREEFOLD to Line("Teen guna", "तीन गुना", "Three times as long"),
            CLOCK_SECONDS to Line("{count} second", "{count} सेकंड", "{count} seconds"),
            CLOCK_MINUTES to Line("{count} minute", "{count} मिनट", "{count} minutes"),
            CLOCK_PASS to Line("Jaane do", "जाने दो", "Let it pass"),
            VOICE to Line("Voice call", "वॉइस कॉल", "Voice call"),
            VIDEO to Line("Video call", "वीडियो कॉल", "Video call"),
            ANSWER to Line("Uthao", "उठाओ", "Answer"),
            DECLINE to Line("Kaat do", "काट दो", "Decline"),
            MESSAGE to Line("Message bhejo", "मैसेज भेजो", "Message"),
            NOT_NOW to Line("Abhi nahi", "अभी नहीं", "Not now"),
            SHOW_IT to Line("Dikhao", "दिखाओ", "Show it"),
            SHOW_WHAT to Line("Camera ke saamne uthao", "कैमरे के सामने उठाओ", "Lift it up to the camera"),
            TELL_IT to Line("Batao", "बताओ", "Describe it"),
            TELL_WHAT to Line("Kiske baare mein batana hai?", "किसके बारे में बताना है?", "What will you describe?"),
            SHOW_NOTHING to
                Line(
                    "Tumhare paas dikhane ko kuch nahi",
                    "तुम्हारे पास दिखाने को कुछ नहीं",
                    "You have nothing to show",
                ),
            SHOWN_BEFORE to Line("Pehle dikhaya", "पहले दिखाया", "Shown before"),
            KEPT to Line("Recording", "रिकॉर्डिंग", "Recording"),
            KEPT_LINE to Line("{who}, {time}. {text}", "{who}, {time}। {text}", "{who}, {time}. {text}"),
            MAKE_SMALL to Line("Chhota karo", "छोटा करो", "Make it small"),
            BACK_TO_CALL to Line("{name} ki call par wapas", "{name} की कॉल पर वापस", "Back to the call with {name}"),
            CALL_NOW to Line("{name} ko call karo", "{name} को कॉल करो", "Call {name}"),
            CALLING to Line("Call ja rahi hai…", "कॉल जा रही है…", "Calling…"),
            ENDED to Line("Call khatam · {time}", "कॉल ख़त्म · {time}", "Call ended · {time}"),
            TAP_TO_SAY to Line("Bolne ke liye chhuo", "बोलने के लिए छुओ", "Tap to say"),
            EARLIER to Line("Pehle kya kaha", "पहले क्या कहा", "What was said before"),
            LOOK to Line("Dekho", "देखो", "Take a look"),
            MUTE to Line("Mute", "म्यूट", "Mute"),
            KEYPAD to Line("Keypad", "कीपैड", "Keypad"),
            SPEAKER to Line("Speaker", "स्पीकर", "Speaker"),
            END to Line("Rakh do", "रख दो", "End"),
            GO_ON to Line("Aage", "आगे", "Go on"),
            YOU to Line("Tum: {text}", "तुम: {text}", "You: {text}"),
            ON_HOLD to Line("Hold par", "होल्ड पर", "On hold"),
            WAITS to Line("Tumhara intezaar", "तुम्हारा इंतज़ार", "Waits for you"),
            TURN to Line("Tumhari baari. {text}", "तुम्हारी बारी। {text}", "Your turn. {text}"),
            TURN_ANSWERS to Line("{count} jawab", "{count} जवाब", "{count} answers"),
        )
}
