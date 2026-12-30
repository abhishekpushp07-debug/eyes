package studio.script.model.words

/** The gallery, picture facts, a seized phone. No line judges what the player found or how. Owner S06. */
public object P58Words {
    public const val PAD_PRICE: String = "photos.pad.price"
    public const val PAD_KNOWN: String = "photos.pad.known"
    public const val PAD_DOTS: String = "photos.pad.dots"
    public const val PAD_TRY: String = "photos.pad.try"
    public const val PAD_DELETE: String = "photos.pad.delete"
    public const val PAD_CLEAR: String = "photos.pad.clear"
    public const val PAD_ENTERED: String = "photos.pad.entered"
    public const val KEY_MARKED: String = "photos.key.marked"
    public const val KEY_WORN: String = "photos.key.worn"
    public const val DOT: String = "photos.dot"
    public const val DOT_MARKED: String = "photos.dot.marked"
    public const val STRIP_LEFT: String = "photos.strip.left"
    public const val STRIP_LAST: String = "photos.strip.last"
    public const val STRIP_OVER: String = "photos.strip.over"
    public const val STRIP_OPEN: String = "photos.strip.open"
    public const val STRIP_COST: String = "photos.strip.cost"
    public const val STRIP_KEPT: String = "photos.strip.kept"
    public const val CUSTODY: String = "photos.custody"
    public const val CUSTODY_NONE: String = "photos.custody.none"
    public const val CUSTODY_TRY: String = "photos.custody.try"
    public const val TITLE: String = "photos.title"
    public const val ALBUMS: String = "photos.albums"
    public const val EMPTY: String = "photos.empty"
    public const val NO_DAY: String = "photos.undated"
    public const val BACK: String = "photos.back"
    public const val PHOTO: String = "photos.photo"
    public const val SCREENSHOT: String = "photos.screenshot"
    public const val CLIP: String = "photos.clip"
    public const val BURST: String = "photos.burst"
    public const val COUNT: String = "photos.count"
    public const val SHUT: String = "photos.shut"
    public const val UNOPENED: String = "photos.unopened"
    public const val FRAME: String = "photos.frame"
    public const val DRAWN: String = "photos.record.drawn"
    public const val STOP: String = "photos.stop"
    public const val SPOT: String = "photos.spot"
    public const val COUNT_ONE: String = "photos.count.one"
    public const val DELETED: String = "photos.deleted"
    public const val DELETED_NONE: String = "photos.deleted.none"
    public const val LEFT: String = "photos.left"
    public const val LEFT_ONE: String = "photos.left.one"
    public const val LEFT_TODAY: String = "photos.left.today"
    public const val LOCK_CLOSED: String = "photos.lock.closed"
    public const val DETAILS: String = "photos.details"
    public const val MADE: String = "photos.made"
    public const val SENT: String = "photos.sent"
    public const val DEVICE: String = "photos.device"
    public const val PLACE: String = "photos.place"
    public const val EDITED: String = "photos.edited"
    public const val YES: String = "photos.yes"
    public const val NO: String = "photos.no"
    public const val UNKNOWN: String = "photos.unknown"
    public const val MOMENT: String = "photos.moment"
    public const val LINE: String = "photos.line"
    public const val MESSAGE: String = "photos.message"
    public const val ARCHIVE_NONE: String = "photos.archive.none"

    /** What the shell says for a tool whose question has no line of its own for a miss. */
    public const val MISS: String = "tool.miss.unlock"

