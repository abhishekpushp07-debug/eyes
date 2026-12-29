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

    internal val words =
        PhaseWords(
            "case.",
            QUOTE to Line("“{text}”", "“{text}”", "“{text}”"),
            SAY to Line("{name} se bol do", "{name} से बोल दो", "Say it to {name}"),
            OTHER to Line("Kuch aur bolo", "कुछ और बोलो", "Say something else"),
            LAY to Line("Yahan kaagaz rakho", "यहाँ काग़ज़ रखो", "Lay a paper here"),
            FETCH to Line("Phone mein dhoondho", "फ़ोन में ढूँढो", "Go and find it in the phone"),
            PAPERS to Line("Tumhare kaagaz", "तुम्हारे काग़ज़", "Your papers"),
            NUMBER to Line("Exhibit {number}", "सबूत {number}", "Exhibit {number}"),
            OPEN to Line("Kholo", "खोलो", "Open"),
            FOLD to Line("Band karo", "बंद करो", "Fold"),
            TAKE to Line("Hatao: {paper}", "हटाओ: {paper}", "Take away: {paper}"),
        )
}
