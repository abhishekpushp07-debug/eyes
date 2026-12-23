import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtPostfixExpression

// Loaded by detekt's isolated CLI via ServiceLoader, never on Gradle's runtime classpath.
class StudioRules : RuleSetProvider {
    override val ruleSetId = "studio"

    override fun instance(config: Config) = RuleSet(ruleSetId, listOf(FileLength(config), NonNullAssertion(config)))
}

private class FileLength(
    config: Config,
) : Rule(config) {
    override val issue = Issue("FileLength", Severity.Maintainability, "Keep files small.", Debt.TEN_MINS)

    override fun visitKtFile(file: KtFile) {
        val limit = valueOrDefault("maxLines", 300)
        val lines =
            file.text
                .removeSuffix("\n")
                .lineSequence()
                .count()
        if (lines > limit) {
            report(CodeSmell(issue, Entity.from(file), "File has $lines lines, maximum is $limit."))
        }
    }
}

private class NonNullAssertion(
    config: Config,
) : Rule(config) {
    override val issue = Issue("NonNullAssertion", Severity.Defect, "Handle the null case.", Debt.FIVE_MINS)

    override fun visitPostfixExpression(expression: KtPostfixExpression) {
        if (expression.operationToken == KtTokens.EXCLEXCL) {
            report(CodeSmell(issue, Entity.from(expression), "Handle null explicitly instead of using !!."))
        }
        super.visitPostfixExpression(expression)
    }
}
