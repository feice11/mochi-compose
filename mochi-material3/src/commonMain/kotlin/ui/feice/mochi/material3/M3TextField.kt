// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import ui.feice.mochi.material3.parts.M3ColorSpring
import ui.feice.mochi.material3.parts.M3StandardEasing
import ui.feice.mochi.material3.parts.M3TextFieldDecoration
import ui.feice.mochi.material3.parts.m3ReduceMotion
import ui.feice.mochi.material3.parts.rememberM3FieldShake
import ui.feice.mochi.material3.parts.rememberM3TransformationPulse
import ui.feice.mochi.theme.MochiTheme

/**
 * Material 3 填充式输入框。标签在聚焦或有内容时收起；聚焦时底部指示线从触点向两侧生长；
 * [isError] 首次变为 `true` 时输入框抖动一次并轻震。
 *
 * @param value 当前文字。
 * @param onValueChange 文字变化回调。
 * @param modifier 修饰符。
 * @param enabled 是否可编辑。
 * @param readOnly 是否只读（可聚焦、可选中，不可编辑）。
 * @param textStyle 输入文字的样式，标签与占位沿用同一样式。
 * @param label 标签槽位，通常是一行 `Text`。
 * @param placeholder 占位槽位，标签收起且内容为空时显示。
 * @param leadingIcon 首部图标槽位。
 * @param trailingIcon 尾部图标槽位，出错时按错误色着色。
 * @param prefix 输入文字前的前缀槽位。
 * @param suffix 输入文字后的后缀槽位。
 * @param supportingText 容器下方的说明文案槽位，出错时按错误色着色。
 * @param isError 是否处于错误状态。
 * @param visualTransformation 文字的视觉变换，例如密码。切换变换时已输入的文字模糊过渡（光标不受影响）。
 * @param keyboardOptions 键盘选项。
 * @param keyboardActions 键盘动作。
 * @param singleLine 是否单行。
 * @param maxLines 最多行数。
 * @param minLines 最少行数。
 * @param interactionSource 交互源。
 * @param shape 容器形状，默认上沿 G2 圆角、下沿直角。
 * @param colors 配色，见 [M3TextFieldDefaults.colors]。
 * @param shakeTrigger 这个值变化时输入框抖动一次，默认跟随 [isError]。
 */
@Composable
public fun M3TextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = MochiTheme.textStyles.bodyLarge,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    shape: Shape = M3TextFieldDefaults.Shape,
    colors: M3TextFieldColors = M3TextFieldDefaults.colors(),
    shakeTrigger: Any? = isError,
) {
    val shake = rememberM3FieldShake(shakeTrigger)
    val shaking by remember { derivedStateOf { shake.value != 0f } }
    val focused by interactionSource.collectIsFocusedAsState()
    val textColor by animateColorAsState(colors.textColor(enabled, isError, focused), M3ColorSpring, label = "text")
    // 视觉变换切换（如密码显隐）时，已输入的文字模糊过渡；光标绘制经实测不受这层模糊影响
    val textPulse = rememberM3TransformationPulse(visualTransformation::class)
    CompositionLocalProvider(LocalTextSelectionColors provides colors.textSelectionColors) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.defaultMinSize(minWidth = M3TextFieldDefaults.MinWidth),
            enabled = enabled,
            readOnly = readOnly,
            textStyle = textStyle.merge(TextStyle(color = textColor)),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = singleLine,
            maxLines = maxLines,
            minLines = minLines,
            visualTransformation = visualTransformation,
            interactionSource = interactionSource,
            cursorBrush = SolidColor(colors.cursorColor(isError)),
            decorationBox = { inner ->
                M3TextFieldDecoration(
                    outlined = false,
                    enabled = enabled,
                    isError = isError,
                    hasText = value.isNotEmpty(),
                    interactionSource = interactionSource,
                    colors = colors,
                    shape = shape,
                    hoverIndicatorColor = MochiTheme.colorScheme.onSurface,
                    contentTextStyle = textStyle,
                    supportingTextStyle = MochiTheme.textStyles.bodySmall,
                    modifier = if (shaking) Modifier.graphicsLayer { translationX = shake.value.dp.toPx() } else Modifier,
                    innerTextField = inner,
                    textPulse = textPulse,
                    label = label,
                    placeholder = placeholder,
                    leading = leadingIcon,
                    trailing = trailingIcon,
                    prefix = prefix,
                    suffix = suffix,
                    supportingText = supportingText,
                )
            },
        )
    }
}

