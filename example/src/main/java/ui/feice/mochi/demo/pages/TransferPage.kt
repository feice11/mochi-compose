// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiTaskProgressCard
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiTheme

private enum class TransferPhase { Connecting, Sending, Cancelled, Complete }

private const val FileSizeMb = 192

@Composable
fun TransferPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var phase by rememberSaveable { mutableStateOf(TransferPhase.Sending) }
    var sent by rememberSaveable { mutableIntStateOf(72) }
    LaunchedEffect(phase) {
        when (phase) {
            TransferPhase.Connecting -> {
                delay(1200)
                if (phase == TransferPhase.Connecting) phase = TransferPhase.Sending
            }

            TransferPhase.Sending -> {
                while (phase == TransferPhase.Sending && sent < FileSizeMb) {
                    delay(500)
                    if (phase == TransferPhase.Sending) sent = (sent + 2).coerceAtMost(FileSizeMb)
                }
                if (sent == FileSizeMb) phase = TransferPhase.Complete
            }

            TransferPhase.Cancelled, TransferPhase.Complete -> Unit
        }
    }
    DemoPanelsPage(entry, modifier) {
        panel {
            val running = phase == TransferPhase.Sending || phase == TransferPhase.Connecting
            val action = if (running) {
                tr("取消传输", "Cancel transfer", "Cancelar transferencia")
            } else {
                tr("重新发送", "Send again", "Volver a enviar")
            }
            MochiTaskProgressCard(
                title = tr(
                    "城市声音档案_春季录音_傍晚的渡口与最后一班轮船_立体声原始录音.wav",
                    "City sound archive_Spring_Ferry landing at dusk and the last boat_Stereo master.wav",
                    "Archivo sonoro urbano_Primavera_El muelle al anochecer y el último barco_Original estéreo.wav",
                ),
                progress = if (phase == TransferPhase.Connecting) null else sent.toFloat() / FileSizeMb,
                status = when (phase) {
                    TransferPhase.Connecting -> tr("正在连接", "Connecting", "Conectando")
                    TransferPhase.Sending -> tr("正在发送", "Sending", "Enviando")
                    TransferPhase.Cancelled -> tr("已取消", "Cancelled", "Cancelada")
                    TransferPhase.Complete -> tr("已发送", "Sent", "Enviado")
                },
                rate = if (phase == TransferPhase.Sending) "4 MB/s" else null,
            ) {
                MochiIconButton(
                    onClick = {
                        if (running) {
                            phase = TransferPhase.Cancelled
                        } else {
                            sent = 0
                            phase = TransferPhase.Connecting
                        }
                    },
                    modifier = Modifier.semantics { contentDescription = action },
                ) {
                    MochiMorphIcon((if (running) DemoIcons.CLOSE else DemoIcons.REFRESH).vector())
                }
            }
        }
        panel {
            MochiListSection {
                MochiListRow(tr("接收设备", "Destination", "Destino"), value = tr("录音室电脑", "Studio PC", "PC del estudio"))
                MochiListRow(tr("文件大小", "File size", "Tamaño"), value = "$FileSizeMb MB")
                MochiListRow(
                    tr("已传输", "Transferred", "Transferido"),
                    trailing = {
                        MochiCounterText(
                            sent.toLong(),
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                            style = MochiTheme.textStyles.body,
                        ) { "$it MB" }
                    },
                )
            }
        }
    }
}
