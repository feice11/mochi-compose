// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package ui.feice.mochi.demo.nativewin

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlin.system.exitProcess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import platform.windows.MK_LBUTTON
import platform.windows.PostMessageW
import platform.windows.WM_LBUTTONDOWN
import platform.windows.WM_LBUTTONUP
import platform.windows.WM_MOUSEMOVE
import ui.feice.mochi.nativewin.Win32WindowScope
import ui.feice.mochi.nativewin.win32ComposeApplication

private class CounterProbeState {
    var count by mutableIntStateOf(0)
    var mainTicks by mutableIntStateOf(0)
    var plusCenterPx: Offset = Offset.Zero
    var minusCenterPx: Offset = Offset.Zero
}

private fun packLParam(x: Int, y: Int): Long {
    val lx = x and 0xFFFF
    val ly = (y and 0xFFFF) shl 16
    return (lx or ly).toLong()
}

fun main(args: Array<String>) {
    args.firstOrNull { it.startsWith("--verify-stage2=") }?.let {
        runStage2Check(it.substringAfter("=").trim('"'))
        return
    }
    args.firstOrNull { it.startsWith("--verify-stage3=") }?.let {
        runStage3Check(it.substringAfter("=").trim('"'))
        return
    }
    args.firstOrNull { it.startsWith("--verify-stage4=") }?.let {
        runStage4Check(it.substringAfter("=").trim('"'))
        return
    }
    if (args.isEmpty()) {
        runMochiDemo()
        return
    }
    val verifyDir = args.firstOrNull { it.startsWith("--verify-stage1=") }
        ?.substringAfter("--verify-stage1=")
        ?.trim('"')
    val probe = CounterProbeState()
    var verifyStep = 0

    win32ComposeApplication(
        title = "Mochi Native Win32 · Kotlin/Native mingwX64",
        size = DpSize(500.dp, 380.dp),
        onAfterFrame = { frameIndex, scope ->
            if (verifyDir != null) {
                runStage1Verification(frameIndex, scope, probe, verifyDir, verifyStep) { nextStep ->
                    verifyStep = nextStep
                }
            }
        },
    ) {
        Stage1CounterScreen(probe)
    }
}

private fun runStage1Verification(
    frameIndex: Int,
    scope: Win32WindowScope,
    probe: CounterProbeState,
    outDir: String,
    step: Int,
    updateStep: (Int) -> Unit,
) {
    val hwnd = scope.hwnd ?: return
    when {
        step == 0 && frameIndex >= 3 && probe.plusCenterPx != Offset.Zero -> {
            scope.captureWindowPng("$outDir/stage1-counter-initial.png")
            scope.captureClientPng("$outDir/stage1-counter-initial-client.png")
            postWin32Click(hwnd, probe.plusCenterPx)
            updateStep(1)
        }

        step in 1..2 && probe.count == step -> {
            postWin32Click(hwnd, probe.plusCenterPx)
            updateStep(step + 1)
        }

        step == 3 && probe.count == 3 -> {
            // Wait a couple extra frames so spring scale & color settle visually
            updateStep(4)
        }

        step in 4..8 -> {
            updateStep(step + 1)
        }

        step == 9 -> {
            val okWin = scope.captureWindowPng("$outDir/stage1-counter-clicked.png")
            val okClient = scope.captureClientPng("$outDir/stage1-counter-clicked-client.png")
            updateStep(10)
            scope.requestClose()
            if (!okWin || !okClient || probe.count != 3) {
                exitProcess(2)
            }
        }
    }
}

private fun postWin32Click(hwnd: platform.windows.HWND, center: Offset) {
    val lp = packLParam(center.x.roundToInt(), center.y.roundToInt())
    PostMessageW(hwnd, WM_MOUSEMOVE.toUInt(), 0u, lp)
    PostMessageW(hwnd, WM_LBUTTONDOWN.toUInt(), MK_LBUTTON.toULong(), lp)
    PostMessageW(hwnd, WM_LBUTTONUP.toUInt(), 0u, lp)
}

@Composable
private fun Stage1CounterScreen(probe: CounterProbeState) {
    // Verify Dispatchers.Main + Delay timer wakeup on Win32MainDispatcher
    LaunchedEffect(Unit) {
        withContext(Dispatchers.Main) {
            while (true) {
                delay(250L)
                probe.mainTicks++
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F6F8))
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BasicText(
                text = "Kotlin/Native mingwX64 · Win32 Compose",
                style = TextStyle(
                    color = Color(0xFF5F6672),
                    fontSize = 13.sp,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(Modifier.height(20.dp))

            BasicText(
                text = "${probe.count}",
                style = TextStyle(
                    color = Color(0xFF14171F),
                    fontSize = 68.sp,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                ),
            )

            Spacer(Modifier.height(8.dp))
            BasicText(
                text = "Win32MainDispatcher 心跳 ${probe.mainTicks}",
                style = TextStyle(
                    color = Color(0xFF7B8391),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.SansSerif,
                ),
            )

            Spacer(Modifier.height(28.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NativeActionPill(
                    label = "减一",
                    primary = false,
                    onPositionedCenter = { probe.minusCenterPx = it },
                    onClick = { probe.count-- },
                )
                NativeActionPill(
                    label = "点击加一",
                    primary = true,
                    onPositionedCenter = { probe.plusCenterPx = it },
                    onClick = { probe.count++ },
                )
                NativeActionPill(
                    label = "归零",
                    primary = false,
                    onPositionedCenter = {},
                    onClick = { probe.count = 0 },
                )
            }
        }
    }
}

@Composable
private fun NativeActionPill(label: String, primary: Boolean, onPositionedCenter: (Offset) -> Unit, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val baseBg = if (primary) Color(0xFF1E66F5) else Color(0xFFE5E8EE)
    val hoverBg = if (primary) Color(0xFF1656D6) else Color(0xFFD9DEE7)
    val pressBg = if (primary) Color(0xFF1046B2) else Color(0xFFCCD2DE)
    val targetBg = when {
        isPressed -> pressBg
        isHovered -> hoverBg
        else -> baseBg
    }
    val bgColor by animateColorAsState(targetValue = targetBg)
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    )

    Box(
        modifier = Modifier
            .onGloballyPositioned { coords ->
                val pos = coords.positionInWindow()
                val sz = coords.size
                onPositionedCenter(Offset(pos.x + sz.width / 2f, pos.y + sz.height / 2f))
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(22.dp))
            .background(bgColor)
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                color = if (primary) Color.White else Color(0xFF1D222C),
                fontSize = 15.sp,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}
