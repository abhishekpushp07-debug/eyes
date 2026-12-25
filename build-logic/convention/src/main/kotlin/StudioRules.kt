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
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtPostfixExpression
import org.jetbrains.kotlin.psi.KtPrimaryConstructor
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPsiUtil
import org.jetbrains.kotlin.psi.KtSimpleNameExpression
import org.jetbrains.kotlin.psi.KtTypeParameter
import org.jetbrains.kotlin.psi.KtUserType
import org.jetbrains.kotlin.psi.psiUtil.parentsWithSelf
import org.jetbrains.kotlin.resolve.BindingContext
import org.jetbrains.kotlin.resolve.DescriptorUtils

// Loaded by detekt's isolated CLI via ServiceLoader, never on Gradle's runtime classpath.
class StudioRules : RuleSetProvider {
    override val ruleSetId = "studio"

    override fun instance(config: Config) =
        RuleSet(
            ruleSetId,
            listOf(
                FileLength(config),
                NonNullAssertion(config),
                PublicAny(config),
                InjectedDispatchers(config),
                MutableStableApi(config),
                TitleFileWalk(config),
                ComposableString(config),
                MotionLiteral(config),
                PressIndication(config),
            ),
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
        // A non-null generic bound (T : Any) still preserves the caller’s type.
        if (type.parent.parent is KtTypeParameter) return
        if (type.inPublicSignature()) {
            report(CodeSmell(issue, Entity.from(type), "Replace Any in this public signature with a domain type."))
        }
    }
}

// A public val/var on a private primary constructor is still a public property.
private fun KtElement.inPublicSignature(): Boolean {
    var constructorProperty = false
    for (owner in parentsWithSelf) {
        if (owner is KtDeclaration) {
            if (owner is KtParameter && owner.hasValOrVar()) constructorProperty = true
            if (owner is KtPrimaryConstructor && constructorProperty) continue
            if (owner.isHidden()) return false
        } else if (owner is KtExpression) {
            return false // Body, initializer or local use.
        }
    }
    return true
}

private fun KtDeclaration.isHidden(): Boolean =
    hasModifier(KtTokens.PRIVATE_KEYWORD) ||
        hasModifier(KtTokens.INTERNAL_KEYWORD) ||
        hasModifier(KtTokens.PROTECTED_KEYWORD)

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

private class MutableStableApi(
    config: Config,
) : Rule(config) {
    override val issue = Issue("MutableStableApi", Severity.Defect, "Preserve Compose stability.", Debt.TEN_MINS)
    private val packages = setOf("studio.kernel", "studio.script.model", "studio.engine.world", "studio.engine.query")
    private val mutableTypes = setOf("MutableList", "MutableMap", "MutableSet", "Array")

    override fun visitKtFile(file: KtFile) {
        if (file.packageFqName.asString() in packages) super.visitKtFile(file)
    }

    override fun visitParameter(parameter: KtParameter) {
        if (parameter.isMutable) checkProperty(parameter)
        super.visitParameter(parameter)
    }

    override fun visitProperty(property: KtProperty) {
        if (property.isVar) checkProperty(property)
        super.visitProperty(property)
    }

    private fun checkProperty(property: KtDeclaration) {
        if (property.inPublicSignature()) {
            report(CodeSmell(issue, Entity.from(property), "Use val for stable properties."))
        }
    }

    override fun visitUserType(type: KtUserType) {
        super.visitUserType(type)
        val name = type.referencedName ?: return
        val imported = type.containingKtFile.findImportByAlias(name)?.importedFqName
        val original = imported?.shortName()?.asString() ?: name
        if (original in mutableTypes && type.inPublicSignature()) {
            report(CodeSmell(issue, Entity.from(type), "Replace $original with an immutable type."))
        }
    }
}

