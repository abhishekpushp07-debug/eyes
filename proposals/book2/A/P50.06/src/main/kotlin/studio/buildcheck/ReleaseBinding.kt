package studio.buildcheck

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.HexFormat
import java.util.zip.ZipFile

private const val mappingEntry = "BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map"

private fun digest(input: InputStream): String {
    val sha = MessageDigest.getInstance("SHA-256")
    DigestInputStream(input, sha).transferTo(OutputStream.nullOutputStream())
    return HexFormat.of().formatHex(sha.digest())
}

/** Run after releaseAudit, inside the same release variant's scoped classes task. */
fun checkReleaseInputs(roots: List<File>, bundle: File, packages: File, mapping: File, audit: File) {
    fun identity(): String {
        val apk = requireNotNull(packages.walkTopDown().filter { it.isFile && it.extension == "apk" }.singleOrNull()) {
            "Expected the single audited release APK"
        }
        val (bundleHash, apkHash, mappingHash) = listOf(bundle, apk, mapping).map { it.inputStream().use(::digest) }
        // Match the exact successful P25.10 record. A failed run can leave a report on disk.
        return """{"manifestFindings":0,"shrinkerFindings":0,"apkFindings":0,""" +
            """"bundleSha256":"$bundleHash","apkSha256":"$apkHash","mappingSha256":"$mappingHash"}""" + "\n"
    }

    val expected = identity()
    require(audit.readText() == expected) { "Release inputs differ from the successful audit" }
    ZipFile(bundle).use { archive ->
        val entry = requireNotNull(archive.entries().asSequence().singleOrNull { it.name == mappingEntry }) {
            "Expected one embedded R8 mapping"
        }
        require(archive.getInputStream(entry).use(::digest) == mapping.inputStream().use(::digest)) {
            "Bundle and release R8 mapping disagree"
        }
    }
    checkReleaseClasses(roots, mapping)
    require(identity() == expected && audit.readText() == expected) { "Release changed during class scan" }
}
