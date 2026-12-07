// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.collections.immutable.persistentListOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.basic.ClearSlot
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiCheckbox
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiCodeField
import ui.feice.mochi.basic.MochiComposerIconButton
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiGlassTabBar
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiKeypad
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.basic.MochiRemovableChip
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSelectFrame
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTabBar
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.chart.ChartSelectionState
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListDisclosure
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.picker.MochiSeedSwatch
import ui.feice.mochi.sound.MochiSoundCue
import ui.feice.mochi.sound.MochiSoundRuntime
import ui.feice.mochi.sound.MochiSoundSpec
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "zh")
class ComponentClickHapticsTest {
    @get:Rule
    val rule = createComposeRule()

    private val recordedEffects = CopyOnWriteArrayList<MochiHapticEffect>()
    private val recordedSounds = CopyOnWriteArrayList<MochiSoundCue>()

    @Before
    fun setUp() {
        recordedEffects.clear()
        recordedSounds.clear()
        MochiHapticRuntime.testEffectObserver = { effect, _ ->
            recordedEffects.add(effect)
        }
        MochiSoundRuntime.testSoundObserver = { record ->
            recordedSounds.add(record.cue)
        }
    }

    @After
    fun tearDown() {
        MochiHapticRuntime.testEffectObserver = null
        MochiSoundRuntime.testSoundObserver = null
        recordedEffects.clear()
        recordedSounds.clear()
    }

