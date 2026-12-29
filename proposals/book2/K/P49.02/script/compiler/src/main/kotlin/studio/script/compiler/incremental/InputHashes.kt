package studio.script.compiler.incremental

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.security.MessageDigest

/** A compiler must consume the same bytes we hashed, even if another save arrives. */
internal class InputSnapshot(file: File) {
    private val content = file.readBytes()
    private val fingerprint = InputHashes.sha256(content)
    internal val digest get() = fingerprint.copyOf()
    fun bytes(): ByteArray = content.copyOf()
}

internal object InputHashes {
    fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

    fun slot(id: String): String = sha256(id.encodeToByteArray()).toHexString() + ".bin"

    // Values are length-framed or fixed-size SHA-256 digests. Host paths and mtimes are irrelevant.
    fun key(version: String, inputs: CompileInputs, witnessed: Boolean = false): ByteArray {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            // Capture sorted the questions. Keep the original key for episodes without scoped inputs.
            if (inputs.questionInventories.isNotEmpty()) {
                out.writeUTF("question-inventories-v1")
                out.writeInt(inputs.questionInventories.size)
                inputs.questionInventories.forEach { (index, snapshot) ->
                    out.writeInt(index)
                    out.write(snapshot.digest)
                }
            }
            // A legacy pack-only entry cannot satisfy a request for producer evidence.
            out.writeUTF(when {
                witnessed -> "episode-cache-witness-v1"
                inputs.projection != null -> "episode-cache-projection-v1"
                else -> "episode-cache-v2"
            })
            out.writeUTF(version)
            out.writeUTF(inputs.id)
            out.write(inputs.script.digest)
            out.write(inputs.bindings.digest)
            out.write(inputs.manifest.digest)
            out.write(inputs.cast.digest)
            out.writeBoolean(inputs.inventory != null)
            inputs.inventory?.let { out.write(it.digest) }
            if (witnessed) out.writeBoolean(inputs.projection != null)
            inputs.projection?.let { view ->
                out.write(view.options.digest)
                out.write(view.history.digest)
                out.writeBoolean(view.overrideData != null)
                view.overrideData?.let { out.write(it.digest) }
            }
            out.writeInt(inputs.earlier.size)
            inputs.earlier.forEach { (id, summary) ->
                out.writeUTF(id)
                out.writeSummary(summary)
            }
            // Keeping the suffix absent preserves keys for compilers that emit no source names.
            inputs.sourceNames?.let { names ->
                out.writeUTF(names.script)
                out.writeUTF(names.bindings)
            }
        }
        return sha256(buffer.toByteArray())
    }
}

internal fun DataOutputStream.writeSummary(summary: EpisodeSummary) {
    for (names in listOf(summary.pins, summary.flags, summary.threads)) {
        writeInt(names.size)
        names.sorted().forEach(::writeUTF)
    }
}
