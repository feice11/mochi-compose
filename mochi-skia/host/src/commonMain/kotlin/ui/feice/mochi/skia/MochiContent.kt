// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.skia

import androidx.compose.runtime.Composable

/**
 * Implement as a Kotlin object in the UI module. [T] must be shared by both renderers.
 * Pass platform values or callbacks, keeping Compose state inside the selected UI.
 */
public interface MochiContent<in T> {
    /** Composes the entry point with the host's arguments. */
    @Composable
    public fun Content(args: T)
}
