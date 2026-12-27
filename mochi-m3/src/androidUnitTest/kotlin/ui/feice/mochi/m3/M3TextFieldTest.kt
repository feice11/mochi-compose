// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.material3.MochiMaterialTheme

/** M3 输入框的槽位渲染、标签收起条件与编辑行为。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "xhdpi")
class M3TextFieldTest {
    @get:Rule val rule = createComposeRule()

    private fun content(body: @Composable () -> Unit) {
        rule.setContent {
            // 减弱动态：标签直接到位，断言不等动画
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MaterialTheme {
                    MochiMaterialTheme { body() }
                }
            }
        }
    }

    @Test
    fun labelCollapsesOnlyWithTextOrFocus() {
        val value = mutableStateOf("")
        content {
            M3TextField(
                value.value,
                { value.value = it },
                Modifier.fillMaxWidth().testTag("field"),
                label = { Text("Name") },
            )
        }
        // 输入框会合并子语义树，标签的独立节点要从未合并树里取
        val expandedTop = rule.onNodeWithText("Name", useUnmergedTree = true).getUnclippedBoundsInRoot().top
        rule.onNodeWithTag("field").performClick()
        val collapsedTop = rule.onNodeWithText("Name", useUnmergedTree = true).getUnclippedBoundsInRoot().top
        assertTrue("label should float up on focus, expanded=$expandedTop collapsed=$collapsedTop", collapsedTop < expandedTop)

        value.value = "Ada"
        rule.onNodeWithText("Name", useUnmergedTree = true).assertIsDisplayed()
        val withTextTop = rule.onNodeWithText("Name", useUnmergedTree = true).getUnclippedBoundsInRoot().top
        assertEquals("label stays collapsed with text", collapsedTop, withTextTop)
    }

    @Test
    fun typingReportsNewValue() {
        val value = mutableStateOf("")
        content {
            M3TextField(value.value, { value.value = it }, Modifier.testTag("field"))
        }
        rule.onNodeWithTag("field").performTextInput("abc")
        rule.runOnIdle { assertEquals("abc", value.value) }
    }

    @Test
    fun stateOverloadEditsTheState() {
        content {
            val state = rememberTextFieldState()
            M3TextField(state, Modifier.testTag("field"))
        }
        rule.onNodeWithTag("field").performTextInput("xyz")
        // state 重载的文本由状态持有，输入直接落在状态里
        rule.onNodeWithText("xyz").assertIsDisplayed()
    }

    @Test
    fun slotsRenderInPlace() {
        content {
            M3TextField(
                "5",
                {},
                Modifier.testTag("field"),
                prefix = { Text("$") },
                suffix = { Text("kg") },
                supportingText = { Text("Weight") },
            )
        }
        rule.onNodeWithText("$").assertIsDisplayed()
        rule.onNodeWithText("kg").assertIsDisplayed()
        rule.onNodeWithText("Weight").assertIsDisplayed()
    }

    @Test
    fun disabledFieldRejectsInput() {
        val value = mutableStateOf("fixed")
        content {
            M3TextField(value.value, { value.value = it }, Modifier.testTag("field"), enabled = false)
        }
        rule.onNodeWithTag("field").assertIsNotEnabled()
        rule.runOnIdle { assertEquals("fixed", value.value) }
    }

    @Test
    fun errorAloneDoesNotCollapseTheLabel() {
        content {
            M3TextField(
                "",
                {},
                Modifier.fillMaxWidth().testTag("field"),
                label = { Text("Name") },
                isError = true,
            )
        }
        // 未聚焦且无内容：官方行为是错误只改色，标签留在展开位
        val fieldTop = rule.onNodeWithTag("field").getUnclippedBoundsInRoot().top
        val labelTop = rule.onNodeWithText("Name", useUnmergedTree = true).getUnclippedBoundsInRoot().top
        // 展开的标签在容器里垂直居中（顶约 16dp），收起时贴着容器顶（约 4dp）
        assertTrue(
            "label should stay expanded on unfocused empty error, field=$fieldTop label=$labelTop",
            labelTop - fieldTop > 8.dp,
        )
    }

    @Test
    fun outlinedLabelRidesOnTheBorder() {
        content {
            M3OutlinedTextField(
                "Ada",
                {},
                Modifier.fillMaxWidth().testTag("field"),
                label = { Text("Name") },
            )
        }
        val labelTop = rule.onNodeWithText("Name", useUnmergedTree = true).getUnclippedBoundsInRoot().top
        val fieldTop = rule.onNodeWithTag("field").getUnclippedBoundsInRoot().top
        // 收起的标签骑在上沿描边上，中心大致落在容器顶边
        assertTrue(
            "outlined label should ride on the top border",
            labelTop < fieldTop || labelTop - fieldTop < 8.dp,
        )
    }
}
