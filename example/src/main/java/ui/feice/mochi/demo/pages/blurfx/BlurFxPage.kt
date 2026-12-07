// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages.blurfx

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBlurSheet
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiCapsuleHudHost
import ui.feice.mochi.basic.MochiLightbox
import ui.feice.mochi.basic.MochiLightboxState
import ui.feice.mochi.basic.MochiSearchOverlay
import ui.feice.mochi.basic.MochiSpotlightItem
import ui.feice.mochi.basic.MochiSpotlightStage
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiLightboxSource
import ui.feice.mochi.basic.rememberMochiBlurSheetState
import ui.feice.mochi.basic.rememberMochiCapsuleHudState
import ui.feice.mochi.basic.rememberMochiLightboxState
import ui.feice.mochi.basic.rememberMochiSpotlightState
import ui.feice.mochi.demo.R
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.pages.vibrancy.rememberPreloadedPhotos
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

internal val BlurSceneryIds = listOf(
    R.drawable.scenery_aurora,
    R.drawable.scenery_sakura,
    R.drawable.scenery_andes,
    R.drawable.scenery_quebec,
    R.drawable.scenery_pines,
    R.drawable.scenery_dunes,
)

/** 模糊特效总览演示页：涵盖 12 个手势、动效与层级整合组件。 */
@Composable
fun BlurFxPage(entry: CatalogEntry, modifier: Modifier = Modifier, initialSection: Int = -1) {
    val photos = rememberPreloadedPhotos(BlurSceneryIds)
    val pageBackdrop = rememberMochiBackdrop()
    val listState = rememberLazyListState()

    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val lightboxState = rememberMochiLightboxState()
    val hudState = rememberMochiCapsuleHudState()
    val sheetState = rememberMochiBlurSheetState()
    val sheetListState = rememberLazyListState()

    LaunchedEffect(initialSection) {
        if (initialSection >= 0) {
            // 跳过顶部大标题项（索引 0），直接对齐对应舞台
            listState.scrollToItem(initialSection + 1)
        }
    }

    Box(modifier.fillMaxSize()) {
        DemoPage(
            entry = entry,
            list = listState,
            modifier = Modifier
                .fillMaxSize()
                .mochiBackdropSource(pageBackdrop),
        ) {
            // 1. 聚焦模式
            demoItem(key = "fx-spotlight") {
                SpotlightStageSection()
            }

            // 2. 速度感应运动模糊
            demoItem(key = "fx-velocity") {
                VelocityBlurSection()
            }

            // 3. 模糊景深卡片堆叠
            demoItem(key = "fx-depth-stack") {
                DepthStackSection(photos)
            }

            // 4. 模糊门户转场
            demoItem(key = "fx-portal") {
                BlurPortalSection(photos)
            }

            // 5. 搜索浮层
            demoItem(key = "fx-search-overlay") {
                MochiListSection(
                    header = tr("搜索浮层"),
                    footer = tr("空白处或列表顶部下拉可收起。"),
                ) {
                    MochiListRow(
                        title = tr("打开搜索"),
                        value = if (searchQuery.isEmpty()) tr("点击展开") else searchQuery,
                        chevron = true,
                        onClick = { searchExpanded = true },
                    )
                }
            }

            // 6. 看图
            demoItem(key = "fx-lightbox") {
                LightboxGallerySection(photos, lightboxState)
            }

            // 7. 顶部胶囊
            demoItem(key = "fx-capsule-hud") {
                DemoSection(
                    title = tr("顶部胶囊"),
                    footer = tr("点击胶囊展开详情，上滑收起。"),
                ) {
                    val primary = MochiTheme.colorScheme.primary
                    MochiButtonGroup(Modifier.fillMaxWidth()) {
                        MochiButton(
                            onClick = {
                                hudState.show(
                                    title = tr("耳机已连接"),
                                    subtitle = tr("剩余电量 92%"),
                                    trailingText = tr("降噪"),
                                    leading = { Glyph(DemoIcons.VOLUME_HIGH, primary, size = 18, filled = true) },
                                    expandedContent = {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            MochiButton(
                                                onClick = { hudState.dismiss() },
                                                modifier = Modifier.weight(1f),
                                                style = MochiButtonStyle.Tonal,
                                                minHeight = 36.dp,
                                            ) { Text(tr("通透")) }
                                            MochiButton(
                                                onClick = { hudState.dismiss() },
                                                modifier = Modifier.weight(1f),
                                                minHeight = 36.dp,
                                            ) { Text(tr("降噪")) }
                                        }
                                    },
                                )
                            },
                            modifier = Modifier.weight(1f),
                            style = MochiButtonStyle.Tonal,
                        ) {
                            Text(tr("弹出胶囊"))
                        }
                        MochiButton(
                            onClick = {
                                if (hudState.current == null) {
                                    hudState.show(
                                        title = tr("正在录音"),
                                        subtitle = tr("会议记录"),
                                        trailingText = "00:42",
                                        expanded = true,
                                        leading = { Glyph(DemoIcons.MIC, MochiTheme.colorScheme.error, size = 18, filled = true) },
                                        expandedContent = {
                                            MochiButton(
                                                onClick = { hudState.dismiss() },
                                                modifier = Modifier.fillMaxWidth(),
                                                style = MochiButtonStyle.Tonal,
                                                minHeight = 36.dp,
                                            ) { Text(tr("结束录音")) }
                                        },
                                    )
                                } else {
                                    hudState.toggleExpanded()
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(tr("展开或收起"))
                        }
                    }
                }
            }

            // 8. 文字渐显
            demoItem(key = "fx-reveal-text") {
                BlurRevealTextSection()
            }

            // 9. 毛玻璃面板
            demoItem(key = "fx-blur-sheet") {
                MochiListSection(
                    header = tr("毛玻璃面板"),
                    footer = tr("向上推动可全屏展开。"),
                ) {
                    MochiListRow(
                        title = tr("打开半屏面板"),
                        chevron = true,
                        onClick = { sheetState.showHalf() },
                    )
                    MochiListRow(
                        title = tr("直接全屏展开"),
                        chevron = true,
                        onClick = { sheetState.expand() },
                    )
                }
            }

            // 10. 方向性运动模糊计数器
            demoItem(key = "fx-motion-ticker") {
                MotionTickerSection()
            }

            // 11. 图片缩略图模糊渐显
            demoItem(key = "fx-progressive-image") {
                ProgressiveImageSection(photos)
            }

            // 12. 光学散焦焦点镜头
            demoItem(key = "fx-focus-lens") {
                FocusLensSection(photos)
            }
        }

        // —— 全屏覆盖层区域（共享 pageBackdrop 单次录制） ——
        SearchOverlayHostLayer(
            expanded = searchExpanded,
            onExpandedChange = { searchExpanded = it },
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            backdrop = pageBackdrop,
        )

        MochiLightbox(
            state = lightboxState,
            backdrop = pageBackdrop,
            caption = { key ->
                val title = LightboxItems.firstOrNull { it.id == key }?.title ?: ""
                Text(
                    text = title,
                    style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.Medium),
                    color = Color.White,
                )
            },
        ) { key ->
            val resId = LightboxItems.firstOrNull { it.id == key }?.resId ?: R.drawable.scenery_aurora
            val bmp = photos[resId]
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.fillMaxSize().background(MochiTheme.colorScheme.primaryContainer))
            }
        }

        MochiBlurSheet(
            state = sheetState,
            listState = sheetListState,
            backdrop = pageBackdrop,
            header = { _, _ ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = tr("播放列表"),
                            style = MochiTheme.textStyles.navTitle,
                            color = MochiTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = tr("共 24 首"),
                            style = MochiTheme.textStyles.footnote,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    MochiButton(
                        onClick = { sheetState.hide() },
                        style = MochiButtonStyle.Tonal,
                        minHeight = 36.dp,
                    ) {
                        Text(tr("关闭", "Close", "Cerrar"))
                    }
                }
            },
        ) {
            items(24, key = { it }) { index ->
                val cs = MochiTheme.colorScheme
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clip(MochiRoundedRectangle(18.dp))
                        .background(cs.surfaceContainerHigh)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val iconColors = Tone.Secondary.tile()
                    AppIcon(DemoIcons.VOLUME_HIGH, iconColors, size = 36.dp)
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = tr("曲目 ${index + 1}", "Track ${index + 1}", "Pista ${index + 1}"),
                            style = MochiTheme.textStyles.body.copy(fontWeight = FontWeight.Medium),
                            color = cs.onSurface,
                        )
                        Text(
                            text = tr("专辑收藏"),
                            style = MochiTheme.textStyles.footnote,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        MochiCapsuleHudHost(
            state = hudState,
            backdrop = pageBackdrop,
        )
    }
}

