package studio.script.model.words

/** Field kit: a stakeout, a tail, a raid. Owner S11. */
public object P65Words {
    public const val OPEN: String = "field.open"
    public const val SLOW: String = "field.form.slow"
    public const val TEXT: String = "field.form.text"

    public const val KEEP: String = "field.watch.keep"
    public const val LEFT: String = "field.watch.left"
    public const val LEFT_ONE: String = "field.watch.left.one"
    public const val FULL: String = "field.watch.full"
    public const val OVER: String = "field.watch.over"
    public const val TWICE: String = "field.watch.twice"
    public const val EMPTY: String = "field.watch.empty"
    public const val KEPT: String = "field.watch.kept"
    public const val CLOSE: String = "field.watch.close"
    public const val DOWN: String = "field.watch.down"
    public const val ENOUGH: String = "field.watch.enough"
    public const val NOTHING: String = "field.watch.nothing"
    public const val YES: String = "field.watch.yes"
    public const val WATCH: String = "field.watch.on"

    public const val NEAR: String = "field.walk.near"
    public const val FAR: String = "field.walk.far"
    public const val GO: String = "field.walk.go"
    public const val LOST: String = "field.walk.lost"
    public const val BEHIND: String = "field.walk.behind"
    public const val WHICH: String = "field.walk.which"
    public const val HOW: String = "field.walk.how"
    public const val GONE: String = "field.walk.gone"
    public const val SEEN_BY: String = "field.walk.seen.by"
    public const val SEEN: String = "field.walk.seen"
    public const val LOOKED: String = "field.walk.looked"
    public const val SIGHT: String = "field.walk.sight"
    public const val ON: String = "field.walk.on"

    public const val DOOR: String = "field.raid.door"
    public const val HOME: String = "field.raid.home"
    public const val STAY: String = "field.raid.stay"
    public const val HINT: String = "field.raid.hint"
    public const val MINUTES: String = "field.raid.minutes"
    public const val PEOPLE: String = "field.raid.people"
    public const val PERSON: String = "field.raid.people.one"
    public const val ORDER: String = "field.raid.order"
    public const val HOLD: String = "field.raid.hold"
    public const val SURE: String = "field.raid.sure"
    public const val SEND: String = "field.raid.send"
    public const val NOBODY: String = "field.raid.nobody"
    public const val NOT_YET: String = "field.raid.later"
    public const val FASTER: String = "field.run.faster"
    public const val LEAVES: String = "field.run.left"
    public const val THERE: String = "field.run.there"
    public const val OPENED: String = "field.run.open"
    public const val OUT: String = "field.run.out"
    public const val ON_HIS_WAY: String = "field.run.out.again"
    public const val LATE: String = "field.run.late"
    public const val HELD: String = "field.run.held"
    public const val HURT: String = "field.run.hurt"
    public const val AT: String = "field.run.at"

