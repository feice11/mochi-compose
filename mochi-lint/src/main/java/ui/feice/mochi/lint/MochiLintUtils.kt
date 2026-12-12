// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.lint

import com.android.tools.lint.client.api.JavaEvaluator
import com.intellij.psi.PsiClassOwner
import com.intellij.psi.PsiMethod
import org.jetbrains.uast.UCallExpression

internal const val MOCHI_PACKAGE = "ui.feice.mochi"
internal const val LINT_DOC_URL = "https://github.com/feice11/mochi-compose/blob/main/docs/guide/lint.md"

internal val CARD_FUNCTIONS = setOf("MochiListCard", "MochiListSection", "mochiListSection")
internal val ICON_FUNCTIONS = setOf("MochiLucideIcon", "MochiIonicon", "MochiIcon")

/** True when [method] is declared in `ui.feice.mochi` or one of its subpackages. */
internal fun JavaEvaluator.isMochiMethod(method: PsiMethod?): Boolean {
    if (method == null) return false
    val pkg = getPackage(method)?.qualifiedName
        ?: (method.containingFile as? PsiClassOwner)?.packageName
        ?: return false
    return pkg == MOCHI_PACKAGE || pkg.startsWith("$MOCHI_PACKAGE.")
}

/** Declared name of the function [this] calls; survives import aliases. */
internal fun UCallExpression.calleeName(): String? = resolve()?.name ?: methodName

/** Name of the Mochi function [call] resolves to, or null when it is not a Mochi call. */
internal fun JavaEvaluator.mochiCallName(call: UCallExpression): String? {
    val method = call.resolve() ?: return null
    return if (isMochiMethod(method)) method.name else null
}
