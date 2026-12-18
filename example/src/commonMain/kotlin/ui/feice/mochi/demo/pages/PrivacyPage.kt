// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.R
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.catalog.catalogTarget
import ui.feice.mochi.demo.common.DemoCard
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.pages.vibrancy.rememberPreloadedPhotos
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.privacy.MochiPrivacyBox
import ui.feice.mochi.effect.privacy.MochiPrivacyScreen
import ui.feice.mochi.effect.privacy.MochiPrivacyStyle
import ui.feice.mochi.effect.privacy.mochiPrivacy
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.icons.rememberMochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiConcentric
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

internal val PrivacyCatalogIcon: DemoIcon = DemoIcon("eye-off")

private val PrivacyPhotoIds = listOf(R.drawable.photo_lorikeet)

/**
 * 点云打码与隐私保护演示页：
 * 展示照片、私密文本与账户敏感列表行在四种隐私遮罩样式下的防还原打码与触点扩散波纹，
 * 并通过外层 [MochiPrivacyScreen] 演示仅作用于本页的退后台自动整页点云遮盖。
 */
@Composable
fun PrivacyPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val photos = rememberPreloadedPhotos(PrivacyPhotoIds)
    val photo = photos[R.drawable.photo_lorikeet]

    var style by rememberSaveable { mutableStateOf(MochiPrivacyStyle.Particles) }
    var maskOnBackground by rememberSaveable { mutableStateOf(true) }

    var photoHidden by rememberSaveable { mutableStateOf(true) }
    var noteHidden by rememberSaveable { mutableStateOf(true) }
    var balanceHidden by rememberSaveable { mutableStateOf(true) }
    var codeHidden by rememberSaveable { mutableStateOf(true) }
    var contactHidden by rememberSaveable { mutableStateOf(true) }

    val anyHidden = photoHidden || noteHidden || balanceHidden || codeHidden || contactHidden
    val cs = MochiTheme.colorScheme

    MochiPrivacyScreen(
        modifier = modifier.fillMaxSize(),
        enabled = maskOnBackground,
        style = MochiPrivacyStyle.Particles,
    ) {
        DemoPage(
            entry = entry,
            actions = {
                val toggleLabel = if (anyHidden) {
                    tr("全部显示", "Reveal all", "Mostrar todo")
                } else {
                    tr("全部打码", "Mask all", "Ocultar todo")
                }
                val actionVector = rememberMochiLucideIcon(if (anyHidden) "eye" else "eye-off")
                MochiBarIconButton(
                    onClick = {
                        val next = !anyHidden
                        photoHidden = next
                        noteHidden = next
                        balanceHidden = next
                        codeHidden = next
                        contactHidden = next
                    },
                    modifier = Modifier
                        .catalogTarget()
                        .semantics { contentDescription = toggleLabel },
                    navId = "privacy.toggleAll",
                    contentKey = anyHidden,
                ) {
                    if (actionVector != null) {
                        MochiMorphIcon(icon = actionVector, tint = cs.onSurface, size = 22.dp)
                    }
                }
            },
        ) {
            demoItem(key = "privacy-stage") {
                PrivacyMediaAndNoteSection(
                    photo = photo,
                    style = style,
                    photoHidden = photoHidden,
                    onTogglePhoto = { photoHidden = !photoHidden },
                    noteHidden = noteHidden,
                    onToggleNote = { noteHidden = !noteHidden },
                )
            }
            demoItem(key = "privacy-list") {
                PrivacyAccountSection(
                    style = style,
                    balanceHidden = balanceHidden,
                    onToggleBalance = { balanceHidden = !balanceHidden },
                    codeHidden = codeHidden,
                    onToggleCode = { codeHidden = !codeHidden },
                    contactHidden = contactHidden,
                    onToggleContact = { contactHidden = !contactHidden },
                )
            }
            demoItem(key = "privacy-settings") {
                PrivacyControlsSection(
                    style = style,
                    onStyleChange = { style = it },
                    maskOnBackground = maskOnBackground,
                    onMaskOnBackgroundChange = { maskOnBackground = it },
                )
            }
        }
    }
}

