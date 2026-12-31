package studio.script.model.words

/** Camera walls, two takes in step, the captured frame. Owner S04. */
public object P54Words {
    // Playing. The first six are read by a screen reader only.
    public const val PLAY: String = "video.play"
    public const val PAUSE: String = "video.pause"
    public const val STEP_BACK: String = "video.step.back"
    public const val STEP_ON: String = "video.step.on"
    public const val EVENT_BEFORE: String = "video.event.before"
    public const val EVENT_NEXT: String = "video.event.next"
    public const val WORDS: String = "video.words"
    public const val LIST: String = "video.list"
    public const val LIST_FILM: String = "video.list.film"
    public const val LIST_CAMERA: String = "video.list.camera"
    public const val LIST_HOW: String = "video.list.how"
    public const val LIST_THING: String = "video.list.thing"
    public const val STILLS: String = "video.stills"
    public const val NOT_RUN: String = "video.not.run"
    public const val NOT_RUN_AGAIN: String = "video.not.run.again"
    public const val AGAIN: String = "video.again"
    public const val SAYS: String = "video.says"

    // Answering and keeping.
    public const val MOMENT: String = "video.moment"
    public const val FROM: String = "video.from"
    public const val TO: String = "video.to"
    public const val REPLAY: String = "video.replay"
    public const val GIVE: String = "video.give"
    public const val HOLD: String = "video.hold"
    public const val KEEP_PICTURE: String = "video.keep.picture"
    public const val KEEP_PART: String = "video.keep.part"
    public const val KEEP_HOLE: String = "video.keep.hole"
    public const val KEPT: String = "video.kept"

    // The wall.
    public const val CAMERAS: String = "video.cameras"
    public const val DARK: String = "video.dark"
    public const val DARK_UNTIL: String = "video.dark.until"
    public const val QUIET_UNTIL: String = "video.quiet.until"
    public const val NO_RECORD: String = "video.record.none"
    public const val HOLE: String = "video.hole"
    public const val WAY_OUT: String = "video.way.out"
    public const val LOOK_IN: String = "video.way.look"
    public const val TRAIL: String = "video.trail"
    public const val TRAIL_BACK: String = "video.trail.back"
    public const val CLOCK: String = "video.clock"
    public const val CLOCK_BACK: String = "video.clock.back"
    public const val CLOCK_ON: String = "video.clock.on"
    public const val CLOCK_AS_IS: String = "video.clock.same"

    // Two takes.
    public const val TAKES: String = "video.takes"
    public const val OVERLAY: String = "video.takes.over"

