package studio.script.model.ir

import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.World
import studio.kernel.Outcome
import java.nio.charset.CharacterCodingException
import studio.kernel.PackFormat
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.pack.PackEnvelope

data class PackHeader(
    val formatVersion: Int = PackFormat.CURRENT,
    val contentHash: String = "",
    val structureHash: String = "",
)

// Test double for the tree API. Tokens describe synthetic input, never real JSON.
private class JsonObject(val payload: String) {
    operator fun get(name: String): Any? {
        check(name == "formatMinor")
        return payload.substringBefore('/').takeUnless { it == "absent" }
    }
}

private object Json {
    fun parseToJsonElement(text: String): Any = if (text == "array") emptyList<String>() else JsonObject(text)

    fun decodeFromJsonElement(serializer: Unit, root: JsonObject): EpisodePack {
        val item = root.payload.substringAfter('/', "")
        check(item != "unknown") { "target dispatch occurred before minor validation" }
        require(item != "malformed")
        val pack = EpisodePack { _, _ -> error("unexpected VM call") }
        when (item) {
            "reading" -> pack.interactions = listOf(
                InteractionDef(Presentation.PROOF, null, Resolution.COMMIT, "select", null,
                    listOf(OptionDef("one"), OptionDef("two", targets = listOf(Nothing)))),
            )
            "enum" -> throw IllegalArgumentException("does not contain element with name")
        }
        pack.withHashes()
        when (item) {
            "hash" -> pack.header = pack.header.copy(contentHash = "bad")
            "structure" -> pack.header = pack.header.copy(structureHash = "bad")
            "version" -> pack.header = pack.header.copy(formatVersion = 0)
        }
        return pack
    }
}

class EpisodePack(val reduce: (World, Input) -> Outcome<Step>) {
    var header = PackHeader()
    var interactions = emptyList<InteractionDef>()
    fun withHashes() = apply { header = header.copy(contentHash = PackEnvelope.hash(encode())) }
    fun encode() = (if (interactions.isEmpty()) "0" else "2/reading").encodeToByteArray()
    fun withContentHash(value: String) = EpisodePack(reduce).also {
        it.header = header.copy(contentHash = value)
        it.interactions = interactions
    }

    companion object {
        fun serializer() = Unit
        // Insert reader from the patched reference in check.sh.
    }
}
