// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:modifier-missing-check")

package ui.feice.mochi.starter

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.icons.rememberMochiLucideIcon
import ui.feice.mochi.m3.M3ContainedLoadingIndicator
import ui.feice.mochi.m3.M3LoadingIndicator
import ui.feice.mochi.m3.M3OutlinedTextField
import ui.feice.mochi.m3.M3RadioButton
import ui.feice.mochi.m3.M3Slider
import ui.feice.mochi.m3.M3Switch
import ui.feice.mochi.m3.M3TextField
import ui.feice.mochi.m3.M3WavyProgressBar
import ui.feice.mochi.m3.M3WavyProgressRing

// M3 组件文档开头的最小用法。文档里的片段取自 snippet 标记之间，由 check_docs.py 核对是否一致。

@Composable
internal fun M3SwitchSnippet() {
    // snippet: m3-switch
    var wifi by rememberSaveable { mutableStateOf(true) }

    M3Switch(
        checked = wifi,
        onCheckedChange = { wifi = it },
    )
    // end snippet
}

@Composable
internal fun M3RadioButtonSnippet() {
    // snippet: m3-radio-button
    var bitrate by rememberSaveable { mutableIntStateOf(256) }

    Row(Modifier.selectableGroup()) {
        listOf(128, 256, 320).forEach { rate ->
            M3RadioButton(
                selected = bitrate == rate,
                onClick = { bitrate = rate },
                modifier = Modifier.semantics { contentDescription = "$rate kbps" },
            )
        }
    }
    // end snippet
}

@Composable
internal fun M3SliderSnippet() {
    // snippet: m3-slider
    var volume by rememberSaveable { mutableFloatStateOf(0.6f) }

    M3Slider(
        value = volume,
        onValueChange = { volume = it },
    )
    // end snippet
}

@Composable
internal fun M3WavyProgressSnippet(downloaded: Float, paused: Boolean) {
    // snippet: m3-wavy-progress
    M3WavyProgressBar(progress = downloaded, active = !paused)

    M3WavyProgressRing(progress = downloaded, active = !paused) {
        Text("${(downloaded * 100).roundToInt()}%")
    }
    // end snippet
}

@Composable
internal fun M3LoadingIndicatorSnippet(downloaded: Float) {
    // snippet: m3-loading-indicator
    M3LoadingIndicator()

    // 知道进度时，形状跟着进度变
    M3LoadingIndicator(progress = { downloaded })

    // 放在图片上时，加一块底色
    M3ContainedLoadingIndicator()
    // end snippet
}

@Composable
internal fun M3TextFieldSnippet() {
    // snippet: m3-text-field
    var name by rememberSaveable { mutableStateOf("") }

    M3TextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("姓名") },
        supportingText = { Text("与证件上一致") },
    )
    // end snippet
}

@Composable
internal fun M3TextFieldPasswordSnippet() {
    val eyeIcon = checkNotNull(rememberMochiLucideIcon("eye"))
    val eyeOffIcon = checkNotNull(rememberMochiLucideIcon("eye-off"))
    // snippet: m3-text-field-password
    var password by rememberSaveable { mutableStateOf("") }
    var revealed by rememberSaveable { mutableStateOf(false) }

    M3TextField(
        value = password,
        onValueChange = { password = it },
        label = { Text("密码") },
        visualTransformation = if (revealed) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            Box(
                Modifier.size(44.dp).clickable(role = Role.Button) { revealed = !revealed },
                contentAlignment = Alignment.Center,
            ) {
                MochiMorphIcon(if (revealed) eyeOffIcon else eyeIcon)
            }
        },
    )
    // end snippet
}

@Composable
internal fun M3TextFieldCounterSnippet() {
    // snippet: m3-text-field-counter
    var bio by rememberSaveable { mutableStateOf("") }

    M3TextField(
        value = bio,
        onValueChange = { if (it.length <= 40) bio = it },
        label = { Text("简介") },
        supportingText = {
            Row(Modifier.fillMaxWidth()) {
                Text("公开可见")
                Spacer(Modifier.weight(1f))
                MochiCounterText(bio.length.toLong(), format = { "$it / 40" })
            }
        },
    )
    // end snippet
}

@Composable
internal fun M3OutlinedTextFieldSnippet() {
    // snippet: m3-outlined-text-field
    var email by rememberSaveable { mutableStateOf("") }

    M3OutlinedTextField(
        value = email,
        onValueChange = { email = it },
        label = { Text("邮箱") },
        isError = email.isNotEmpty() && "@" !in email,
        supportingText = { Text("不会分享给任何人") },
    )
    // end snippet
}
