package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.script.model.story.CallScript
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertNotNull

/** What the player's phone would load. Reading it fails where the compiler refused the script. */
internal class CompiledCalls(
    private val prepared: PreparedTitle,
) {
    /** Without the one that says the call app waits for its phase. It goes when that phase sets its row to `ready`. */
    val problems: List<Problem> = prepared.compilation.problems.filter { it.code != ProblemCode.STORY_NEED_PLANNED }
    val errors: List<Problem> = problems.filter { it.severity == Severity.ERROR }
    val title: TitlePack by lazy { assertNotNull(TitlePack.decode(file("title.pack")).getOrNull()) }
    val pack: EpisodePack by lazy { assertNotNull(PackCodec.V1.decode(file("s1/e01.pack")).getOrNull()) }
    val film: String? = prepared.compilation.reports["film"]
    val calls: List<CallScript> by lazy { CallScript.of(title.cast, pack) }

    private fun file(name: String): ByteArray = assertNotNull(prepared.files[name], problems.toString())
}

/** A title of one episode that declares its people and no call, as a writer would hand it in. */
internal class CallFixture(
    private val root: Path,
) {
    fun title(
        script: String,
        binding: String = "",
        apps: String = "",
        cast: String = CAST,
    ): TitleSource {
        val season = Files.createDirectories(root.resolve("seasons/s1"))
        Files.writeString(root.resolve("title.toml"), MANIFEST + apps)
        Files.writeString(root.resolve("cast.toml"), cast)
        Files.writeString(season.resolve("e1.txt"), script)
        Files.writeString(season.resolve("e1.bind.toml"), binding)
        return assertNotNull(ManifestReader.read(root).getOrNull())
    }

    fun compile(
        script: String,
        binding: String = "",
        apps: String = "",
        cast: String = CAST,
    ): CompiledCalls = CompiledCalls(Emitter.prepare(title(script, binding, apps, cast), CompileOptions()))

    companion object {
        const val CALLS_APP = "\n[[apps]]\nid = \"phone\"\nkind = \"calls\"\nlabel = \"Phone\"\n"
        private const val MANIFEST =
            """
id = "namoona"
name = "Namoona"
version = 1
engineApi = 1

[vocab]
replyPrompts = ["Reply"]

[[seasons]]
id = "s1"
name = "One"
episodes = [{ id = "e1", number = 1, file = "e1.txt", name = "One" }]

[[apps]]
id = "chat"
kind = "chat"
label = "Chats"
[[apps]]
id = "evidence"
kind = "evidence"
label = "Evidence"
"""
        const val CAST =
            """
[[contacts]]
id = "asha"
name = "Asha"
aliases = ["ME"]
kind = "ME"

[[contacts]]
id = "ravi"
name = "Ravi Kumar"
aliases = ["Ravi"]

[[contacts]]
id = "maa"
name = "Maa"

[[threads]]
id = "ravi"
written = "Ravi"
kind = "CHAT"
title = "Ravi"
host = "chat"
members = ["asha", "ravi"]

[[threads]]
id = "purana"
written = "ARCHIVE · Ravi purana"
kind = "ARCHIVE"
title = "Ravi purana"
host = "chat"
members = ["asha", "ravi"]
"""
    }
}
