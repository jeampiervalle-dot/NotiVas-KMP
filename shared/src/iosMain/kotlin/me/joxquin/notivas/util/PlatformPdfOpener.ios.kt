package me.joxquin.notivas.util

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

/**
 * iOS fase 1 mínima: intenta abrir el PDF con `UIApplication.openURL`.
 * Apertura robusta (UIDocumentInteractionController / QuickLook) marcada como pendiente.
 */
@OptIn(ExperimentalForeignApi::class)
actual object PlatformPdfOpener {
    actual fun openPdf(path: String): Boolean {
        return try {
            if (!NSFileManager.defaultManager.fileExistsAtPath(path)) return false
            val url = NSURL.fileURLWithPath(path)
            UIApplication.sharedApplication.openURL(url)
        } catch (_: Throwable) {
            false
        }
    }
}
