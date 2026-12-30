package studio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.xml.sax.SAXParseException

internal class ReleaseManifestAuditTest {
    private val manifest =
        """
        <manifest xmlns:a="http://schemas.android.com/apk/res/android">
          <application a:allowBackup="false" a:fullBackupContent="false">
            <activity a:name=".Main" a:exported="true">
              <intent-filter>
                <action a:name="android.intent.action.MAIN"/>
                <category a:name="android.intent.category.LAUNCHER"/>
              </intent-filter>
            </activity>
          </application>
        </manifest>
        """.trimIndent()

    private fun issues(text: String): Set<ManifestIssue> =
        text.byteInputStream().use { ReleaseManifestAudit.inspect(it, mapOf("fullBackupContent" to "false")) }

    @Test
    fun namespaceAndBackupAttributesAreCheckedOnTheApplication() {
        assertTrue(issues(manifest).isEmpty())
        val changed = manifest.replace("a:fullBackupContent=\"false\"", "a:debuggable=\"true\" a:testOnly=\"true\"")
        assertEquals(setOf(ManifestIssue.BACKUP, ManifestIssue.DEBUGGABLE, ManifestIssue.TEST_ONLY), issues(changed))
    }

    /** Android gives the save of a newer app to no older one, unless the manifest asks for it. */
    @Test
    fun aSaveNeverComesBackToAnOlderApp() {
        val open = manifest.replace("a:allowBackup=\"false\"", "a:allowBackup=\"false\" a:restoreAnyVersion=\"true\"")
        assertEquals(setOf(ManifestIssue.BACKUP), issues(open))
        assertEquals(emptySet(), issues(open.replace("restoreAnyVersion=\"true\"", "restoreAnyVersion=\"false\"")))
    }

    @Test
    fun rejectsDoctypeBeforeResolvingDeclaredEntities() {
        val declaration = """<!DOCTYPE manifest [<!ENTITY value "false">]>"""
        val changed = manifest.replace("a:allowBackup=\"false\"", "a:allowBackup=\"&value;\"")
        assertThrows(SAXParseException::class.java) { issues(declaration + changed) }
    }

    @Test
    fun detectsVersionedNetworkPermissionAndAdditionalExport() {
        val permission = """<uses-permission-sdk-23 a:name="android.permission.INTERNET"/>"""
        val alias = """<activity-alias a:exported="true" a:name=".Alias"/>"""
        val changed =
            manifest
                .replace("<application", "$permission<application")
                .replace("</application>", "$alias</application>")
        assertEquals(setOf(ManifestIssue.NETWORK, ManifestIssue.EXPORTED), issues(changed))
    }

    @Test
    fun additionalLauncherActionsAndImplicitReceiverAreRejected() {
        val extra = """<action a:name="external"/>"""
        val changed = manifest.replace("</intent-filter>", "$extra</intent-filter>")
        assertEquals(setOf(ManifestIssue.EXPORTED, ManifestIssue.LAUNCHER), issues(changed))
        val receiver = "<receiver><intent-filter>$extra</intent-filter></receiver>"
        assertEquals(
            setOf(ManifestIssue.EXPORTED),
            issues(manifest.replace("</application>", "$receiver</application>")),
        )
    }
}
