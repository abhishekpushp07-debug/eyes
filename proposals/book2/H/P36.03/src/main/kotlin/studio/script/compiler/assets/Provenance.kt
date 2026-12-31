package studio.script.compiler.assets

import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.time.LocalDate

/** Build-only. Supply parsed intake fields and the hash measured by the manifest. */
internal object Provenance {
    private val kinds = setOf("photographed", "illustrated", "generated", "stock", "composed")
    private val checksum = Regex("[0-9a-fA-F]{64}")
    private val required = setOf("source", "maker", "licence", "date", "input_sha256", "output_sha256")
    private val keys = required + setOf("tool", "model", "lock_sha256")

    enum class Issue {
        ASSET_PROVENANCE_MISSING,
        ASSET_PROVENANCE_INVALID,
        ASSET_CHECKSUM_MISMATCH,
    }

    data class Finding(val issue: Issue, val fatal: Boolean)

    fun check(
        measuredSha256: String,
        sidecar: Map<String, String>?,
        release: Boolean,
        expectedLock: String? = null,
    ): Finding? {
        if (sidecar == null) return Finding(Issue.ASSET_PROVENANCE_MISSING, release)
        if (!sidecar.keys.containsAll(required) || !keys.containsAll(sidecar.keys) ||
            sidecar.values.any { it.isBlank() } || sidecar["source"] !in kinds ||
            (sidecar["source"] == "generated" && ("tool" !in sidecar || "model" !in sidecar)) ||
            sidecar["lock_sha256"] != expectedLock ||
            (expectedLock != null && !checksum.matches(expectedLock)) ||
            !validDate(sidecar.getValue("date")) ||
            !checksum.matches(sidecar.getValue("input_sha256")) ||
            !checksum.matches(sidecar.getValue("output_sha256"))
        ) return Finding(Issue.ASSET_PROVENANCE_INVALID, true)
        if (!measuredSha256.equals(sidecar.getValue("output_sha256"), ignoreCase = true)) {
            return Finding(Issue.ASSET_CHECKSUM_MISMATCH, true)
        }
        return null
    }

    // Inspect decoded object keys directly. Ordinary text filters miss short names.
    fun forbiddenKey(decodedKeys: Sequence<String>): Boolean = decodedKeys.any { it in keys }

    // Compare the decoded TitlePack.assets column to the measured AssetManifest, before release.
    fun matchesPack(manifest: Sequence<Pair<String, String>>, assets: Map<String, String>): Boolean {
        val expected = mutableMapOf<String, String>()
        for ((path, digest) in manifest) {
            if (!path.startsWith("assets/") || !checksum.matches(digest)) return false
            val name = path.substringAfterLast('/')
            if (name.endsWith(".asset.toml", ignoreCase = true) ||
                name.equals("assets-ledger.csv", ignoreCase = true)
            ) return false
            val id = name.substringBeforeLast('.')
            if (id.isBlank() || id in keys) return false
            val previous = expected.putIfAbsent(id, digest)
            if (previous != null && previous != digest) return false
        }
        return expected == assets
    }

    private fun validDate(text: String): Boolean = try {
        text.length == 10 && LocalDate.parse(text).year in 1..9999
    } catch (_: java.time.format.DateTimeParseException) {
        false
    }

    private val asset = Regex("""assets/(img/e[1-9][0-9]*/[a-z0-9]+(?:[-_][a-z0-9]+)*+)\.webp""")

    fun isImagePath(path: String): Boolean = asset.matches(path)

    fun measure(stage: Path, image: String): Pair<Long, String> {
        require(isImagePath(image)) { "Invalid image path: $image" }
        return measureFile(stage.resolve(image))
    }

    fun depthMatches(stage: Path, companion: String, digest: String): Boolean {
        require(companion.endsWith(".depth.webp") && asset.matches(companion.removeSuffix(".depth.webp") + ".webp"))
        return try {
            val (size, measured) = measureFile(stage.resolve(companion))
            size > 0 && measured == digest
        } catch (_: NoSuchFileException) {
            false
        }
    }

    private fun measureFile(file: Path): Pair<Long, String> {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val bytes = Files.newInputStream(file).use { stream ->
            java.security.DigestInputStream(stream, digest).transferTo(java.io.OutputStream.nullOutputStream())
        }
        return bytes to java.util.HexFormat.of().formatHex(digest.digest())
    }

    // Only flat, double-quoted strings produced by the offline intake command.
    private fun decode(value: String): String? {
        val text = StringBuilder()
        var i = 0
        while (i < value.length) {
            val ch = value[i++]
            if (ch == '"' || ch < ' ' || ch == '\u007f') return null
            if (ch != '\\') {
                text.append(ch)
                continue
            }
            val code = value.getOrNull(i++) ?: return null
            if (code == 'u') {
                if (value.length - i < 4) return null
                val hex = value.substring(i, i + 4)
                if (!hex.matches(Regex("00[01][0-9a-f]"))) return null
                text.append(hex.toInt(16).toChar())
                i += 4
            } else {
                val index = "bfnrt\"\\".indexOf(code)
                text.append("\b\u000c\n\r\t\"\\".getOrNull(index) ?: return null)
            }
        }
        return text.toString()
    }

    // Null means absent. Bad input yields an invalid record even in development.
    fun read(stage: Path, image: String): Map<String, String>? {
        val stem = asset.matchEntire(image)?.groupValues?.get(1) ?: return emptyMap()
        if (stem.substringAfterLast('/') in keys) return emptyMap()
        val file = stage.resolve("provenance/$stem.asset.toml")
        val lines = try {
            Files.readAllLines(file)
        } catch (_: NoSuchFileException) {
            return null
        } catch (_: java.io.IOException) {
            return emptyMap()
        }
        val fields = mutableMapOf<String, String>()
        for (line in lines) {
            val key = line.substringBefore(" = \"", "")
            if (key in fields || key !in keys || !line.endsWith('"') || line.length < key.length + 5) return emptyMap()
            fields[key] = decode(line.substring(key.length + 4, line.length - 1)) ?: return emptyMap()
        }
        return fields
    }
}
