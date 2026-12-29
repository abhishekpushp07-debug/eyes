package studio.script.model.ir

private const val MINUTE = 60
private const val DIGITS = 2

/** The words of a bubble that a search, a proof and an answer go by. The compiler and the phone must mean the same ones. */
public fun Body.searchableText(): String =
    when (this) {
        is Body.Text -> text
        is Body.Doc -> name
        is Body.Forward -> what
        is Body.Media -> listOfNotNull(description(), caption, transcript).joinToString(" ")
    }

private fun Body.Media.description(): String {
    val duration = seconds ?: return kind
    if (kind != "voice") return kind
    val remainder = (duration % MINUTE).toString().padStart(DIGITS, '0')
    return "voice note ${duration / MINUTE}:$remainder"
}