    internal val words =
        PhaseWords(
            "photos.",
            PAD_PRICE to
                Line(
                    "Galat code = {minutes} min kam",
                    "गलत कोड = {minutes} मिनट कम",
                    "A wrong code takes {minutes} min",
                ),
            PAD_KNOWN to
                Line(
                    "Pehle try kiya tha. Time nahi gaya",
                    "पहले आज़माया था। समय नहीं गया",
                    "Tried before. No time lost",
                ),
            PAD_DOTS to
                Line(
                    "Kam se kam {count} dots. Time nahi gaya",
                    "कम से कम {count} बिंदु। समय नहीं गया",
                    "At least {count} dots. No time lost",
                ),
            MISS to Line("Galat code", "गलत कोड", "Wrong code"),
            PAD_TRY to Line("Try karo", "आज़माओ", "Try"),
            PAD_DELETE to Line("Hatao", "हटाओ", "Delete"),
            PAD_CLEAR to Line("Mitao", "मिटाओ", "Clear"),
            PAD_ENTERED to Line("{length} mein se {count}", "{length} में से {count}", "{count} of {length}"),
            KEY_MARKED to Line("{key}, nishaan hai", "{key}, निशान है", "{key}, with a mark"),
            KEY_WORN to Line("{key}, gehra nishaan hai", "{key}, गहरा निशान है", "{key}, with a heavy mark"),
            DOT to Line("Dot {key}", "बिंदु {key}", "Dot {key}"),
            DOT_MARKED to Line("Dot {key}, nishaan hai", "बिंदु {key}, निशान है", "Dot {key}, with a mark"),
            STRIP_LEFT to Line("{count} min bache", "{count} मिनट बचे", "{count} min left"),
            STRIP_LAST to Line("1 min bacha", "1 मिनट बचा", "1 min left"),
            STRIP_OVER to
                Line("Time khatam. Yeh page padh lo", "समय ख़त्म। यह पन्ना पढ़ लो", "Time is up. Finish this page"),
            STRIP_COST to
                Line(
                    "Chat {chat}, kaagaz {paper}, photo {picture} min",
                    "चैट {chat}, काग़ज़ {paper}, फ़ोटो {picture} मिनट",
                    "Chat {chat}, paper {paper}, photo {picture} min",
                ),
            STRIP_KEPT to Line("Zimma: {name}", "ज़िम्मा: {name}", "Kept by {name}"),
            STRIP_OPEN to Line("Kya khola, dekho", "क्या खोला, देखो", "See what was opened"),
            CUSTODY to Line("Is phone pe kya khola", "इस फ़ोन पर क्या खोला", "Opened on this phone"),
            CUSTODY_NONE to Line("Abhi kuch nahi khola", "अभी कुछ नहीं खोला", "Nothing yet"),
            CUSTODY_TRY to Line("Galat code", "गलत कोड", "Wrong code"),
            TITLE to Line("Photos", "फ़ोटो", "Photos"),
            ALBUMS to Line("Albums", "एल्बम", "Albums"),
            EMPTY to Line("Abhi koi photo nahi", "अभी कोई फ़ोटो नहीं", "No photos yet"),
            NO_DAY to Line("Date record nahi hai", "तारीख दर्ज नहीं है", "Date not recorded"),
            BACK to Line("Peeche", "पीछे", "Back"),
            PHOTO to Line("Photo", "फ़ोटो", "Photo"),
            SCREENSHOT to Line("Screenshot", "स्क्रीनशॉट", "Screenshot"),
            CLIP to Line("Clip", "क्लिप", "Clip"),
            BURST to Line("{count} photos ek saath", "{count} फ़ोटो एक साथ", "{count} photos in one go"),
            COUNT to Line("{name}, {count} photos", "{name}, {count} फ़ोटो", "{name}, {count} photos"),
            SHUT to Line("{name}, lock hai", "{name}, लॉक है", "{name}, locked"),
            UNOPENED to Line("Yeh photo nahi khul rahi", "यह फ़ोटो नहीं खुल रही", "This photo can't be opened"),
            FRAME to
                Line("{count} mein se photo {number}", "{count} में से फ़ोटो {number}", "Photo {number} of {count}"),
            DRAWN to
                Line(
                    "Din ke ghanton par bana hai. Sab kuch neeche ki lines mein likha hai.",
                    "दिन के घंटों पर बना है। सब कुछ नीचे की लाइनों में लिखा है।",
                    "Drawn on the hours of the day. The rows below say all of it.",
                ),
            STOP to Line("Band karo", "बंद करो", "Stop"),
            SPOT to Line("Yeh jagah", "यह जगह", "This spot"),
            COUNT_ONE to Line("{name}, 1 photo", "{name}, 1 फ़ोटो", "{name}, 1 photo"),
            DELETED to Line("Haal mein delete hui", "हाल में डिलीट हुई", "Recently deleted"),
            DELETED_NONE to Line("Yahan kuch nahi hai", "यहाँ कुछ नहीं है", "Nothing here"),
            LEFT to Line("{count} din bache", "{count} दिन बचे", "{count} days left"),
            LEFT_ONE to Line("1 din bacha", "1 दिन बचा", "1 day left"),
            LEFT_TODAY to Line("Sirf aaj", "सिर्फ़ आज", "Only today"),
            LOCK_CLOSED to Line("Naya message", "नया मैसेज", "New message"),
            DETAILS to Line("Details", "जानकारी", "Details"),
            MADE to Line("Kab bani", "कब बनी", "Made"),
            SENT to Line("Kab bheji", "कब भेजी", "Sent"),
            DEVICE to Line("Device", "डिवाइस", "Device"),
            PLACE to Line("Jagah", "जगह", "Place"),
            EDITED to Line("Edit hui", "एडिट हुई", "Edited"),
            YES to Line("Haan", "हाँ", "Yes"),
            NO to Line("Nahi", "नहीं", "No"),
            UNKNOWN to Line("Record nahi hai", "दर्ज नहीं है", "Not recorded"),
            MOMENT to same("{date}  {time}"),
            LINE to same("{label}: {value}"),
            MESSAGE to Line("{sender} ka message", "{sender} का मैसेज", "Message from {sender}"),
            ARCHIVE_NONE to
                Line("Isme koi message nahi hai", "इसमें कोई मैसेज नहीं है", "There are no messages in it"),
        )

    private fun same(form: String) = Line(form, form, form)
}
