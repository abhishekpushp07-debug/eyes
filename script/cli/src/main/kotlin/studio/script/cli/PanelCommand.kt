package studio.script.cli

import studio.panel.PanelBook
import studio.panel.PanelDay
import studio.panel.PanelFile
import studio.panel.PanelGuest
import studio.panel.PanelLanguage
import studio.script.cli.round.filled
import studio.script.cli.round.tag
import studio.script.model.seal.Invitation
import studio.script.model.words.P60LetterWords
import java.security.SecureRandom
import java.time.LocalDate

/**
 * `studioc panel <step> <private folder> ...`: who holds a build. One folder is one season, because the doors are
 * counted there. Nothing of it is ever inside a repository.
 */
internal fun panelBookCommand(call: PanelCall): Int {
    val words = call.operands
    val step = steps[words.firstOrNull()]
    val place = words.drop(STEP).firstOrNull()
    if (step == null || place == null || words.size != step.operands) {
        steps.values.forEach { call.output.appendLine("Usage: studioc panel ${it.usage}") }
        return USAGE
    }
    step.run(call, PanelFolder(call.privateFolder(place)))
    return SUCCESS
}

private class PanelVerb(
    val usage: String,
    val operands: Int,
    val run: (PanelCall, PanelFolder) -> Unit,
)

private val steps =
    mapOf(
        "invite" to
            PanelVerb(
                "invite <folder> --name <any name> [--phone <model>] [--language <one of three>] [--cap 30]",
                ALL,
                ::invite,
            ),
        "list" to PanelVerb("list <folder>", ALL, ::list),
        "leave" to PanelVerb("leave <folder> <name|door|mark|code>", ONE, ::leave),
        "page" to PanelVerb("page <folder> <title folder> [--watch]", ONE, ::pageCommand),
        "trace" to PanelVerb("trace <folder> <name|door|mark|code|message>", ONE, ::trace),
    )

private fun invite(
    call: PanelCall,
    folder: PanelFolder,
) {
    val options = call.options(NAME, PHONE, LANGUAGE, CAP)
    val name = options[NAME]?.trim().orEmpty()
    if (name.isEmpty()) refuse("Say $NAME. Any name you will know again is enough, it need not be the real one")
    val language = language(options[LANGUAGE] ?: PanelLanguage.HINGLISH.name)
    val old = folder.bookOrNew()
    val book = old.copy(cap = options[CAP]?.let(::cap) ?: old.cap)
    val today = PanelDay(LocalDate.now().toEpochDay().toInt())
    val random = SecureRandom()
    val new =
        book.invite(name, options[PHONE].orEmpty(), language, today) { ByteArray(it).also(random::nextBytes) }
            ?: refuse(book.whyNot(name))
    folder.save(new)
    val guest = new.guests.last()
    // Which title this will be nobody knows here, so the app is quoted in the language of the guest.
    val places = P60LetterWords.inApp(language.tag) + ("code" to guest.door.code)
    val parts = listOf(P60LetterWords.INVITATION, P60LetterWords.LOST, P60LetterWords.SEND, P60LetterWords.LEAVE)
    call.output.appendLine(parts.joinToString("\n\n") { it.text(language.tag) }.filled(places))
    call.output.appendLine(
        "\n---\nDoor ${guest.door.number}, mark ${guest.door.mark}. ${new.guests.size} of ${new.cap} are in.",
    )
    call.output.appendLine("The door opens in the next build that is sealed with this book.")
}

private fun language(word: String): PanelLanguage =
    PanelLanguage.entries.find { it.name.equals(word, ignoreCase = true) }
        ?: refuse("$LANGUAGE is one of ${PanelLanguage.entries.joinToString { it.name.lowercase() }}")

private fun cap(word: String): Int =
    word.toIntOrNull()?.takeIf { it in STEP..Invitation.DOORS } ?: refuse("$CAP is a number up to ${Invitation.DOORS}")

private fun PanelBook.whyNot(name: String): String =
    when {
        full -> "${guests.size} of $cap are in. Somebody has to leave first, or say a higher $CAP"
        outOfDoors -> "All ${Invitation.DOORS} doors of this season were given out, and none is given twice"
        else -> "$name is in already. `studioc panel trace` shows the code again"
    }

private fun list(
    call: PanelCall,
    folder: PanelFolder,
) {
    val old = folder.book()
    val files = folder.handedIn()
    val book = old.heard(files)
    if (book != old) folder.save(book)
    val here = book.guests.size
    call.output.appendLine("In: $here of ${book.cap}, room for ${book.cap - here} more. Gone: ${book.left}")
    for (guest in book.guests) call.output.appendLine(guest.row(files))
}

private fun PanelGuest.row(files: List<PanelFile>): String {
    val said = listOfNotNull("counts".takeIf { yes.counts != null }, "road".takeIf { yes.road != null })
    val yes = said.joinToString(" and ").ifEmpty { "nothing yet" }
    val his = files.filter { it.mark.shown == door.mark }
    val newest = his.mapNotNull { it.paper.handed }.maxOrNull()?.toString() ?: "an unknown day"
    val age = if (his.isEmpty() || said.isEmpty()) "" else ", file of $newest"
    val spoken = language.name.lowercase()
    return listOf("${door.number}", name, phone, spoken, "${door.day}", door.mark, "yes to $yes$age").joinToString("\t")
}

private fun leave(
    call: PanelCall,
    folder: PanelFolder,
) {
    val book = folder.book()
    val guest = book.sought(call)
    // The files first: if this breaks off, the row is still there to begin again with.
    val gone = folder.forget(guest)
    folder.save(book.without(guest))
    val counted = "${gone.files.of("file")} and ${gone.pages.of("page")}"
    call.output.appendLine("Gone: the row, $counted. The door stays shut from the next build on.")
    if (gone.open.isEmpty()) {
        call.output.appendLine("Nothing else in this folder holds his mark, his code or a word that he handed in.")
    } else {
        call.output.appendLine(
            "Something of him may still be here. Please look at these yourself, and delete what is his:",
        )
        gone.open.forEach(call.output::appendLine)
    }
}

private fun trace(
    call: PanelCall,
    folder: PanelFolder,
) {
    val files = folder.handedIn()
    val guest = folder.book().heard(files).sought(call)
    call.output.appendLine(guest.row(files))
    call.output.appendLine("Code ${guest.door.code}. $NOT_WHOSE_HAND")
}

private fun PanelBook.sought(call: PanelCall): PanelGuest =
    find(call.operands.last()) ?: refuse("Nobody in the book has this name, door, mark or code")

private const val STEP = 1
private const val ALL = 2
private const val ONE = 3
private const val NAME = "--name"
private const val PHONE = "--phone"
private const val LANGUAGE = "--language"
private const val CAP = "--cap"