@Composable
private fun PrivacyMediaAndNoteSection(
    photo: ImageBitmap?,
    style: MochiPrivacyStyle,
    photoHidden: Boolean,
    onTogglePhoto: () -> Unit,
    noteHidden: Boolean,
    onToggleNote: () -> Unit,
) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val photoShape = MochiTheme.shapes.extraLarge

    DemoSection(
        title = tr("照片与私密备忘", "Photo and Private Note", "Foto y nota privada"),
        container = false,
        footer = tr(
            "点按任意被遮区域从触点扩散揭开，再次点按重新打码。",
            "Tap any masked region to reveal it from your touch point; tap again to cover it.",
            "Toca cualquier área oculta para descubrirla desde ese punto; vuelve a tocar para cubrirla.",
        ),
    ) {
        MochiPrivacyBox(
            hidden = photoHidden,
            style = style,
            shape = photoShape,
            onClick = onTogglePhoto,
            hiddenContentDescription = tr(
                "已打码照片，点按显示",
                "Masked photo, tap to reveal",
                "Foto oculta, toca para mostrar",
            ),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.6f)
                .mochiPressDeform()
                .clip(photoShape)
                .background(cs.surfaceContainerHigh, photoShape)
                .catalogTarget(photoShape),
        ) {
            if (photo != null) {
                Image(
                    bitmap = photo,
                    contentDescription = tr("彩虹吸蜜鹦鹉", "Rainbow lorikeet", "Lori arcoíris"),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(cs.tertiaryContainer),
                )
            }
        }

        DemoCard {
            val innerCorner = MochiConcentric.current ?: 12.dp
            val noteMaskShape = remember(innerCorner) { MochiRoundedRectangle(innerCorner) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tr("入户与网络备忘", "Access and Wi-Fi Note", "Nota de acceso y Wi-Fi"),
                    style = remember(ts.subhead) { ts.subhead.emphasized() },
                    color = cs.onSurface,
                )
                Text(
                    text = tr("仅自己可见", "Private", "Privado"),
                    style = ts.footnote,
                    color = cs.onSurfaceVariant,
                )
            }
            MochiPrivacyBox(
                hidden = noteHidden,
                style = style,
                shape = noteMaskShape,
                onClick = onToggleNote,
                hiddenContentDescription = tr(
                    "已打码备忘文本，点按显示",
                    "Masked note text, tap to reveal",
                    "Texto de nota oculto, toca para mostrar",
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .catalogTarget(noteMaskShape),
            ) {
                Text(
                    text = tr(
                        "门禁密码 2408#，备用钥匙放在入户玄关第二格抽屉；无线网络 Mochi-5G 的接入密钥为 K9m4-Qp72-Vx81。",
                        "Gate code 2408#, spare key in the second hallway drawer. Wi-Fi Mochi-5G passphrase is K9m4-Qp72-Vx81.",
                        "Código de acceso 2408#, llave de repuesto en el segundo cajón de la entrada. La clave de Wi-Fi Mochi-5G es K9m4-Qp72-Vx81.",
                    ),
                    style = ts.body,
                    color = cs.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun PrivacyAccountSection(
    style: MochiPrivacyStyle,
    balanceHidden: Boolean,
    onToggleBalance: () -> Unit,
    codeHidden: Boolean,
    onToggleCode: () -> Unit,
    contactHidden: Boolean,
    onToggleContact: () -> Unit,
) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val tabularBody = remember(ts.body) { ts.body.copy(fontFeatureSettings = "tnum") }
    val tabularCode = remember(ts.body) { ts.body.emphasized().copy(fontFeatureSettings = "tnum") }
    val tabularSubhead = remember(ts.subhead) { ts.subhead.copy(fontFeatureSettings = "tnum") }
    val inlineShape = remember { MochiRoundedRectangle(6.dp) }

    MochiListSection(header = tr("账户与联系人", "Account and Contacts", "Cuenta y contactos")) {
        MochiListRow(
            title = tr("可用余额", "Available Balance", "Saldo disponible"),
            modifier = Modifier.catalogTarget(onActivate = onToggleBalance),
            onClick = onToggleBalance,
            leading = { MochiLucideIcon("wallet", tint = cs.onSurfaceVariant) },
            trailing = {
                Text(
                    text = "¥ 128,450.00",
                    style = tabularBody,
                    color = cs.onSurface,
                    modifier = Modifier
                        .mochiPrivacy(hidden = balanceHidden, style = style, shape = inlineShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            },
        )
        MochiListRow(
            title = tr("动态验证码", "Verification Code", "Código de verificación"),
            modifier = Modifier.catalogTarget(onActivate = onToggleCode),
            onClick = onToggleCode,
            leading = { MochiLucideIcon("key-round", tint = cs.onSurfaceVariant) },
            trailing = {
                Text(
                    text = "492 817",
                    style = tabularCode,
                    color = cs.primary,
                    modifier = Modifier
                        .mochiPrivacy(hidden = codeHidden, style = style, shape = inlineShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            },
        )
        MochiListRow(
            title = tr("紧急联系人", "Emergency Contact", "Contacto de emergencia"),
            modifier = Modifier.catalogTarget(onActivate = onToggleContact),
            onClick = onToggleContact,
            leading = { MochiLucideIcon("phone", tint = cs.onSurfaceVariant) },
            trailing = {
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier
                        .mochiPrivacy(hidden = contactHidden, style = style, shape = inlineShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = tr("林知夏", "Lin Zhixia", "Lin Zhixia"),
                        style = ts.subhead,
                        color = cs.onSurface,
                    )
                    Text(
                        text = "138 0013 8420",
                        style = tabularSubhead,
                        color = cs.onSurfaceVariant,
                    )
                }
            },
        )
    }
}

@Composable
private fun PrivacyControlsSection(
    style: MochiPrivacyStyle,
    onStyleChange: (MochiPrivacyStyle) -> Unit,
    maskOnBackground: Boolean,
    onMaskOnBackgroundChange: (Boolean) -> Unit,
) {
    val styleOptions = listOf(
        tr("点云", "Particles", "Partículas") to MochiPrivacyStyle.Particles,
        tr("模糊", "Blur", "Desenfoque") to MochiPrivacyStyle.Frosted,
        tr("马赛克", "Mosaic", "Mosaico") to MochiPrivacyStyle.Mosaic,
        tr("涂抹", "Solid", "Bloque") to MochiPrivacyStyle.Redacted,
    )

    DemoSettingsSection(
        title = tr("遮罩与后台保护", "Masking and Background Protection", "Máscara y protección en segundo plano"),
        footer = tr(
            "隐藏态不绘制原内容像素，仅由低分辨率调和色块合成遮罩。开启后台自动打码后，应用切入后台或进入最近任务时本页自动整页点云遮盖。",
            "Hidden items never draw original pixels; masks are synthesized from low-resolution harmonized color cells. When background masking is on, leaving the app or opening Recents covers this page in particles.",
            "Los elementos ocultos no dibujan los píxeles originales; la máscara se genera con celdas de color de baja resolución armonizadas con el tema. Al activar la protección en segundo plano, toda esta página se cubre con partículas al salir de la app.",
        ),
    ) {
        Toggles(
            label = tr("遮罩样式", "Mask Style", "Estilo de máscara"),
            options = styleOptions,
            value = style,
            onChange = onStyleChange,
        )
        MochiListRow(
            title = tr("后台自动打码", "Mask in Background", "Ocultar en segundo plano"),
            trailing = {
                MochiSwitch(
                    checked = maskOnBackground,
                    onCheckedChange = onMaskOnBackgroundChange,
                )
            },
        )
    }
}
