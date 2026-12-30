// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.platform

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 开启液态玻璃后，选择列表是否使用 iOS 自带的菜单，默认使用。需要 iOS 26，更早的系统始终由 Mochi 绘制。
 *
 * 想保留 Mochi 的菜单外观时设为 `false`，可以只作用于一部分界面：
 *
 * ```kotlin
 * CompositionLocalProvider(LocalMochiSystemMenu provides false) { SortMenu() }
 * ```
 *
 * 菜单项里有自定义内容时，系统菜单显示不了，会自动改由 Mochi 绘制。
 */
@Suppress("ktlint:compose:compositionlocal-allowlist")
public val LocalMochiSystemMenu: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { true }

/**
 * 顶栏的渐变模糊是否使用 iOS 内部的渐变模糊，默认不使用。它的过渡更自然，也更省性能。
 *
 * **上架风险：** 这是苹果没有公开的接口，应用可能因此被 App Store 拒绝，系统升级后也可能失效。
 * 默认的做法只用公开接口，把普通模糊按渐变淡出，可以放心上架。
 *
 * ```kotlin
 * CompositionLocalProvider(LocalMochiPrivateGradientBlur provides true) { App() }
 * ```
 */
@Suppress("ktlint:compose:compositionlocal-allowlist")
public val LocalMochiPrivateGradientBlur: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }
