import ReleaseArchiveFixture.FIRST_EPISODE
import org.gradle.api.GradleException
import org.junit.Assert.assertThrows
import org.junit.Test

private const val LONGEST_SEASON_ID = 48

class ReleaseTitleInventoryTest {
    private val inventory = ReleaseTitleInventory(setOf("demo"))
    private val root = "assets/titles/demo/"
    private val episodeHeader =
        mapOf("title" to "demo", "season" to "s1", "episode" to FIRST_EPISODE, "release" to true)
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

    @Test
    fun releaseEpisodesRejectDevelopmentMediaEvenAfterAValidReference() {
        val path = "${root}s1/e01.pack"
        val image = mapOf("id" to "photo", "kind" to "image", "placeholder" to false, "hash" to emptyHash)

        fun inspect(refs: Any?) {
            checkPackDirectory(path, mapOf("header" to (episodeHeader + ("assetRefs" to refs))))
        }

        inspect(listOf(image, image + ("brief" to null)))
        val invalid =
            listOf(
                image + ("brief" to "Private"),
                image + mapOf("placeholder" to true, "hash" to null),
                image + ("placeholder" to true),
                image + ("placeholder" to "false"),
                image - "placeholder",
                image + ("hash" to null),
                image + ("hash" to false),
                image - "hash",
                null,
            )
        for (ref in invalid) {
            assertThrows(GradleException::class.java) { inspect(listOf(image, ref)) }
        }
        assertThrows(GradleException::class.java) { inspect(image) }
        assertThrows(GradleException::class.java) { inspect(null) }
    }

    @Test
    fun episodeCoordinatesRequireAStringSeasonAndAnIntEpisode() {
        val path = "${root}s1/e01.pack"
        checkPackDirectory(path, mapOf("header" to episodeHeader))

        val invalidFields =
            listOf(
                "season" to listOf(null, FIRST_EPISODE, FIRST_EPISODE.toDouble(), true),
                "episode" to listOf(null, "1", FIRST_EPISODE.toDouble(), true),
            )
        for ((field, values) in invalidFields) {
            for (value in values) {
                val invalidHeader = if (value == null) episodeHeader - field else episodeHeader + (field to value)
                assertThrows("$field=$value", GradleException::class.java) {
                    checkPackDirectory(path, mapOf("header" to invalidHeader))
                }
            }
        }
    }

    @Test
    fun episodePackSeasonIdMayContainAtMost48Characters() {
        val season = "s".repeat(LONGEST_SEASON_ID)
        val header = episodeHeader + ("season" to season)
        checkPackDirectory("$root$season/e01.pack", mapOf("header" to header))

        val oversizedSeason = "${season}s"
        val oversizedHeader = header + ("season" to oversizedSeason)
        assertThrows(GradleException::class.java) {
            checkPackDirectory("$root$oversizedSeason/e01.pack", mapOf("header" to oversizedHeader))
        }
    }

    private fun index(asset: String): ByteArray {
        val row = """{"path":"assets/$asset","sha256":"$emptyHash","size":0}"""
        return """{"files":[$row],"title":"demo"}""".encodeToByteArray()
    }
}