/**
 * 使用 [TextFieldState] 的 [M3TextField]，状态自带选区与编辑历史，适合需要编程控制光标与选区的场景。
 *
 * @param state 输入框状态。
 * @param modifier 修饰符。
 * @param enabled 是否可编辑。
 * @param readOnly 是否只读（可聚焦、可选中，不可编辑）。
 * @param textStyle 输入文字的样式，标签与占位沿用同一样式。
 * @param label 标签槽位，通常是一行 `Text`。
 * @param placeholder 占位槽位，标签收起且内容为空时显示。
 * @param leadingIcon 首部图标槽位。
 * @param trailingIcon 尾部图标槽位，出错时按错误色着色。
 * @param prefix 输入文字前的前缀槽位。
 * @param suffix 输入文字后的后缀槽位。
 * @param supportingText 容器下方的说明文案槽位，出错时按错误色着色。
 * @param isError 是否处于错误状态。
 * @param inputTransformation 输入变换，例如强制大写。
 * @param outputTransformation 输出变换，例如密码掩码。切换变换时已输入的文字模糊过渡（光标不受影响）。
 * @param keyboardOptions 键盘选项。
 * @param onKeyboardAction 键盘动作。
 * @param lineLimits 行数限制。
 * @param interactionSource 交互源。
 * @param shape 容器形状，默认上沿 G2 圆角、下沿直角。
 * @param colors 配色，见 [M3TextFieldDefaults.colors]。
 * @param shakeTrigger 这个值变化时输入框抖动一次，默认跟随 [isError]。
 */
@Composable
public fun M3TextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = MochiTheme.textStyles.bodyLarge,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    shape: Shape = M3TextFieldDefaults.Shape,
    colors: M3TextFieldColors = M3TextFieldDefaults.colors(),
    shakeTrigger: Any? = isError,
) {
    val shake = rememberM3FieldShake(shakeTrigger)
    val shaking by remember { derivedStateOf { shake.value != 0f } }
    val focused by interactionSource.collectIsFocusedAsState()
    val textColor by animateColorAsState(colors.textColor(enabled, isError, focused), M3ColorSpring, label = "text")
    // 视觉变换切换（如密码显隐）时，已输入的文字模糊过渡；光标绘制经实测不受这层模糊影响
    val textPulse = rememberM3TransformationPulse(if (outputTransformation == null) null else outputTransformation::class)
    CompositionLocalProvider(LocalTextSelectionColors provides colors.textSelectionColors) {
        BasicTextField(
            state = state,
            modifier = modifier.defaultMinSize(minWidth = M3TextFieldDefaults.MinWidth),
            enabled = enabled,
            readOnly = readOnly,
            inputTransformation = inputTransformation,
            textStyle = textStyle.merge(TextStyle(color = textColor)),
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            lineLimits = lineLimits,
            interactionSource = interactionSource,
            cursorBrush = SolidColor(colors.cursorColor(isError)),
            outputTransformation = outputTransformation,
            decorator = TextFieldDecorator { inner ->
                M3TextFieldDecoration(
                    outlined = false,
                    enabled = enabled,
                    isError = isError,
                    hasText = state.text.isNotEmpty(),
                    interactionSource = interactionSource,
                    colors = colors,
                    shape = shape,
                    hoverIndicatorColor = MochiTheme.colorScheme.onSurface,
                    contentTextStyle = textStyle,
                    supportingTextStyle = MochiTheme.textStyles.bodySmall,
                    modifier = if (shaking) Modifier.graphicsLayer { translationX = shake.value.dp.toPx() } else Modifier,
                    innerTextField = inner,
                    textPulse = textPulse,
                    label = label,
                    placeholder = placeholder,
                    leading = leadingIcon,
                    trailing = trailingIcon,
                    prefix = prefix,
                    suffix = suffix,
                    supportingText = supportingText,
                )
            },
        )
    }
}

