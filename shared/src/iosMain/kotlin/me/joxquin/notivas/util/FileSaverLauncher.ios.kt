package me.joxquin.notivas.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.create
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
@Composable
actual fun rememberFileSaver(mimeType: String): FileSaverLauncher {
    return remember(mimeType) {
        FileSaverLauncher { suggestedName, payload ->
            runCatching {
                val path = NSTemporaryDirectory() + suggestedName
                val data = if (payload.isEmpty()) {
                    NSData.create(bytes = null, length = 0u)
                } else {
                    payload.usePinned { pinned ->
                        NSData.create(bytes = pinned.addressOf(0), length = payload.size.toULong())
                    }
                }
                data.writeToFile(path, true)
                val url = NSURL.fileURLWithPath(path)
                val controller = UIActivityViewController(activityItems = listOf(url), applicationActivities = null)
                val root = UIApplication.sharedApplication.keyWindow?.rootViewController
                root?.presentViewController(controller, animated = true, completion = null)
            }
        }
    }
}
