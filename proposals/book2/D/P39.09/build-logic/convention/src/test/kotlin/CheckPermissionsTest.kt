import java.io.File
import kotlin.test.*

class CheckPermissionsTest {
    private val artifact = File("fixtures/merged-release.xml")
    private val ledger = File("docs/book2/permissions.md")
    private val post = "android.permission.POST_NOTIFICATIONS"
    private val boot = "android.permission.RECEIVE_BOOT_COMPLETED"

    private fun compare(xml: String = artifact.readText(), rows: String = ledger.readText()) {
        val temp = kotlin.io.path.createTempDirectory("permissions").toFile()
        try {
            val merged = temp.resolve("AndroidManifest.xml").apply { writeText(xml) }
            val changes = temp.resolve("permissions.md").apply { writeText(rows) }
            checkPermissions(merged, changes)
        } finally {
            temp.deleteRecursively()
        }
    }

    private fun reject(reason: String, xml: String = artifact.readText(), rows: String = ledger.readText()) {
        val failure = assertFails { compare(xml, rows) }
        assertContains(assertNotNull(failure.message), reason)
    }

    private fun extra(name: String, tag: String = "uses-permission") =
        artifact.readText().replace("<application />", """<$tag android:name="$name" />""")

    @Test fun matchesBothPhaseRowsAndNamespaceAliases() {
        checkPermissions(artifact, ledger)
        compare(artifact.readText().replace("xmlns:android", "xmlns:a").replace("android:name", "a:name"))
    }

    @Test fun exactAlarmRequestsFailByNameEvenWithAnExtraLedgerRow() {
        for (suffix in listOf("SCHEDULE_EXACT_ALARM", "USE_EXACT_ALARM")) {
            val name = "android.permission.$suffix"
            for (tag in listOf("uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m")) {
                reject(name, extra(name, tag), ledger.readText() + "| $name | 39 | Example. | No |\n")
            }
        }
    }

    @Test fun neitherSdkSpellingCanHideARequest() {
        for (tag in listOf("uses-permission-sdk-23", "uses-permission-sdk-m")) {
            compare(artifact.readText().replace("<uses-permission ", "<$tag "))
        }
        reject("uses-permission-sdk-99", extra(post, "uses-permission-sdk-99"))
    }

    @Test fun forbiddenFamiliesAndUnexpectedRequestsFail() {
        for (suffix in listOf("USE_FULL_SCREEN_INTENT", "FOREGROUND_SERVICE", "FOREGROUND_SERVICE_MEDIA_PLAYBACK",
            "REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "READ_CONTACTS", "WRITE_CONTACTS", "ACCESS_FINE_LOCATION",
            "ACCESS_COARSE_LOCATION", "ACCESS_BACKGROUND_LOCATION", "RECORD_AUDIO", "CAMERA", "INTERNET")) {
            val name = "android.permission.$suffix"
            reject(name, extra(name))
        }
        reject("foregroundServiceType", artifact.readText().replace("<application />",
            """<application><service android:foregroundServiceType="mediaPlayback" /></application>"""))
    }

    @Test fun eachMissingSideAndIdenticalOmissionFail() {
        val xml = artifact.readLines().filterNot { boot in it }.joinToString("\n")
        val rows = ledger.readLines().filterNot { boot in it }.joinToString("\n")
        reject(boot, xml)
        reject(boot, rows = rows)
        reject(boot, xml, rows)
        reject(post, rows = ledger.readText().replace("Yes", "No"))
    }

    @Test fun duplicatedUnboundOrNestedRequestsCannotStandInForAnEntry() {
        reject(post, extra(post))
        reject(post, rows = ledger.readText() + ledger.readLines().first { post in it })
        reject("android:name", artifact.readText().replace("android:name", "name"))
        reject(post, artifact.readText().replace(
            "<application />", """<application><uses-permission android:name="$post" /></application>"""))
    }

    @Test fun aPhaseAndAPlayerReasonAreRequiredOnEachLine() {
        val rows = ledger.readText()
        reject(post, rows = rows.replaceFirst(" 39 ", " 38 "))
        val reason = rows.lines().first { post in it }.split('|')[3]
        reject(post, rows = rows.replace(reason, " "))
        reject("Malformed row", rows = rows + "extra\n")
    }
}
