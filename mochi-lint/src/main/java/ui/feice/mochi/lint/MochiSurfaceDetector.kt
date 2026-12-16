// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.lint

import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiMethod
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.ULambdaExpression
import org.jetbrains.uast.UMethod
import org.jetbrains.uast.getParentOfType
import org.jetbrains.uast.visitor.AbstractUastVisitor

/** Shape and press feedback checks on Compose surfaces. */
class MochiSurfaceDetector :
    Detector(),
    SourceCodeScanner {
    override fun getApplicableMethodNames(): List<String> = listOf("RoundedCornerShape", "drawRoundRect", "clickable")

    override fun getApplicableConstructorTypes(): List<String> = listOf("androidx.compose.foundation.shape.RoundedCornerShape")

    override fun visitConstructor(context: JavaContext, node: UCallExpression, constructor: PsiMethod) {
        reportCorner(context, node)
    }

    override fun visitMethodCall(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        val pkg = context.evaluator.packageName(method)
        when (method.kotlinName()) {
            "RoundedCornerShape" -> if (!method.isConstructor && pkg == "androidx.compose.foundation.shape") reportCorner(context, node)

            "drawRoundRect" -> if (pkg == "androidx.compose.ui.graphics.drawscope" || pkg == "androidx.compose.ui.graphics") {
                reportCorner(context, node)
            }

            "clickable" -> if (pkg == "androidx.compose.foundation") checkPress(context, node, method)
        }
    }

    private fun reportCorner(context: JavaContext, node: UCallExpression) {
        if (context.uastFile?.packageName == "$MOCHI_PACKAGE.effect.shadow") return
        // At the declaration of a shared shape we cannot tell which surface, if any, uses it.
        if (node.getParentOfType<UMethod>() == null && node.getParentOfType<ULambdaExpression>() == null) return
        // Paths in an icon fallback describe a glyph rather than a control.
        var enclosing = node.uastParent
        while (enclosing != null && enclosing !is UMethod) {
            if (enclosing is UCallExpression && context.evaluator.mochiCallName(enclosing) == "MochiIcon") return
            enclosing = enclosing.uastParent
        }
        context.report(
            CIRCULAR_CORNER,
            node,
            context.getCallLocation(node, includeReceiver = false, includeArguments = false),
            "Use a continuous G2 corner with `MochiRoundedRectangle` or `MochiCapsule`",
        )
    }

    private fun checkPress(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        val arguments = context.evaluator.computeArgumentMapping(node, method)
        if (arguments.values.any { it.name == "indication" }) return
        if (arguments.any { (arg, parameter) -> parameter.name == "enabled" && arg.evaluate() == false }) return
        var feedback = false
        node.modifierChain().accept(
            object : AbstractUastVisitor() {
                override fun visitLambdaExpression(node: ULambdaExpression): Boolean = true

                override fun visitCallExpression(node: UCallExpression): Boolean {
                    if (context.evaluator.mochiCallName(node) in PRESS_FUNCTIONS) feedback = true
                    return feedback
                }
            },
        )
        if (feedback) return
        context.report(
            DEFAULT_CLICKABLE,
            node,
            context.getCallLocation(node, includeReceiver = false, includeArguments = false),
            "Set `indication = mochiPressIndication()` or provide press feedback with `mochiPressGlow`",
        )
    }

    companion object {
        private val PRESS_FUNCTIONS = setOf("mochiPressIndication", "mochiPressGlow")
        private val IMPLEMENTATION = Implementation(MochiSurfaceDetector::class.java, Scope.JAVA_FILE_SCOPE)

        @JvmField
        val CIRCULAR_CORNER: Issue = Issue.create(
            id = "MochiCircularCorner",
            briefDescription = "Circular arc corner on a Compose surface",
            explanation = """
                Use `MochiRoundedRectangle` for continuous corners and `MochiCapsule` for pills. Inside the library, \
                drawing code can use `drawG2RoundRect` or `drawG2Capsule`. Circles and shadow internals are exempt.

                圆角用 `MochiRoundedRectangle`，库内绘制用 `drawG2RoundRect` 或 `drawG2Capsule`。
                """,
            category = Category.USABILITY,
            priority = 4,
            severity = Severity.WARNING,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )

        @JvmField
        val DEFAULT_CLICKABLE: Issue = Issue.create(
            id = "MochiDefaultClickable",
            briefDescription = "Default clickable feedback",
            explanation = """
                Pass `mochiPressIndication()` to `clickable` for matching press feedback. A modifier chain with \
                `mochiPressGlow` already supplies the highlight.

                点击时用 `mochiPressIndication` 或 `mochiPressGlow` 提供按压反馈。
                """,
            category = Category.USABILITY,
            priority = 4,
            severity = Severity.WARNING,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )
    }
}
