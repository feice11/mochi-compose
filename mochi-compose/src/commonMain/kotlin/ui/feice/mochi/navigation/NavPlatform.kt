// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable

@Composable
internal expect fun rememberHostBackAction(): () -> Unit

@Composable
internal expect fun rememberImeVisibility(): () -> Boolean

@Composable
internal expect fun rememberPlatformScreenCorners(): MochiScreenCorners

@Composable
internal expect fun sidebarNavigationBars(): WindowInsets

@Composable
internal expect fun HideNavBarWhileOpen(state: MochiSidebarState)
