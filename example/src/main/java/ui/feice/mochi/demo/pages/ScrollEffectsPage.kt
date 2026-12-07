// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.R
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.Code
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.pages.vibrancy.rememberPreloadedPhotos
import ui.feice.mochi.demo.routeTitle
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.effect.mask.MochiSmoothGradient
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.effect.mask.mochiScrollFadeMask
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.effect.overscroll.mochiContainedScroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.effect.scroll.MochiScrollTransitions
import ui.feice.mochi.effect.scroll.MochiStretchyHeader
import ui.feice.mochi.effect.scroll.MochiStretchyHeaderDefaults
import ui.feice.mochi.effect.scroll.mochiScrollIndicator
import ui.feice.mochi.effect.scroll.mochiScrollTransition
import ui.feice.mochi.effect.scroll.rememberMochiStretchyHeaderState
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

internal const val StretchyHeaderRoute: String = "scroll-effects/header"
internal val StretchyHeaderTitle: String get() = tr("极光纪事")

/** 滚动效果 */
@Composable
fun ScrollEffectsPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val nav = MochiNavigator.current
    val photos = rememberPreloadedPhotos(SceneryIds)
    var preset by rememberSaveable { mutableStateOf(TransitionPreset.Carousel) }

    DemoPage(entry, modifier) {
        demoItem(key = "indicator") {
            DemoSection(
                title = tr("滚动条"),
                footer = tr("按住右侧滚动条上下拖动可以快速跳行。"),
                padding = 0.dp,
            ) {
                val listState = rememberLazyListState()
                val overscroll = rememberMochiOverscrollEffect()
                val fling = MochiScrollDefaults.flingBehavior()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .mochiScrollIndicator(
                            state = listState,
                            insets = PaddingValues(vertical = 10.dp),
                            overscroll = overscroll,
                        )
                        .mochiScrollFadeMask(listState, extent = 16.dp)
                        .mochiContainedScroll(overscroll),
                    state = listState,
                    contentPadding = PaddingValues(vertical = 4.dp),
                    flingBehavior = fling,
                    overscrollEffect = overscroll,
                ) {
                    itemsIndexed(ReadingNotes, key = { _, it -> it.chapter }) { index, note ->
                        NoteRow(note = note, divider = index < ReadingNotes.lastIndex)
                    }
                }
            }
        }

        demoItem(key = "transition") {
            DemoSettingsSection(title = tr("边缘过渡")) {
                Toggles(
                    label = tr("样式"),
                    options = PresetOptions,
                    value = preset,
                    onChange = { preset = it },
                )
            }
            DemoSection(
                title = null,
                footer = tr("左右滑动明信片。"),
                padding = 0.dp,
            ) {
                val rowState = rememberLazyListState()
                val overscroll = rememberMochiOverscrollEffect()
                val fling = MochiScrollDefaults.flingBehavior()
                val transition = remember(preset) {
                    when (preset) {
                        TransitionPreset.Carousel -> MochiScrollTransitions.carousel()
                        TransitionPreset.EdgeFade -> MochiScrollTransitions.edgeFade()
                        TransitionPreset.Parallax -> MochiScrollTransitions.parallax()
                    }
                }
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .mochiScrollIndicator(
                            state = rowState,
                            insets = PaddingValues(horizontal = 16.dp),
                            overscroll = overscroll,
                        )
                        .mochiScrollFadeMask(rowState, extent = 16.dp, vertical = false)
                        .mochiContainedScroll(overscroll),
                    state = rowState,
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    flingBehavior = fling,
                    overscrollEffect = overscroll,
                ) {
                    itemsIndexed(Postcards, key = { _, it -> it.title }) { _, card ->
                        PostcardItem(
                            card = card,
                            bitmap = photos[card.resId],
                            modifier = Modifier.mochiScrollTransition(
                                orientation = Orientation.Horizontal,
                                insets = PaddingValues(horizontal = 16.dp),
                                transition = transition,
                            ),
                        )
                    }
                }
            }
        }

        demoItem(key = "stretchy") {
            MochiListSection(
                header = tr("弹性头图"),
                footer = tr("在顶部往下拉放大封面，往上滚收进顶栏。"),
            ) {
                val iconColors = Tone.Tertiary.tile()
                MochiListRow(
                    title = StretchyHeaderTitle,
                    subtitle = tr("现场录音专辑，共 10 首"),
                    chevron = true,
                    leadingStyle = MochiListLeadingStyle.Tile,
                    leading = {
                        AppIcon(
                            glyph = DemoIcons.IMAGE,
                            colors = iconColors,
                            size = MochiListDefaults.LeadingSize,
                            corner = MochiListDefaults.LeadingCorner,
                        )
                    },
                    onClick = { nav?.push(StretchyHeaderRoute) },
                )
            }
        }

        demoItem(key = "code") {
            DemoSection(tr("用法")) {
                Code(
                    "Modifier.mochiScrollIndicator(listState, overscroll = overscroll)\n" +
                        "Modifier.mochiScrollTransition(Orientation.Horizontal, transition = MochiScrollTransitions.carousel())\n" +
                        "MochiStretchyHeader(height = 300.dp, state = headerState) { Image(...) }",
                )
            }
        }
    }
}