    internal val words =
        PhaseWords(
            "video.",
            PLAY to Line("Chalao", "चलाओ", "Play"),
            PAUSE to Line("Roko", "रोको", "Pause"),
            STEP_BACK to Line("Ek frame peeche", "एक फ़्रेम पीछे", "One frame back"),
            STEP_ON to Line("Ek frame aage", "एक फ़्रेम आगे", "One frame on"),
            EVENT_BEFORE to Line("Pichhli halchal", "पिछली हलचल", "The movement before"),
            EVENT_NEXT to Line("Agli halchal", "अगली हलचल", "The next movement"),
            WORDS to Line("Jo sunai deta hai, likha hua", "जो सुनाई देता है, लिखा हुआ", "What is heard, written"),
            LIST to Line("List mein dekho", "लिस्ट में देखो", "See it as a list"),
            LIST_FILM to Line("{seconds} second ki film", "{seconds} सेकंड की फ़िल्म", "{seconds}-second film"),
            LIST_CAMERA to Line("{name}, {from} se {to}", "{name}, {from} से {to}", "{name}, {from} to {to}"),
            LIST_HOW to
                Line(
                    "Line chhuo to picture uske shuru par jaati hai, dobara chhuo to uske end par",
                    "लाइन छुओ तो पिक्चर उसके शुरू पर जाती है, दोबारा छुओ तो उसके अंत पर",
                    "Tap a line to go to its start, tap it again for its end",
                ),
            LIST_THING to
                Line(
                    "Line chhuo, phir jo wahan dikhe woh chuno",
                    "लाइन छुओ, फिर जो वहाँ दिखे वह चुनो",
                    "Tap a line, then choose what you see there",
                ),
            STILLS to
                Line(
                    "Yeh phone film ki jagah tasveerein dikha raha hai",
                    "यह फ़ोन फ़िल्म की जगह तस्वीरें दिखा रहा है",
                    "This phone shows pictures in place of the film",
                ),
            NOT_RUN to
                Line(
                    "Film nahi chali. Yeh uski tasveerein hain",
                    "फ़िल्म नहीं चली। ये उसकी तस्वीरें हैं",
                    "The film did not run. These are pictures from it",
                ),
            NOT_RUN_AGAIN to
                Line(
                    "{count} baar chalayi, film nahi chali",
                    "{count} बार चलाई, फ़िल्म नहीं चली",
                    "Tried {count} times, the film did not run",
                ),
            AGAIN to Line("Film dobara chalao", "फ़िल्म दोबारा चलाओ", "Try the film again"),
            SAYS to Line("{name}: {text}", "{name}: {text}", "{name}: {text}"),
            MOMENT to Line("Yeh pal", "यह पल", "This moment"),
            FROM to Line("Yahan se", "यहाँ से", "From here"),
            TO to Line("Yahan tak", "यहाँ तक", "To here"),
            REPLAY to Line("Itna hissa chalao", "इतना हिस्सा चलाओ", "Play this part"),
            GIVE to Line("Yahi jawab", "यही जवाब", "This is my answer"),
            HOLD to Line("Pakka? Daba ke rakho", "पक्का? दबा के रखो", "Sure? Hold it"),
            KEEP_PICTURE to Line("Yeh tasveer rakh lo", "यह तस्वीर रख लो", "Keep this picture"),
            KEEP_PART to Line("Yeh hissa rakh lo", "यह हिस्सा रख लो", "Keep this part"),
            KEEP_HOLE to Line("Yeh {count} minute rakh lo", "ये {count} मिनट रख लो", "Keep these {count} minutes"),
            KEPT to Line("Rakh liya", "रख लिया", "Kept"),
            CAMERAS to
                Line(
                    "{count} camere, {from} se {to}",
                    "{count} कैमरे, {from} से {to}",
                    "{count} cameras, {from} to {to}",
                ),
            DARK to Line("Picture nahi aa rahi", "पिक्चर नहीं आ रही", "No picture"),
            DARK_UNTIL to Line("{time} tak picture nahi", "{time} तक पिक्चर नहीं", "No picture until {time}"),
            QUIET_UNTIL to Line("{time} tak koi halchal nahi", "{time} तक कोई हलचल नहीं", "Nothing moves until {time}"),
            NO_RECORD to
                Line("Is waqt ki recording nahi hai", "इस वक़्त की रिकॉर्डिंग नहीं है", "Not recorded at this time"),
            HOLE to
                Line(
                    "{from} se {to}: kisi camere mein picture nahi",
                    "{from} से {to}: किसी कैमरे में पिक्चर नहीं",
                    "{from} to {to}: no camera has a picture",
                ),
            WAY_OUT to Line("Yahan se bahar: {name}", "यहाँ से बाहर: {name}", "Way out: {name}"),
            LOOK_IN to Line("{name} mein dekho", "{name} में देखो", "Look in {name}"),
            TRAIL to Line("Ab tak ka raasta", "अब तक का रास्ता", "The way so far"),
            TRAIL_BACK to Line("Aakhri wala hatao", "आख़िरी वाला हटाओ", "Take off the last"),
            CLOCK to Line("Is camere ka time", "इस कैमरे का टाइम", "This camera's time"),
            CLOCK_BACK to
                Line(
                    "{minutes} min {seconds} s peeche",
                    "{minutes} मिनट {seconds} सेकंड पीछे",
                    "{minutes} min {seconds} s back",
                ),
            CLOCK_ON to
                Line(
                    "{minutes} min {seconds} s aage",
                    "{minutes} मिनट {seconds} सेकंड आगे",
                    "{minutes} min {seconds} s forward",
                ),
            CLOCK_AS_IS to Line("Jaisa hai waisa", "जैसा है वैसा", "As it is"),
            TAKES to Line("Dono saath mein", "दोनों साथ में", "Both together"),
            OVERLAY to Line("Ek ke upar ek rakho", "एक के ऊपर एक रखो", "Lay one over the other"),
        )
}
