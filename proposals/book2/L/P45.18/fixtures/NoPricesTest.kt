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
        val space = '\u00a0'
        val literals = listOf(
            "₹$digit", "$digit€", "USD$space$digit", "${digit}inr",
            "£\u200e\u202f$digit", "\u0660\tAED", "￥．$digit", "USD\u200f−$digit",
        )
        for (literal in literals) {
            val failure = runCatching {
                CheckNoPricesTask.checkNoPrices(path, "$clean\nextra = \"$literal\"")
            }.exceptionOrNull()
            check(failure is IllegalStateException && failure.message == "$path:3 contains a currency amount")
        }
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
        )
        for ((file, text) in invalid) {
            val failure = runCatching { CheckNoPricesTask.checkNoPrices(file, text) }.exceptionOrNull()
            check(failure is IllegalStateException)
        }
        val rejected = literals.size + invalid.size
        println("NoPricesTest passed: ${sources.size} source files, 3 clean inputs, $rejected rejected inputs")
    }
}
