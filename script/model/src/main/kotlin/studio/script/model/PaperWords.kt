package studio.script.model

/** Phase 59: every word a paper tool shows or says. No line here judges what the player has found. */
public object PaperWords {
    public const val LIFT: String = "paper.lift"
    public const val PUT_DOWN: String = "paper.putDown"
    public const val FEW: String = "paper.few"
    public const val USE_PLACE: String = "paper.usePlace"
    public const val ONE_HAND: String = "paper.hand.one"
    public const val TWO_HANDS: String = "paper.hand.two"
    public const val ONE_MACHINE: String = "paper.machine.one"
    public const val TWO_MACHINES: String = "paper.machine.two"
    public const val LIFT_LETTER: String = "paper.strip.lift"
    public const val PAIR: String = "paper.strip.pair"
    public const val WAITING: String = "paper.strip.waiting"
    public const val TAKE_OFF: String = "paper.strip.takeOff"
    public const val LAY_OVER: String = "paper.strip.layOver"
    public const val KEEP_ROW: String = "paper.habit.keep"
    public const val HABIT_MARGIN: String = "paper.habit.margin"
    public const val HABIT_LEADING: String = "paper.habit.leading"
    public const val HABIT_STOP: String = "paper.habit.stop"
    public const val HABIT_SINKS: String = "paper.habit.sinks"
    public const val HABIT_WORN: String = "paper.habit.worn"
    public const val HABIT_NUMBERS: String = "paper.habit.numbers"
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
    public const val EDGES_MEET: String = "paper.torn.meet"
    public const val LIGHT_LEFT: String = "paper.torn.left"
    public const val LIGHT_MIDDLE: String = "paper.torn.middle"
    public const val LIGHT_RIGHT: String = "paper.torn.right"
    public const val LIGHT_TOP: String = "paper.torn.top"
    public const val LIGHT_BOTTOM: String = "paper.torn.bottom"
    public const val FOLD: String = "paper.fold.crease"
    public const val UNFOLD: String = "paper.fold.open"
    public const val PACKET: String = "paper.fold.size"
    public const val GOES_IN: String = "paper.envelope.in"
    public const val STANDS_OUT: String = "paper.envelope.out"
    public const val THIS_ENVELOPE: String = "paper.envelope.use"
    public const val COVERED: String = "paper.bar.covered"
    public const val BARS: String = "paper.bar.count"
    public const val WORD_FITS: String = "paper.bar.fits"
    public const val WORD_LONG: String = "paper.bar.long"
    public const val WORD_SHORT: String = "paper.bar.short"
    public const val THIS_BAR: String = "paper.bar.use"

    internal val english: Map<String, String> =
        mapOf(
            LIFT to "Lift",
            PUT_DOWN to "Put down",
            FEW to "Too little to be sure yet.",
            USE_PLACE to "Use this place",
            ONE_HAND to "One hand",
            TWO_HANDS to "Two hands",
            ONE_MACHINE to "One machine",
            TWO_MACHINES to "Two machines",
            LIFT_LETTER to "Lift out: {name}, {look}",
            PAIR to "{name}. Here: {first}. There: {second}.",
            WAITING to "{name}, only from one paper so far",
            TAKE_OFF to "Take off {name}",
            LAY_OVER to "Lay one over the other",
            KEEP_ROW to "Keep",
            HABIT_MARGIN to "Left margin, {value} per cent of the width",
            HABIT_LEADING to "Line gap, {value} per cent",
            HABIT_STOP to "Spaces after a full stop: {value}",
            HABIT_SINKS to "The letter {value} sits low",
            HABIT_WORN to "The letter {value} prints pale",
            HABIT_NUMBERS to "Paragraphs are counted {value}",
            LAMP to "Lamp",
            LAMP_OVERHEAD to "Lamp overhead",
            LAMP_LEFT to "Low lamp on the left",
            LAMP_ABOVE to "Low lamp behind the page",
            LAMP_RIGHT to "Low lamp on the right",
            SMOOTH to "In this light the paper is smooth.",
            PRESSED to "Pressed into the paper: {text}",
            BEHIND to "Light behind the page",
            WATERMARK to "Watermark: {text}",
            SECOND_INK to "In another ink: {text}",
            RUBBED_OUT to "Rubbed out: {text}",
            BACK to "On the back: {text}",
            LAY to "Lay it against the tear",
            THIS_PIECE to "Use this piece",
            PIECE_APART to "Not touching yet",
            EDGES_MEET to "The edges meet all along",
            LIGHT_LEFT to "Light shows between them, most on the left",
            LIGHT_MIDDLE to "Light shows between them, most in the middle",
            LIGHT_RIGHT to "Light shows between them, most on the right",
            LIGHT_TOP to "Light shows between them, most at the top",
            LIGHT_BOTTOM to "Light shows between them, most at the bottom",
            FOLD to "Fold along crease {number}",
            UNFOLD to "Open crease {number}",
            PACKET to "Folded: {width} by {height} millimetres",
            GOES_IN to "It goes in",
            STANDS_OUT to "It stands out by {count} millimetres",
            THIS_ENVELOPE to "Use this envelope",
            COVERED to "Covered, {count} letters",
            BARS to "Black bars: {count}",
            WORD_FITS to "{word} covers it exactly",
            WORD_LONG to "{word} is too long by {count}",
            WORD_SHORT to "{word} is too short by {count}",
            THIS_BAR to "Use this bar",
        )

