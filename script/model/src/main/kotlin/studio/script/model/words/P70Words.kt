package studio.script.model.words

/** Hearing and interrogation: bench, exhibits, proof chains. Owner S14. */
public object P70Words {
    /** Over what came out of play, in his files. */
    public const val WRITTEN: String = "hearing.written"
    public const val RECORD: String = "hearing.record"

    internal val words =
        PhaseWords(
            "hearing.",
            "tool.miss.exhibit" to Line("Aage badhiye.", "आगे बढ़िए।", "Go on."),
            "tool.miss.chain" to Line("Aage badhiye.", "आगे बढ़िए।", "Go on."),
            WRITTEN to Line("Jo likha gaya", "जो लिखा गया", "Written down"),
            RECORD to Line("Record", "रिकॉर्ड", "Record"),
            "hearing.record.latest" to Line("Aakhri line", "आखिरी पंक्ति", "Latest line"),
            "hearing.record.line" to
                Line(
                    "Line {number}. {who}: {words}",
                    "पंक्ति {number}। {who}: {words}",
                    "Line {number}. {who}: {words}",
                ),
            "hearing.record.struck" to
                Line(
                    "Record se hataya gaya.",
                    "रिकॉर्ड से हटाया गया।",
                    "Struck from the record.",
                ),
            "hearing.record.mark" to Line("Nishaan {mark}.", "प्रदर्श {mark}।", "Marked {mark}."),
            "hearing.record.take" to Line("Is line ka jawab do", "इस पंक्ति का जवाब दें", "Answer this line"),
            "hearing.record.release" to Line("Yeh line chhodo", "यह पंक्ति छोड़ें", "Let this line go"),
            "hearing.record.plain" to
                Line(
                    "Line {number}. {words}",
                    "पंक्ति {number}। {words}",
                    "Line {number}. {words}",
                ),
            "hearing.room.presides" to Line("Peeth par {who}.", "पीठ पर {who}।", "{who} presides."),
            "hearing.room.speaks" to Line("Abhi {who} ki baat.", "अभी {who} की बात।", "{who} speaks."),
            "hearing.room.speaks.unnamed" to Line("Abhi kisi aur ki baat.", "अभी किसी और की बात।", "Somebody speaks."),
            "hearing.room.turn" to Line("{who} ki baari hai.", "{who} की बारी है।", "It is {who}'s turn."),
            "hearing.room.turn.unnamed" to
                Line(
                    "Kisi aur ki baari hai.",
                    "किसी और की बारी है।",
                    "It is somebody else's turn.",
                ),
            "hearing.room.yours" to Line("Aapki baari hai.", "आपकी बारी है।", "It is your turn."),
            "hearing.table.read" to Line("Padho", "पढ़ें", "Read it"),
            "hearing.table.marked" to Line("Isme nishaan laga hai", "इसमें निशान लगा है", "Something in it is marked"),
            "hearing.table.laid" to
                Line(
                    "Iska ek hissa rakha ja chuka hai",
                    "इसका एक हिस्सा रखा जा चुका है",
                    "A part of it is already laid down",
                ),
            "hearing.table.all" to Line("Saare kaagaz", "सारे काग़ज़", "All papers"),
            "hearing.table.pull" to
                Line(
                    "Kaagaz upar kheench kar padho.",
                    "काग़ज़ ऊपर खींचकर पढ़ें।",
                    "Pull a paper up to read it.",
                ),
            "hearing.paper.against" to
                Line(
                    "Line {number} ke jawab mein: {words}",
                    "पंक्ति {number} के जवाब में: {words}",
                    "Against line {number}: {words}",
                ),
            "hearing.paper.back" to Line("Wapas rakho", "वापस रखें", "Put it back"),
            "hearing.paper.lay" to Line("Pesh karo", "पेश करें", "Lay it down"),
            "hearing.paper.mark" to Line("Is par nishaan lagao", "इस पर निशान लगाएँ", "Mark this"),
            "hearing.paper.unmark" to Line("Nishaan hatao", "निशान हटाएँ", "Take the mark off"),
            "hearing.bench.turn" to Line("Abhi {name} ki baari hai.", "अभी {name} की बारी है।", "It is {name}'s turn."),
            "hearing.bench.wait" to
                Line(
                    "Pehle baat poori hone do.",
                    "पहले बात पूरी होने दो।",
                    "Let that be said first.",
                ),
            "hearing.bench.gone" to
                Line(
                    "Yeh ab wahan nahi hai.",
                    "यह अब वहाँ नहीं है।",
                    "That is not there any more.",
                ),
            "hearing.bench.passed" to
                Line(
                    "Woh sawaal ab guzar gaya.",
                    "वह सवाल अब गुज़र गया।",
                    "That question has passed.",
                ),
            "hearing.bench.alone" to
                Line(
                    "Sirf isse baat nahi banti.",
                    "सिर्फ़ इससे बात नहीं बनती।",
                    "That alone does not carry it.",
                ),
            "hearing.bench.voice" to
                Line(
                    "Dono {name} ki hi baat hain.",
                    "दोनों {name} की ही बात हैं।",
                    "Both of these are {name}'s word.",
                ),
            "hearing.bench.paper" to
                Line(
                    "Dono ek hi jagah likhe hain: {name}.",
                    "दोनों एक ही जगह लिखे हैं: {name}।",
                    "Both of these stand in one place: {name}.",
                ),
            "hearing.bench.hand" to
                Line(
                    "Dono ke peeche ek hi haath hai.",
                    "दोनों के पीछे एक ही हाथ है।",
                    "Both of these come from one hand.",
                ),
            "hearing.bench.full" to Line("Pehle ek wapas lo.", "पहले एक वापस लें।", "Take one of them out first."),
            "hearing.mark.paper" to Line("Ek kaagaz", "एक काग़ज़", "A paper"),
            "hearing.mark.passage" to Line("{paper}: “{passage}”", "{paper}: “{passage}”", "{paper}, “{passage}”"),
            "hearing.mark.put" to
                Line(
                    "{papers} · is baat par: “{line}”",
                    "{papers} · इस बात पर: “{line}”",
                    "{papers} · put to “{line}”",
                ),
            "hearing.mark.objection" to Line("Objection", "आपत्ति", "Objection"),
            "hearing.mark.passed" to Line("Koi objection nahi", "कोई आपत्ति नहीं", "No objection"),
            "hearing.mark.silence" to Line("Koi jawab nahi", "कोई जवाब नहीं", "No answer"),
            "hearing.mark.hours" to
                Line("Jitna waqt mila tha, khatam.", "जितना वक़्त मिला था, ख़त्म।", "The hours allowed are over."),
            "hearing.clock.now" to Line("{now} baje hain.", "{now} बजे हैं।", "It is {now}."),
            "hearing.clock.until" to
                Line(
                    "{who} ko {until} baje tak rok sakte hain.",
                    "{who} को {until} बजे तक रोका जा सकता है।",
                    "{who} can be held until {until}.",
                ),
            "hearing.clock.until.unnamed" to
                Line(
                    "{until} baje tak ka waqt mila hai.",
                    "{until} बजे तक का वक़्त मिला है।",
                    "The time allowed ends at {until}.",
                ),
            "hearing.clock.left" to
                Line(
                    "{hours} ghante {minutes} minute baaki.",
                    "{hours} घंटे {minutes} मिनट बाक़ी।",
                    "{hours} h {minutes} min left.",
                ),
            "hearing.clock.left.minutes" to
                Line("{minutes} minute baaki.", "{minutes} मिनट बाक़ी।", "{minutes} min left."),
            "hearing.chain.place" to Line("Pramaan", "सबूत", "Proof"),
            "hearing.chain.empty" to
                Line(
                    "Pramaan {number}/{count}: abhi khaali.",
                    "सबूत {number}/{count}: अभी ख़ाली।",
                    "Proof {number} of {count}: still empty.",
                ),
            "hearing.chain.proof" to
                Line(
                    "Pramaan {number}/{count}: {title}. {words}",
                    "सबूत {number}/{count}: {title}। {words}",
                    "Proof {number} of {count}: {title}. {words}",
                ),
            "hearing.chain.out" to Line("Wapas lo", "वापस लें", "Take it out"),
            "hearing.breath.object" to Line("Objection", "आपत्ति", "Object"),
            "hearing.breath.pass" to Line("Jaane do", "जाने दें", "Let it pass"),
            "hearing.breath.coming" to
                Line(
                    "Line {number} par jawab aane wala hai.",
                    "पंक्ति {number} पर जवाब आने वाला है।",
                    "Line {number}: the answer is about to come.",
                ),
        )
}
