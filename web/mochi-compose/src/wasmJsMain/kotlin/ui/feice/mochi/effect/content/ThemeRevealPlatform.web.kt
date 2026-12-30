// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.layer.GraphicsLayer
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import ui.feice.mochi.utils.HostView
import ui.feice.mochi.utils.MochiRuntimeShader

private const val HostFadeMillis = 320
private const val HostRevealMillis = 560

/**
 * 网页上的 Compose 取一张整屏截图要用处理器重画一遍，可能停住好几秒。这里让浏览器在显卡上复制画布，
 * 盖在最上面，换好主题后再把它淡出或挖开。换主题这一下再慢，过渡动画也不会缺帧。
 */
internal actual suspend fun HostView.playHostReveal(origin: Offset?, change: () -> Unit): Boolean {
    // 画布的内容只在画完的这一刻能读到
    withFrameNanos { }
    val frozen = suspendCancellableCoroutine { continuation ->
        freezeCanvasAfterFrame { continuation.resume(it) }
    }
    var playing = false
    try {
        change()
        if (!frozen) return true
        // 新画面真正画出来之后再开始过渡
        repeat(3) { withFrameNanos { } }
        playing = true
        suspendCancellableCoroutine { continuation ->
            val finish = { if (continuation.isActive) continuation.resume(Unit) }
            if (origin == null) {
                fadeFrozenCanvas(HostFadeMillis, finish)
            } else {
                openFrozenCanvas(origin.x.toDouble(), origin.y.toDouble(), HostRevealMillis, finish)
            }
        }
    } finally {
        // 已经开始的过渡会自己放完并清理，中途又切换时由下一次接上当时的画面
        if (!playing) releaseFrozenCanvas()
    }
    return true
}

private fun freezeCanvasAfterFrame(done: (Boolean) -> Unit) {
    js(
        """{
            const find = node => {
                if (node.tagName === 'CANVAS') return node;
                for (const child of [...node.children, ...(node.shadowRoot ? node.shadowRoot.children : [])]) {
                    const canvas = child.dataset && child.dataset.mochiFrozen ? null : find(child);
                    if (canvas) return canvas;
                }
                return null;
            };
            // 帧回调按登记顺序执行，此时登记的排在 Compose 之后，同一帧里画布还没有交给屏幕
            queueMicrotask(() => {
                try {
                    const canvas = find(document.body);
                    const context = canvas && document.createElement('canvas').getContext('2d');
                    if (!context) { done(false); return; }
                    const copy = context.canvas;
                    copy.width = canvas.width;
                    copy.height = canvas.height;
                    context.drawImage(canvas, 0, 0);
                    const box = canvas.getBoundingClientRect();
                    copy.dataset.mochiFrozen = 'true';
                    copy.style.cssText = 'position:fixed;pointer-events:none;z-index:2147483647;left:' + box.left + 'px;top:' +
                        box.top + 'px;width:' + box.width + 'px;height:' + box.height + 'px';
                    const previous = globalThis.mochiFrozen;
                    if (previous) {
                        // 上一次还没淡完：把它当时的样子一起画进来，画面不会跳
                        if (!previous.style.webkitMaskImage) {
                            context.globalAlpha = Number(getComputedStyle(previous).opacity);
                            context.drawImage(previous, 0, 0);
                        }
                        previous.remove();
                        previous.width = 0;
                    }
                    document.body.appendChild(copy);
                    globalThis.mochiFrozen = copy;
                    done(true);
                } catch (e) {
                    done(false);
                }
            });
        }""",
    )
}

private fun fadeFrozenCanvas(millis: Int, done: () -> Unit) {
    js(
        """{
            const copy = globalThis.mochiFrozen;
            const fade = copy.animate([{ opacity: 1 }, { opacity: 0 }],
                { duration: millis, easing: 'cubic-bezier(0.33, 0, 0.2, 1)', fill: 'forwards' });
            fade.onfinish = () => {
                if (globalThis.mochiFrozen !== copy) return;
                copy.remove();
                copy.width = 0;
                globalThis.mochiFrozen = null;
                done();
            };
        }""",
    )
}

private fun openFrozenCanvas(x: Double, y: Double, millis: Int, done: () -> Unit) {
    js(
        """{
            const copy = globalThis.mochiFrozen;
            const scale = copy.width / copy.clientWidth;
            const cx = x / scale, cy = y / scale;
            const far = Math.hypot(Math.max(cx, copy.clientWidth - cx), Math.max(cy, copy.clientHeight - cy)) + 24;
            const start = performance.now();
            const step = () => {
                if (globalThis.mochiFrozen !== copy) return;
                const t = Math.min(1, (performance.now() - start) / millis);
                if (t >= 1) {
                    copy.remove();
                    copy.width = 0;
                    globalThis.mochiFrozen = null;
                    done();
                    return;
                }
                const radius = far * (1 - Math.pow(1 - t, 3));
                const mask = 'radial-gradient(circle at ' + cx + 'px ' + cy + 'px, transparent ' + Math.max(0, radius - 24) +
                    'px, black ' + radius + 'px)';
                copy.style.webkitMaskImage = mask;
                copy.style.maskImage = mask;
                requestAnimationFrame(step);
            };
            step();
        }""",
    )
}

private fun releaseFrozenCanvas() {
    js(
        """{
            const copy = globalThis.mochiFrozen;
            if (copy) {
                copy.remove();
                copy.width = 0;
                globalThis.mochiFrozen = null;
            }
        }""",
    )
}

@Composable
internal actual fun rememberRevealLayer(): GraphicsLayer? = null

internal actual fun Modifier.recordRevealLayer(layer: GraphicsLayer?): Modifier = this

internal actual fun HostView.canCaptureReveal(): Boolean = true

// 过渡全部由浏览器播放，用不到截图和下面的画法。
internal actual suspend fun captureWindow(view: HostView, bounds: Rect, layer: GraphicsLayer?): ImageBitmap? = null

internal actual fun ImageBitmap.recycleSafely() = Unit

internal actual fun MochiRuntimeShader.bindRevealShot(shot: ImageBitmap?): Boolean = false

internal actual fun applyRevealFeather(hole: Paint, glow: Paint, radius: Float): Boolean = false
