// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest.kotlin
import com.android.tools.lint.checks.infrastructure.TestFile

/** Minimal Compose and Mochi signatures (mirroring mochi-compose / mochi-icons) for the lint tests. */
internal object MochiStubs {
    private val compose: TestFile = kotlin(
        """
        package androidx.compose.runtime

        annotation class Composable
        """,
    ).indented()

    private val ui: TestFile = kotlin(
        """
        package androidx.compose.ui

        interface Modifier {
            companion object : Modifier
        }
        """,
    ).indented()

    private val graphics: TestFile = kotlin(
        """
        package androidx.compose.ui.graphics

        class Color(val value: Long)

        abstract class Brush {
            companion object {
                fun linearGradient(colors: List<Color>): Brush = TODO()
                fun verticalGradient(colors: List<Color>): Brush = TODO()
                fun horizontalGradient(colors: List<Color>): Brush = TODO()
                fun radialGradient(colors: List<Color>): Brush = TODO()
                fun sweepGradient(colors: List<Color>): Brush = TODO()
            }
        }
        """,
    ).indented()

    private val foundation: TestFile = kotlin(
        """
        package androidx.compose.foundation

        import androidx.compose.ui.Modifier
        import androidx.compose.ui.graphics.Brush
        import androidx.compose.ui.graphics.Color

        fun Modifier.background(color: Color): Modifier = this
        fun Modifier.background(brush: Brush, alpha: Float = 1f): Modifier = this
        """,
    ).indented()

    private val layout: TestFile = kotlin(
        """
        package androidx.compose.foundation.layout

        import androidx.compose.runtime.Composable
        import androidx.compose.ui.Modifier

        interface RowScope
        fun Modifier.fillMaxWidth(fraction: Float = 1f): Modifier = this
        fun Modifier.padding(all: Int): Modifier = this

        @Composable
        fun Column(modifier: Modifier = Modifier, content: @Composable () -> Unit) {}
        """,
    ).indented()

    private val lazy: TestFile = kotlin(
        """
        package androidx.compose.foundation.lazy

        import androidx.compose.runtime.Composable

        interface LazyListScope {
            fun item(key: Any? = null, content: @Composable () -> Unit)
        }

        @Composable
        fun LazyColumn(content: LazyListScope.() -> Unit) {}
        """,
    ).indented()

    private val material: TestFile = kotlin(
        """
        package androidx.compose.material3

        import androidx.compose.runtime.Composable

        @Composable
        fun Text(text: String) {}
        """,
    ).indented()

    private val mochiBasic: TestFile = kotlin(
        """
        package ui.feice.mochi.basic

        import androidx.compose.foundation.layout.RowScope
        import androidx.compose.runtime.Composable
        import androidx.compose.ui.Modifier

        @Composable
        fun MochiButton(
            onClick: () -> Unit,
            modifier: Modifier = Modifier,
            enabled: Boolean = true,
            content: @Composable RowScope.() -> Unit,
        ) {}

        @Composable
        fun MochiIconButton(
            onClick: () -> Unit,
            modifier: Modifier = Modifier,
            enabled: Boolean = true,
            content: @Composable () -> Unit,
        ) {}

        @Composable
        fun MochiHeroIconButton(
            onClick: () -> Unit,
            modifier: Modifier = Modifier,
            enabled: Boolean = true,
            content: @Composable () -> Unit,
        ) {}

        @Composable
        fun Text(text: String, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {}
        """,
    ).indented()

    private val mochiList: TestFile = kotlin(
        """
        package ui.feice.mochi.list

        import androidx.compose.foundation.lazy.LazyListScope
        import androidx.compose.runtime.Composable
        import androidx.compose.ui.Modifier

        @Composable
        fun MochiListSection(
            modifier: Modifier = Modifier,
            header: String? = null,
            footer: String? = null,
            content: @Composable () -> Unit,
        ) {}

        @Composable
        fun MochiListCard(
            modifier: Modifier = Modifier,
            showDividers: Boolean = true,
            content: @Composable () -> Unit,
        ) {}

        @Composable
        fun MochiListRow(
            title: String,
            modifier: Modifier = Modifier,
            subtitle: String? = null,
            value: String? = null,
        ) {}

        interface MochiListSectionScope {
            fun row(key: Any, content: @Composable () -> Unit)
        }

        fun LazyListScope.mochiListSection(
            key: Any,
            header: String? = null,
            footer: String? = null,
            content: MochiListSectionScope.() -> Unit,
        ) {}
        """,
    ).indented()

    private val mochiTheme: TestFile = kotlin(
        """
        package ui.feice.mochi.theme

        import androidx.compose.runtime.Composable
        import androidx.compose.ui.Modifier

        @Composable
        fun MochiIcon(
            key: String,
            modifier: Modifier = Modifier,
            contentDescription: String? = null,
            fallback: @Composable (Modifier) -> Unit,
        ) {}
        """,
    ).indented()

    private val mochiIcons: TestFile = kotlin(
        """
        package ui.feice.mochi.icons

        import androidx.compose.runtime.Composable
        import androidx.compose.ui.Modifier

        @Composable
        fun MochiLucideIcon(name: String, modifier: Modifier = Modifier, contentDescription: String? = null) {}

        @Composable
        fun MochiIonicon(name: String, modifier: Modifier = Modifier, contentDescription: String? = null) {}
        """,
    ).indented()

    val all: Array<TestFile> = arrayOf(
        compose,
        ui,
        graphics,
        foundation,
        layout,
        lazy,
        material,
        mochiBasic,
        mochiList,
        mochiTheme,
        mochiIcons,
    )
}
