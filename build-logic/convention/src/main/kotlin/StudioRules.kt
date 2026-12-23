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
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtPostfixExpression
import org.jetbrains.kotlin.psi.KtSimpleNameExpression
import org.jetbrains.kotlin.psi.KtUserType
import org.jetbrains.kotlin.psi.psiUtil.parents

// Loaded by detekt's isolated CLI via ServiceLoader, never on Gradle's runtime classpath.
class StudioRules : RuleSetProvider {
    override val ruleSetId = "studio"

    override fun instance(config: Config) =
        RuleSet(
            ruleSetId,
            listOf(FileLength(config), NonNullAssertion(config), PublicAny(config), InjectedDispatchers(config)),
        )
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

private class PublicAny(
    config: Config,
) : Rule(config) {
    override val issue = Issue("PublicAny", Severity.Maintainability, "Use a specific public type.", Debt.TEN_MINS)
    private val pattern = Regex(valueOrDefault("typePattern", "^Any$"))

    override fun visitUserType(type: KtUserType) {
        super.visitUserType(type)
        if (!pattern.matches(type.referencedName.orEmpty())) return
        for (owner in type.parents) {
            when (owner) {
                is KtDeclaration -> if (owner.isHidden()) return
                is KtExpression -> return // Body, initializer or local use, outside the signature.
            }
        }
        report(CodeSmell(issue, Entity.from(type), "Replace Any in this public signature with a domain type."))
    }

    private fun KtDeclaration.isHidden(): Boolean =
        hasModifier(KtTokens.PRIVATE_KEYWORD) ||
            hasModifier(KtTokens.INTERNAL_KEYWORD) ||
            hasModifier(KtTokens.PROTECTED_KEYWORD)
}

private class InjectedDispatchers(
    config: Config,
) : Rule(config) {
    override val issue = Issue("InjectedDispatchers", Severity.Defect, "Inject execution contexts.", Debt.TEN_MINS)

    // Imports are references too, so aliases and member imports cannot bypass this check.
    override fun visitSimpleNameExpression(expression: KtSimpleNameExpression) {
        super.visitSimpleNameExpression(expression)
        val reason =
            when (expression.getReferencedName()) {
                "Dispatchers" -> "Use the injected AppDispatchers."
                "runBlocking" -> "Suspend instead of blocking the caller."
                else -> return
            }
        report(CodeSmell(issue, Entity.from(expression), reason))
    }
}
