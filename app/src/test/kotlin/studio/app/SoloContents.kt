package studio.app

import java.io.File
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

// AAPT omits ZIP directory entries. Inspect every member and bind the two runtime reads to this archive.
internal fun verifySoloContents(
    archive: File,
    selected: String,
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
        zip.getInputStream(zip.getEntry(catalog)).use { it.readBytes() } to
            zip.getInputStream(zip.getEntry(title)).use { it.readBytes() }
    }

private val episode = Regex("""[^/]+/e[0-9]+\.pack""")
