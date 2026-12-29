package studio.buildcheck

import java.io.DataInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.util.zip.CRC32
import java.util.zip.ZipFile

private val tools = setOf("studio/engine/query/RouteReport", "studio/script/cli/SaveRoute")

private fun checkName(internalName: String) {
    val owner = internalName.substringBefore('$').removeSuffix("Kt")
    require(owner !in tools) { "P35.14 developer class in release: $owner" }
}

// Read this_class without loading code, trusting a ZIP path or counting constant-pool references.
private fun className(bytes: ByteArray): String = DataInputStream(bytes.inputStream()).use { input ->
    require(input.readInt() == 0xcafebabe.toInt())
    input.skipNBytes(4)
    val size = input.readUnsignedShort()
    val text = arrayOfNulls<String>(size)
    val names = IntArray(size)
    var index = 1
    while (index < size) {
        when (input.readUnsignedByte()) {
            1 -> text[index] = input.readUTF()
            7 -> names[index] = input.readUnsignedShort()
            8, 16, 19, 20 -> input.skipNBytes(2)
            3, 4, 9, 10, 11, 12, 17, 18 -> input.skipNBytes(4)
            15 -> input.skipNBytes(3)
            5, 6 -> {
                input.skipNBytes(8)
                require(++index < size)
            }
            else -> throw IllegalArgumentException("Unknown class constant")
        }
        index++
    }
    input.skipNBytes(2)
    val name = requireNotNull(text[names[input.readUnsignedShort()]])
    require(name.isNotEmpty() && input.available() >= 10)
    name
}

// Standard single-header DEX. Follow class_defs -> type_ids -> string_ids, including non-primary DEX files.
private fun dexClasses(bytes: ByteArray, visit: (String) -> Unit): Int {
    val dex = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    require(bytes.size >= 112 && dex.getInt(32) == bytes.size && dex.getInt(36) == 112)
    require(dex.getInt(0) == 0x0a786564 && dex.getInt(40) == 0x12345678)
    val version = String(bytes, 4, 3, Charsets.US_ASCII)
    require(bytes[7] == 0.toByte() && version in setOf("035", "037", "038", "039", "040"))
    fun table(header: Int, width: Int): Int {
        val count = dex.getInt(header)
        val offset = dex.getInt(header + 4)
        require(offset >= 112 && offset % 4 == 0 && count in 1..(bytes.size - offset) / width)
        return offset
    }
    val strings = table(56, 4)
    val types = table(64, 4)
    val classes = table(96, 32)
    val count = dex.getInt(96)
    val data = dex.getInt(108)
    require(data >= classes + count * 32 && dex.getInt(104) == bytes.size - data)
    require(types >= strings + dex.getInt(56) * 4 && classes >= types + dex.getInt(64) * 4)
    repeat(count) { i ->
        val type = dex.getInt(classes + i * 32)
        require(type in 0 until dex.getInt(64))
        val string = dex.getInt(types + type * 4)
        require(string in 0 until dex.getInt(56))
        var start = dex.getInt(strings + string * 4)
        require(start in data until bytes.size)
        var chars = 0L
        var shift = 0
        do {
            require(shift <= 28)
            val digit = bytes[start++].toInt()
            chars = chars or ((digit.toLong() and 127) shl shift)
            shift += 7
        } while (digit < 0)
        var end = start
        while (bytes[end] != 0.toByte()) end++
        require(end - start in 3..65535)
        val encoded = ByteBuffer.allocate(end - start + 2).putShort((end - start).toShort())
        encoded.put(bytes, start, end - start)
        val value = DataInputStream(encoded.array().inputStream()).readUTF()
        require(chars == value.length.toLong() && value.startsWith('L') && value.endsWith(';'))
        visit(value.substring(1, value.lastIndex))
    }
    return count
}

