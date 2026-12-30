package tareekh.check

import java.io.File
import tareekh.core.*

/** The whole season as words in a terminal: the lowest level that must always work. Type a number, "b" to go back, "q" to stop (your place is saved).
 *  Usage: PlayKt <shared folder> [en] [save file] */
fun main(args: Array<String>) {
    System.setOut(java.io.PrintStream(java.io.FileOutputStream(java.io.FileDescriptor.out), true, "UTF-8"))
    val dir = File(args[0])
    val l = if ("en" in args) Language.ENGLISH else Language.HINGLISH
    val save = args.drop(1).firstOrNull { it != "en" }?.let(::File)
    val season = Season { File(dir, it).readText() }
    var s = if (save != null && save.exists()) Session.restore(season, save.readText()).session else Session.start(season)
    s.timed = false
    while (true) {
        val v = s.view
        println("\n— ${listOfNotNull("Chapter ${s.chapter.n}", v.title?.read(l)).joinToString(" · ")}")
        v.context?.let { println("  [${it.read(l)}]") }
        val spoken = (v.play?.get("lines") as? List<*>).orEmpty().takeIf { v.playType == "chat" || v.playType == "call" }.orEmpty().mapNotNull { Text.of(if (it is Map<*, *> && it["t"] != null) it["t"] else it) }
        for (t in v.text + spoken) { val x = t.line(l); println(if (x.speaker == null) "  ${x.words}" else "  ${x.speaker}: ${x.words}") }
        v.goal?.let { println("  > ${it.read(l)}") }
        if (s.ended) { s = s.finish() ?: run { println("\nThe end."); return }; s.timed = false; save?.writeText(s.save()); continue }
        val m = s.moves
        m.forEachIndexed { i, x -> println("  ${i + 1}. ${x.label?.read(l) ?: "…"}") }
        when (val a = readlnOrNull()?.trim()) {
            null, "q" -> { save?.writeText(s.save()); return }
            "b" -> s.back()
            else -> { val x = m.getOrNull((a.toIntOrNull() ?: 0) - 1) ?: continue; s.choose(s.ticket, x); x.say?.let { y -> Text.of(y)?.let { println("  ${it.line(l).words}") } }; save?.writeText(s.save()) }
        }
    }
}
