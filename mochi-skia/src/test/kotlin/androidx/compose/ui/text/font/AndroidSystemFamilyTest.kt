// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: MIT

@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package androidx.compose.ui.text.font

import androidx.compose.ui.text.platform.SystemFont
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
class AndroidSystemFamilyTest {
    @Test
    fun codeUsesAndroidMonospaceAlias() {
        val family = assertIs<FontListFontFamily>(FontFamily.Monospace.androidSystemFamily())
        assertEquals("monospace", assertIs<SystemFont>(family.fonts.single()).identity)
    }

    @Test
    fun preservesOtherFamiliesAndExplicitFontLists() {
        val custom = FontFamily(SystemFont("custom"))
        for (family in listOf(FontFamily.Default, FontFamily.SansSerif, FontFamily.Serif, FontFamily.Cursive, custom)) {
            assertSame(family, family.androidSystemFamily())
        }
    }
}