// R8 records original -> surviving names, including classes whose original descriptor disappeared.
private fun mappedClasses(
    mapping: Path,
    targets: MutableSet<String>?,
    origins: MutableSet<String>,
): Set<String> {
    val studio = mutableSetOf<String>()
    Files.newBufferedReader(mapping).useLines { lines ->
        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith('#')) continue
            if (!line.endsWith(':') && raw.first().isWhitespace()) {
                // A qualified original method can survive under a different class after inlining.
                val member = line.substringBefore(" -> ").substringBefore('(').substringAfterLast(' ')
                if ('.' in member) checkName(member.substringBeforeLast('.').replace('.', '/'))
                continue
            }
            val source = line.substringBefore(" -> ")
            val target = line.substringAfter(" -> ", "").removeSuffix(":")
            require(line.endsWith(':') && source.isNotEmpty() && target.isNotEmpty())
            require(source.none { it.isWhitespace() } && target.none { it.isWhitespace() })
            checkName(source.replace('.', '/'))
            require(origins.add(source.replace('.', '/'))) { "Repeated mapping origin" }
            targets?.add(target.replace('.', '/'))
            if (source.startsWith("studio.")) studio.add(target.replace('.', '/'))
        }
    }
    require(studio.isNotEmpty()) { "No Studio classes in mapping" }
    return studio
}

/** Diagnostic scan only. Release callers also need the producer inventory and full mapping coverage. */
fun auditRouteClasses(archives: List<Path>, mapping: Path? = null): Int =
    scanRouteClasses(archives, mapping, complete = false)

private val nestedArchives = setOf("jar", "aar", "zip")

internal fun scanRouteClasses(archives: List<Path>, mapping: Path?, complete: Boolean): Int = try {
    require(archives.isNotEmpty())
    val targets = if (complete) mutableSetOf<String>() else null
    val origins = mutableSetOf<String>()
    val mapped = mapping?.let { mappedClasses(it, targets, origins) }
    val seen = mutableSetOf<Any>()
    val total = archives.sumOf { archive ->
        val key = Files.readAttributes(archive, BasicFileAttributes::class.java).fileKey()
        require(seen.add(key ?: archive.toRealPath())) { "Repeated archive" }
        val kind = archive.fileName.toString().substringAfterLast('.')
        require(kind in setOf("jar", "apk", "aab"))
        val android = kind != "jar"
        var matched = false
        var count = 0
        val paths = mutableSetOf<String>()
        ZipFile(archive.toFile()).use { zip ->
            for (entry in zip.entries()) {
                if (entry.isDirectory) continue
                val path = entry.name
                require(paths.add(path)) { "Duplicate archive entry" }
                require(!complete || path.substringAfterLast('.').lowercase() !in nestedArchives) {
                    "Flatten nested archives before inspection"
                }
                val dex = path.endsWith(".dex", ignoreCase = true)
                if (!dex && !path.endsWith(".class", ignoreCase = true)) continue
                require(entry.size in 1L..(if (dex) 128L else 16L) * 1024 * 1024)
                val bytes = zip.getInputStream(entry).use { it.readNBytes(entry.size.toInt() + 1) }
                require(bytes.size.toLong() == entry.size && CRC32().apply { update(bytes) }.value == entry.crc)
                if (dex) {
                    require(android && mapped != null) { "DEX requires an Android artifact and mapping" }
                    count += dexClasses(bytes) { name ->
                        checkName(name)
                        require(targets == null || name in targets) { "Unmapped DEX definition" }
                        if (name in mapped) matched = true
                    }
                } else {
                    val name = className(bytes)
                    checkName(name)
                    if (!android) origins.remove(name)
                    require(!android || targets == null || name in targets) { "Unmapped packaged class" }
                    require(path == "$name.class" || path.endsWith("/$name.class")) { "Class path mismatch" }
                    count++
                }
            }
        }
        if (android) {
            val bundle = kind == "aab"
            require((if (bundle) "base/dex/classes.dex" else "classes.dex") in paths)
            require((if (bundle) "base/manifest/AndroidManifest.xml" else "AndroidManifest.xml") in paths)
            require(matched) { "No mapped Studio class in packaged DEX" }
        }
        require(count > 0) { "No class definitions" }
        count
    }
    require(!complete || origins.isEmpty()) { "Mapping origin missing from program inputs" }
    total
} catch (failure: IOException) {
    throw IllegalArgumentException("Unreadable release input", failure)
} catch (failure: IndexOutOfBoundsException) {
    throw IllegalArgumentException("Malformed release class index", failure)
}

fun main(args: Array<String>) {
    val mapping = if (args.firstOrNull() == "--mapping") Path.of(requireNotNull(args.getOrNull(1))) else null
    val archives = args.drop(if (mapping == null) 0 else 2).map { Path.of(it) }
    val count = auditRouteClasses(archives, mapping)
    println("P35.14 diagnostic scan of $count definitions only. Release inventory unverified.")
}
