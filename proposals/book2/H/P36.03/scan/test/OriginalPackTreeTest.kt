package studio.script.compiler.report

import org.junit.Test

class OriginalPackTreeTest {
    private val episode = """{"header":{"title":"demo","season":"s1","episode":2,"name":"sample","date":"29 Feb 2000","logline":""},"ops":[]}"""

    private fun scan(title: String, body: String = episode) = AssetsLedger.scanPackFields(
        mapOf("title.pack" to title.encodeToByteArray(), "s1/e02.pack" to body.encodeToByteArray()),
        setOf("s1/e02.pack"),
    ) { _, payload -> originalPackTree(payload) }.map { it.message }

    @Test fun aLaterCleanObjectCannotReplaceAnEarlierPrivateOne() {
        val hidden = """{"images":[{"meta":{"maker":"hidden"},"m\u0065ta":{}}]}"""
        check(scan(hidden) == listOf("Cannot verify title.pack"))
        check(scan(hidden.replace("0065", "0061")) == listOf("Private asset field in title.pack"))
        check(scan("""{"images":[{"meta":null,"meta":{}}]}""").size == 1)
        val repeated = episode.replace("\"date\"", """"date":"invalid","date"""")
        check(scan(hidden, repeated) == listOf("Cannot verify title.pack", "Cannot verify episode pack"))
    }

    @Test fun namesAreLocalToTheirOwnObjectAndStringValuesAreOpaque() {
        val clean = """{"images":[{"label":"},\"maker\":3"},{"label":"\uD83D\uDE00"}],"extra":[true,false,null,-2.5e+3]}"""
        check(scan(clean).isEmpty())
        check(scan(clean, episode.replace(":2,", ":2.0,")).size == 1)
        check(scan(clean, episode.replace(":2,", ":2147483648,")).size == 1)
    }

    @Test fun malformedDataFailsClosed() {
        for (value in listOf("01", "1e", "true false", "[1,]", """{"x":1,}""", """"\uD800"""", """"\x41"""",
            "[".repeat(150) + "]".repeat(150))) {
            check(scan("""{"v":$value}""") == listOf("Cannot verify title.pack"))
        }
        check(scan("""{"v":true}{}""").size == 1)
        val broken = "{\"v\":\"".encodeToByteArray() + 0xff.toByte() + "\"}".encodeToByteArray()
        check(runCatching { originalPackTree(broken) }.exceptionOrNull() is IllegalArgumentException)
    }
}
