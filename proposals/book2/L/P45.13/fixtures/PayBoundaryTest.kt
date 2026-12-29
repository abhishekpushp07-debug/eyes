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
        val nested = "/* outer /* } \" */ still hidden */"
        val id = "studio.`services`.$nested core.`pay`.ProductId"
        val expr = "\${run { $id() }}"
        check(forbiddenSource(":apps", "import $id as Key"))
        check(forbiddenSource(":apps", "typealias Key = $id"))
        check(forbiddenSource(":engine", "val label = \"$expr\""))
        check(forbiddenSource(":sim", "val label = \"\"\"$expr\"\"\""))
        check(forbiddenSource(":surfaces", "val label = \"\${run { \"}\" + \"$expr\" }}\""))
        check(!forbiddenSource(":apps", "/* /* nested */ $scratch */\ntypealias Key = Int"))
        check(!forbiddenSource(":engine", "val label = \"\"\"$id\"\"\""))
        check(!forbiddenSource(":engine", "val label = \"\"\"$id\"\"\"\""))
        check(forbiddenSource(":engine", "val label = \"\"\"value\"\"\"\"\ntypealias Key = $id"))
        check(!forbiddenSource(":sim", "val label = \"\\\${studio.services.core.pay.ProductId()}\""))
        check(!forbiddenSource(":apps", "val label = \"\${run { $nested \"$scratch\" }}\""))
        check(forbiddenSource(":apps", "/* missing end /* still open */ $scratch"))
        check(forbiddenSource(":apps", "val label = \"unterminated"))
        check(forbiddenSource(":apps", "val label = \"\${run { 1 }"))
        check(forbiddenApi("fun intent(id: studio.ProductId)"))
        check(forbiddenApi("public fun send (Lstudio/services/core/pay/Offer;)V"))
        check(forbiddenApi("public fun send (ILstudio/services/core/pay/Offer;)V"))
        check(forbiddenApi("public fun send (Lstudio/services/play/pay/Receipt;)V"))
        check(!forbiddenApi("fun reveal(ordinal: Int)"))
        check(forbiddenApi("public fun send ([Lstudio/services/core/pay/Offer;)V"))
        check(!forbiddenApi("public fun send (Lstudio/services/core/payment/Offer;)V"))
        println("PayBoundaryTest 54 synthetic boundary checks passed")
    }
}
