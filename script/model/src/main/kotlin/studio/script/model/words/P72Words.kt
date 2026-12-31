package studio.script.model.words

/** Case file, recap, threads, suspicion. Owner S15. */
public object P72Words {
    public const val QUOTE: String = "case.quote"
    public const val SAY: String = "case.say"
    public const val OTHER: String = "case.other"
    public const val LAY: String = "case.lay"
    public const val FETCH: String = "case.fetch"
    public const val PAPERS: String = "case.papers"
    public const val NUMBER: String = "case.number"
    public const val OPEN: String = "case.open"
    public const val FOLD: String = "case.fold"
    public const val TAKE: String = "case.take"
    public const val THEN: String = "case.then"
    public const val STRANGE: String = "case.strange"
    public const val MISSING: String = "case.missing"
    public const val TITLE: String = "case.title"
    public const val OWED: String = "case.owed"
    public const val DAY: String = "case.day"
    public const val FOUND: String = "case.found"
    public const val PROVED: String = "case.proved"
    public const val DECIDED: String = "case.decided"
    public const val SEALED: String = "case.sealed"
    public const val OPENED: String = "case.opened"
    public const val WITH: String = "case.with"
    public const val EVERYONE: String = "case.everyone"
    public const val ORIGIN: String = "case.origin"
    public const val TODAY: String = "case.today"
    public const val NOTHING: String = "case.nothing"
    public const val AWAY: String = "case.away"
    public const val FINGER: String = "case.finger"
    public const val PREVIOUSLY: String = "case.previously"
    public const val ON: String = "case.on"
    public const val SUSPECTED: String = "case.suspected"
    public const val SAID_SO: String = "case.saidso"
    public const val SAID_THEN: String = "case.saidthen"

    internal val words =
        PhaseWords(
            "case.",
            QUOTE to Line("“{text}”", "“{text}”", "“{text}”"),
            SAY to Line("{name} se kaho", "{name} से कहो", "Say it to {name}"),
            OTHER to Line("Kuch aur kaho", "कुछ और कहो", "Say something else"),
            LAY to Line("Yahan kaagaz rakho", "यहाँ काग़ज़ रखो", "Lay a paper here"),
            FETCH to Line("Phone mein dhoondho", "फ़ोन में ढूँढो", "Go and find it in the phone"),
            PAPERS to Line("Tumhare kaagaz", "तुम्हारे काग़ज़", "Your papers"),
            NUMBER to Line("Exhibit {number}", "सबूत {number}", "Exhibit {number}"),
            OPEN to Line("Kholo", "खोलो", "Open"),
            FOLD to Line("Band karo", "बंद करो", "Fold"),
            THEN to
                Line(
                    "Yeh chuno, phir kaagaz rakho",
                    "यह चुनो, फिर काग़ज़ रखो",
                    "Choose this, then lay your papers",
                ),
            STRANGE to
                Line(
                    "Iska isse kya lena-dena?",
                    "इसका इससे क्या लेना-देना?",
                    "What has this got to do with it?",
                ),
            MISSING to Line("Kuch chhoot raha hai.", "कुछ छूट रहा है।", "Something is still missing."),
            TAKE to Line("Hatao: {paper}", "हटाओ: {paper}", "Take away: {paper}"),
            TITLE to Line("Case file", "केस फ़ाइल", "Case file"),
            OWED to Line("Abhi baaki hai", "अभी बाक़ी है", "Still open"),
            DAY to Line("Din {number}", "दिन {number}", "Day {number}"),
            FOUND to Line("Mila", "मिला", "Found"),
            PROVED to Line("Saaf hua", "साफ़ हुआ", "Proved"),
            DECIDED to Line("Tumne kaha", "तुमने कहा", "You said"),
            SEALED to Line("Lifafe mein band", "लिफ़ाफ़े में बंद", "Sealed"),
            OPENED to Line("Lifafa khula", "लिफ़ाफ़ा खुला", "Opened"),
            WITH to Line("Sirf {name} ke din", "सिर्फ़ {name} के दिन", "Only the days with {name}"),
            EVERYONE to Line("{name}: phir se sab din", "{name}: फिर से सब दिन", "{name}: back to all days"),
            ORIGIN to Line("Yeh kahan se aaya", "यह कहाँ से आया", "Where it came from"),
            TODAY to Line("Aaj", "आज", "Today"),
            NOTHING to Line("Kuch nahi mila", "कुछ नहीं मिला", "Nothing found"),
            AWAY to Line("Wapas rakho", "वापस रखो", "Put it away"),
            FINGER to Line("Kholo", "खोलो", "Open it"),
            PREVIOUSLY to Line("Pichhli baar", "पिछली बार", "Previously"),
            ON to Line("Aage", "आगे", "Next"),
            SUSPECTED to
                Line("Tumhe {name} par shak tha", "तुम्हें {name} पर शक था", "You suspected {name}"),
            SAID_SO to
                Line(
                    "Tumne din {number} ko yahi kaha tha",
                    "तुमने दिन {number} को यही कहा था",
                    "You said so on day {number}",
                ),
            SAID_THEN to Line("Tumne {date} ko yahi kaha tha", "तुमने {date} को यही कहा था", "You said so on {date}"),
        )
}
