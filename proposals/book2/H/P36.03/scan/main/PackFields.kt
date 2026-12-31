package studio.script.compiler.report

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.assets.Provenance

/** Supply the complete emitter output and the compiler's checked title/episode decoder. */
internal fun AssetsLedger.scanPackFields(
    files: Map<String, ByteArray>,
    decode: (String, ByteArray) -> Map<String, *>?,
): List<Problem> {
    fun error(message: String) = Problem(ProblemCode.PACK_PRIVATE_TEXT, Severity.ERROR, message)
    if ("title.pack" !in files) return listOf(error("Cannot verify title.pack"))
    return files.mapNotNull { (name, bytes) ->
        val root = decode(name, bytes)
        when {
            root.isNullOrEmpty() -> error("Cannot verify $name")
            Provenance.forbiddenKey(decodedKeys(sequenceOf(root))) -> error("Private asset field in $name")
            else -> null
        }
    }
}