    @Test
    fun ordinaryButtonsStayQuietInIosLikeWithoutBridgeDoubleFireAndDispatchTapInRich() {
        var spec by mutableStateOf(MochiHapticSpec.Default)
        var buttonClicks = 0
        var iconButtonClicks = 0
        var groupButtonClicks = 0
        var barButtonClicks = 0
        var barGroupItemClicks = 0

        rule.setContent {
            MochiTheme(systemBarAppearance = false, hapticSpec = spec, soundSpec = MochiSoundSpec.Preview) {
                Column {
                    MochiButton(
                        onClick = { buttonClicks++ },
                        modifier = Modifier.testTag("btn"),
                    ) { Text("按钮") }

                    MochiIconButton(
                        onClick = { iconButtonClicks++ },
                        modifier = Modifier.testTag("icon-btn"),
                    ) { Text("+") }

                    MochiButtonGroup {
                        MochiButton(
                            onClick = { groupButtonClicks++ },
                            modifier = Modifier.testTag("group-btn"),
                        ) { Text("组按钮") }
                        MochiButton(onClick = {}) { Text("次按钮") }
                    }

                    MochiBarButton(
                        text = "完成",
                        onClick = { barButtonClicks++ },
                        modifier = Modifier.testTag("bar-btn"),
                    )

                    MochiBarGroup {
                        MochiBarGroupItem(
                            onClick = { barGroupItemClicks++ },
                            modifier = Modifier.testTag("bar-group-item"),
                        ) { Text("A") }
                    }
                }
            }
        }
        rule.waitForIdle()

        for (tag in listOf("btn", "icon-btn", "group-btn", "bar-btn", "bar-group-item")) {
            recordedEffects.clear()
            rule.onNodeWithTag(tag).performClick()
            rule.waitForIdle()
            assertTrue("Expected $tag silent under Default (IosLike), got $recordedEffects", recordedEffects.isEmpty())
        }
        assertEquals(1, buttonClicks)
        assertEquals(1, iconButtonClicks)
        assertEquals(1, groupButtonClicks)
        assertEquals(1, barButtonClicks)
        assertEquals(1, barGroupItemClicks)

        spec = MochiHapticSpec.Rich
        rule.waitForIdle()

        val pairedTap = MochiSoundHaptics.effectFor(MochiSoundCue.Tap)
        for (tag in listOf("btn", "icon-btn", "group-btn", "bar-btn", "bar-group-item")) {
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(5))
            recordedEffects.clear()
            recordedSounds.clear()
            rule.onNodeWithTag(tag).performClick()
            rule.waitForIdle()
            assertEquals("Expected paired Tap for $tag under Rich", listOf(pairedTap), recordedEffects.toList())
            assertEquals(listOf(MochiSoundCue.Tap), recordedSounds.toList())
        }
    }

    @Test
    fun listRowsDifferentiateQuietNavigationDestructiveActionAndDisclosureSelection() {
        var rowClicks = 0
        var listButtonClicks = 0
        var expanded by mutableStateOf(false)

        rule.setContent {
            MochiTheme(systemBarAppearance = false, soundSpec = MochiSoundSpec.Preview) {
                MochiListSection(modifier = Modifier.width(340.dp)) {
                    MochiListRow(
                        title = "通用设置",
                        onClick = { rowClicks++ },
                        chevron = true,
                        modifier = Modifier.testTag("list-row"),
                    )
                    MochiListButton(
                        text = "退出登录",
                        onClick = { listButtonClicks++ },
                        destructive = true,
                        modifier = Modifier.testTag("list-button"),
                    )
                    MochiListDisclosure(
                        title = "高级选项",
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        modifier = Modifier.testTag("list-disclosure"),
                    ) {
                        MochiListRow(title = "子行")
                    }
                }
            }
        }
        rule.waitForIdle()

        recordedEffects.clear()
        rule.onNodeWithTag("list-row").performClick()
        rule.waitForIdle()
        assertEquals(1, rowClicks)
        assertTrue("Navigation MochiListRow must stay quiet in Default", recordedEffects.isEmpty())

        recordedEffects.clear()
        recordedSounds.clear()
        rule.onNodeWithTag("list-button").performClick()
        rule.waitForIdle()
        assertEquals(1, listButtonClicks)
        assertEquals(listOf(MochiSoundHaptics.effectFor(MochiSoundCue.Destructive)), recordedEffects.toList())
        assertEquals(listOf(MochiSoundCue.Destructive), recordedSounds.toList())

        recordedEffects.clear()
        recordedSounds.clear()
        rule.onNodeWithTag("list-disclosure").performClick()
        rule.waitForIdle()
        assertTrue(expanded)
        assertEquals(listOf(MochiSoundHaptics.effectFor(MochiSoundCue.Selection)), recordedEffects.toList())
        assertEquals(listOf(MochiSoundCue.Selection), recordedSounds.toList())
    }

    @Test
    fun chipsSwitchAndCheckboxDispatchDifferentiatedSemanticsAndPairedSounds() {
        var chipSelected by mutableStateOf(false)
        var removedCount = 0
        var switchChecked by mutableStateOf(false)
        var checkboxChecked by mutableStateOf(false)

        rule.setContent {
            MochiTheme(systemBarAppearance = false, soundSpec = MochiSoundSpec.Preview) {
                Column {
                    MochiChip(
                        label = "未读",
                        selected = chipSelected,
                        onClick = { chipSelected = !chipSelected },
                        modifier = Modifier.testTag("chip"),
                    )
                    MochiRemovableChip(
                        label = "筛选条件",
                        onRemove = { removedCount++ },
                        modifier = Modifier.testTag("removable-chip"),
                    )
                    MochiSwitch(
                        checked = switchChecked,
                        onCheckedChange = { switchChecked = it },
                        modifier = Modifier.testTag("switch"),
                    )
                    MochiCheckbox(
                        checked = checkboxChecked,
                        onCheckedChange = { checkboxChecked = it },
                        modifier = Modifier.testTag("checkbox"),
                    )
                }
            }
        }
        rule.waitForIdle()

        recordedEffects.clear()
        recordedSounds.clear()
        rule.onNodeWithTag("chip").performClick()
        rule.waitForIdle()
        assertTrue(chipSelected)
        assertEquals(listOf(MochiSoundHaptics.effectFor(MochiSoundCue.Selection)), recordedEffects.toList())
        assertEquals(listOf(MochiSoundCue.Selection), recordedSounds.toList())

        recordedEffects.clear()
        recordedSounds.clear()
        rule.onNodeWithTag("removable-chip").performClick()
        rule.waitForIdle()
        assertEquals(1, removedCount)
        assertEquals(listOf(MochiSoundHaptics.effectFor(MochiSoundCue.Light)), recordedEffects.toList())
        assertEquals(listOf(MochiSoundCue.Light), recordedSounds.toList())

        recordedEffects.clear()
        recordedSounds.clear()
        rule.onNodeWithTag("switch").performClick()
        rule.waitForIdle()
        assertTrue(switchChecked)
        assertEquals(listOf(MochiSoundHaptics.effectFor(MochiSoundCue.ToggleOn)), recordedEffects.toList())
        assertEquals(listOf(MochiSoundCue.ToggleOn), recordedSounds.toList())

        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(5))
        recordedEffects.clear()
        recordedSounds.clear()
        rule.onNodeWithTag("checkbox").performClick()
        rule.waitForIdle()
        assertTrue(checkboxChecked)
        assertEquals(listOf(MochiSoundHaptics.effectFor(MochiSoundCue.ToggleOn)), recordedEffects.toList())
        assertEquals(listOf(MochiSoundCue.ToggleOn), recordedSounds.toList())
    }

    @Test
    fun segmentedControlAndTabBarsDispatchSelectionOnChangeAndStayQuietOnReselectInIosLike() {
        var segment by mutableIntStateOf(0)
        var tab by mutableIntStateOf(0)
        var glassTab by mutableIntStateOf(0)
        var reselectCount = 0
        var glassReselectCount = 0
        val tabs = persistentListOf(
            MochiTabItem("首页") { Text("1") },
            MochiTabItem("发现") { Text("2") },
        )
        val glassTabs = persistentListOf(
            MochiTabItem("消息") { Text("1") },
            MochiTabItem("我的") { Text("2") },
        )

        rule.setContent {
            MochiTheme(systemBarAppearance = false, soundSpec = MochiSoundSpec.Preview) {
                Column(Modifier.width(340.dp)) {
                    MochiSegmentedControl(
                        selectedIndex = segment,
                        onSelect = { segment = it },
                        items = persistentListOf("日", "周", "月"),
                        modifier = Modifier.width(280.dp),
                    )
                    MochiTabBar(
                        selectedIndex = tab,
                        onSelect = { tab = it },
                        items = tabs,
                        onReselect = { reselectCount++ },
                        material = null,
                    )
                    MochiGlassTabBar(
                        selectedIndex = glassTab,
                        onSelect = { glassTab = it },
                        items = glassTabs,
                        enabled = true,
                        colors = MochiTabBarDefaults.colors(),
                        behavior = MochiTabBarDefaults.behavior(),
                        windowInsets = MochiTabBarDefaults.windowInsets,
                        onReselect = { glassReselectCount++ },
                        scrollBehavior = null,
                        search = null,
                        accessory = null,
                        glass = MochiGlass(adaptive = false),
                        backdrop = null,
                    )
                }
            }
        }
        rule.waitForIdle()

        val pairedSelection = MochiSoundHaptics.effectFor(MochiSoundCue.Selection)
        recordedEffects.clear()
        rule.onNodeWithText("周").performClick()
        rule.waitForIdle()
        assertEquals(1, segment)
        assertEquals(listOf(pairedSelection), recordedEffects.toList())

        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(5))
        recordedEffects.clear()
        rule.onNodeWithContentDescription("发现").performClick()
        rule.waitForIdle()
        assertEquals(1, tab)
        assertEquals(listOf(pairedSelection), recordedEffects.toList())

        recordedEffects.clear()
        rule.onNodeWithContentDescription("发现").performClick()
        rule.waitForIdle()
        assertEquals(1, reselectCount)
        assertTrue("Reselect in IosLike stays quiet", recordedEffects.isEmpty())

        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(5))
        recordedEffects.clear()
        rule.onNodeWithContentDescription("我的").performClick()
        rule.waitForIdle()
        assertEquals(1, glassTab)
        assertEquals(listOf(pairedSelection), recordedEffects.toList())

        recordedEffects.clear()
        rule.onNodeWithContentDescription("我的").performClick()
        rule.waitForIdle()
        assertEquals(1, glassReselectCount)
        assertTrue("GlassTabBar reselect in IosLike stays quiet", recordedEffects.isEmpty())
    }

    @Test
    fun segmentedControlHumanPressAndReleaseKeepsEverySegmentCenteredWithoutJumpingToOrigin() {
        var selected by mutableIntStateOf(0)
        val labels = persistentListOf("声震一起", "仅声音", "仅震动")

        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(systemBarAppearance = false, soundSpec = MochiSoundSpec.Off) {
                Box(Modifier.width(340.dp)) {
                    MochiSegmentedControl(
                        selectedIndex = selected,
                        onSelect = { selected = it },
                        items = labels,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()

        // Multi-frame human tap (>= 1 frame between down and up) on middle segment "仅声音"
        rule.onNodeWithText("仅声音").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(120L)
        rule.onNodeWithText("仅声音").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(320L)
        rule.waitForIdle()

        assertEquals(1, selected)
        val b0 = rule.onNodeWithText("声震一起").fetchSemanticsNode().boundsInRoot
        val b1 = rule.onNodeWithText("仅声音").fetchSemanticsNode().boundsInRoot
        val b2 = rule.onNodeWithText("仅震动").fetchSemanticsNode().boundsInRoot

        assertTrue("Middle segment '仅声音' must stay in middle slot, got $b1 vs $b0", b1.left >= b0.right - 1f)
        assertTrue("Right segment '仅震动' must stay in right slot, got $b2 vs $b1", b2.left >= b1.right - 1f)

        rule.mainClock.autoAdvance = true
    }

    @Test
    fun dropdownTriggerDoesNotDoubleFireBridgeHapticsOnOpenAndSelectFrameSeedSwatchUseSelection() {
        var expanded by mutableStateOf(false)
        var frameSelected by mutableStateOf(false)
        var composerClicks = 0
        var swatchClicks = 0

        rule.setContent {
            MochiTheme(systemBarAppearance = false, soundSpec = MochiSoundSpec.Preview) {
                MochiPageMenuHost {
                    Column {
                        MochiDropdown(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            items = persistentListOf(MochiItem("复制"), MochiItem("删除", destructive = true)),
                            onItemClick = {},
                            modifier = Modifier.testTag("dropdown-trigger"),
                        ) {
                            Text("更多")
                        }
                        MochiSelectFrame(
                            selected = frameSelected,
                            onClick = { frameSelected = true },
                            modifier = Modifier.size(84.dp, 120.dp).testTag("select-frame"),
                        ) {
                            Text("浅色")
                        }
                        MochiComposerIconButton(
                            onClick = { composerClicks++ },
                            modifier = Modifier.testTag("composer-icon-btn"),
                        ) {
                            Text("+")
                        }
                        MochiSeedSwatch(
                            seed = Color(0xFF4A6FA5),
                            selected = false,
                            onClick = { swatchClicks++ },
                            modifier = Modifier.size(52.dp).testTag("seed-swatch"),
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        recordedEffects.clear()
        rule.onNodeWithTag("dropdown-trigger").performClick()
        rule.waitForIdle()
        assertTrue(expanded)
        assertTrue(
            "Dropdown tap-open in IosLike must not fire LiquidCoalesce/PinchOff, got $recordedEffects",
            recordedEffects.none {
                it is MochiHapticEffect.LiquidCoalesce ||
                    it is MochiHapticEffect.LiquidPinchOff ||
                    (
                        it is MochiHapticEffect.SoundPaired &&
                            (it.cue == MochiSoundCue.LiquidCoalesce || it.cue == MochiSoundCue.LiquidPinchOff)
                        )
            },
        )
        expanded = false
        rule.waitForIdle()

        val pairedSelection = MochiSoundHaptics.effectFor(MochiSoundCue.Selection)
        recordedEffects.clear()
        rule.onNodeWithTag("select-frame").performClick()
        rule.waitForIdle()
        assertTrue(frameSelected)
        assertEquals(listOf(pairedSelection), recordedEffects.toList())

        recordedEffects.clear()
        rule.onNodeWithTag("composer-icon-btn").performClick()
        rule.waitForIdle()
        assertEquals(1, composerClicks)
        assertTrue("Ordinary composer icon button stays quiet in IosLike", recordedEffects.isEmpty())

        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(5))
        recordedEffects.clear()
        rule.onNodeWithTag("seed-swatch").performClick()
        rule.waitForIdle()
        assertEquals(1, swatchClicks)
        assertEquals(listOf(pairedSelection), recordedEffects.toList())
    }

    @Test
    fun buttonInsideContextMenuDoesNotPrematurelyChargeAndPreservesRichClickHaptic() {
        var clicks = 0
        var spec by mutableStateOf(MochiHapticSpec.Default)

        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(systemBarAppearance = false, hapticSpec = spec, soundSpec = MochiSoundSpec.Preview) {
                Box(Modifier.size(320.dp)) {
                    MochiContextMenu(
                        items = persistentListOf(MochiItem("复制"), MochiItem("分享")),
                    ) {
                        MochiButton(
                            onClick = { clicks++ },
                            modifier = Modifier.testTag("ctx-inner-btn"),
                        ) {
                            Text("内部操作")
                        }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()

        recordedEffects.clear()
        rule.onNodeWithTag("ctx-inner-btn").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(120L)
        rule.onNodeWithTag("ctx-inner-btn").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(64L)
        rule.waitForIdle()

        assertEquals(1, clicks)
        assertTrue(recordedEffects.none { it is MochiHapticEffect.LongPressCharge })
        rule.onNodeWithText("复制").assertDoesNotExist()

        spec = MochiHapticSpec.Rich
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()

        val pairedTap = MochiSoundHaptics.effectFor(MochiSoundCue.Tap)
        recordedEffects.clear()
        rule.onNodeWithTag("ctx-inner-btn").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(120L)
        assertTrue(recordedEffects.none { it is MochiHapticEffect.LongPressCharge })
        rule.onNodeWithTag("ctx-inner-btn").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(64L)
        rule.waitForIdle()
        assertEquals(2, clicks)
        assertEquals(listOf(pairedTap), recordedEffects.toList())

        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(10))
        recordedEffects.clear()
        rule.onNodeWithTag("ctx-inner-btn").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(200L)
        recordedEffects.clear()
        rule.onNodeWithTag("ctx-inner-btn").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(64L)
        rule.waitForIdle()
        assertEquals(3, clicks)
        assertEquals(listOf(pairedTap), recordedEffects.toList())

        rule.mainClock.autoAdvance = true
    }

    @Test
    fun textFieldClearSlotSearchClearAndPasswordVisibilityDispatchLightFeedback() {
        var clearedSlot = 0
        var query by mutableStateOf("search")
        var secret by mutableStateOf("123456")

        rule.setContent {
            MochiTheme(systemBarAppearance = false, soundSpec = MochiSoundSpec.Preview) {
                MochiPageMenuHost {
                    val nav = rememberMochiNavigator("home")
                    Column(Modifier.width(340.dp)) {
                        MochiNavHost(navigator = nav, modifier = Modifier.size(200.dp, 80.dp)) { route ->
                            if (route == "home") {
                                MochiButton(
                                    onClick = { nav.push("detail") },
                                    modifier = Modifier.testTag("push-detail"),
                                ) { Text("进入详情") }
                            } else {
                                MochiBackButton(
                                    history = { it },
                                    modifier = Modifier.testTag("history-back"),
                                )
                            }
                        }
                        ClearSlot(
                            visible = true,
                            onClear = { clearedSlot++ },
                            color = Color.Gray,
                            hole = Color.White,
                            modifier = Modifier.size(32.dp).testTag("field-clear-slot"),
                        )
                        MochiSearchBar(
                            query = query,
                            onQueryChange = { query = it },
                        )
                        MochiTextField(
                            value = secret,
                            onValueChange = { secret = it },
                            secure = true,
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag("push-detail").performClick()
        rule.waitForIdle()

        recordedEffects.clear()
        rule.onNodeWithTag("history-back").performTouchInput { click() }
        rule.waitForIdle()
        assertTrue("Short back navigation tap stays quiet in IosLike", recordedEffects.isEmpty())

        val pairedLight = MochiSoundHaptics.effectFor(MochiSoundCue.Light)
        recordedEffects.clear()
        recordedSounds.clear()
        rule.onNodeWithTag("field-clear-slot").performClick()
        rule.waitForIdle()
        assertEquals(1, clearedSlot)
        assertEquals(listOf(pairedLight), recordedEffects.toList())
        assertEquals(listOf(MochiSoundCue.Light), recordedSounds.toList())

        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(5))
        recordedEffects.clear()
        recordedSounds.clear()
        rule.onNodeWithContentDescription("显示密码").performClick()
        rule.waitForIdle()
        assertEquals(listOf(pairedLight), recordedEffects.toList())
        assertEquals(listOf(MochiSoundCue.Light), recordedSounds.toList())
    }

    @Test
    fun rapidKeypadDigitsChartDeselectAndCodeFieldCompleteDispatchCrispDifferentiatedFeedback() {
        val digits = mutableListOf<Int>()
        var code by mutableStateOf("123")
        lateinit var chartState: ChartSelectionState

        rule.setContent {
            MochiTheme(systemBarAppearance = false, soundSpec = MochiSoundSpec.Preview) {
                val haptics = rememberMochiHaptics()
                chartState = ChartSelectionState().also { it.haptics = haptics }
                Column(Modifier.width(340.dp)) {
                    MochiKeypad(
                        onDigit = { digits += it },
                    )
                    MochiCodeField(
                        value = code,
                        onValueChange = { code = it },
                        length = 4,
                        modifier = Modifier.testTag("otp-field"),
                    )
                }
            }
        }
        rule.waitForIdle()

        val pairedLight = MochiSoundHaptics.effectFor(MochiSoundCue.Light)
        recordedEffects.clear()
        recordedSounds.clear()
        for (label in listOf("1", "2", "3", "4")) {
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(5))
            rule.onNodeWithContentDescription(label).performClick()
        }
        rule.waitForIdle()
        assertEquals(listOf(1, 2, 3, 4), digits)
        assertEquals(List(4) { pairedLight }, recordedEffects.toList())
        assertEquals(List(4) { MochiSoundCue.Light }, recordedSounds.toList())

        recordedEffects.clear()
        recordedSounds.clear()
        rule.onNodeWithTag("otp-field").performTextInput("4")
        rule.waitForIdle()
        assertEquals("1234", code)
        assertEquals(listOf(MochiSoundHaptics.effectFor(MochiSoundCue.Success)), recordedEffects.toList())
        assertEquals(listOf(MochiSoundCue.Success), recordedSounds.toList())

        // Chart scrubbing uses standalone MochiHaptics -> vibrates only, zero sound!
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(15))
        recordedEffects.clear()
        recordedSounds.clear()
        chartState.select(index = 2, uptimeMillis = 1000L)
        assertEquals(1, recordedEffects.count { it is MochiHapticEffect.Tick })
        assertTrue("Chart scrubbing via MochiHaptics must not emit sound", recordedSounds.isEmpty())

        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(15))
        recordedEffects.clear()
        chartState.select(index = -1, uptimeMillis = 1200L, isUserDeselect = true)
        assertEquals(listOf(MochiHapticEffect.LowTick), recordedEffects.toList())

        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(15))
        chartState.select(index = 1, uptimeMillis = 1400L)
        recordedEffects.clear()
        chartState.select(index = -1, uptimeMillis = 1600L, isUserDeselect = false)
        assertTrue("Automatic non-keep finger-up clear must stay silent", recordedEffects.isEmpty())
    }
}
