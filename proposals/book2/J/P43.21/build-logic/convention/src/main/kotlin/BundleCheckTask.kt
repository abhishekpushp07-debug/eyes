import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

internal data class DeliveryCut(val name: String, val base: Boolean, val manifest: Map<String, String>)

/** Isolated archive check. The build supplies trusted cuts, the measured base download and its manifest reader. */
internal fun bundleCheck(
    archive: File,
    cuts: List<DeliveryCut>,
    arm64BaseBytes: Long,
    onDemand: (ByteArray) -> Boolean,
    forbidden: (String) -> Boolean,
) {
    require(arm64BaseBytes in 1..18_000_000) { "base download" }
    require(cuts.any { it.base } && cuts.count { !it.base } <= 100) { "pack count" }
    val names = mutableSetOf<String>()
    val expected = mutableMapOf<String, Pair<String, String>>()
    val modules = mutableSetOf("base")
    for ((name, base, manifest) in cuts) {
        require(name.matches(Regex("[a-z][a-z0-9_]*")) && name != "base" && names.add(name)) { name }
        require(manifest.isNotEmpty()) { name }
        val module = if (base) "base" else name
        modules.add(module)
        for ((path, hash) in manifest) {
            val entry = "$module/assets/$name/$path"
            require(expected.put(entry, name to hash) == null) { entry }
        }
    }
    val seen = mutableSetOf<String>()
    val declared = mutableSetOf<String>()
    val totals = mutableMapOf<String, Long>()
    val chunk = ByteArray(65536)
    ZipFile(archive).use { zip ->
        for (entry in zip.entries()) {
            val path = entry.name
            val parts = path.removeSuffix("/").split('/')
            require(seen.add(path) && '\\' !in path && parts.none { it in listOf("", ".", "..") }) { path }
            require(!forbidden(path)) { path }
            if (entry.isDirectory) continue
            val module = parts.first()
            require(module in modules) { path }
            if (path == "$module/manifest/AndroidManifest.xml") {
                require(entry.size in 1..1_000_000) { path }
                if (module != "base") {
                    val bytes = zip.getInputStream(entry).use { it.readNBytes(1_000_001) }
                    require(bytes.size <= 1_000_000 && onDemand(bytes)) { path }
                }
                declared.add(module)
                continue
            }
            val (unit, hash) = requireNotNull(expected.remove(path)) { path }
            val digest = MessageDigest.getInstance("SHA-256")
            var total = totals[unit] ?: 0L
            zip.getInputStream(entry).use { input ->
                while (true) {
                    val count = input.read(chunk)
                    if (count < 0) break
                    total += count
                    require(total <= 60_000_000L) { path }
                    digest.update(chunk, 0, count)
                }
            }
            totals[unit] = total
            require(digest.digest().toHexString() == hash) { path }
        }
    }
    require(expected.isEmpty()) { expected.keys.first() }
    require(modules == declared) { (modules - declared).first() }
}
