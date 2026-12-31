package studio.script.model.words

/** Call records, sightings, the gap, the chronology. Owner S12. */
public object P67Words {
    public const val CALL_ROW: String = "timeline.calls.row"
    public const val CALL_WAY: String = "timeline.calls.way"
    public const val CALL_NUMBER: String = "timeline.calls.number"
    public const val CALL_LASTS: String = "timeline.calls.lasts"
    public const val CALL_TOWER: String = "timeline.calls.tower"
    public const val CALL_OUT: String = "timeline.calls.out"
    public const val CALL_IN: String = "timeline.calls.in"
    public const val CALL_MISSED: String = "timeline.calls.missed"
    public const val CALL_MINUTES: String = "timeline.calls.minutes"
    public const val CALL_SECONDS: String = "timeline.calls.seconds"
    public const val CALL_ONLY: String = "timeline.calls.only"
    public const val CALL_OFF: String = "timeline.calls.off"
    public const val CALL_LEFT_ONE: String = "timeline.calls.left.one"
    public const val CALL_LEFT: String = "timeline.calls.left"
    public const val KEEP: String = "timeline.keep"
    public const val KEPT: String = "timeline.kept"
    public const val LET_GO: String = "timeline.drop"
    public const val KEEP_ALL: String = "timeline.keep.all"
    public const val LET_ALL_GO: String = "timeline.drop.all"
    public const val MINUTE: String = "timeline.length.minute"
    public const val MINUTES: String = "timeline.length.minutes"
    public const val HOUR: String = "timeline.length.hour"
    public const val HOURS: String = "timeline.length.hours"
    public const val CLOCK_FAST: String = "timeline.clock.fast"
    public const val CLOCK_SLOW: String = "timeline.clock.slow"

    /** For a double tap and for a screen reader. A finger turns the dial itself and needs no word. */
    public const val CLOCK_TURN: String = "timeline.clock.turn"
    public const val CLOCK_BACK: String = "timeline.clock.back"
    public const val CLOCK_RIGHT: String = "timeline.clock.right"
    public const val CLOCK_TOLD: String = "timeline.clock.told"
    public const val CLOCK_FORGOTTEN: String = "timeline.clock.forgotten"
    public const val ABOUT: String = "timeline.about"
    public const val PRINTED: String = "timeline.printed"
    public const val REALLY: String = "timeline.really"
    public const val OPEN: String = "timeline.open"
    public const val HOLD: String = "timeline.hold"
    public const val KNOT: String = "timeline.knot"
    public const val SILENCE: String = "timeline.silence"
    public const val SPLIT: String = "timeline.split"

    /** Something has come between the two ends of a silence that he had marked. */
    public const val FILLED: String = "timeline.filled"
    public const val EMPTY: String = "timeline.empty"
    public const val AS_LIST: String = "timeline.list"
    public const val AS_LINE: String = "timeline.line"
    public const val SHOW_THIS: String = "timeline.show"

    /** His answer did not go in: the question is another one now, or what he marked is not on his line any more. */
    public const val PASSED: String = "timeline.show.passed"
    public const val CHANGED: String = "timeline.show.changed"
    public const val CLOSER: String = "timeline.closer"
    public const val FURTHER: String = "timeline.further"
    public const val COACH: String = "timeline.coach"
    public const val LAY_OUT: String = "timeline.board.line"

    /** Takes the line away again: his things lie as he had put them. */
    public const val AS_KEPT: String = "timeline.board.back"
    public const val PAPER_TITLE: String = "timeline.paper.title"
    public const val PAPER_SILENCE: String = "timeline.paper.silence"
    public const val PAPER_SPLIT: String = "timeline.paper.split"
    public const val PAPER_PRINTED: String = "timeline.paper.printed"

