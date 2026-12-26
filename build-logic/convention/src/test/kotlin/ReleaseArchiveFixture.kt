import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Index the actual compressed test bytes before a test changes the payload or its declaration. */
internal object ReleaseArchiveFixture {
    private const val PACK_VERSION = 1
    const val ROOT_PACK = "title.pack"
    const val FIRST_EPISODE = 1
    const val SECOND_EPISODE = 2
    const val EPISODE = "s1/e01.pack"
    const val DAYS = "catalog.days"
    const val EPOCH_DAY = 20_000

    fun writeArchive(
        file: File,
        entries: Map<String, ByteArray>,
    ) {
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    fun payloads(
        id: String,
        episode: String = EPISODE,
    ): Map<String, ByteArray> {
        val asset = "clean fixture".encodeToByteArray()
        val season = episode.substringBefore('/')
        val number = episode.substringAfter("/e").substringBefore('.').toInt()
        return mapOf(
            ROOT_PACK to rootPack(id),
            episode to episodePack(id, season, number),
            DAYS to days(EPOCH_DAY),
            assetPath(asset) to asset,
        )
    }

    fun archive(titles: Map<String, Map<String, ByteArray>>): Map<String, ByteArray> =
        buildMap {
            put(
                "catalog",
                titles.keys
                    .sorted()
                    .joinToString("\n", postfix = "\n")
                    .encodeToByteArray(),
            )
            for ((id, payload) in titles) {
                put("$id/index.json", index(id, inventory(payload)))
                for ((path, bytes) in payload) put("$id/$path", bytes)
            }
        }

    fun inventory(
        payload: Map<String, ByteArray>,
        daysSize: Int? = null,
    ): List<String> =
        payload.toSortedMap().map { (path, bytes) ->
            val size = if (path == DAYS) daysSize ?: bytes.size else bytes.size
            """{"path":"$path","sha256":"${sha256(bytes)}","size":$size}"""
        }

    fun index(
        id: String,
        files: List<String>,
    ): ByteArray =
        """{"engineApi":1,"files":[${files.joinToString(",")}],"title":"$id","version":1}""".encodeToByteArray()

    fun rootPack(
        manifest: String,
        catalog: String = manifest,
        release: Boolean = true,
    ): ByteArray = pack("""{"catalog":{"id":"$catalog"},"manifest":{"id":"$manifest"},"release":$release}""")

    fun episodePack(
        id: String,
        season: String = "s1",
        episode: Int = FIRST_EPISODE,
    ): ByteArray = pack("""{"header":{"episode":$episode,"release":true,"season":"$season","title":"$id"}}""")

    private fun pack(json: String): ByteArray =
        ByteArrayOutputStream()
            .apply {
                write("STPK".encodeToByteArray())
                write(PACK_VERSION)
                GZIPOutputStream(this).use { it.write(json.encodeToByteArray()) }
            }.toByteArray()

    fun days(vararg epochs: Int): ByteArray =
        ByteBuffer.allocate(epochs.size * Int.SIZE_BYTES).apply { epochs.forEach { putInt(it) } }.array()

    fun assetPath(bytes: ByteArray): String = "assets/${sha256(bytes)}"

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
}
