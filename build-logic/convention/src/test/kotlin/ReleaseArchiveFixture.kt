import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Index the actual compressed test bytes before a test changes the payload or its declaration. */
internal object ReleaseArchiveFixture {
    private const val PACK_MAGIC = "STPK"
    private const val PACK_VERSION = 1
    private const val INVALID_VERSION: Byte = 0
    private const val NONZERO_BYTE: Byte = 1
    private const val GZIP_MTIME_OFFSET = 4
    private const val GZIP_TRAILER_SIZE = 8
    const val ROOT_PACK = "title.pack"
    const val FIRST_EPISODE = 1
    const val SECOND_EPISODE = 2
    const val EPISODE = "s1/e01.pack"
    const val DAYS = "catalog.days"
    const val EPOCH_DAY = 20_000

    fun writeArchive(
        file: File,
        entries: Map<String, ByteArray>,
        open: Boolean = true,
    ) {
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(if (open && digest.matches(name)) stored(name, bytes) else ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    private val digest = Regex(""".*/assets/[0-9a-f]{64}""")

    private fun stored(
        name: String,
        bytes: ByteArray,
    ) = ZipEntry(name).apply {
        method = ZipEntry.STORED
        size = bytes.size.toLong()
        crc = CRC32().apply { update(bytes) }.value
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

    fun invalidIndexes(
        id: String,
        files: List<String>,
    ): List<ByteArray> {
        val other = if (id == "harbour") "island" else "harbour"
        val original = index(id, files).decodeToString()
        val repeated = files.map { """{"note":{"title":"$id"},${it.removePrefix("{")}""" }
        val nested = index(id, repeated)
        val missing = nested.decodeToString().replace(",\"title\":\"$id\",\"version\":", ",\"version\":")
        return listOf(
            index(other, files),
            index("extra", files),
            "{bad-index".encodeToByteArray(),
            original.replace("\"title\":", "\"title\":\"$other\",\"title\":").encodeToByteArray(),
            nested,
            missing.encodeToByteArray(),
        )
    }

    fun duplicateIds(): List<Pair<String, ByteArray>> {
        val id = """{"id":"harbour","id":"island"}"""
        val validId = """{"id":"island"}"""
        val manifest = pack("""{"catalog":$validId,"manifest":$id,"release":true}""")
        val catalog = pack("""{"catalog":$id,"manifest":$validId,"release":true}""")
        val header = """{"episode":1,"release":true,"season":"s1","title":"harbour","tit\u006ce":"island"}"""
        val episode = pack("""{"header":$header}""")
        return listOf(ROOT_PACK to manifest, ROOT_PACK to catalog, EPISODE to episode)
    }

    fun quotedEpisode(): ByteArray {
        val header = """{"episode":1,"release":true,"season":"s1","title":"island"}"""
        val body = """[{"text":"दोपहर 12:30 \"title\":\"harbour\" \\"},{"text":"🙂"}]"""
        return pack("""{"body":$body,"header":$header}""")
    }

    fun invalidCatalogs() =
        listOf(
            "island\n",
            "island\nisland\n",
            "island\nextra\n",
            "island\nharbour\n",
            "harbour\nisland/extra\n",
        )

    fun unexpectedEntries(valid: Map<String, ByteArray>) =
        listOf(
            "mini/label" to "clean".encodeToByteArray(),
            "extra/label" to "clean".encodeToByteArray(),
            "extra/index.json" to index("extra", inventory(payloads("extra"))),
            "harbour/copy/index.json" to valid.getValue("harbour/index.json"),
            "island/copy/index.json" to valid.getValue("island/index.json"),
            "catalog.json" to "harbour\n".encodeToByteArray(),
        )

    fun invalidEnvelopes(pack: ByteArray): Map<String, ByteArray> {
        val version = PACK_MAGIC.length
        val mtime = version + Byte.SIZE_BYTES + GZIP_MTIME_OFFSET
        val trailer = pack.size - GZIP_TRAILER_SIZE
        val length = pack.size - Int.SIZE_BYTES
        return mapOf(
            "version zero" to pack.copyOf().apply { this[version] = INVALID_VERSION },
            "future version" to pack.copyOf().apply { this[version] = PACK_VERSION.inc().toByte() },
            "appended pack" to pack + pack,
            "second gzip member" to pack + pack.copyOfRange(version + Byte.SIZE_BYTES, pack.size),
            "trailing byte" to pack + NONZERO_BYTE,
            "duplicate trailer" to pack + pack.copyOfRange(trailer, pack.size),
            "nonzero mtime" to pack.copyOf().apply { this[mtime] = NONZERO_BYTE },
            "wrong CRC" to pack.copyOf().apply { this[trailer] = this[trailer].inc() },
            "wrong length" to pack.copyOf().apply { this[length] = this[length].inc() },
            "truncated body" to pack.copyOf(trailer - Byte.SIZE_BYTES) +
                pack.copyOfRange(trailer, pack.size),
        )
    }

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
                write(PACK_MAGIC.encodeToByteArray())
                write(PACK_VERSION)
                GZIPOutputStream(this).use { it.write(json.encodeToByteArray()) }
            }.toByteArray()

    fun days(vararg epochs: Int): ByteArray =
        ByteBuffer.allocate(epochs.size * Int.SIZE_BYTES).apply { epochs.forEach { putInt(it) } }.array()

    fun assetPath(bytes: ByteArray): String = "assets/${sha256(bytes)}"

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
}