    internal val words =
        PhaseWords(
            "timeline.",
            CALL_ROW to Line("Line {number}", "लाइन {number}", "Row {number}"),
            CALL_WAY to Line("Call", "कॉल", "Call"),
            CALL_NUMBER to Line("Number", "नंबर", "Number"),
            CALL_LASTS to Line("Kitni der", "कितनी देर", "Length"),
            CALL_TOWER to Line("Tower", "टावर", "Tower"),
            CALL_OUT to Line("Gayi", "गई", "Out"),
            CALL_IN to Line("Aayi", "आई", "In"),
            CALL_MISSED to Line("Missed", "छूटी", "Missed"),
            CALL_MINUTES to
                Line("{minutes} min {seconds} sec", "{minutes} मिनट {seconds} सेकंड", "{minutes} min {seconds} sec"),
            CALL_SECONDS to Line("{seconds} sec", "{seconds} सेकंड", "{seconds} sec"),
            CALL_ONLY to Line("Sirf {value}", "सिर्फ़ {value}", "Only {value}"),
            CALL_OFF to Line("{value} hata do", "{value} हटा दो", "Take off {value}"),
            CALL_LEFT_ONE to Line("1 line bachi", "1 लाइन बची", "One row left"),
            CALL_LEFT to Line("{count} lines bachi", "{count} लाइनें बचीं", "{count} rows left"),
            KEEP to Line("Rakh lo", "रख लो", "Keep"),
            KEPT to Line("Rakh liya", "रख लिया", "Kept"),
            LET_GO to Line("Chhod do", "छोड़ दो", "Let go"),
            KEEP_ALL to Line("{count} lines rakh lo", "{count} लाइनें रख लो", "Keep these {count}"),
            LET_ALL_GO to Line("{count} lines chhod do", "{count} लाइनें छोड़ दो", "Let these {count} go"),
            MINUTE to Line("1 minute", "1 मिनट", "1 minute"),
            MINUTES to Line("{count} minute", "{count} मिनट", "{count} minutes"),
            HOUR to Line("1 ghanta", "1 घंटा", "1 hour"),
            HOURS to Line("{count} ghante", "{count} घंटे", "{count} hours"),
            CLOCK_FAST to Line("{clock}, {length} aage", "{clock}, {length} आगे", "{clock}, {length} fast"),
            CLOCK_SLOW to Line("{clock}, {length} peeche", "{clock}, {length} पीछे", "{clock}, {length} slow"),
            CLOCK_TURN to Line("Sahi time pe lao", "सही समय पर लाओ", "Set it right"),
            CLOCK_BACK to Line("Pehle jaisa karo", "पहले जैसा करो", "Put it back"),
            CLOCK_RIGHT to Line("{clock}, ab sahi time pe", "{clock}, अब सही समय पर", "{clock}, now set right"),
            CLOCK_TOLD to Line("Kahan likha hai", "कहाँ लिखा है", "Where it says so"),
            CLOCK_FORGOTTEN to
                Line(
                    "{clock} ka time sahi hai kya?",
                    "{clock} का समय सही है क्या?",
                    "Is the time of the {clock} right?",
                ),
            ABOUT to Line("{time} ke aaspaas", "{time} के आसपास", "about {time}"),
            PRINTED to Line("Kagaz pe {time}", "कागज़ पर {time}", "{time} on paper"),
            REALLY to Line("Asal mein {time}", "असल में {time}", "Really {time}"),
            OPEN to Line("Kholo", "खोलो", "Open"),
            HOLD to Line("Pakdo", "पकड़ो", "Hold"),
            KNOT to Line("Yahan {count} cheezein", "यहाँ {count} चीज़ें", "{count} things here"),
            SILENCE to
                Line(
                    "{from} se {to} tak kuch nahi, {length}",
                    "{from} से {to} तक कुछ नहीं, {length}",
                    "Nothing from {from} to {to}, {length}",
                ),
            SPLIT to
                Line(
                    "{time}: {one}, aur {other} bhi",
                    "{time}: {one}, और {other} भी",
                    "{time}: {one}, and {other} too",
                ),
            FILLED to
                Line(
                    "{length} khaali the. Ab yahan kuch hai.",
                    "{length} ख़ाली थे। अब यहाँ कुछ है।",
                    "{length} were bare. Now something stands here.",
                ),
            EMPTY to
                Line(
                    "Time wali koi cheez rakho, yahan aa jayegi",
                    "समय वाली कोई चीज़ रखो, यहाँ आ जाएगी",
                    "Keep something with a time and it lands here",
                ),
            AS_LIST to Line("List", "सूची", "List"),
            AS_LINE to Line("Line", "लाइन", "Line"),
            SHOW_THIS to Line("Yeh dikhao", "यह दिखाओ", "Show this"),
            PASSED to
                Line(
                    "Woh sawaal nikal gaya. Jawab nahi gaya.",
                    "वह सवाल निकल गया। जवाब नहीं गया।",
                    "That question has passed. Your answer did not go in.",
                ),
            CHANGED to
                Line(
                    "Line badal gayi hai. Jawab nahi gaya.",
                    "लाइन बदल गई है। जवाब नहीं गया।",
                    "The line has changed. Your answer did not go in.",
                ),
            CLOSER to Line("Paas se", "पास से", "Closer"),
            FURTHER to Line("Door se", "दूर से", "Further"),
            COACH to
                Line(
                    "Jahan line khaali hai, wahan chhuo",
                    "जहाँ लाइन खाली है, वहाँ छुओ",
                    "Touch where the line is bare",
                ),
            LAY_OUT to Line("Time se lagao", "समय से लगाओ", "Lay out by time"),
            AS_KEPT to Line("Jaise rakha tha", "जैसे रखा था", "As I had it"),
            PAPER_TITLE to Line("Time ke hisaab se", "समय के हिसाब से", "In order of time"),
            PAPER_SILENCE to
                Line(
                    "{name}: {from} se {to} tak kuch nahi, {length}",
                    "{name}: {from} से {to} तक कुछ नहीं, {length}",
                    "{name}: nothing from {from} to {to}, {length}",
                ),
            PAPER_SPLIT to
                Line(
                    "{name}: {one} aur {other}, ek hi time pe",
                    "{name}: {one} और {other}, एक ही समय पर",
                    "{name}: {one} and {other} at the same time",
                ),
            PAPER_PRINTED to
                Line("{time} (kagaz pe {printed})", "{time} (कागज़ पर {printed})", "{time} ({printed} on paper)"),
        )
}
