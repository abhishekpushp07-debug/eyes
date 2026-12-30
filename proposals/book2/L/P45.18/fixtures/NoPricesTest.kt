import java.io.File

object NoPricesTest {
    @JvmStatic fun main(args: Array<String>) {
        val root = File(args.single())
        val sources = root.walkTopDown().filter { it.extension == "kt" }.toList()
        check(sources.isNotEmpty())
        for (file in sources) CheckNoPricesTask.checkNoPrices(file.relativeTo(root).path, file.readText())

        val path = "lexicon/fixture.toml"
        val clean = "episode = 2\npass = \"store display\""
        CheckNoPricesTask.checkNoPrices(path, clean)
        CheckNoPricesTask.checkNoPrices(path, "status = \"PAUSED 3\"")
        val digit = '0'
        val arabicDigit = '\u0660'
        val space = '\u00a0'
        fun escaped(vararg codes: String) = codes.joinToString("") { "\\$it" }
        val literals = listOf(
            "₹$digit", "$digit€", "USD$space$digit", "${digit}inr",
            "£\u200e\u202f$digit", "$arabicDigit\tAED", "￥．$digit", "USD\u200f−$digit",
            "₹−\u202f$digit", "INR" + escaped("u2212", "u202F") + arabicDigit,
            escaped("u20AC", "u0031"), escaped("U0001D7CE", "u00A0") + "EUR",
            "U" + escaped("u0053D", "t") + digit, escaped("U0000FF04") + digit,
        )
        for (literal in literals) {
            val failure = runCatching {
                CheckNoPricesTask.checkNoPrices(path, "$clean\nextra = \"$literal\"")
            }.exceptionOrNull()
            check(failure is IllegalStateException && failure.message == "$path:3 contains a currency amount")
        }
        val cleanEscapes = listOf(
            "₹−\u202fitem $digit", "INR−\n$digit",
            "\\" + escaped("u20AC") + digit, escaped("UFFFFFFFF") + digit, "PAU" + escaped("u0053") + "ED $digit",
        )
        for (literal in cleanEscapes) CheckNoPricesTask.checkNoPrices(path, "line = \"$literal\"")
        val type = "CRC" + "32"
        val header = "import java.util.zip.$type\n"
        val call = "val bytes = $type().value"
        CheckNoPricesTask.checkNoPrices("Fixture.kt", header + call)
        val invalid = listOf(
            path to header + call,
            "Fixture.kt" to call,
            "Fixture.kt" to header + "val label = \"$call\"",
            "Fixture.kt" to header + "val label = \"\"\"\n$call\n\"\"\"",
            "Fixture.kt" to header + "$call // $type",
            "Fixture.kt" to "val label = \"" + escaped("u20B9", "uD835", "uDFCE") + "\"",
            "Fixture.kt" to header + "val label = \"$digit" + escaped("u20AC") + "\"",
        )
        for ((file, text) in invalid) {
            val failure = runCatching { CheckNoPricesTask.checkNoPrices(file, text) }.exceptionOrNull()
            check(failure is IllegalStateException)
        }
        val rejected = literals.size + invalid.size
        val accepted = 3 + cleanEscapes.size
        println("NoPricesTest passed: ${sources.size} source files, $accepted clean inputs, $rejected rejected inputs")
    }
}
