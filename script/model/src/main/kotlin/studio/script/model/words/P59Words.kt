package studio.script.model.words

/** Paper as an object: light, tears, typing habits. No line judges what the player has found. Owner S07. */
public object P59Words {
    public const val LIFT: String = "paper.lift"
    public const val PUT_DOWN: String = "paper.putDown"
    public const val FEW: String = "paper.few"
    public const val START_MACHINE: String = "paper.start.machine"
    public const val START_TEAR: String = "paper.start.tear"
    public const val START_FOLD: String = "paper.start.fold"
    public const val START_BAR: String = "paper.start.bar"
    public const val START_LIGHT: String = "paper.start.light"

    /** The same for somebody who hears the page: his finger reads, it does not draw. */
    public const val START_LAMP: String = "paper.start.lamp"
    public const val START_LAYERS: String = "paper.start.layers"
    public const val USE_PLACE: String = "paper.usePlace"
    public const val ONE_HAND: String = "paper.hand.one"
    public const val TWO_HANDS: String = "paper.hand.two"
    public const val ONE_MACHINE: String = "paper.machine.one"
    public const val TWO_MACHINES: String = "paper.machine.two"
    public const val SAME_LETTER: String = "paper.strip.same"
    public const val LIFT_LETTER: String = "paper.strip.lift"
    public const val LIFT_NOTHING: String = "paper.lift.nothing"
    public const val LIFT_GONE: String = "paper.lift.gone"
    public const val LIFT_OTHER: String = "paper.lift.other"
    public const val PAIR: String = "paper.strip.pair"
    public const val WAITING: String = "paper.strip.waiting"
    public const val TAKE_OFF: String = "paper.strip.takeOff"
    public const val LAY_OVER: String = "paper.strip.layOver"
    public const val KEEP_ROW: String = "paper.habit.keep"
    public const val KEEP_HABIT: String = "paper.habit.keepNamed"
    public const val KEPT: String = "paper.habit.kept"
    public const val NOT_KEPT: String = "paper.habit.notKept"
    public const val MARGIN: String = "paper.trait.margin"
    public const val LEADING: String = "paper.trait.leading"
    public const val AFTER_STOP: String = "paper.trait.stop"
    public const val SINKS: String = "paper.trait.sinks"
    public const val WORN: String = "paper.trait.worn"
    public const val NUMBERS: String = "paper.trait.numbers"
    public const val HABIT_MARGIN: String = "paper.habit.margin"
    public const val HABIT_LEADING: String = "paper.habit.leading"
    public const val HABIT_STOP: String = "paper.habit.stop"
    public const val HABIT_SINKS: String = "paper.habit.sinks"
    public const val HABIT_WORN: String = "paper.habit.worn"
    public const val HABIT_NUMBERS: String = "paper.habit.numbers"
    public const val HABIT_PLAIN: String = "paper.habit.plain"
    public const val HABIT_UNSEEN: String = "paper.habit.unseen"
    public const val LAMP: String = "paper.lamp"
    public const val LAMP_OVERHEAD: String = "paper.lamp.overhead"
    public const val LAMP_LEFT: String = "paper.lamp.left"
    public const val LAMP_ABOVE: String = "paper.lamp.above"
    public const val LAMP_RIGHT: String = "paper.lamp.right"
    public const val SMOOTH: String = "paper.lamp.smooth"
    public const val PRESSED: String = "paper.lamp.pressed"
    public const val BEHIND: String = "paper.behind"
    public const val WATERMARK: String = "paper.layer.watermark"
    public const val SECOND_INK: String = "paper.layer.ink"
    public const val RUBBED_OUT: String = "paper.layer.rubbed"
    public const val BACK: String = "paper.layer.back"
    public const val LAY: String = "paper.torn.lay"
    public const val THIS_PIECE: String = "paper.torn.use"
    public const val PIECE_APART: String = "paper.torn.apart"
    public const val PIECE_CROOKED: String = "paper.torn.crooked"
    public const val PIECE_ASIDE: String = "paper.torn.aside"
    public const val EDGES_MEET: String = "paper.torn.meet"
    public const val LIGHT_LEFT: String = "paper.torn.left"
    public const val LIGHT_MIDDLE: String = "paper.torn.middle"
    public const val LIGHT_RIGHT: String = "paper.torn.right"
    public const val LIGHT_TOP: String = "paper.torn.top"
    public const val LIGHT_BOTTOM: String = "paper.torn.bottom"
    public const val FOLD: String = "paper.fold.crease"
    public const val UNFOLD: String = "paper.fold.open"
    public const val PACKET: String = "paper.fold.size"
    public const val SLIDE_IN: String = "paper.envelope.try"
    public const val TOO_WIDE: String = "paper.envelope.wide"
    public const val GOES_IN: String = "paper.envelope.in"
    public const val STANDS_OUT: String = "paper.envelope.out"
    public const val THIS_ENVELOPE: String = "paper.envelope.use"
    public const val COVERED: String = "paper.bar.covered"
    public const val BARS: String = "paper.bar.count"
    public const val WORD_FITS: String = "paper.bar.fits"
    public const val WORD_LONG: String = "paper.bar.long"
    public const val WORD_SHORT: String = "paper.bar.short"
    public const val THIS_BAR: String = "paper.bar.use"

