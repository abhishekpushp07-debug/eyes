import org.gradle.api.GradleException
import org.junit.Assert.assertThrows
import org.junit.Test

class ReleaseTitleInventoryTest {
    private val inventory = ReleaseTitleInventory(setOf("demo"))
    private val root = "assets/titles/demo/"
    private val emptyHash = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"

    @Test
    fun duplicateZipNamesCannotOverwriteTheFirstRecord() {
        val path = "${root}assets/$emptyHash"
        inventory.scanContent(path, byteArrayOf())
        assertThrows(GradleException::class.java) { inventory.scanContent(path, byteArrayOf()) }
    }

    @Test
    fun emptyAssetMayArriveBeforeTheIndex() {
        inventory.scanContent("${root}assets/$emptyHash", byteArrayOf())
        inventory.scanContent("${root}index.json", index(emptyHash))
        inventory.verify()
    }

    @Test
    fun matchingBytesUnderTheWrongAssetNameDoNotPass() {
        val wrong = emptyHash.reversed()
        inventory.scanContent("${root}assets/$wrong", byteArrayOf())
        assertThrows(GradleException::class.java) {
            inventory.scanContent("${root}index.json", index(wrong))
            inventory.verify()
        }
    }

    @Test
    fun releaseFlagMatchesThePackKind() {
        val rootPath = "${root}title.pack"
        val episodePath = "${root}s1/e01.pack"
        val identity = mapOf("id" to "demo")
        val rootPack = mapOf("catalog" to identity, "manifest" to identity, "release" to true)
        val episodeHeader = mapOf("title" to "demo", "release" to true)
        checkPackDirectory(rootPath, rootPack)
        checkPackDirectory(episodePath, mapOf("header" to episodeHeader))

        assertThrows(GradleException::class.java) {
            checkPackDirectory(rootPath, rootPack + mapOf("release" to false, "header" to mapOf("release" to true)))
        }
        assertThrows(GradleException::class.java) {
            val developmentHeader = episodeHeader + ("release" to false)
            checkPackDirectory(episodePath, mapOf("release" to true, "header" to developmentHeader))
        }
    }

    private fun index(asset: String): ByteArray {
        val row = """{"path":"assets/$asset","sha256":"$emptyHash","size":0}"""
        return """{"files":[$row],"title":"demo"}""".encodeToByteArray()
    }
}
