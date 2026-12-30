package studio.script.model.words

/** His page, what was written down, and the way out. Owner S05. */
public object P57PageWords {
    public const val PAGE_HEAD: String = "panel.page.head"
    public const val PAGE_BACK: String = "panel.page.back"
    public const val PAGE_STAYS: String = "panel.page.stays"
    public const val PAGE_MARK: String = "panel.page.mark"
    public const val PAGE_WRITTEN: String = "panel.page.written"
    public const val PAGE_EMPTY: String = "panel.page.empty"
    public const val PAGE_SKIPPED: String = "panel.page.skipped"
    public const val PAGE_PLACE: String = "panel.page.place"
    public const val PAGE_WORDS: String = "panel.page.words"
    public const val PAGE_STOPPED: String = "panel.page.stopped"
    public const val PAGE_ERASE: String = "panel.page.erase"
    public const val PAGE_SAVE: String = "panel.page.save"
    public const val PAGE_SAVE_SEND: String = "panel.page.save.send"
    public const val PAGE_SAVE_MORE: String = "panel.page.save.more"
    public const val PAGE_SAVE_FAILED: String = "panel.page.save.failed"
    public const val YES_ROAD: String = "panel.yes.road"
    public const val YES_ROAD_MORE: String = "panel.yes.road.more"
    public const val LEAVE_NAME: String = "panel.leave.name"
    public const val LEAVE_ASK: String = "panel.leave.ask"
    public const val LEAVE_STAY: String = "panel.leave.stay"
    public const val LEAVE_GO: String = "panel.leave.go"
    public const val LEAVE_STUCK: String = "panel.leave.stuck"
    public const val GONE_HEAD: String = "panel.gone.head"
    public const val GONE_WHAT: String = "panel.gone.what"
    public const val GONE_STAYS: String = "panel.gone.stays"
    public const val ROW_LEFT: String = "panel.row.left"
    public const val ROW_STOP_DAY: String = "panel.row.stop.day"
    public const val ROW_STOP_LONGER: String = "panel.row.stop.longer"
    public const val ROW_MISS_OPTION: String = "panel.row.miss.option"
    public const val ROW_MISS_TOOL: String = "panel.row.miss.tool"
    public const val ROW_MISS_PROOF: String = "panel.row.miss.proof"
    public const val ROW_MISS_TYPED: String = "panel.row.miss.typed"
    public const val ROW_MISS_WHICH: String = "panel.row.miss.which"
    public const val ROW_SOLVED: String = "panel.row.solved"
    public const val ROW_SOLVED_HINT: String = "panel.row.solved.hint"
    public const val ROW_PASSED: String = "panel.row.passed"
    public const val ROW_FINISHED: String = "panel.row.finished"
    public const val ROW_LOST: String = "panel.row.lost"
    public const val ROW_BROKEN_FELL: String = "panel.row.broken.fell"
    public const val ROW_BROKEN_RESTARTED: String = "panel.row.broken.restarted"
    public const val ROW_BROKEN_BACKUP: String = "panel.row.broken.backup"

