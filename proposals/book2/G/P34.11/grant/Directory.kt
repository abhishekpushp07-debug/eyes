package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.PinId

// Reduced test inputs. Resolution and precedence are compiled from the reference.
internal class FileDeclarations(val byId: Map<AssetId, FileEntry>)
internal class FileEntry(val gate: FileGate)
internal sealed interface FileGate {
    data object Always : FileGate
    class Pin(val id: PinId) : FileGate
    class Point(val episode: Int, val anchor: String) : FileGate
}
