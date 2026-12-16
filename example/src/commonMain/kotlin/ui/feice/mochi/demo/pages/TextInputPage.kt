// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiCodeField
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogTextField
import ui.feice.mochi.basic.MochiInlineTextField
import ui.feice.mochi.basic.MochiListFormRow
import ui.feice.mochi.basic.MochiListTextFieldRow
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.DemoChatBubble
import ui.feice.mochi.demo.common.DemoComposerRow
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiTheme

/** 文字输入 */
@Composable
fun TextInputPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    // 0 = 没开，1 = 新建文件夹，2 = Wi-Fi 密码
    var dialog by rememberSaveable { mutableIntStateOf(0) }
    var folder by rememberSaveable { mutableStateOf("") }
    var wifi by rememberSaveable { mutableStateOf("") }
    var dialogResult by remember { mutableStateOf<String?>(null) }

    DemoPage(entry, modifier) {
        demoItem {
            InlineEditSection()
        }
        demoItem {
            FieldsSection()
        }
        demoItem {
            DemoSection(tr("多行与字数")) {
                var bio by rememberSaveable { mutableStateOf("") }
                MochiTextField(
                    bio,
                    { bio = it },
                    Modifier.fillMaxWidth(),
                    placeholder = tr("介绍一下自己"),
                    singleLine = false,
                    maxLines = 6,
                    maxLength = 80,
                    supportingText = tr("会显示在你的主页上"),
                )
            }
        }
        demoItem {
            FormSection()
        }
        demoItem {
            DemoSection(tr("对话框里的输入框"), footer = dialogResult) {
                MochiButton(
                    onClick = {
                        folder = ""
                        dialog = 1
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) { Text(tr("新建文件夹")) }
                MochiButton(
                    onClick = {
                        wifi = ""
                        dialog = 2
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    style = MochiButtonStyle.Tonal,
                ) { Text(tr("加入 Wi-Fi（密码）")) }
            }
        }
        demoItem {
            CodeSection()
        }
        demoItem {
            ComposerSection()
        }
        demoItem {
            DemoSection(tr("搜索栏")) {
                var q by rememberSaveable { mutableStateOf("") }
                MochiSearchBar(q, { q = it })
            }
        }
    }

    MochiDialog(
        visible = dialog == 1,
        onDismissRequest = { dialog = 0 },
        title = tr("新建文件夹"),
        message = tr("输入这个文件夹的名称。"),
        actions = persistentListOf(
            MochiDialogAction(tr("取消"), MochiDialogActionRole.Cancel) { dialogResult = tr("取消了新建") },
            MochiDialogAction(tr("存储"), MochiDialogActionRole.Primary, enabled = folder.isNotBlank()) {
                dialogResult = tr("已新建文件夹「${folder.trim()}」", "Created folder ${folder.trim()}", "Carpeta creada: ${folder.trim()}")
            },
        ),
    ) {
        MochiDialogTextField(
            folder,
            { folder = it },
            placeholder = tr("名称"),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        )
    }
    MochiDialog(
        visible = dialog == 2,
        onDismissRequest = { dialog = 0 },
        title = tr("输入「HONOR-1059」的密码"),
        actions = persistentListOf(
            MochiDialogAction(tr("取消"), MochiDialogActionRole.Cancel) { dialogResult = tr("没有加入") },
            MochiDialogAction(tr("加入"), MochiDialogActionRole.Primary, enabled = wifi.length >= 8) { dialogResult = tr("已加入「HONOR-1059」") },
        ),
    ) {
        MochiDialogTextField(wifi, { wifi = it }, placeholder = tr("密码（至少 8 位）"), secure = true)
    }
}

/** 原地更改：文件名、列表标题 */
@Composable
private fun InlineEditSection() {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    var name by rememberSaveable { mutableStateOf(tr("周末采购清单")) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf(tr("我的提醒")) }
    var editingTitle by rememberSaveable { mutableStateOf(false) }
    DemoSection(tr("原地更改"), footer = tr("点名字或「重命名」编辑，点别处提交，按返回放弃。")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(DemoIcons.NOTE, Tone.Primary.tile(), 44.dp, corner = 12.dp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                MochiInlineTextField(name, { name = it }, editing, { editing = it }, style = ts.navTitle)
                Text(tr("12 KB，今天 09:41"), style = ts.footnote, color = cs.onSurfaceVariant, maxLines = 1)
            }
            MochiBlurVisibility(!editing) {
                MochiButton(
                    onClick = { editing = true },
                    style = MochiButtonStyle.Tonal,
                    minHeight = 34.dp,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp),
                ) { Text(tr("重命名"), style = ts.subhead) }
            }
        }
        MochiInlineTextField(
            title,
            { title = it },
            editingTitle,
            { editingTitle = it },
            modifier = Modifier.padding(horizontal = 4.dp),
            style = ts.largeTitle,
            color = cs.primary,
        )
    }
}

