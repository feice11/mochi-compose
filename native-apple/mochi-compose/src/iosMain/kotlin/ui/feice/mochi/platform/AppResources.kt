// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.platform

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import platform.posix.memcpy

/** 应用包里存放 Mochi 图标与字体的文件夹。 */
public const val MochiResourceFolder: String = "mochi-resources"

/** 读取 [MochiResourceFolder] 里的文件。找不到时抛出异常。 */
public fun readBundledResource(path: String): ByteArray =
    checkNotNull(readFile("${NSBundle.mainBundle.resourcePath}/$MochiResourceFolder/$path")) { "Missing resource: $path" }

/** 读取整个文件，不存在时返回 `null`。 */
public fun readFile(path: String): ByteArray? {
    val data = NSData.dataWithContentsOfFile(path) ?: return null
    val bytes = ByteArray(data.length.toInt())
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
    return bytes
}
