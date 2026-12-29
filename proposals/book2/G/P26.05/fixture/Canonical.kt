package studio.script.model

import studio.script.model.ir.EpisodePack

internal object CanonicalJson {
    fun encode(serializer: Unit, pack: EpisodePack, size: Int): ByteArray {
        check(pack.header.contentHash.isEmpty() && size >= 1)
        return pack.encode()
    }
}
