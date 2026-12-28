object PayBoundaryTest {
    @JvmStatic fun main(args: Array<String>) = with(CheckPayBoundaryTask) {
        val scratch = "import studio.services.core.pay.ProductId as Key"
        for (module in listOf(":kernel", ":engine", ":sim", ":apps:sample", ":surfaces:test")) {
            check(forbiddenEdge(module, ":services:core"))
            check(!forbiddenEdge(module, ":script:model"))
            check(forbiddenSource(module, scratch))
            check(forbiddenSource(module, "studio . services.play./* gap */pay.*"))
            check(!forbiddenSource(module, "import studio.engine.Intent"))
        }
        check(!forbiddenSource(":app", scratch))
        check(!forbiddenEdge(":ui:hub", ":services:core"))
        check(forbiddenApi("fun intent(id: studio.ProductId)"))
        check(!forbiddenApi("fun reveal(ordinal: Int)"))
        println("PayBoundaryTest 29 synthetic boundary checks passed")
    }
}