/** 弹性头图详情页 */
@Composable
fun StretchyHeaderDemoPage(modifier: Modifier = Modifier) {
    val bg = MochiDefaults.groupedBackground()
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val photos = rememberPreloadedPhotos(HeaderPhotos)
    val cover = photos[R.drawable.scenery_aurora]

    val listState = rememberLazyListState()
    val overscroll = rememberMochiOverscrollEffect()
    val fling = MochiScrollDefaults.flingBehavior()
    val headerState = rememberMochiStretchyHeaderState(listState)

    var parallaxMode by rememberSaveable { mutableIntStateOf(1) }
    var playingTrack by rememberSaveable { mutableIntStateOf(1) }
    var liked by rememberSaveable { mutableStateOf(false) }

    val parallaxRatio = when (parallaxMode) {
        0 -> 0f
        2 -> 0.8f
        else -> MochiStretchyHeaderDefaults.ParallaxRatio
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barBottom = statusTop + MochiTitleBarDefaults.Height
    val barAlpha = MochiStretchyHeaderDefaults.barProgress(headerState, barBottom)
    val backdrop = rememberMochiBarBackdrop(bg)

    Box(
        modifier
            .fillMaxSize()
            .background(bg),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .mochiBackdropSource(backdrop)
                .mochiScrollEdgeBlur(top = barBottom, alpha = barAlpha)
                .mochiScrollIndicator(
                    state = listState,
                    insets = PaddingValues(top = barBottom, bottom = navBottom),
                    overscroll = overscroll,
                ),
            state = listState,
            contentPadding = PaddingValues(bottom = navBottom + 28.dp),
            flingBehavior = fling,
            overscrollEffect = overscroll,
        ) {
            item(key = "header") {
                MochiStretchyHeader(
                    height = 320.dp,
                    state = headerState,
                    overscroll = overscroll,
                    parallaxRatio = parallaxRatio,
                    overlay = {
                        Box(
                            Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(
                                    MochiSmoothGradient.vertical(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.72f),
                                        startY = 0f,
                                        endY = 420f,
                                    ),
                                )
                                .padding(horizontal = 20.dp, vertical = 20.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    StretchyHeaderTitle,
                                    style = ts.largeTitle,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    tr("冰岛雷克雅未克现场录音，共 10 首曲目"),
                                    style = ts.subhead,
                                    color = Color.White.copy(alpha = 0.82f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                ) {
                    if (cover != null) {
                        Image(
                            bitmap = cover,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Box(Modifier.fillMaxSize().background(cs.surfaceContainerHighest))
                    }
                }
            }

            item(key = "settings") {
                DemoSettingsSection(
                    title = tr("设置"),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(top = 20.dp),
                ) {
                    Toggles(
                        label = tr("视差"),
                        options = ParallaxOptions,
                        value = parallaxMode,
                        onChange = { parallaxMode = it },
                    )
                }
            }

            item(key = "tracks") {
                MochiListSection(
                    header = tr("曲目"),
                    footer = tr("在列表顶部往下拉可放大封面。"),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(top = MochiListDefaults.SectionSpacing),
                ) {
                    AlbumTracks.forEach { track ->
                        MochiListRow(
                            title = track.title,
                            subtitle = track.subtitle,
                            value = track.duration,
                            checked = playingTrack == track.number,
                            onClick = { playingTrack = track.number },
                        )
                    }
                }
            }
        }

        MochiTitleBar(
            title = StretchyHeaderTitle,
            navigationIcon = { MochiBackButton(history = ::routeTitle) },
            actions = {
                val tint = cs.onSurface
                MochiBarGroup(navId = "stretchy.trailing") {
                    MochiBarGroupItem(
                        onClick = { liked = !liked },
                        navId = "stretchy.like",
                        contentKey = liked,
                    ) {
                        Glyph(
                            icon = DemoIcons.HEART,
                            tint = if (liked) cs.primary else tint,
                            size = 22,
                            filled = liked,
                        )
                    }
                    MochiBarGroupItem(
                        onClick = {},
                        navId = "stretchy.share",
                        contentKey = DemoIcons.SHARE,
                    ) {
                        Glyph(DemoIcons.SHARE, tint, size = 22)
                    }
                }
            },
            background = bg,
            titleProgress = barAlpha,
            backgroundProgress = barAlpha,
            backdrop = backdrop,
        )
    }
}

private enum class TransitionPreset { Carousel, EdgeFade, Parallax }

private val PresetOptions get() = listOf(
    tr("轮播") to TransitionPreset.Carousel,
    tr("淡出") to TransitionPreset.EdgeFade,
    tr("视差") to TransitionPreset.Parallax,
)

private val ParallaxOptions get() = listOf(
    tr("关闭") to 0,
    tr("半速") to 1,
    tr("深视差") to 2,
)

private class ReadingNote(val chapter: Int, val title: String, val location: String, val pages: String, val icon: DemoIcon, val tone: Tone)

private val ReadingNotes get() = listOf(
    ReadingNote(1, tr("看不见的城市与记忆"), tr("第一卷 第 1 章"), tr("第 4 页"), DemoIcons.HOME, Tone.Primary),
    ReadingNote(2, tr("连绵的拱廊与水渠"), tr("第一卷 第 2 章"), tr("第 11 页"), DemoIcons.METABALL, Tone.Secondary),
    ReadingNote(3, tr("细瘦的高脚楼群"), tr("第一卷 第 3 章"), tr("第 19 页"), DemoIcons.NAVBAR, Tone.Tertiary),
    ReadingNote(4, tr("贸易与交换的集市"), tr("第二卷 第 1 章"), tr("第 28 页"), DemoIcons.CHIP, Tone.Neutral),
    ReadingNote(5, tr("镜面折射的码头"), tr("第二卷 第 2 章"), tr("第 36 页"), DemoIcons.VIBRANCY, Tone.Primary),
    ReadingNote(6, tr("天文台与风向标"), tr("第二卷 第 3 章"), tr("第 45 页"), DemoIcons.MOON, Tone.Secondary),
    ReadingNote(7, tr("双层街道的钟楼"), tr("第三卷 第 1 章"), tr("第 53 页"), DemoIcons.PICKER, Tone.Tertiary),
    ReadingNote(8, tr("沙漠边缘的驿站"), tr("第三卷 第 2 章"), tr("第 62 页"), DemoIcons.SUN, Tone.Neutral),
    ReadingNote(9, tr("悬索桥上的雾气"), tr("第三卷 第 3 章"), tr("第 74 页"), DemoIcons.LINK, Tone.Primary),
    ReadingNote(10, tr("潮汐涨落的阶梯"), tr("第四卷 第 1 章"), tr("第 83 页"), DemoIcons.PULSE, Tone.Secondary),
    ReadingNote(11, tr("玻璃工坊与透镜"), tr("第四卷 第 2 章"), tr("第 95 页"), DemoIcons.SEARCH, Tone.Tertiary),
    ReadingNote(12, tr("手稿装订与索引"), tr("第四卷 第 3 章"), tr("第 108 页"), DemoIcons.NOTE, Tone.Neutral),
    ReadingNote(13, tr("山脊线上的灯塔"), tr("第五卷 第 1 章"), tr("第 119 页"), DemoIcons.GLOW, Tone.Primary),
    ReadingNote(14, tr("冬季港口的航线"), tr("第五卷 第 2 章"), tr("第 131 页"), DemoIcons.SNOW, Tone.Secondary),
    ReadingNote(15, tr("地图册的最末页"), tr("第五卷 第 3 章"), tr("第 144 页"), DemoIcons.FLAG, Tone.Tertiary),
)

@Composable
private fun NoteRow(note: ReadingNote, divider: Boolean) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val tileColors = note.tone.tile()
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MochiListDefaults.RowPadding, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MochiListDefaults.LeadingGap),
        ) {
            AppIcon(
                glyph = note.icon,
                colors = tileColors,
                size = MochiListDefaults.LeadingSize,
                corner = MochiListDefaults.LeadingCorner,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = note.title,
                        style = ts.body,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(text = note.pages, style = ts.footnote, color = cs.onSurfaceVariant)
                }
                Text(
                    text = note.location,
                    style = ts.subhead,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (divider) {
            Box(
                Modifier
                    .padding(start = MochiListDefaults.RowPadding + MochiListDefaults.LeadingSize + MochiListDefaults.LeadingGap)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(MochiListDefaults.colors().divider),
            )
        }
    }
}

private class Postcard(val title: String, val region: String, @param:DrawableRes val resId: Int)

private val Postcards get() = listOf(
    Postcard(tr("北极光带"), tr("特罗姆瑟，北纬 69°"), R.drawable.scenery_aurora),
    Postcard(tr("安第斯山脊"), tr("巴塔哥尼亚高原"), R.drawable.scenery_andes),
    Postcard(tr("枫林峡谷"), tr("魁北克秋日河谷"), R.drawable.scenery_quebec),
    Postcard(tr("晨雾冷杉"), tr("喀斯喀特山脉"), R.drawable.scenery_pines),
    Postcard(tr("风蚀沙丘"), tr("纳米布海岸线"), R.drawable.scenery_dunes),
    Postcard(tr("春樱河岸"), tr("京都鸭川步道"), R.drawable.scenery_sakura),
)

private val SceneryIds = Postcards.map { it.resId }
private val HeaderPhotos = listOf(R.drawable.scenery_aurora)
private val PostcardShape = MochiRoundedRectangle(20.dp)

@Composable
private fun PostcardItem(card: Postcard, bitmap: ImageBitmap?, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    Column(
        modifier = modifier.width(216.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(136.dp)
                .clip(PostcardShape)
                .background(cs.surfaceContainerHighest),
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = card.title,
                style = ts.body.emphasized(),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = card.region,
                style = ts.footnote,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private class AlbumTrack(val number: Int, val title: String, val subtitle: String, val duration: String)

private val AlbumTracks get() = listOf(
    AlbumTrack(1, tr("苔原初雪"), tr("哈帕音乐厅北厅"), "04:18"),
    AlbumTrack(2, tr("峡湾微光"), tr("胡萨维克海岸"), "05:06"),
    AlbumTrack(3, tr("冰川回声"), tr("瓦特纳冰原边缘"), "03:52"),
    AlbumTrack(4, tr("子夜磁暴"), tr("辛格韦德利裂谷"), "06:14"),
    AlbumTrack(5, tr("玄武岩海岸"), tr("维克黑沙滩"), "04:41"),
    AlbumTrack(6, tr("远航灯标"), tr("斯奈山半岛"), "03:39"),
    AlbumTrack(7, tr("地热蒸汽"), tr("米湖地热区"), "05:27"),
    AlbumTrack(8, tr("浮冰漂流"), tr("杰古沙龙冰河湖"), "04:33"),
    AlbumTrack(9, tr("极夜无线电"), tr("阿克雷里观测站"), "05:12"),
    AlbumTrack(10, tr("破晓返航"), tr("雷克雅未克旧港"), "04:55"),
)
