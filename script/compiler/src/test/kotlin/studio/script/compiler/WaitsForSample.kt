package studio.script.compiler

import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.read.ManifestReader
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A story that asks for three things nobody has built, two of one kind, and what the compiler says of it. */
internal abstract class WaitsForSample {
    /** Everything the compiler says about needs, `file:line: words`, for the rows of `book/needs.toml`. */
    protected fun told(
        rows: String?,
        release: Boolean = false,
        story: SmallTitle = story(),
    ): List<String> =
        compiled(rows, release, story).compilation.problems.filter { it.code.name.startsWith("STORY_NEED_") }.map {
            val stops = if (it.severity == Severity.ERROR) "STOP " else ""
            "$stops${it.ref?.file}:${it.ref?.line}: ${it.message}".replace("seasons/s1/", "")
        }

    protected fun compiled(
        rows: String?,
        release: Boolean,
        story: SmallTitle,
    ): PreparedTitle {
        val root = story.source.titleDir
        rows?.let {
            Files.writeString(
                Files.createDirectories(root.resolve("book")).resolve("needs.toml"),
                it.trimIndent(),
            )
        }
        val made =
            Emitter.prepare(
                assertNotNull(ManifestReader.read(root).getOrNull()),
                CompileOptions(release = release),
            )
        val others = made.compilation.problems.filter { !it.code.name.startsWith("STORY_NEED_") }
        assertEquals(emptyList(), others.filter { it.severity == Severity.ERROR })
        return made
    }

    /** The word SEND is for a tool of the room that nobody has built yet. */
    protected fun story(targets: String = "") =
        SmallTitle(STORY.trimIndent())
            .bind(FIRST, "${QUESTION.trimIndent()}\n${targets.trimIndent()}\n")
            .tools("SEND=\"channel\"", "SEND=\"plea\"")

    protected fun SmallTitle.tools(
        old: String,
        new: String,
    ): SmallTitle =
        apply {
            val file = source.titleDir.resolve("title.toml")
            Files.writeString(file, Files.readString(file).replace(old, new))
        }

    /** A story whose title has the word for searching. */
    protected fun search(
        note: String = "",
        bind: String = "",
    ): SmallTitle =
        SmallTitle("@ Tove\n06:05 Tove: The key is gone\n$note$LOST")
            .bind(FIRST, bind)
            .tools("tools = { ", "tools = { FIND=\"search\", ")

    protected companion object {
        const val FIRST = 1
        const val FOR_GOOD = "For good? Then met = \"text\", with why and by, in book/needs.toml"
        const val NO_TARGETS = "Its binding names nothing to touch or find: give its answers targets."
        const val LATER = 99
        const val DESK = "? The slip is still on the desk\n- [ok] Take it => Yes.\n- [x] Leave it => No."
        const val ACT = "[[choice]]\nat = \"The slip\"\npresent = \"action\"\n"
        const val SIGNED = "why = \"The list says the same\"\nby = \"writer\"\n"
        const val LOST = "? FIND · What is gone?\n- [ok] The key => Yes.\n- [x] A cup => No."
        const val FIND = "[[choice]]\nat = \"FIND\"\ntool = \"search\"\n"
        const val WHERE = """$FIND
[[choice.option]]
at = "The key"
targets = ['message(tove, 06:05, "The key")']
[[choice.option]]
at = "A cup"
targets = ['text("cup")']
"""
        const val STORY = """
            @ Tove
            06:05 Tove: The key is gone
            ? SEND · How does the first word go out?
            - [ok] By phone => {HERE}
            - [ok] To the face => Tove: "Fine."
            % IF HERE | Here
            06:06 ME: It is under the pot.
            % END
            ? SEND · How does the second word go out?
            - [ok] By hand => Tove: "Fine."
            - [ok] To her door => Tove: "Fine."
            ? RADAR · Where is the van?
            - [ok] North => Tove: "Fine."
            ? What now
            - [ok] Wait => Tove: "Fine."
        """
        const val WAYS = """

            [[choice.option]]
            at = "By phone"
            targets = ['thread(tove)']
            [[choice.option]]
            at = "To the face"
            targets = ['contact(tove)']
        """
        const val QUESTION = """
            [[choice]]
            at = "SEND · How does the first"
            tool = "plea"
        """
    }
}
