package studio.engine.save

import studio.kernel.SaveFormat
import studio.kernel.TitleId

// Standalone envelope harness only. The payload is a synthetic title and a single claimed input.
public class SaveFile(public val titleId: TitleId, public val input: Int)

internal object Migrator {
    fun read(version: Int, text: String): SaveFile {
        require(version == SaveFormat.CURRENT)
        val parts = text.split('|')
        require(parts.size == 2)
        return SaveFile(checkNotNull(TitleId.of(parts[0]).getOrNull()), parts[1].toInt())
    }
}

internal fun fixture(text: String = "sample|1", version: Int = SaveFormat.CURRENT): ByteArray =
    SaveCodec.envelope(version, text.encodeToByteArray())

internal fun fixtureInput(file: SaveFile): Int = file.input
