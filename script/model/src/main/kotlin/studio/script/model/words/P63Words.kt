package studio.script.model.words

/** Posts, stories, reels, live, message forms. Owner S09. */
public object P63Words {
    public const val FIND_HINT: String = "social.find.hint"
    public const val FIND_AT: String = "social.find.at"
    public const val FIND_NOWHERE: String = "social.find.nowhere"
    public const val FIND_NOWHERE_ALL: String = "social.find.nowhere.all"
    public const val FIND_NOT_HERE: String = "social.find.not.here"
    public const val FIND_ALL: String = "social.find.all"
    public const val FIND_PART: String = "social.find.part"
    public const val FIND_NEXT: String = "social.find.next"
    public const val FIND_PREVIOUS: String = "social.find.previous"
    public const val FIND_CLOSE: String = "social.find.close"

    internal val words =
        PhaseWords(
            "social.",
            FIND_HINT to Line("Is kaagaz mein dhoondo", "इस काग़ज़ में ढूँढो", "Find in this paper"),
            FIND_AT to Line("{count} mein se {at}", "{count} में से {at}", "{at} of {count}"),
            FIND_NOWHERE to Line("“{words}” kahin nahi hai", "“{words}” कहीं नहीं है", "“{words}” stands nowhere"),
            FIND_NOWHERE_ALL to
                Line(
                    "“{words}” poore {pages} pages mein kahin nahi hai",
                    "“{words}” पूरे {pages} पन्नों में कहीं नहीं है",
                    "“{words}” stands nowhere in all {pages} pages",
                ),
            FIND_NOT_HERE to Line("In pages pe nahi hai", "इन पन्नों पर नहीं है", "Not on these pages"),
            FIND_ALL to
                Line(
                    "Poore {pages} pages mein: {count}",
                    "पूरे {pages} पन्नों में: {count}",
                    "All {pages} pages: {count}",
                ),
            FIND_PART to
                Line(
                    "{pages} pages mein se kuch hi yahan hain",
                    "{pages} में से कुछ ही पन्ने यहाँ हैं",
                    "Only some of {pages} pages are here",
                ),
            FIND_NEXT to Line("Agli jagah", "अगली जगह", "Next place"),
            FIND_PREVIOUS to Line("Pichhli jagah", "पिछली जगह", "Previous place"),
            FIND_CLOSE to Line("Dhoondna band karo", "ढूँढना बंद करो", "Close the search"),
        )
}