@Composable
private fun SpotlightStageSection() {
    val spotlightState = rememberMochiSpotlightState()
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val items = remember {
        listOf(
            Triple("air", tr("客厅空调"), tr("24°C 制冷")) to DemoIcons.SUN,
            Triple("net", tr("无线网络"), tr("已连接")) to DemoIcons.WIFI,
            Triple("power", tr("备用电源"), tr("电量 86%")) to DemoIcons.FLAME,
            Triple("lock", tr("玄关门锁"), tr("已上锁")) to DemoIcons.LOCK,
        )
    }

    DemoSection(
        title = tr("聚焦"),
        footer = tr("点选卡片浮起查看，拖远松手收起。"),
        padding = 0.dp,
    ) {
        MochiSpotlightStage(
            state = spotlightState,
            modifier = Modifier
                .fillMaxWidth()
                .height(276.dp),
            backgroundColor = MochiDefaults.groupedContainer(),
            detail = { key ->
                val found = items.firstOrNull { it.first.first == key }?.first
                if (found != null) {
                    Box(
                        Modifier
                            .clip(MochiRoundedRectangle(16.dp))
                            .background(cs.surfaceContainerHighest)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "${found.second}：${found.third}",
                            style = ts.footnote,
                            color = cs.onSurface,
                        )
                    }
                }
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                for (row in 0..1) {
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        for (col in 0..1) {
                            val (info, icon) = items[row * 2 + col]
                            MochiSpotlightItem(
                                state = spotlightState,
                                key = info.first,
                                cornerRadius = 18.dp,
                                modifier = Modifier.weight(1f).fillMaxSize(),
                            ) {
                                SpotlightMetricTile(info.second, info.third, icon)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotlightMetricTile(title: String, status: String, icon: DemoIcon) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val tileColors = Tone.Primary.tile()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.surfaceContainerLow)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        AppIcon(icon, tileColors, size = 32.dp)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = ts.subhead.copy(fontWeight = FontWeight.SemiBold), color = cs.onSurface)
            Text(status, style = ts.footnote, color = cs.onSurfaceVariant, maxLines = 1)
        }
    }
}

private data class LightboxEntry(val id: String, val title: String, val resId: Int)

private val LightboxItems get() = listOf(
    LightboxEntry("aurora", tr("极光夜空"), R.drawable.scenery_aurora),
    LightboxEntry("sakura", tr("春日樱花"), R.drawable.scenery_sakura),
    LightboxEntry("andes", tr("安第斯山"), R.drawable.scenery_andes),
)

@Composable
private fun LightboxGallerySection(photos: Map<Int, ImageBitmap>, state: MochiLightboxState) {
    DemoSection(
        title = tr("看图"),
        footer = tr("点击缩略图打开，下滑关闭。"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (item in LightboxItems) {
                val bmp = photos[item.resId]
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .mochiLightboxSource(state, item.id, cornerRadius = 16.dp)
                        .clip(MochiRoundedRectangle(16.dp))
                        .background(MochiTheme.colorScheme.surfaceContainerHigh)
                        .clickable { state.open(item.id) },
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchOverlayHostLayer(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    backdrop: ui.feice.mochi.effect.glass.MochiBackdrop,
) {
    val suggestions = remember {
        listOf(
            tr("周末采购清单"),
            tr("机票订单"),
            tr("会议纪要"),
            tr("常用联系人"),
            tr("收藏照片"),
        )
    }
    val filtered = remember(query) {
        if (query.isBlank()) suggestions else suggestions.filter { it.contains(query, ignoreCase = true) }
    }

    MochiSearchOverlay(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        query = query,
        onQueryChange = onQueryChange,
        placeholder = tr("搜索"),
        backdrop = backdrop,
    ) { pullProgress ->
        MochiListSection(
            header = when {
                pullProgress >= 1f -> tr("松手关闭")
                pullProgress > 0.02f -> tr("下拉关闭")
                else -> tr("最近搜索")
            },
        ) {
            for (item in filtered.take(5)) {
                MochiListRow(
                    title = item,
                    leadingStyle = MochiListLeadingStyle.Symbol,
                    leading = { Glyph(DemoIcons.SEARCH, MochiTheme.colorScheme.onSurfaceVariant, size = 18) },
                    onClick = {
                        onQueryChange(item)
                        onExpandedChange(false)
                    },
                )
            }
        }
    }
}
