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
        check(forbiddenSource(":apps:sample", "import studio.services.// wrapped\n core.pay.*;"))
        check(forbiddenSource(":apps", "import studio.services.core./* outside /* inside */ end */pay.Store"))
        check(!forbiddenSource(":apps", "/* $scratch */\n// $scratch"))
        check(!forbiddenSource(":apps", "val sample = \"$scratch\""))
        check(forbiddenSource(":surfaces", "import studio.`services`.play.pay.*"))
        check(!forbiddenSource(":apps", "import studio.services.core.payment.*"))
        check(forbiddenApi("fun intent(id: studio.ProductId)"))
        check(forbiddenApi("public fun send (Lstudio/services/core/pay/Offer;)V"))
        check(forbiddenApi("public fun send (Lstudio/services/play/pay/Receipt;)V"))
        check(!forbiddenApi("fun reveal(ordinal: Int)"))
        println("PayBoundaryTest 37 synthetic boundary checks passed")
    }
}
