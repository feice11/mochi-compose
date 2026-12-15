package me.earzuchan.hiro.compose.internal.windowinsets

import android.graphics.Rect as AndroidRect
import android.view.View
import androidx.compose.ui.geometry.Rect
import androidx.core.graphics.Insets as AndroidXInsets
import androidx.core.view.OnApplyWindowInsetsListener
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import me.earzuchan.hiro.compose.internal.util.logText
import me.earzuchan.hiro.compose.windowinsets.HiroInsetsValues
import me.earzuchan.hiro.compose.windowinsets.HiroWindowInsetsSnapshot
import me.earzuchan.hiro.log.HiroLog

internal class HiroWindowInsetsFiddlerForAndroid(private val changeWatcher: (HiroWindowInsetsSnapshot) -> Unit) : AutoCloseable {
    private var hostView: View? = null
    private var lastSnapshot: HiroWindowInsetsSnapshot? = null

    companion object {
        private const val TAG = "HiroWindowInsetsFiddler"
    }

    private val insetsListener = OnApplyWindowInsetsListener { _, insets ->
        applyInsets(insets)
        insets
    }

    private val animationCallback = object : WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
        override fun onProgress(insets: WindowInsetsCompat, runningAnimations: MutableList<WindowInsetsAnimationCompat>): WindowInsetsCompat {
            applyInsets(insets)
            return insets
        }
    }

    fun attach(view: View) {
        check(hostView == null) { "Hiro Android 窗口 Insets 桥已经挂载" }

        hostView = view
        ViewCompat.setOnApplyWindowInsetsListener(view, insetsListener)
        ViewCompat.setWindowInsetsAnimationCallback(view, animationCallback)

        HiroLog.d(TAG) { "已挂载" }

        readCurrentInsets(view)
        requestApplyInsets(view)
    }

    fun requestApplyInsets() {
        hostView?.let(::requestApplyInsets)
    }

    override fun close() {
        val view = hostView ?: return

        HiroLog.d(TAG) { "已卸载" }

        ViewCompat.setWindowInsetsAnimationCallback(view, null)
        ViewCompat.setOnApplyWindowInsetsListener(view, null)
        hostView = null
    }

    private fun requestApplyInsets(view: View) {
        if (view.isAttachedToWindow) ViewCompat.requestApplyInsets(view)
    }

    private fun readCurrentInsets(view: View) = ViewCompat.getRootWindowInsets(view)?.let(::applyInsets)

    private fun applyInsets(insets: WindowInsetsCompat) {
        val snapshot = insets.toHiroSnapshot()
        if (lastSnapshot == snapshot) return
        lastSnapshot = snapshot
        HiroLog.d(TAG) { "窗口Insets变化：状态栏=${snapshot.statusBars.logText()}，导航栏=${snapshot.navigationBars.logText()}，IME=${snapshot.ime.logText()}，刘海数=${snapshot.displayCutouts.size}" }
        changeWatcher(snapshot)
    }
}

private fun WindowInsetsCompat.toHiroSnapshot() = HiroWindowInsetsSnapshot(
    captionBar = getInsets(WindowInsetsCompat.Type.captionBar()).toHiroInsetsValues(),
    displayCutout = getInsets(WindowInsetsCompat.Type.displayCutout()).toHiroInsetsValues(),
    ime = getInsets(WindowInsetsCompat.Type.ime()).toHiroInsetsValues(),
    mandatorySystemGestures = getInsets(WindowInsetsCompat.Type.mandatorySystemGestures()).toHiroInsetsValues(),
    navigationBars = getInsets(WindowInsetsCompat.Type.navigationBars()).toHiroInsetsValues(),
    statusBars = getInsets(WindowInsetsCompat.Type.statusBars()).toHiroInsetsValues(),
    systemBars = getInsets(WindowInsetsCompat.Type.systemBars()).toHiroInsetsValues(),
    systemGestures = getInsets(WindowInsetsCompat.Type.systemGestures()).toHiroInsetsValues(),
    tappableElement = getInsets(WindowInsetsCompat.Type.tappableElement()).toHiroInsetsValues(),
    waterfall = displayCutout?.waterfallInsets?.toHiroInsetsValues() ?: HiroInsetsValues.Zero,
    displayCutouts = displayCutout?.boundingRects.orEmpty().map(AndroidRect::toComposeRect),
)

private fun AndroidXInsets.toHiroInsetsValues() = HiroInsetsValues(left, top, right, bottom)

private fun AndroidRect.toComposeRect() = Rect(
    left = left.toFloat(),
    top = top.toFloat(),
    right = right.toFloat(),
    bottom = bottom.toFloat(),
)