    internal val lines =
        arrayOf(
            PAGE_HEAD to Line("Tumhara page", "तुम्हारा पन्ना", "Your page"),
            PAGE_BACK to Line("Wapas", "वापस", "Back"),
            PAGE_STAYS to
                Line(
                    "Jo bhi likha gaya, sab yahan hai. Yeh isi phone mein rehta hai.",
                    "जो भी लिखा गया, सब यहाँ है। यह इसी फ़ोन में रहता है।",
                    "All that was written down is here. It stays on this phone.",
                ),
            PAGE_MARK to Line("Tumhara nishaan: {mark}", "तुम्हारा निशान: {mark}", "Your mark: {mark}"),
            PAGE_WRITTEN to Line("Kya likha gaya", "क्या लिखा गया", "What was written down"),
            PAGE_EMPTY to
                Line(
                    "Abhi kuch nahi likha gaya.",
                    "अभी कुछ नहीं लिखा गया।",
                    "Nothing has been written down yet.",
                ),
            PAGE_SKIPPED to
                Line(
                    "Itni lines yeh version nahi padh paata: {count}",
                    "इतनी लाइनें यह वर्ज़न नहीं पढ़ पाता: {count}",
                    "Lines this version cannot read: {count}",
                ),
            PAGE_PLACE to
                Line(
                    "{date} · Din {day}, line {line}",
                    "{date} · दिन {day}, लाइन {line}",
                    "{date} · Day {day}, line {line}",
                ),
            PAGE_WORDS to Line("Tumhare shabd", "तुम्हारे शब्द", "Your own words"),
            PAGE_STOPPED to
                Line(
                    "Ginti band hai. Jo pehle likha gaya tha, woh bhi mita dein?",
                    "गिनती बंद है। जो पहले लिखा गया था, वह भी मिटा दें?",
                    "Counting has stopped. Delete what was written before, too?",
                ),
            PAGE_ERASE to Line("Woh bhi mita do", "वह भी मिटा दो", "Delete that too"),
            PAGE_SAVE to Line("Mera page save karo", "मेरा पन्ना सेव करो", "Save my page"),
            PAGE_SAVE_SEND to
                Line(
                    "Baat pahunchani ho, toh yeh file use bhej do jisne code diya tha. App khud kuch nahi bhejta.",
                    "बात पहुँचानी हो, तो यह फ़ाइल उसे भेज दो जिसने कोड दिया था। ऐप ख़ुद कुछ नहीं भेजता।",
                    "To pass it on, send this file to whoever gave you the code. The app sends nothing by itself.",
                ),
            PAGE_SAVE_MORE to
                Line(
                    "File mein sirf wahi hai jo is page par hai, computer ke liye likha hua. Bina tick ke shabd usmein nahi hain.",
                    "फ़ाइल में सिर्फ़ वही है जो इस पन्ने पर है, कंप्यूटर के लिए लिखा हुआ। बिना टिक के शब्द उसमें नहीं हैं।",
                    "The file holds only what is on this page, written for a computer. Words you did not tick are left out.",
                ),
            PAGE_SAVE_FAILED to
                Line(
                    "Page save nahi hua. Koi doosri jagah chuno.",
                    "पन्ना सेव नहीं हुआ। कोई दूसरी जगह चुनो।",
                    "Your page was not saved. Choose another place.",
                ),
            YES_ROAD to
                Line(
                    "Likhne wala mera poora raasta padh le.",
                    "लिखने वाला मेरा पूरा रास्ता पढ़ ले।",
                    "The writer may read my whole road through the story.",
                ),
            YES_ROAD_MORE to
                Line(
                    "Sirf woh, aur sirf tab jab yeh page us tak pahunche.",
                    "सिर्फ़ वह, और सिर्फ़ तब जब यह पन्ना उस तक पहुँचे।",
                    "Only the writer, and only once this page is handed over.",
                ),
            LEAVE_NAME to Line("Chhod do aur sab mita do", "छोड़ दो और सब मिटा दो", "Leave and delete it all"),
            LEAVE_ASK to
                Line(
                    "Yahan ka sab kuch mit jaayega: page, shabd, code, aur kahani mein jahan tak pahunche ho. Chhod dein?",
                    "यहाँ का सब कुछ मिट जाएगा: पन्ना, शब्द, कोड, और कहानी में जहाँ तक पहुँचे हो। छोड़ दें?",
                    "Your page, your words, your code and your progress in the story will be deleted. Leave?",
                ),
            LEAVE_STAY to Line("Nahi, rehne do", "नहीं, रहने दो", "No, stay"),
            LEAVE_GO to Line("Haan, sab mita do", "हाँ, सब मिटा दो", "Yes, delete it all"),
            LEAVE_STUCK to
                Line(
                    "Kuch files abhi nahi mitin. Ek baar phir koshish karo.",
                    "कुछ फ़ाइलें अभी नहीं मिटीं। एक बार फिर कोशिश करो।",
                    "Some files could not be deleted. Try once more.",
                ),
            GONE_HEAD to Line("Sab mit gaya. Shukriya.", "सब मिट गया। शुक्रिया।", "It is all gone. Thank you."),
            GONE_WHAT to
                Line(
                    "Page, shabd, code, aur kahani mein jahan tak pahunche the: ab is app mein kuch nahi hai.",
                    "पन्ना, शब्द, कोड, और कहानी में जहाँ तक पहुँचे थे: अब इस ऐप में कुछ नहीं है।",
                    "Your page, your words, your code and your progress are no longer in this app.",
                ),
            GONE_STAYS to
                Line(
                    "Jo file tumne khud save ki, jo pehle hi kisi ko de diya, aur jo tumhe yaad hai, woh rehta hai.",
                    "जो फ़ाइल तुमने ख़ुद सेव की, जो पहले ही किसी को दे दिया, और जो तुम्हें याद है, वह रहता है।",
                    "What stays is any file you saved yourself, what you already gave away, and what you remember.",
                ),
            ROW_LEFT to
                Line(
                    "Phone beech mein rakh diya gaya.",
                    "फ़ोन बीच में रख दिया गया।",
                    "The phone was put away in the middle.",
                ),
            ROW_STOP_DAY to
                Line(
                    "Yahan kahani ruki, aur ek din baad aage badhi.",
                    "यहाँ कहानी रुकी, और एक दिन बाद आगे बढ़ी।",
                    "The story stopped here and went on a day later.",
                ),
            ROW_STOP_LONGER to
                Line(
                    "Yahan kahani ruki, aur kai din baad aage badhi.",
                    "यहाँ कहानी रुकी, और कई दिन बाद आगे बढ़ी।",
                    "The story stopped here and went on days later.",
                ),
            ROW_MISS_OPTION to
                Line(
                    "Jawab galat chuna gaya, koshish {nth}.",
                    "जवाब ग़लत चुना गया, कोशिश {nth}।",
                    "Attempt {nth}: a wrong answer was picked.",
                ),
            ROW_MISS_TOOL to
                Line(
                    "Tool se jawab nahi mila, koshish {nth}.",
                    "टूल से जवाब नहीं मिला, कोशिश {nth}।",
                    "Attempt {nth}: the tool found nothing.",
                ),
            ROW_MISS_PROOF to
                Line(
                    "Jo dikhaya, woh kaafi nahi tha, koshish {nth}.",
                    "जो दिखाया, वह काफ़ी नहीं था, कोशिश {nth}।",
                    "Attempt {nth}: the proof was not enough.",
                ),
            ROW_MISS_TYPED to
                Line(
                    "Likha hua jawab galat tha, koshish {nth}.",
                    "लिखा हुआ जवाब ग़लत था, कोशिश {nth}।",
                    "Attempt {nth}: a typed answer was wrong.",
                ),
            ROW_MISS_WHICH to
                Line(
                    "Woh jawab number {option} tha.",
                    "वह जवाब नंबर {option} था।",
                    "It was answer number {option}.",
                ),
            ROW_SOLVED to
                Line(
                    "Sahi jawab, bina hint ke.",
                    "सही जवाब, बिना हिंट के।",
                    "The right answer, without a hint.",
                ),
            ROW_SOLVED_HINT to
                Line(
                    "Sahi jawab, hint {hint} ke baad.",
                    "सही जवाब, हिंट {hint} के बाद।",
                    "The right answer, after hint {hint}.",
                ),
            ROW_PASSED to Line("Jawab nahi diya gaya.", "जवाब नहीं दिया गया।", "You skipped this."),
            ROW_FINISHED to Line("Din poora hua.", "दिन पूरा हुआ।", "The day was finished."),
            ROW_LOST to Line("Yahan baat samajh nahi aayi.", "यहाँ बात समझ नहीं आई।", "This lost you."),
            ROW_BROKEN_FELL to
                Line(
                    "App beech mein band ho gaya. Galti hamari thi.",
                    "ऐप बीच में बंद हो गया। ग़लती हमारी थी।",
                    "The app closed by itself here. That was our fault.",
                ),
            ROW_BROKEN_RESTARTED to
                Line(
                    "Naye version ne yeh din shuru se chalaya.",
                    "नए वर्ज़न ने यह दिन शुरू से चलाया।",
                    "A new version made this day begin again.",
                ),
            ROW_BROKEN_BACKUP to
                Line(
                    "Save padha nahi gaya. Uski purani copy se kahani aage badhi.",
                    "सेव पढ़ा नहीं गया। उसकी पुरानी कॉपी से कहानी आगे बढ़ी।",
                    "The save could not be read. The story went on from an older copy.",
                ),
        )
}