    internal val words =
        PhaseWords(
            "field.",
            OPEN to Line("Wahan chalo", "वहाँ चलो", "Go there"),
            SLOW to Line("Aaram se chalo", "आराम से चलो", "Take it slow"),
            TEXT to Line("Padh ke dekho", "पढ़ कर देखो", "Read it instead"),
            KEEP to Line("Photo lo", "फ़ोटो लो", "Take the picture"),
            LEFT to Line("{count} photo baaki", "{count} फ़ोटो बाक़ी", "{count} pictures left"),
            LEFT_ONE to Line("1 photo baaki", "1 फ़ोटो बाक़ी", "1 picture left"),
            FULL to
                Line(
                    "Reel khatam. Aur photo nahi.",
                    "रील ख़त्म। और फ़ोटो नहीं।",
                    "The roll is full. No more pictures.",
                ),
            OVER to
                Line(
                    "Bas itna hi. Ab kuch naya nahi.",
                    "बस इतना ही। अब कुछ नया नहीं।",
                    "That was all. Nothing new comes now.",
                ),
            TWICE to Line("Yeh photo tumhare paas hai", "यह फ़ोटो तुम्हारे पास है", "You have this one already"),
            EMPTY to Line("Khaali jagah", "ख़ाली जगह", "Empty place"),
            KEPT to Line("{time} ki photo", "{time} की फ़ोटो", "Picture from {time}"),
            CLOSE to Line("Photo band karo", "फ़ोटो बंद करो", "Close the picture"),
            DOWN to Line("Rakh do", "रख दो", "Put it down"),
            ENOUGH to
                Line("Bas? Yahi photo jaayenge.", "बस? यही फ़ोटो जाएँगे।", "Enough? You bring back these pictures."),
            NOTHING to
                Line(
                    "Ek bhi photo nahi. Rakh dein?",
                    "एक भी फ़ोटो नहीं। रख दें?",
                    "No picture yet. Put the camera down?",
                ),
            YES to Line("Haan, bas", "हाँ, बस", "Yes, enough"),
            WATCH to Line("Dekhte raho", "देखते रहो", "Keep watching"),
            NEAR to Line("Paas raho", "पास रहो", "Stay close"),
            FAR to Line("Door raho", "दूर रहो", "Stay back"),
            GO to Line("Chalo", "चलो", "Go"),
            LOST to Line("Woh is raaste nahi gaya", "वह इस रास्ते नहीं गया", "He did not go this way"),
            BEHIND to Line("Bahut door the. Bheed mein kho gaya", "बहुत दूर थे। भीड़ में खो गया", "Too far back. The crowd hides him"),
            WHICH to Line("Kaunsa raasta?", "कौन-सा रास्ता?", "Which way?"),
            HOW to Line("Paas ya door?", "पास या दूर?", "Close or far?"),
            GONE to
                Line(
                    "Nazar se ojhal. Peecha yahin khatam.",
                    "नज़र से ओझल। पीछा यहीं ख़त्म।",
                    "Out of sight. The walk ends here.",
                ),
            SEEN_BY to Line("{name} ne tumhe dekh liya", "{name} ने तुम्हें देख लिया", "{name} has noticed you"),
            SEEN to Line("Kisi ne tumhe dekh liya", "किसी ने तुम्हें देख लिया", "Somebody has noticed you"),
            LOOKED to
                Line("Aage se kisi ne mud kar dekha", "आगे से किसी ने मुड़कर देखा", "Somebody ahead has looked back"),
            SIGHT to Line("Ab bhi nazar mein", "अब भी नज़र में", "Still in sight"),
            ON to Line("Aage", "आगे", "Go on"),
            DOOR to Line("{door} pe {name}", "{door} पर {name}", "{name} at the {door}"),
            HOME to Line("{name} yahin", "{name} यहीं", "{name} stays here"),
            STAY to Line("Yahin ruko", "यहीं रुको", "Stay here"),
            HINT to Line("Pehle team chuno, phir darwaza", "पहले टीम चुनो, फिर दरवाज़ा", "Tap a unit, then a door"),
            MINUTES to Line("{count} min", "{count} मिनट", "{count} min"),
            PEOPLE to Line("{count} log", "{count} लोग", "{count} people"),
            PERSON to Line("1 jan", "1 जन", "1 person"),
            ORDER to Line("Hukm do", "हुक्म दो", "Give the order"),
            HOLD to Line("Dabaye rakho, ya ek baar dabao", "दबाए रखो, या एक बार दबाओ", "Hold it, or press once"),
            SURE to Line("Iske baad kuch nahi badlega", "इसके बाद कुछ नहीं बदलेगा", "After this nothing can be moved"),
            SEND to Line("Bhej do", "भेज दो", "Send them"),
            NOBODY to Line("Koi nahi jaayega", "कोई नहीं जाएगा", "Nobody goes"),
            NOT_YET to Line("Abhi nahi", "अभी नहीं", "Not yet"),
            FASTER to Line("Jaldi", "जल्दी", "Faster"),
            LEAVES to Line("{name} nikal gaye", "{name} निकल गए", "{name} on the way"),
            THERE to Line("{name} pahunch gaye", "{name} पहुँच गए", "{name} is there"),
            OPENED to Line("Khula", "खुला", "Open"),
            OUT to Line("Khula, koi nikal gaya", "खुला, कोई निकल गया", "Open, somebody got out"),
            ON_HIS_WAY to
                Line("Khula, wahi yahan se bhi nikla", "खुला, वही यहाँ से भी निकला", "Open, he got through here too"),
            LATE to Line("{name} der se aaye", "{name} देर से आए", "{name} is too late"),
            HELD to Line("Rok liya", "रोक लिया", "Stopped"),
            HURT to Line("Kam the. {name} ko chot lagi", "कम थे। {name} को चोट लगी", "Too few. {name} is hurt"),
            AT to Line("{door}: {what}", "{door}: {what}", "{door}: {what}"),
        )
}
