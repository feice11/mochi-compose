// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import kotlinx.cinterop.readValue
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIPasteboard
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import ui.feice.mochi.basic.MochiBrowserState
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.nativecompat.monotonicNanos
import ui.feice.mochi.nativecompat.use

internal fun elapsedMillis() = monotonicNanos() / 1_000_000L

@Composable
internal fun rememberDemoActions() = DemoActions

internal object DemoActions {
    val version = DemoVersionName

    @Composable
    fun avatar() = remember {
        val bytes = runBlocking { demoPhotoBytes(R.drawable.avatar_feice) }
        Image.makeFromEncoded(bytes).use { BitmapPainter(it.toComposeImageBitmap()) }
    }

    fun catalog() = MochiLucide.catalog()

    fun vector(name: String, style: MochiIconStyle, weight: FontWeight = FontWeight.Normal) = MochiLucide.vector(name, style, weight)

    fun copy(text: String): Boolean {
        UIPasteboard.generalPasteboard.string = text
        return true
    }

    @Suppress("UNUSED_PARAMETER")
    fun share(url: String, title: String): Boolean {
        val link = NSURL.URLWithString(url) ?: return false
        val sheet = UIActivityViewController(activityItems = listOf(link), applicationActivities = null)
        return present(sheet)
    }

    @Suppress("UNUSED_PARAMETER")
    fun openArticle(browser: MochiBrowserState, url: String, title: String, html: String): Boolean {
        // 链接指向演示用的虚构文章，只打开随应用提供的本地正文
        val web = WKWebView(frame = CGRectZero.readValue(), configuration = WKWebViewConfiguration())
        web.loadHTMLString(html, baseURL = null)
        val page = UIViewController(nibName = null, bundle = null)
        page.view = web
        return present(page)
    }

    private fun present(controller: UIViewController): Boolean {
        var host = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return false
        while (true) host = host.presentedViewController ?: break
        // iPad 上分享面板是弹出框，必须指定从哪里弹出
        controller.popoverPresentationController?.let { popover ->
            popover.sourceView = host.view
            popover.sourceRect = CGRectMake(0.0, 0.0, 1.0, 1.0)
        }
        host.presentViewController(controller, animated = true, completion = null)
        return true
    }
}

internal const val SupportsWebPreview = false
