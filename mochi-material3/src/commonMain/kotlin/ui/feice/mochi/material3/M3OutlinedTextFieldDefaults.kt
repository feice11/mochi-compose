// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import ui.feice.mochi.theme.MochiTheme

/** [M3OutlinedTextField] 的默认形状与配色。尺寸令牌与 [M3TextFieldDefaults] 共用。 */
public object M3OutlinedTextFieldDefaults {
    /** 默认描边容器形状：四个 G2 连续圆角。 */
    public val Shape: Shape = M3OutlinedG2Shape

    /** 创建 outlined 输入框配色，未传入的颜色取自当前主题的 M3 同名角色。 */
    @Composable
    public fun colors(
        focusedText: Color = MochiTheme.colorScheme.onSurface,
        unfocusedText: Color = MochiTheme.colorScheme.onSurface,
        disabledText: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorText: Color = MochiTheme.colorScheme.onSurface,
        focusedContainer: Color = Color.Transparent,
        unfocusedContainer: Color = Color.Transparent,
        disabledContainer: Color = Color.Transparent,
        errorContainer: Color = Color.Transparent,
        cursor: Color = MochiTheme.colorScheme.primary,
        errorCursor: Color = MochiTheme.colorScheme.error,
        textSelectionColors: TextSelectionColors = TextSelectionColors(
            handleColor = MochiTheme.colorScheme.primary,
            backgroundColor = MochiTheme.colorScheme.primary.copy(alpha = 0.4f).compositeOver(MochiTheme.colorScheme.surface),
        ),
        focusedIndicator: Color = MochiTheme.colorScheme.primary,
        unfocusedIndicator: Color = MochiTheme.colorScheme.outline,
        disabledIndicator: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.12f).compositeOver(MochiTheme.colorScheme.surface),
        errorIndicator: Color = MochiTheme.colorScheme.error,
        focusedLabel: Color = MochiTheme.colorScheme.primary,
        unfocusedLabel: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledLabel: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorLabel: Color = MochiTheme.colorScheme.error,
        focusedLeadingIcon: Color = MochiTheme.colorScheme.onSurfaceVariant,
        unfocusedLeadingIcon: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledLeadingIcon: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorLeadingIcon: Color = MochiTheme.colorScheme.onSurfaceVariant,
        focusedTrailingIcon: Color = MochiTheme.colorScheme.onSurfaceVariant,
        unfocusedTrailingIcon: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledTrailingIcon: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorTrailingIcon: Color = MochiTheme.colorScheme.error,
        focusedPlaceholder: Color = MochiTheme.colorScheme.onSurfaceVariant,
        unfocusedPlaceholder: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledPlaceholder: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorPlaceholder: Color = MochiTheme.colorScheme.onSurfaceVariant,
        focusedSupporting: Color = MochiTheme.colorScheme.onSurfaceVariant,
        unfocusedSupporting: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledSupporting: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorSupporting: Color = MochiTheme.colorScheme.error,
        focusedPrefix: Color = MochiTheme.colorScheme.onSurfaceVariant,
        unfocusedPrefix: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledPrefix: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorPrefix: Color = MochiTheme.colorScheme.onSurfaceVariant,
        focusedSuffix: Color = MochiTheme.colorScheme.onSurfaceVariant,
        unfocusedSuffix: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledSuffix: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorSuffix: Color = MochiTheme.colorScheme.onSurfaceVariant,
    ): M3TextFieldColors = M3TextFieldColors(
        focusedText = focusedText,
        unfocusedText = unfocusedText,
        disabledText = disabledText,
        errorText = errorText,
        focusedContainer = focusedContainer,
        unfocusedContainer = unfocusedContainer,
        disabledContainer = disabledContainer,
        errorContainer = errorContainer,
        cursor = cursor,
        errorCursor = errorCursor,
        textSelectionColors = textSelectionColors,
        focusedIndicator = focusedIndicator,
        unfocusedIndicator = unfocusedIndicator,
        disabledIndicator = disabledIndicator,
        errorIndicator = errorIndicator,
        focusedLabel = focusedLabel,
        unfocusedLabel = unfocusedLabel,
        disabledLabel = disabledLabel,
        errorLabel = errorLabel,
        focusedLeadingIcon = focusedLeadingIcon,
        unfocusedLeadingIcon = unfocusedLeadingIcon,
        disabledLeadingIcon = disabledLeadingIcon,
        errorLeadingIcon = errorLeadingIcon,
        focusedTrailingIcon = focusedTrailingIcon,
        unfocusedTrailingIcon = unfocusedTrailingIcon,
        disabledTrailingIcon = disabledTrailingIcon,
        errorTrailingIcon = errorTrailingIcon,
        focusedPlaceholder = focusedPlaceholder,
        unfocusedPlaceholder = unfocusedPlaceholder,
        disabledPlaceholder = disabledPlaceholder,
        errorPlaceholder = errorPlaceholder,
        focusedSupporting = focusedSupporting,
        unfocusedSupporting = unfocusedSupporting,
        disabledSupporting = disabledSupporting,
        errorSupporting = errorSupporting,
        focusedPrefix = focusedPrefix,
        unfocusedPrefix = unfocusedPrefix,
        disabledPrefix = disabledPrefix,
        errorPrefix = errorPrefix,
        focusedSuffix = focusedSuffix,
        unfocusedSuffix = unfocusedSuffix,
        disabledSuffix = disabledSuffix,
        errorSuffix = errorSuffix,
    )
}
