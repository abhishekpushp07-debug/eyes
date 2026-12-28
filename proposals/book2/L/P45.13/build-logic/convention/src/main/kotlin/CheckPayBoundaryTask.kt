/** Pure predicates for the proposed build task. The :app host is separate from :apps:* story modules. */
object CheckPayBoundaryTask {
    private val restricted = setOf("kernel", "engine", "sim", "apps", "surfaces")
    private val payPackage = Regex("""\bstudio\.services\.(core|play)\.pay\b""")
    private val productType = Regex("""\b(Product|ProductId|ProductDetails|Entitlements?)\b""")

    private fun restricted(module: String) = module.removePrefix(":").substringBefore(':') in restricted

    fun forbiddenEdge(from: String, to: String) =
        restricted(from) && to.removePrefix(":").substringBefore(':') == "services"

    fun forbiddenSource(module: String, source: String): Boolean {
        if (!restricted(module)) return false
        val compact = source.replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "")
            .replace("`", "").replace(Regex("""\s*\.\s*"""), ".")
        return payPackage.containsMatchIn(compact)
    }

    fun forbiddenApi(dump: String) = payPackage.containsMatchIn(dump) ||
        productType.containsMatchIn(dump.replace('/', '.'))
}
