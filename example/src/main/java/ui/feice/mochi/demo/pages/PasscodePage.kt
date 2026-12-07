// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiKeypad
import ui.feice.mochi.basic.MochiPasscodePad
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiPasscodeState
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.sound.MochiSoundCue
import ui.feice.mochi.theme.MochiTheme

/** 密码与拨号键盘 */
@Composable
fun PasscodePage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val feedback = MochiTheme.feedback

    var length by rememberSaveable { mutableIntStateOf(4) }
    var showLetters by rememberSaveable { mutableStateOf(true) }
    var unlocked by rememberSaveable { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    val expectedCode = if (length == 4) "1234" else "123456"
    val passcode = rememberMochiPasscodeState(length = length) { code ->
        if (code == expectedCode) {
            unlocked = true
            failed = false
            feedback.perform(MochiSoundCue.Success)
        } else {
            failed = true
            reject()
        }
    }
    LaunchedEffect(passcode.code) {
        if (passcode.code.isNotEmpty() && !passcode.isRejecting) {
            failed = false
        }
    }

    var dialNumber by rememberSaveable { mutableStateOf("") }
    var lastDialed by rememberSaveable { mutableStateOf("") }
    var calling by rememberSaveable { mutableStateOf(false) }

    DemoPage(entry, modifier) {
        demoItem {
            DemoSettingsSection(
                title = tr("锁屏设置"),
                footer = tr(
                    "正确密码是 $expectedCode，输错会抖动清空。",
                    "The passcode is $expectedCode. A wrong entry shakes and clears.",
                    "El código es $expectedCode. Si fallas, se agita y se borra.",
                ),
            ) {
                Toggles(tr("密码位数"), LengthOptions, length) {
                    length = it
                    unlocked = false
                    failed = false
                }
                MochiListRow(
                    tr("显示按键字母"),
                    trailing = { MochiSwitch(showLetters, { showLetters = it }) },
                )
            }
        }
        demoItem {
            DemoSection(tr("锁屏密码")) {
                val prompt = when {
                    unlocked -> tr("已解锁")
                    failed -> tr("密码不对，再试一次")
                    else -> tr("输入密码")
                }
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    MochiPasscodePad(
                        state = passcode,
                        enabled = !unlocked,
                        showLetters = showLetters,
                        title = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                MochiBlurCrossfade(unlocked) { isUnlocked ->
                                    MochiLucideIcon(
                                        name = if (isUnlocked) "lock-open" else "lock",
                                        style = MochiIconStyle.Filled,
                                        tint = if (isUnlocked) cs.primary else cs.onSurfaceVariant,
                                        size = 24.dp,
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                MochiBlurText(
                                    text = prompt,
                                    style = ts.titleLarge,
                                    color = if (unlocked) cs.primary else cs.onSurface,
                                    contentAlignment = Alignment.Center,
                                )
                            }
                        },
                        bottomStart = {
                            MochiBlurVisibility(unlocked) {
                                MochiButton(
                                    onClick = {
                                        unlocked = false
                                        failed = false
                                        passcode.clear()
                                    },
                                    style = MochiButtonStyle.Text,
                                    contentPadding = SlotTextButtonPadding,
                                    minHeight = 44.dp,
                                ) {
                                    Text(tr("重新锁定"))
                                }
                            }
                        },
                        bottomEnd = {
                            MochiBlurVisibility(!unlocked && passcode.code.isNotEmpty() && !passcode.isRejecting) {
                                MochiButton(
                                    onClick = {
                                        if (passcode.deleteLast()) feedback.perform(MochiSoundCue.Light)
                                    },
                                    style = MochiButtonStyle.Text,
                                    contentPadding = SlotTextButtonPadding,
                                    minHeight = 44.dp,
                                ) {
                                    Text(tr("删除"))
                                }
                            }
                        },
                    )
                }
            }
        }
        demoItem {
            DemoSection(tr("电话拨号"), footer = tr("按住 0 输入 +；号码为空时点呼叫键填回上次号码。")) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiBlurCrossfade(calling to dialNumber.isEmpty()) { (isCalling, isEmpty) ->
                            when {
                                isCalling -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        dialNumber,
                                        style = ts.headlineMedium,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                        minFontScale = 0.65f,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(tr("正在呼叫"), style = ts.footnote, color = cs.primary)
                                }

                                isEmpty -> Text(tr("输入电话号码"), style = ts.titleMedium, color = cs.onSurfaceVariant)

                                else -> Text(
                                    dialNumber,
                                    style = ts.headlineMedium,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    minFontScale = 0.65f,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    val defaultFilledColors = MochiButtonDefaults.colors(MochiButtonStyle.Filled)
                    val hangupColors = remember(defaultFilledColors, cs.error, cs.onError) {
                        defaultFilledColors.copy(container = cs.error, content = cs.onError)
                    }
                    MochiKeypad(
                        onDigit = { digit ->
                            if (dialNumber.length < MaxDialDigits) {
                                dialNumber += ('0' + digit)
                            }
                        },
                        enabled = !calling,
                        showLetters = true,
                        showPlus = true,
                        onDigitLongPress = { digit ->
                            if (digit == 0 && dialNumber.endsWith("0")) {
                                dialNumber = dialNumber.dropLast(1) + "+"
                            }
                        },
                        bottomStart = {
                            MochiIconButton(
                                onClick = {
                                    if (calling) {
                                        calling = false
                                    } else if (dialNumber.isNotEmpty()) {
                                        lastDialed = dialNumber
                                        calling = true
                                    } else if (lastDialed.isNotEmpty()) {
                                        dialNumber = lastDialed
                                    }
                                },
                                enabled = calling || dialNumber.isNotEmpty() || lastDialed.isNotEmpty(),
                                style = MochiButtonStyle.Filled,
                                colors = if (calling) hangupColors else defaultFilledColors,
                                size = 56.dp,
                            ) {
                                MochiBlurCrossfade(calling) { isCalling ->
                                    MochiLucideIcon(
                                        name = if (isCalling) "x" else "phone",
                                        style = MochiIconStyle.Filled,
                                        size = 24.dp,
                                        contentDescription = when {
                                            isCalling -> tr("挂断")
                                            dialNumber.isEmpty() && lastDialed.isNotEmpty() -> tr("重拨上次号码")
                                            else -> tr("呼叫")
                                        },
                                        optical = !isCalling,
                                    )
                                }
                            }
                        },
                        bottomEnd = {
                            MochiBlurVisibility(!calling && dialNumber.isNotEmpty()) {
                                MochiIconButton(
                                    onClick = {
                                        feedback.perform(MochiSoundCue.Light)
                                        dialNumber = dialNumber.dropLast(1)
                                    },
                                    style = MochiButtonStyle.Text,
                                    size = 56.dp,
                                ) {
                                    MochiLucideIcon(
                                        name = "delete",
                                        size = 26.dp,
                                        contentDescription = tr("删除"),
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

private val LengthOptions get() = listOf(tr("4 位") to 4, tr("6 位") to 6)
private val SlotTextButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
private const val MaxDialDigits = 20