    internal val hinglish: Map<String, String> =
        mapOf(
            LIFT to "Uthao",
            PUT_DOWN to "Rakh do",
            FEW to "Itne se abhi pakka nahi hota.",
            USE_PLACE to "Yeh jagah chuno",
            ONE_HAND to "Ek hi likhawat",
            TWO_HANDS to "Do alag likhawat",
            ONE_MACHINE to "Ek hi machine",
            TWO_MACHINES to "Do alag machine",
            LIFT_LETTER to "Nikalo: {name}, {look}",
            PAIR to "{name}. Yahan: {first}. Wahan: {second}.",
            WAITING to "{name}, abhi ek hi kaagaz se",
            TAKE_OFF to "{name} hatao",
            LAY_OVER to "Ek ko doosre par rakho",
            KEEP_ROW to "Rakho",
            HABIT_MARGIN to "Baayan haashiya, chaudai ka {value} pratishat",
            HABIT_LEADING to "Laainon ki doori, {value} pratishat",
            HABIT_STOP to "Full stop ke baad khaali jagah: {value}",
            HABIT_SINKS to "Akshar {value} neeche baithta hai",
            HABIT_WORN to "Akshar {value} halka chhapta hai",
            HABIT_NUMBERS to "Para ki ginti: {value}",
            LAMP to "Lamp",
            LAMP_OVERHEAD to "Lamp theek upar",
            LAMP_LEFT to "Neecha lamp, baayin taraf",
            LAMP_ABOVE to "Neecha lamp, panne ke peeche",
            LAMP_RIGHT to "Neecha lamp, daayin taraf",
            SMOOTH to "Is roshni mein kaagaz saaf hai.",
            PRESSED to "Kaagaz mein daba hua: {text}",
            BEHIND to "Panne ke peeche ki roshni",
            WATERMARK to "Watermark: {text}",
            SECOND_INK to "Doosri syaahi mein: {text}",
            RUBBED_OUT to "Mitaya hua: {text}",
            BACK to "Peeche likha hai: {text}",
            LAY to "Phate kinare se lagao",
            THIS_PIECE to "Yeh tukda chuno",
            PIECE_APART to "Abhi door hai",
            EDGES_MEET to "Kinare poore mil gaye",
            LIGHT_LEFT to "Beech se roshni aati hai, baayin taraf zyada",
            LIGHT_MIDDLE to "Beech se roshni aati hai, beech mein zyada",
            LIGHT_RIGHT to "Beech se roshni aati hai, daayin taraf zyada",
            LIGHT_TOP to "Beech se roshni aati hai, upar zyada",
            LIGHT_BOTTOM to "Beech se roshni aati hai, neeche zyada",
            FOLD to "Mod {number} par modo",
            UNFOLD to "Mod {number} kholo",
            PACKET to "Mudne ke baad: {width} x {height} millimetre",
            GOES_IN to "Andar chala gaya",
            STANDS_OUT to "{count} millimetre bahar reh gaya",
            THIS_ENVELOPE to "Yeh lifafa chuno",
            COVERED to "Dhaka hua, {count} akshar",
            BARS to "Kaali pattiyan: {count}",
            WORD_FITS to "{word} poora baithta hai",
            WORD_LONG to "{word} {count} akshar lamba hai",
            WORD_SHORT to "{word} {count} akshar chhota hai",
            THIS_BAR to "Yeh patti chuno",
        )

