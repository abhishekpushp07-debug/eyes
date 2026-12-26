package studio.app

import java.io.File
import java.io.InputStream
import java.util.Properties
import java.util.zip.ZipFile

// AGP supplies the exact resource archive for this unit-test variant. Never pick a nearby build output.
internal fun Class<*>.unitResourceArchive(): File {
    val config = Properties()
    checkNotNull(getResourceAsStream("/com/android/tools/test_config.properties")).use { config.load(it) }
    val file = File(checkNotNull(config.getProperty("android_resource_apk")))
    check(file.isFile)
    return file
}

// AAPT omits ZIP directory entries. Inspect every member and bind each leaf to its mounted bytes.
internal fun verifySoloContents(
    archive: File,
    selected: String,
    mounted: (String) -> InputStream,
): Pair<ByteArray, ByteArray> =
    ZipFile(archive).use { zip ->
        val root = "assets/titles/"
        val catalog = root + "catalog"
        val prefix = "$root$selected/"
        val title = prefix + "title.pack"
        val names = mutableSetOf<String>()
        for (entry in zip.entries()) {
            val name = entry.name
            if (!name.startsWith(root)) continue
            check(names.add(name)) { "Duplicate entry in solo assets" }
            if (name == root || name == catalog || name == prefix) continue
            check(name.startsWith(prefix)) { "Unexpected title in solo archive" }
            val path = name.removePrefix(prefix).removeSuffix("/")
            check('\\' !in path && path.split('/').none { it.isEmpty() || it == "." || it == ".." })
        }
        check(catalog in names && title in names && prefix + "index.json" in names)
        check(names.any { it.startsWith(prefix) && episode.matches(it.removePrefix(prefix)) })
        var index: ByteArray? = null
        var pack: ByteArray? = null
        for (name in names) {
            val entry = zip.getEntry(name)
            if (entry.isDirectory) continue
            val live = mounted(name.removePrefix("assets/")).use { it.readBytes() }
            check(zip.getInputStream(entry).use { live.contentEquals(it.readBytes()) }) { "Solo asset mismatch" }
            when (name) {
                catalog -> index = live
                title -> pack = live
            }
        }
        checkNotNull(index) to checkNotNull(pack)
    }

private val episode = Regex("""[^/]+/e[0-9]{2,}\.pack""")