/**
 * Material 3 描边式输入框。标签收起时骑在上沿描边上（描边开出缺口）；聚焦时描边加粗变色；
 * [isError] 首次变为 `true` 时输入框抖动一次并轻震。
 *
 * @param value 当前文字。
 * @param onValueChange 文字变化回调。
 * @param modifier 修饰符。
 * @param enabled 是否可编辑。
 * @param readOnly 是否只读（可聚焦、可选中，不可编辑）。
 * @param textStyle 输入文字的样式，标签与占位沿用同一样式。
 * @param label 标签槽位，通常是一行 `Text`。
 * @param placeholder 占位槽位，标签收起且内容为空时显示。
 * @param leadingIcon 首部图标槽位。
 * @param trailingIcon 尾部图标槽位，出错时按错误色着色。
 * @param prefix 输入文字前的前缀槽位。
 * @param suffix 输入文字后的后缀槽位。
 * @param supportingText 容器下方的说明文案槽位，出错时按错误色着色。
 * @param isError 是否处于错误状态。
 * @param visualTransformation 文字的视觉变换，例如密码。切换变换时已输入的文字模糊过渡（光标不受影响）。
 * @param keyboardOptions 键盘选项。
 * @param keyboardActions 键盘动作。
 * @param singleLine 是否单行。
 * @param maxLines 最多行数。
 * @param minLines 最少行数。
 * @param interactionSource 交互源。
 * @param shape 容器形状，默认四个 G2 圆角的描边框。
 * @param colors 配色，见 [M3OutlinedTextFieldDefaults.colors]。
 * @param shakeTrigger 这个值变化时输入框抖动一次，默认跟随 [isError]。
 */
@Composable
public fun M3OutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = MochiTheme.textStyles.bodyLarge,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    shape: Shape = M3OutlinedTextFieldDefaults.Shape,
    colors: M3TextFieldColors = M3OutlinedTextFieldDefaults.colors(),
    shakeTrigger: Any? = isError,
) {
    val shake = rememberM3FieldShake(shakeTrigger)
    val shaking by remember { derivedStateOf { shake.value != 0f } }
    val focused by interactionSource.collectIsFocusedAsState()
    val textColor by animateColorAsState(colors.textColor(enabled, isError, focused), M3ColorSpring, label = "text")
    // 视觉变换切换（如密码显隐）时，已输入的文字模糊过渡；光标绘制经实测不受这层模糊影响
    val textPulse = rememberM3TransformationPulse(visualTransformation::class)
    CompositionLocalProvider(LocalTextSelectionColors provides colors.textSelectionColors) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.defaultMinSize(minWidth = M3TextFieldDefaults.MinWidth),
            enabled = enabled,
            readOnly = readOnly,
            textStyle = textStyle.merge(TextStyle(color = textColor)),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = singleLine,
            maxLines = maxLines,
            minLines = minLines,
            visualTransformation = visualTransformation,
            interactionSource = interactionSource,
            cursorBrush = SolidColor(colors.cursorColor(isError)),
            decorationBox = { inner ->
                M3TextFieldDecoration(
                    outlined = true,
                    enabled = enabled,
                    isError = isError,
                    hasText = value.isNotEmpty(),
                    interactionSource = interactionSource,
                    colors = colors,
                    shape = shape,
                    hoverIndicatorColor = MochiTheme.colorScheme.onSurface,
                    contentTextStyle = textStyle,
                    supportingTextStyle = MochiTheme.textStyles.bodySmall,
                    modifier = if (shaking) Modifier.graphicsLayer { translationX = shake.value.dp.toPx() } else Modifier,
                    innerTextField = inner,
                    textPulse = textPulse,
                    label = label,
                    placeholder = placeholder,
                    leading = leadingIcon,
                    trailing = trailingIcon,
                    prefix = prefix,
                    suffix = suffix,
                    supportingText = supportingText,
                )
            },
        )
    }
}

