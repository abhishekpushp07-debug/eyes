import java.io.File
import org.jetbrains.kotlin.cli.create
import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.psi.KtPsiFactory
import org.jetbrains.kotlin.psi.KtWhenExpression

// Harness only. Fail closed on a new consumer so changes to the scan boundary get reviewed.
@OptIn(org.jetbrains.kotlin.CoreEnvironmentDeprecation::class)
fun main(args: Array<String>) {
    val expected = mutableMapOf(
        "DeviceTierProbe.kt" to 2,
        "TierBuckets.kt" to 1,
        "MemoryBudget.kt" to 1,
        "AudioBudget.kt" to 1,
        "GovernorV2.kt" to 1,
    )
    val lifetime = Disposer.newDisposable()
    try {
        val env = KotlinCoreEnvironment.createForProduction(
            lifetime, CompilerConfiguration.create(), EnvironmentConfigFiles.JVM_CONFIG_FILES,
        )
        val parser = KtPsiFactory(env.project, false)
        for (path in File(args.single()).walkTopDown()) {
            if (path.extension != "kt" || "/src/main/" !in path.invariantSeparatorsPath) continue
            val source = path.readText()
            if (!source.contains("DeviceTier")) continue
            val file = parser.createFile(path.name, source)
            val switches = PsiTreeUtil.findChildrenOfType(file, KtWhenExpression::class.java)
            var count = 0
            for (expr in switches) {
                val usesTier = expr.entries.any { entry -> entry.conditions.any { "DeviceTier" in it.text } }
                if (usesTier || expr.subjectExpression != null) {
                    check(expr.entries.none { it.isElse }) { "Catch-all in $path at ${expr.textOffset}" }
                }
                if (usesTier) {
                    val cases = expr.entries.flatMap { it.conditions.toList() }.map { it.text }.toSet()
                    check(cases == setOf("DeviceTier.Lite", "DeviceTier.Floor", "DeviceTier.Mid", "DeviceTier.Reference")) {
                        "Review tier branches in $path"
                    }
                    count++
                }
            }
            check(expected.remove(path.name) == count) { "Review consumer $path ($count tier switches)" }
        }
        check(expected.isEmpty()) { "Missing tier files ${expected.keys}" }
        println("Reviewed six tier switches in five production files")
    } finally {
        Disposer.dispose(lifetime)
    }
}
