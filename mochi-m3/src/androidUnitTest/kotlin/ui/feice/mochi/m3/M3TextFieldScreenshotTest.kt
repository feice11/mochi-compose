// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.material3.MochiMaterialTheme
import ui.feice.mochi.theme.MochiTheme

/**
 * M3 输入框截图回归：浅色、深色、RTL 与聚焦各一张，与 src/androidUnitTest/screenshots 里的基准图逐像素比。
 * 有意调整外观后跑 ./gradlew :mochi-material3:recordRoborazziDebug 重录基准，逐张核对差异再提交。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class M3TextFieldScreenshotTest {
    private companion object {
        // 抗锯齿在不同机器上差一两个像素不算回归
        val Options = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.005f))
    }

    @get:Rule val rule = createComposeRule()

    private fun capture(name: String, dark: Boolean, rtl: Boolean = false, content: @Composable () -> Unit) {
        rule.setContent {
            // 截图基准：在桥外提供减弱值，M3 控件直接到位，不受动画时序影响
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                    MochiMaterialTheme {
                        val direction = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                        CompositionLocalProvider(LocalLayoutDirection provides direction) {
                            Box(Modifier.background(MochiTheme.colorScheme.surface).padding(16.dp)) { content() }
                        }
                    }
                }
            }
        }
        rule.onRoot().captureRoboImage("src/androidUnitTest/screenshots/$name-${if (dark) "dark" else "light"}.png", Options)
    }

    @Composable
    private fun Fields() {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            M3TextField(
                value = "",
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Name") },
                placeholder = { Text("Your name") },
            )
            M3TextField(
                value = "Ada Lovelace",
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Name") },
                supportingText = { Text("As printed on your ID") },
            )
            M3TextField(
                value = "not-an-email",
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Email") },
                isError = true,
                supportingText = { Text("Invalid email address") },
            )
            M3TextField(
                value = "128",
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Price") },
                leadingIcon = { Text("¥") },
                prefix = { Text("$") },
                suffix = { Text("USD") },
            )
            // 未聚焦且无内容的错误态：标签保持展开，指示线与说明按错误色
            M3TextField(
                value = "",
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Email") },
                isError = true,
                supportingText = { Text("Invalid email address") },
            )
            M3TextField(
                value = "Locked",
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Name") },
                enabled = false,
            )
        }
    }

    @Composable
    private fun OutlinedFields() {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            M3OutlinedTextField(
                value = "",
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Name") },
                placeholder = { Text("Your name") },
            )
            M3OutlinedTextField(
                value = "Ada Lovelace",
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Name") },
                supportingText = { Text("As printed on your ID") },
            )
            M3OutlinedTextField(
                value = "not-an-email",
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Email") },
                isError = true,
                supportingText = { Text("Invalid email address") },
            )
            M3OutlinedTextField(
                value = "128",
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Price") },
                leadingIcon = { Text("¥") },
                prefix = { Text("$") },
                suffix = { Text("USD") },
            )
            M3OutlinedTextField(
                value = "",
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Email") },
                isError = true,
                supportingText = { Text("Invalid email address") },
            )
            M3OutlinedTextField(
                value = "Locked",
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Name") },
                enabled = false,
            )
        }
    }

    @Test fun textFieldsLight() = capture("m3-text-fields", false) { Fields() }

    @Test fun textFieldsDark() = capture("m3-text-fields", true) { Fields() }

    @Test fun outlinedTextFieldsLight() = capture("m3-outlined-text-fields", false) { OutlinedFields() }

    @Test fun outlinedTextFieldsDark() = capture("m3-outlined-text-fields", true) { OutlinedFields() }

    @Test fun textFieldsRtlLight() = capture("m3-text-fields-rtl", false, rtl = true) { Fields() }

    @Test fun outlinedTextFieldsRtlLight() = capture("m3-outlined-text-fields-rtl", false, rtl = true) { OutlinedFields() }

    @Test
    fun outlinedTextFieldFocusedLight() {
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MaterialTheme(colorScheme = lightColorScheme()) {
                    MochiMaterialTheme {
                        Box(Modifier.background(MochiTheme.colorScheme.surface).padding(16.dp)) {
                            M3OutlinedTextField(
                                value = "",
                                onValueChange = {},
                                modifier = Modifier.fillMaxWidth().testTag("field"),
                                label = { Text("Name") },
                                placeholder = { Text("Your name") },
                            )
                        }
                    }
                }
            }
        }
        // 只截聚焦这一帧：2dp 描边、骑线标签与缺口
        rule.onNodeWithTag("field").performTouchInput { click(Offset(centerX * 0.5f, centerY)) }
        rule.onRoot().captureRoboImage("src/androidUnitTest/screenshots/m3-outlined-text-field-focused-light.png", Options)
    }

    @Test
    fun textFieldFocusedLight() {
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MaterialTheme(colorScheme = lightColorScheme()) {
                    MochiMaterialTheme {
                        Box(Modifier.background(MochiTheme.colorScheme.surface).padding(16.dp)) {
                            M3TextField(
                                value = "",
                                onValueChange = {},
                                modifier = Modifier.fillMaxWidth().testTag("field"),
                                label = { Text("Name") },
                                placeholder = { Text("Your name") },
                            )
                        }
                    }
                }
            }
        }
        // 文字输入框点按抬起才聚焦；只截聚焦这一帧
        rule.onNodeWithTag("field").performTouchInput { click(Offset(centerX * 0.5f, centerY)) }
        rule.onRoot().captureRoboImage("src/androidUnitTest/screenshots/m3-text-field-focused-light.png", Options)
    }
}
