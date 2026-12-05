package me.joxquin.notivas.util

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

/**
 * iOS: abre el PDF mediante la app por defecto del sistema.
 * (Implementación mínima; se puede mejorar con UIDocumentInteractionController.)
 */
@OptIn(ExperimentalForeignApi::class)
actual object PlatformPdfOpener {
    actual suspend fun openPdf(path: String): Boolean {
        return runCatching {
            val exists = NSFileManager.defaultManager.fileExistsAtPath(path)
            if (!exists) return@runCatching false
            val url = NSURL.fileURLWithPath(path)
            val app = UIApplication.sharedApplication
            if (app.canOpenURL(url)) {
                app.openURL(url)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }
}
