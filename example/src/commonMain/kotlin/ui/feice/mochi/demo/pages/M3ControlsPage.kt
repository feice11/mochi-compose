// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.m3.M3Checkbox
import ui.feice.mochi.m3.M3OutlinedTextField
import ui.feice.mochi.m3.M3RadioButton
import ui.feice.mochi.m3.M3RangeSlider
import ui.feice.mochi.m3.M3Slider
import ui.feice.mochi.m3.M3Switch
import ui.feice.mochi.m3.M3TextField
import ui.feice.mochi.m3.M3TriStateCheckbox
import ui.feice.mochi.theme.LocalContentColor

/** Material 3 的开关、多选、滑块、进度、加载图标与输入框 */
@Composable
fun M3ControlsPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var wifi by rememberSaveable { mutableStateOf(true) }
    var plane by rememberSaveable { mutableStateOf(false) }
    var dnd by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableIntStateOf(1) }
    var volume by rememberSaveable { mutableFloatStateOf(0.6f) }
    var warmth by rememberSaveable { mutableFloatStateOf(3f) }
    var budgetStart by rememberSaveable { mutableFloatStateOf(200f) }
    var budgetEnd by rememberSaveable { mutableFloatStateOf(800f) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var revealed by rememberSaveable { mutableStateOf(false) }
    var bio by rememberSaveable { mutableStateOf("") }

    DemoPanelsPage(entry, modifier) {
        panel {
            MochiListSection(header = tr("连接", "Connections", "Conexiones")) {
                MochiListRow(
                    title = tr("无线局域网"),
                    trailing = {
                        M3Switch(
                            wifi,
                            { wifi = it },
                            thumbContent = { Glyph(DemoIcons.CHECK, Color.Unspecified, size = 16) },
                        )
                    },
                )
                MochiListRow(title = tr("飞行模式"), trailing = { M3Switch(plane, { plane = it }) })
                MochiListRow(title = tr("勿扰模式"), trailing = { M3Switch(dnd, { dnd = it }) })
                MochiListRow(title = tr("不可用"), enabled = false, trailing = { M3Switch(true, null, enabled = false) })
            }
        }
        panel {
            val files = listOf(
                tr("行程单.pdf", "Itinerary.pdf", "Itinerario.pdf"),
                tr("车票.pdf", "Tickets.pdf", "Billetes.pdf"),
                tr("路线图.png", "Route map.png", "Mapa de ruta.png"),
            )
            val all = (1 shl files.size) - 1
            val selection = when (selected) {
                0 -> ToggleableState.Off
                all -> ToggleableState.On
                else -> ToggleableState.Indeterminate
            }
            MochiListSection(header = tr("离线文件", "Offline files", "Archivos sin conexión")) {
                MochiListRow(
                    title = tr("全选", "Select all", "Seleccionar todo"),
                    onClick = { selected = if (selected == all) 0 else all },
                    toggleableState = selection,
                    role = Role.Checkbox,
                    trailing = { M3TriStateCheckbox(selection, onClick = null) },
                )
                files.forEachIndexed { index, name ->
                    val bit = 1 shl index
                    val checked = (selected and bit) != 0
                    MochiListRow(
                        title = name,
                        onClick = { selected = if (!checked) selected or bit else selected and bit.inv() },
                        toggleableState = ToggleableState(checked),
                        role = Role.Checkbox,
                        trailing = { M3Checkbox(checked, onCheckedChange = null) },
                    )
                }
                MochiListRow(
                    title = tr("不可用"),
                    enabled = false,
                    toggleableState = ToggleableState.On,
                    role = Role.Checkbox,
                    trailing = { M3Checkbox(true, onCheckedChange = null, enabled = false) },
                )
            }
        }
        panel {
            var bitrateIndex by rememberSaveable { mutableIntStateOf(1) }
            MochiListSection(Modifier.selectableGroup(), header = tr("音频码率")) {
                listOf("128 kbps", "256 kbps", "320 kbps").forEachIndexed { index, bitrate ->
                    MochiListRow(
                        title = bitrate,
                        onClick = { bitrateIndex = index },
                        selected = bitrateIndex == index,
                        role = Role.RadioButton,
                        trailing = { M3RadioButton(bitrateIndex == index, onClick = null) },
                    )
                }
            }
        }
        panel {
            MochiListSection(header = tr("滑块", "Sliders", "Controles deslizantes")) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    M3Slider(value = volume, onValueChange = { volume = it })
                    M3Slider(value = warmth, onValueChange = { warmth = it }, valueRange = 0f..5f, steps = 4)
                    M3RangeSlider(
                        value = budgetStart..budgetEnd,
                        onValueChange = {
                            budgetStart = it.start
                            budgetEnd = it.endInclusive
                        },
                        valueRange = 0f..1000f,
                    )
                    M3Slider(value = 0.4f, onValueChange = {}, enabled = false)
                }
            }
        }
        panel { M3WavyProgressDemo() }
        panel { M3LoadingIndicatorDemo() }
        panel {
            // 邮箱离开非空且不带 @ 即错误，演示错误抖动、错误色与文案模糊切换
            val emailError = email.isNotEmpty() && "@" !in email
            MochiListSection(header = tr("输入框", "Text fields", "Campos de texto")) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    M3TextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(tr("姓名", "Name", "Nombre")) },
                        supportingText = { Text(tr("与证件上一致", "As printed on your ID", "Tal como figura en tu documento")) },
                    )
                    M3OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(tr("邮箱", "Email", "Correo")) },
                        isError = emailError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        supportingText = {
                            MochiBlurText(
                                if (emailError) {
                                    tr("邮箱格式不对", "Invalid email address", "Correo no válido")
                                } else {
                                    tr("不会分享给任何人", "Never shared with anyone", "Nunca se comparte")
                                },
                            )
                        },
                    )
                    // 密码配方：trailing 眼睛 + PasswordVisualTransformation
                    M3OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(tr("密码", "Password", "Contraseña")) },
                        visualTransformation = if (revealed) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            Box(
                                Modifier.size(44.dp).clickable(role = Role.Button) { revealed = !revealed },
                                contentAlignment = Alignment.Center,
                            ) {
                                MochiMorphIcon(
                                    if (revealed) DemoIcons.EYE_OFF.vector() else DemoIcons.EYE.vector(),
                                    tint = LocalContentColor.current,
                                )
                            }
                        },
                    )
                    // 计数器配方：说明行右侧放 MochiCounterText
                    M3TextField(
                        value = bio,
                        onValueChange = { if (it.length <= 40) bio = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(tr("简介", "Bio", "Biografía")) },
                        supportingText = {
                            Row(Modifier.fillMaxWidth()) {
                                Text(tr("公开可见", "Publicly visible", "Visible públicamente"))
                                Spacer(Modifier.weight(1f))
                                MochiCounterText(bio.length.toLong(), format = { "$it / 40" })
                            }
                        },
                    )
                }
            }
        }
    }
}
