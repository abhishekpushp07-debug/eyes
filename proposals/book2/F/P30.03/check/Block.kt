package studio.script.compiler.bind

import studio.kernel.SourceRef

// Unused by Anchors.at, required by the separate Anchors.choice overload.
class FileDeclarations
class BindingBlock(val ref: SourceRef, private val fields: Map<String, String>) {
    operator fun get(key: String): String? = fields[key]
}
