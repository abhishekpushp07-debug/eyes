import java.nio.file.Files
import java.nio.file.Path

/** Conservative source check for checkNoIdentifiers. Supply all module source roots, including tests. */
object CheckNoIdentifiersTask {
    private val unicode = Regex("""\\u+([0-9a-fA-F]{4})""")
    private val forbidden = Regex(
        """\b(?:ANDROID_ID|android_id|SERIAL|getSerial|(?:get)?(?:DeviceId|Imei|Meid|SubscriberId|SimSerialNumber)|""" +
            """deviceId|imei|meid|subscriberId|simSerialNumber|(?:get)?(?:Line1Number|MacAddress)|line1Number|""" +
            """macAddress|AdvertisingId(?:Client|Manager|Provider)?|getAdvertisingIdInfo|advertisingId|""" +
            """AdId(?:Manager)?|getAdId|adId|AppSet(?:Id(?:Client|Info)?)?|getAppSetIdInfo|AccountManager|""" +
            """getAccounts(?:ByType(?:AndFeatures)?|ByTypeForPackage|ByTypeAsUser|AsUser)?|""" +
            """GoogleSignInAccount|(?:get)?AccountId|accountId|getPlayerId|playerId)\b"""
    )

    fun checkNoIdentifiers(path: Path) {
        val source = unicode.replace(Files.readString(path)) { it.groupValues[1].toInt(16).toChar().toString() }
        val match = forbidden.find(source) ?: return
        val line = source.take(match.range.first).count { it == '\n' } + 1
        error("$path:$line contains a restricted identifier API")
    }

    @JvmStatic fun main(roots: Array<String>) {
        require(roots.isNotEmpty())
        var count = 0
        val extensions = setOf("kt", "java", "kts", "groovy", "gradle")
        for (root in roots) {
            val before = count
            Files.walk(Path.of(root)).use { files ->
                files.forEach { path ->
                    check(!Files.isSymbolicLink(path)) { "Unresolved source link: $path" }
                    if (Files.isRegularFile(path) && path.fileName.toString().substringAfterLast('.') in extensions) {
                        checkNoIdentifiers(path)
                        count++
                    }
                }
            }
            check(count > before) { "No sources: $root" }
        }
        println("checkNoIdentifiers passed for $count source files")
    }
}
