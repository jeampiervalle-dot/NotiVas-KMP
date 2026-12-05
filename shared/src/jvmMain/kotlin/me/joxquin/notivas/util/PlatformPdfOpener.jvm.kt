package me.joxquin.notivas.util

import java.awt.Desktop
import java.io.File

/** Desktop fase 1 mínima: abre con el visor del sistema si `java.awt.Desktop` lo soporta. */
actual object PlatformPdfOpener {
    actual fun openPdf(path: String): Boolean {
        return try {
            val file = File(path)
            if (!file.exists()) return false
            if (!Desktop.isDesktopSupported()) return false
            val desktop = Desktop.getDesktop()
            if (!desktop.isSupported(Desktop.Action.OPEN)) return false
            desktop.open(file)
            true
        } catch (_: Throwable) {
            false
        }
    }
}