/** 普通输入框：图标、清除、校验、密码 */
@Composable
private fun FieldsSection() {
    val cs = MochiTheme.colorScheme
    var nick by rememberSaveable { mutableStateOf("") }
    var mail by rememberSaveable { mutableStateOf("") }
    var editingMail by remember { mutableStateOf(false) }
    var pwd by rememberSaveable { mutableStateOf("") }
    var pwdError by remember { mutableStateOf<String?>(null) }
    var attempts by rememberSaveable { mutableIntStateOf(0) }
    var signedIn by rememberSaveable { mutableStateOf(false) }
    val missingAt = mail.isNotEmpty() && '@' !in mail
    DemoSection(tr("输入框"), footer = tr("正确密码是 mochi。")) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MochiTextField(
                nick,
                { nick = it },
                Modifier.fillMaxWidth(),
                placeholder = tr("昵称"),
                leading = { Glyph(DemoIcons.USER, cs.onSurfaceVariant, size = 20) },
            )
            MochiTextField(
                mail,
                {
                    mail = it
                    signedIn = false
                },
                Modifier.fillMaxWidth(),
                placeholder = tr("邮箱"),
                error = if (missingAt && !editingMail) tr("邮箱里少了 @") else null,
                leading = { Glyph(DemoIcons.LINK, cs.onSurfaceVariant, size = 20) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                onFocusChange = { editingMail = it },
            )
            MochiTextField(
                pwd,
                {
                    pwd = it
                    pwdError = null
                    signedIn = false
                },
                Modifier.fillMaxWidth(),
                placeholder = tr("密码"),
                secure = true,
                error = pwdError,
                shakeTrigger = attempts,
                leading = { Glyph(DemoIcons.LOCK, cs.onSurfaceVariant, size = 20) },
            )
            MochiButton(
                onClick = {
                    if (pwd == "mochi") {
                        signedIn = true
                        pwdError = null
                    } else {
                        pwdError = tr("密码不对，再试一次")
                        attempts++
                    }
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
                enabled = pwd.isNotEmpty() && !missingAt,
            ) { MochiBlurText(if (signedIn) tr("已登录") else tr("登录")) }
        }
    }
}

/** 设置式表单 */
@Composable
private fun FormSection() {
    var first by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var mail by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var birthday by remember { mutableStateOf<String?>(tr("3月14日")) }
    MochiListSection(header = tr("表单")) {
        MochiListTextFieldRow(first, { first = it }, label = tr("姓名"), placeholder = tr("必填"))
        MochiListTextFieldRow(
            phone,
            { phone = it },
            label = tr("电话"),
            placeholder = tr("手机号"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        )
        MochiListTextFieldRow(
            mail,
            { mail = it },
            label = tr("邮箱"),
            placeholder = "name@example.com",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )
        MochiListFormRow(tr("生日"), birthday, onClick = { birthday = if (birthday == null) tr("3月14日") else null }, placeholder = tr("添加生日"))
    }
    MochiListSection(header = tr("备注")) {
        MochiListTextFieldRow(note, { note = it }, placeholder = tr("添加备注"), singleLine = false)
    }
}

/** 验证码：6 格 */
@Composable
private fun CodeSection() {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    var code by rememberSaveable { mutableStateOf("") }
    var wrong by rememberSaveable { mutableStateOf(false) }
    var attempts by rememberSaveable { mutableIntStateOf(0) }
    var passed by rememberSaveable { mutableStateOf(false) }
    DemoSection(tr("验证码"), footer = tr("输入 123456 通过。")) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(tr("验证码已发送到 138 **** 0000"), style = ts.subhead, color = cs.onSurfaceVariant)
            MochiCodeField(
                code,
                {
                    code = it
                    wrong = false
                    passed = false
                },
                error = wrong,
                shakeTrigger = attempts,
                onComplete = {
                    if (it == "123456") {
                        passed = true
                    } else {
                        wrong = true
                        attempts++
                    }
                },
            )
            MochiBlurText(
                when {
                    passed -> tr("验证通过")
                    wrong -> tr("验证码不对")
                    else -> tr("60 秒后可以重新发送")
                },
                style = ts.footnote,
                color = when {
                    passed -> cs.primary
                    wrong -> cs.error
                    else -> cs.onSurfaceVariant
                },
            )
        }
    }
}

/** iMessage 式输入栏 */
@Composable
private fun ComposerSection() {
    val sent = remember { mutableStateListOf(tr("晚上一起吃饭吗？")) }
    DemoSection(tr("消息输入栏")) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            sent.forEach { m -> DemoChatBubble(true, m) }
        }
        DemoComposerRow(tr("信息"), { m ->
            sent.add(m)
            if (sent.size > 4) sent.removeAt(0)
        })
    }
}