    /** Stands where he would write while somebody asks to see something. It never says what. */
    public const val SHOW: String = "paper.show"

    /** On the page of a title that he has played to its end. */
    public const val PLAY_AGAIN: String = "paper.again"
    public const val NOT_ALONE: String = "paper.again.alone"

    internal val words =
        PhaseWords(
            "paper.",
            LIFT to Line("Uthao", "उठाओ", "Lift"),
            PUT_DOWN to Line("Rakh do", "रख दो", "Put down"),
            FEW to
                Line(
                    "Itne se pakka nahi hota. {count} chahiye.",
                    "इतने से पक्का नहीं होता। {count} चाहिए।",
                    "Too little to be sure. It takes {count}.",
                ),
            START_MACHINE to
                Line(
                    "Ek aadat chhuo, dono panne dekho",
                    "एक आदत छुओ, दोनों पन्ने देखो",
                    "Touch a habit and look at both pages",
                ),
            START_TEAR to
                Line(
                    "Ek tukda uthao aur phate kinare se lagao",
                    "एक टुकड़ा उठाओ और फटे किनारे से लगाओ",
                    "Pick up a piece and lay it against the tear",
                ),
            START_FOLD to
                Line(
                    "Mod par modo, phir ek lifafa lo",
                    "मोड़ पर मोड़ो, फिर एक लिफ़ाफ़ा लो",
                    "Fold it along a crease, then take an envelope",
                ),
            START_BAR to Line("Ek kaali patti chhuo", "एक काली पट्टी छुओ", "Touch a black bar"),
            START_LIGHT to
                Line(
                    "Panne par ungli chalao, lamp neeche aata hai",
                    "पन्ने पर उँगली चलाओ, लैंप नीचे आता है",
                    "Draw a finger across the page to lower the lamp",
                ),
            START_LAMP to Line("Ek neecha lamp chuno", "एक नीचा लैंप चुनो", "Choose a low lamp"),
            START_LAYERS to
                Line(
                    "Panne ke peeche ki roshni badhao",
                    "पन्ने के पीछे की रोशनी बढ़ाओ",
                    "Turn up the light behind the page",
                ),
            USE_PLACE to Line("Yeh nishaan chuno", "यह निशान चुनो", "Use this mark"),
            ONE_HAND to Line("Ek hi likhawat", "एक ही लिखावट", "One hand"),
            TWO_HANDS to Line("Do alag likhawat", "दो अलग लिखावट", "Two hands"),
            ONE_MACHINE to Line("Ek hi machine", "एक ही मशीन", "One machine"),
            TWO_MACHINES to Line("Do alag machine", "दो अलग मशीन", "Two machines"),
            SAME_LETTER to
                Line(
                    "Ek hi akshar dono kaagaz par chhuo",
                    "एक ही अक्षर दोनों काग़ज़ पर छुओ",
                    "Touch the same letter on both papers",
                ),
            LIFT_LETTER to Line("Nikalo: {name}, {look}", "निकालो: {name}, {look}", "Lift out: {name}, {look}"),
            LIFT_NOTHING to
                Line("Yahan nikaalne ko kuch nahi", "यहाँ निकालने को कुछ नहीं", "Nothing to lift out here"),
            LIFT_GONE to Line("Yeh nikal chuka hai", "यह निकल चुका है", "This is lifted out already"),
            LIFT_OTHER to
                Line(
                    "Pehle is kaagaz se bhi wahi: {name}",
                    "पहले इस काग़ज़ से भी वही: {name}",
                    "First the same one from this paper: {name}",
                ),
            PAIR to
                Line(
                    "{name}. Pehle kaagaz par: {first}. Doosre par: {second}.",
                    "{name}। पहले काग़ज़ पर: {first}। दूसरे पर: {second}।",
                    "{name}. On the first paper: {first}. On the second: {second}.",
                ),
            WAITING to
                Line(
                    "{name}, abhi ek hi kaagaz se",
                    "{name}, अभी एक ही काग़ज़ से",
                    "{name}, only from one paper so far",
                ),
            TAKE_OFF to Line("{name} hatao", "{name} हटाओ", "Take off {name}"),
            LAY_OVER to Line("Ek ko doosre par rakho", "एक को दूसरे पर रखो", "Lay one over the other"),
            KEEP_ROW to Line("Rakho", "रखो", "Keep"),
            KEEP_HABIT to Line("Rakho: {name}", "रखो: {name}", "Keep: {name}"),
            KEPT to Line("Rakha hai", "रखा है", "Kept"),
            NOT_KEPT to Line("Nahi rakha", "नहीं रखा", "Not kept"),
            MARGIN to Line("Haashiya", "हाशिया", "Left margin"),
            LEADING to Line("Laainon ki doori", "लाइनों की दूरी", "Line gap"),
            AFTER_STOP to Line("Full stop ke baad", "फ़ुल स्टॉप के बाद", "After a full stop"),
            SINKS to Line("Neeche baitha akshar", "नीचे बैठा अक्षर", "A low letter"),
            WORN to Line("Halka chhapa akshar", "हल्का छपा अक्षर", "A pale letter"),
            NUMBERS to Line("Para ki ginti", "पैरा की गिनती", "Counting paragraphs"),
            HABIT_MARGIN to
                Line(
                    "Baayan haashiya, chaudai ka {value}%",
                    "बायाँ हाशिया, चौड़ाई का {value}%",
                    "Left margin, {value}% of the width",
                ),
            HABIT_LEADING to Line("Do laainon ki doori, {value}%", "दो लाइनों की दूरी, {value}%", "Line gap, {value}%"),
            HABIT_STOP to
                Line(
                    "Full stop ke baad khaali jagah: {value}",
                    "फ़ुल स्टॉप के बाद ख़ाली जगह: {value}",
                    "Spaces after a full stop: {value}",
                ),
            HABIT_SINKS to
                Line("Akshar {value} neeche baithta hai", "अक्षर {value} नीचे बैठता है", "The letter {value} sits low"),
            HABIT_WORN to
                Line(
                    "Akshar {value} halka chhapta hai",
                    "अक्षर {value} हल्का छपता है",
                    "The letter {value} prints pale",
                ),
            HABIT_NUMBERS to Line("Para ki ginti: {value}", "पैरा की गिनती: {value}", "Paragraphs are counted {value}"),
            HABIT_PLAIN to
                Line(
                    "Akshar {value} baaki jaisa hi hai",
                    "अक्षर {value} बाक़ी जैसा ही है",
                    "The letter {value} looks like the others",
                ),
            HABIT_UNSEEN to Line("Naapne ko kuch nahi", "नापने को कुछ नहीं", "Nothing to measure"),
            LAMP to Line("Lamp", "लैंप", "Lamp"),
            LAMP_OVERHEAD to Line("Lamp theek upar", "लैंप ठीक ऊपर", "Lamp overhead"),
            LAMP_LEFT to Line("Neecha lamp, baayin taraf", "नीचा लैंप, बाईं तरफ़", "Low lamp on the left"),
            LAMP_ABOVE to Line("Neecha lamp, upar ki taraf", "नीचा लैंप, ऊपर की तरफ़", "Low lamp at the top"),
            LAMP_RIGHT to Line("Neecha lamp, daayin taraf", "नीचा लैंप, दाईं तरफ़", "Low lamp on the right"),
            SMOOTH to
                Line(
                    "Is roshni mein kaagaz saaf hai.",
                    "इस रोशनी में काग़ज़ साफ़ है।",
                    "In this light the paper is smooth.",
                ),
            PRESSED to
                Line("Kaagaz mein daba hua: {text}", "काग़ज़ में दबा हुआ: {text}", "Pressed into the paper: {text}"),
            BEHIND to Line("Panne ke peeche ki roshni", "पन्ने के पीछे की रोशनी", "Light behind the page"),
            WATERMARK to Line("Watermark: {text}", "वॉटरमार्क: {text}", "Watermark: {text}"),
            SECOND_INK to Line("Doosri syaahi mein: {text}", "दूसरी स्याही में: {text}", "In another ink: {text}"),
            RUBBED_OUT to Line("Mitaya hua: {text}", "मिटाया हुआ: {text}", "Rubbed out: {text}"),
            BACK to Line("Peeche likha hai: {text}", "पीछे लिखा है: {text}", "On the back: {text}"),
            LAY to Line("Phate kinare se lagao", "फटे किनारे से लगाओ", "Lay it against the tear"),
            THIS_PIECE to Line("Yeh tukda chuno", "यह टुकड़ा चुनो", "Use this piece"),
            PIECE_APART to Line("Abhi door hai", "अभी दूर है", "Not touching yet"),
            PIECE_CROOKED to
                Line("Phate kinare par tirchha pada hai", "फटे किनारे पर तिरछा पड़ा है", "It lies crooked at the tear"),
            PIECE_ASIDE to
                Line("Phate kinare se khiska hua hai", "फटे किनारे से खिसका हुआ है", "It lies moved along the tear"),
            EDGES_MEET to Line("Kinare poore mil gaye", "किनारे पूरे मिल गए", "The edges meet all along"),
            LIGHT_LEFT to
                Line(
                    "Beech se roshni aati hai, baayin taraf zyada",
                    "बीच से रोशनी आती है, बाईं तरफ़ ज़्यादा",
                    "Light shows between them, most on the left",
                ),
            LIGHT_MIDDLE to
                Line(
                    "Beech se roshni aati hai, beech mein zyada",
                    "बीच से रोशनी आती है, बीच में ज़्यादा",
                    "Light shows between them, most in the middle",
                ),
            LIGHT_RIGHT to
                Line(
                    "Beech se roshni aati hai, daayin taraf zyada",
                    "बीच से रोशनी आती है, दाईं तरफ़ ज़्यादा",
                    "Light shows between them, most on the right",
                ),
            LIGHT_TOP to
                Line(
                    "Beech se roshni aati hai, upar zyada",
                    "बीच से रोशनी आती है, ऊपर ज़्यादा",
                    "Light shows between them, most at the top",
                ),
            LIGHT_BOTTOM to
                Line(
                    "Beech se roshni aati hai, neeche zyada",
                    "बीच से रोशनी आती है, नीचे ज़्यादा",
                    "Light shows between them, most at the bottom",
                ),
            FOLD to Line("Mod {number} par modo", "मोड़ {number} पर मोड़ो", "Fold along crease {number}"),
            UNFOLD to Line("Mod {number} kholo", "मोड़ {number} खोलो", "Open crease {number}"),
            PACKET to
                Line(
                    "Mudne ke baad: {width} x {height} mm",
                    "मुड़ने के बाद: {width} x {height} मिमी",
                    "Folded: {width} by {height} mm",
                ),
            SLIDE_IN to Line("Andar daalo", "अंदर डालो", "Slide it in"),
            TOO_WIDE to Line("{count} mm zyada chauda hai", "{count} मिमी ज़्यादा चौड़ा है", "Too wide by {count} mm"),
            GOES_IN to Line("Andar chala gaya", "अंदर चला गया", "It goes in"),
            STANDS_OUT to Line("{count} mm bahar reh gaya", "{count} मिमी बाहर रह गया", "It stands out by {count} mm"),
            THIS_ENVELOPE to Line("Yeh lifafa chuno", "यह लिफ़ाफ़ा चुनो", "Use this envelope"),
            COVERED to Line("Dhaka hua, akshar: {count}", "ढका हुआ, अक्षर: {count}", "Covered, letters: {count}"),
            BARS to Line("Kaali pattiyan: {count}", "काली पट्टियाँ: {count}", "Black bars: {count}"),
            WORD_FITS to Line("{word} poora baithta hai", "{word} पूरा बैठता है", "{word} covers it exactly"),
            WORD_LONG to
                Line(
                    "{word}: {count} akshar zyada",
                    "{word}: {count} अक्षर ज़्यादा",
                    "{word} is too long by {count}",
                ),
            WORD_SHORT to
                Line(
                    "{word}: {count} akshar kam",
                    "{word}: {count} अक्षर कम",
                    "{word} is too short by {count}",
                ),
            THIS_BAR to Line("Yeh patti chuno", "यह पट्टी चुनो", "Use this bar"),
            SHOW to Line("Apne paas se kuch dikhao", "अपने पास से कुछ दिखाओ", "Show something you have"),
            PLAY_AGAIN to Line("Phir se khelo", "फिर से खेलो", "Play again"),
            NOT_ALONE to
                Line(
                    "Yeh pehle ke hisson par tika hai, isliye akele nahi khela ja sakta.",
                    "यह पहले के हिस्सों पर टिका है, इसलिए अकेले नहीं खेला जा सकता।",
                    "This one builds on what came before it, so it can't be played alone.",
                ),
        )
}
