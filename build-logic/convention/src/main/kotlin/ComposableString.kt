import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtAnnotated
import org.jetbrains.kotlin.psi.KtAnnotatedExpression
import org.jetbrains.kotlin.psi.KtEscapeStringTemplateEntry
import org.jetbrains.kotlin.psi.KtLiteralStringTemplateEntry
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import org.jetbrains.kotlin.psi.psiUtil.parentsWithSelf

/** Count literal text only. Spaces in a template's Kotlin expression do not reach the player. */
internal class ComposableString(
    config: Config,
) : Rule(config) {
    override val issue =
        Issue(
            "ComposableString",
            Severity.Maintainability,
            "Use lexicon keys for UI copy in apps and surfaces.",
            Debt.FIVE_MINS,
        )

    override fun visitStringTemplateExpression(expression: KtStringTemplateExpression) {
        super.visitStringTemplateExpression(expression)
        if (!expression.containsSpace()) return
        val composable =
            expression.parentsWithSelf.any { owner ->
                when (owner) {
                    is KtNamedFunction -> owner.composable()
                    is KtAnnotatedExpression -> owner.composable()
                    is KtProperty -> owner.typeReference?.composable() == true
                    else -> false
                }
            }
        if (composable) {
            report(CodeSmell(issue, Entity.from(expression), "Resolve this label through the lexicon."))
        }
    }

    private fun KtStringTemplateExpression.containsSpace(): Boolean =
        entries.any { entry ->
            when (entry) {
                is KtLiteralStringTemplateEntry -> ' ' in entry.text
                is KtEscapeStringTemplateEntry -> ' ' in entry.unescapedValue
                else -> false
            }
        }

    private fun KtAnnotated.composable(): Boolean =
        annotationEntries.any { annotation ->
            val name = annotation.shortName?.asString() ?: return@any false
            val imported = annotation.containingKtFile.findImportByAlias(name)?.importedFqName
            (imported?.shortName()?.asString() ?: name) == "Composable"
        }
}
