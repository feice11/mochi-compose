// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.platform

import kotlin.js.JsException
import kotlinx.browser.window
import kotlinx.coroutines.async
import kotlinx.coroutines.await
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int8Array
import org.khronos.webgl.toByteArray
import org.w3c.fetch.Response

/** 网页里存放 Mochi 图标与字体的文件夹。 */
public const val MochiResourceFolder: String = "mochi-resources"

private val loaded = HashMap<String, ByteArray>()

/**
 * 下载 [MochiResourceFolder] 里的文件并留在内存里。图标和字体在绘制时立即要用，显示界面前先调用一次。
 *
 * @param paths 相对 [MochiResourceFolder] 的路径。
 */
public suspend fun preloadWebResources(paths: List<String>): Unit = coroutineScope {
    paths.map { path -> async { loadWebResource(path) } }.awaitAll()
}

/** 读取一个文件，没有下载过时先下载。网络中断时会再试两次，仍然失败或找不到文件时抛出异常。 */
public suspend fun loadWebResource(path: String): ByteArray = loaded[path] ?: run {
    var attempt = 1
    var bytes: ByteArray? = null
    while (bytes == null) {
        bytes = try {
            download(path)
        } catch (error: JsException) {
            // 只有连接中断才会走到这里，文件不存在时 fetch 正常返回
            if (attempt == MaxAttempts) throw IllegalStateException("Could not download $path", error)
            delay(attempt++ * RetryMillis)
            null
        }
    }
    bytes.also { loaded[path] = it }
}

private const val MaxAttempts = 3
private const val RetryMillis = 500L

private suspend fun download(path: String): ByteArray {
    val response = window.fetch("$MochiResourceFolder/$path").await<Response>()
    check(response.ok) { "Missing resource: $path" }
    return Int8Array(response.arrayBuffer().await<ArrayBuffer>()).toByteArray()
}

/** 读取已经下载好的文件。 */
public fun readBundledResource(path: String): ByteArray =
    checkNotNull(loaded[path]) { "Resource is not loaded yet: $path. Call preloadWebResources first." }