private class TitleFileWalk(
    config: Config,
) : Rule(config) {
    override val issue = Issue("TitleFileWalk", Severity.Defect, "Keep file discovery in TitleWalker.", Debt.TEN_MINS)
    private val traversal = setOf("walk", "walkFileTree", "walkTopDown", "walkBottomUp")

    override fun visitSimpleNameExpression(expression: KtSimpleNameExpression) {
        super.visitSimpleNameExpression(expression)
        if (expression.getReferencedName() !in traversal) return
        val target = bindingContext[BindingContext.REFERENCE_TARGET, expression]
        if (target != null) {
            val name = DescriptorUtils.getFqName(target).asString()
            if (!name.startsWith("java.nio.file.Files.") && !name.startsWith("kotlin.io.")) return
        }
        report(CodeSmell(issue, Entity.from(expression), "Use TitleWalker.files(titleDir) for title files."))
    }
}

private class MotionLiteral(
    config: Config,
) : Rule(config) {
    override val issue = Issue("MotionLiteral", Severity.Defect, "Use shared motion tokens.", Debt.FIVE_MINS)

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val name = (expression.calleeExpression as? KtSimpleNameExpression)?.getReferencedName() ?: return
        val original =
            expression.containingKtFile
                .findImportByAlias(name)
                ?.importedFqName
                ?.shortName()
                ?.asString()
        when (original ?: name) {
            "spring", "tween" -> report(CodeSmell(issue, Entity.from(expression), "Use Studio.motion instead."))
        }
    }
}

/** A plain Compose click inherits the theme. An explicit indication can silently replace or discard it. */
private class PressIndication(
    config: Config,
) : Rule(config) {
    override val issue = Issue("PressIndication", Severity.Defect, "Keep the kit's touch feedback.", Debt.FIVE_MINS)

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val callee = expression.calleeExpression as? KtSimpleNameExpression ?: return
        val name = callee.originalName()
        if (name in providers) {
            val access = expression.parent as? KtDotQualifiedExpression ?: return
            checkProvider(access, access.receiverExpression)
            return
        }
        if (name !in targets) return
        val actual = expression.indicationArgument(name) ?: return
        val property = KtPsiUtil.deparenthesize(actual) as? KtDotQualifiedExpression
        if (property?.selectorExpression?.text == "current" && property.receiverExpression.isLocalIndication()) return
        report(CodeSmell(issue, Entity.from(actual), "Remove the override to inherit StudioTheme's indication."))
    }

    override fun visitBinaryExpression(expression: KtBinaryExpression) {
        super.visitBinaryExpression(expression)
        if (expression.operationReference.text in providers) checkProvider(expression, expression.left)
    }

    private fun checkProvider(
        expression: KtExpression,
        local: KtExpression?,
    ) {
        if (local?.isLocalIndication() == true) {
            report(CodeSmell(issue, Entity.from(expression), "Only StudioTheme sets LocalIndication."))
        }
    }

    private fun KtExpression.isLocalIndication(): Boolean {
        val current = KtPsiUtil.deparenthesize(this)
        val selector = (current as? KtDotQualifiedExpression)?.selectorExpression ?: current
        return (selector as? KtSimpleNameExpression)?.originalName() == "LocalIndication"
    }

    private fun KtCallExpression.indicationArgument(name: String): KtExpression? {
        val named = valueArguments.firstOrNull { it.getArgumentName()?.asName?.asString() == "indication" }
        if (named != null) return named.getArgumentExpression()
        val index = if (name == "selectable") SELECTION else CLICK
        val candidate = valueArguments.getOrNull(index)?.takeUnless { it.isNamed() }?.getArgumentExpression()
        val callee = calleeExpression ?: return null
        val call = bindingContext[BindingContext.CALL, callee]
        val resolved = call?.let { bindingContext[BindingContext.RESOLVED_CALL, it] }
        val parameter = resolved?.resultingDescriptor?.valueParameters?.getOrNull(index)
        return if (parameter == null) {
            candidate?.takeIf { it.text == "null" }
        } else {
            candidate?.takeIf { parameter.name.asString() == "indication" }
        }
    }

    private fun KtSimpleNameExpression.originalName(): String {
        val name = getReferencedName()
        return containingKtFile
            .findImportByAlias(name)
            ?.importedFqName
            ?.shortName()
            ?.asString() ?: name
    }

    private companion object {
        const val CLICK = 1
        const val SELECTION = 2
        val providers = setOf("provides", "providesDefault", "providesComputed")
        val targets = setOf("clickable", "combinedClickable", "selectable")
    }
}