/**
 * 使用 [TextFieldState] 的 [M3OutlinedTextField]，状态自带选区与编辑历史。
 *
 * @param state 输入框状态。
 * @param modifier 修饰符。
 * @param enabled 是否可编辑。
 * @param readOnly 是否只读（可聚焦、可选中，不可编辑）。
 * @param textStyle 输入文字的样式，标签与占位沿用同一样式。
 * @param label 标签槽位，通常是一行 `Text`。
 * @param placeholder 占位槽位，标签收起且内容为空时显示。
 * @param leadingIcon 首部图标槽位。
 * @param trailingIcon 尾部图标槽位，出错时按错误色着色。
 * @param prefix 输入文字前的前缀槽位。
 * @param suffix 输入文字后的后缀槽位。
 * @param supportingText 容器下方的说明文案槽位，出错时按错误色着色。
 * @param isError 是否处于错误状态。
 * @param inputTransformation 输入变换，例如强制大写。
 * @param outputTransformation 输出变换，例如密码掩码。切换变换时已输入的文字模糊过渡（光标不受影响）。
 * @param keyboardOptions 键盘选项。
 * @param onKeyboardAction 键盘动作。
 * @param lineLimits 行数限制。
 * @param interactionSource 交互源。
 * @param shape 容器形状，默认四个 G2 圆角的描边框。
 * @param colors 配色，见 [M3OutlinedTextFieldDefaults.colors]。
 * @param shakeTrigger 这个值变化时输入框抖动一次，默认跟随 [isError]。
 */
@Composable
public fun M3OutlinedTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = MochiTheme.textStyles.bodyLarge,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    shape: Shape = M3OutlinedTextFieldDefaults.Shape,
    colors: M3TextFieldColors = M3OutlinedTextFieldDefaults.colors(),
    shakeTrigger: Any? = isError,
) {
    val shake = rememberM3FieldShake(shakeTrigger)
    val shaking by remember { derivedStateOf { shake.value != 0f } }
    val focused by interactionSource.collectIsFocusedAsState()
    val textColor by animateColorAsState(colors.textColor(enabled, isError, focused), M3ColorSpring, label = "text")
    // 视觉变换切换（如密码显隐）时，已输入的文字模糊过渡；光标绘制经实测不受这层模糊影响
    val textPulse = rememberM3TransformationPulse(if (outputTransformation == null) null else outputTransformation::class)
    CompositionLocalProvider(LocalTextSelectionColors provides colors.textSelectionColors) {
        BasicTextField(
            state = state,
            modifier = modifier.defaultMinSize(minWidth = M3TextFieldDefaults.MinWidth),
            enabled = enabled,
            readOnly = readOnly,
            inputTransformation = inputTransformation,
            textStyle = textStyle.merge(TextStyle(color = textColor)),
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            lineLimits = lineLimits,
            interactionSource = interactionSource,
            cursorBrush = SolidColor(colors.cursorColor(isError)),
            outputTransformation = outputTransformation,
            decorator = TextFieldDecorator { inner ->
                M3TextFieldDecoration(
                    outlined = true,
                    enabled = enabled,
                    isError = isError,
                    hasText = state.text.isNotEmpty(),
                    interactionSource = interactionSource,
                    colors = colors,
                    shape = shape,
                    hoverIndicatorColor = MochiTheme.colorScheme.onSurface,
                    contentTextStyle = textStyle,
                    supportingTextStyle = MochiTheme.textStyles.bodySmall,
                    modifier = if (shaking) Modifier.graphicsLayer { translationX = shake.value.dp.toPx() } else Modifier,
                    innerTextField = inner,
                    textPulse = textPulse,
                    label = label,
                    placeholder = placeholder,
                    leading = leadingIcon,
                    trailing = trailingIcon,
                    prefix = prefix,
                    suffix = suffix,
                    supportingText = supportingText,
                )
            },
        )
    }
}