    internal val hindi: Map<String, String> =
        mapOf(
            LIFT to "उठाओ",
            PUT_DOWN to "रख दो",
            FEW to "इतने से अभी पक्का नहीं होता।",
            USE_PLACE to "यह जगह चुनो",
            ONE_HAND to "एक ही लिखावट",
            TWO_HANDS to "दो अलग लिखावट",
            ONE_MACHINE to "एक ही मशीन",
            TWO_MACHINES to "दो अलग मशीन",
            LIFT_LETTER to "निकालो: {name}, {look}",
            PAIR to "{name}। यहाँ: {first}। वहाँ: {second}।",
            WAITING to "{name}, अभी एक ही काग़ज़ से",
            TAKE_OFF to "{name} हटाओ",
            LAY_OVER to "एक को दूसरे पर रखो",
            KEEP_ROW to "रखो",
            HABIT_MARGIN to "बायाँ हाशिया, चौड़ाई का {value} प्रतिशत",
            HABIT_LEADING to "लाइनों की दूरी, {value} प्रतिशत",
            HABIT_STOP to "पूर्ण विराम के बाद ख़ाली जगह: {value}",
            HABIT_SINKS to "अक्षर {value} नीचे बैठता है",
            HABIT_WORN to "अक्षर {value} हल्का छपता है",
            HABIT_NUMBERS to "पैरा की गिनती: {value}",
            LAMP to "लैंप",
            LAMP_OVERHEAD to "लैंप ठीक ऊपर",
            LAMP_LEFT to "नीचा लैंप, बाईं तरफ़",
            LAMP_ABOVE to "नीचा लैंप, पन्ने के पीछे",
            LAMP_RIGHT to "नीचा लैंप, दाईं तरफ़",
            SMOOTH to "इस रोशनी में काग़ज़ साफ़ है।",
            PRESSED to "काग़ज़ में दबा हुआ: {text}",
            BEHIND to "पन्ने के पीछे की रोशनी",
            WATERMARK to "वॉटरमार्क: {text}",
            SECOND_INK to "दूसरी स्याही में: {text}",
            RUBBED_OUT to "मिटाया हुआ: {text}",
            BACK to "पीछे लिखा है: {text}",
            LAY to "फटे किनारे से लगाओ",
            THIS_PIECE to "यह टुकड़ा चुनो",
            PIECE_APART to "अभी दूर है",
            EDGES_MEET to "किनारे पूरे मिल गए",
            LIGHT_LEFT to "बीच से रोशनी आती है, बाईं तरफ़ ज़्यादा",
            LIGHT_MIDDLE to "बीच से रोशनी आती है, बीच में ज़्यादा",
            LIGHT_RIGHT to "बीच से रोशनी आती है, दाईं तरफ़ ज़्यादा",
            LIGHT_TOP to "बीच से रोशनी आती है, ऊपर ज़्यादा",
            LIGHT_BOTTOM to "बीच से रोशनी आती है, नीचे ज़्यादा",
            FOLD to "मोड़ {number} पर मोड़ो",
            UNFOLD to "मोड़ {number} खोलो",
            PACKET to "मुड़ने के बाद: {width} x {height} मिलीमीटर",
            GOES_IN to "अंदर चला गया",
            STANDS_OUT to "{count} मिलीमीटर बाहर रह गया",
            THIS_ENVELOPE to "यह लिफ़ाफ़ा चुनो",
            COVERED to "ढका हुआ, {count} अक्षर",
            BARS to "काली पट्टियाँ: {count}",
            WORD_FITS to "{word} पूरा बैठता है",
            WORD_LONG to "{word} {count} अक्षर लंबा है",
            WORD_SHORT to "{word} {count} अक्षर छोटा है",
            THIS_BAR to "यह पट्टी चुनो",
        )
}
