package me.joxquin.notivas.util

import java.awt.Desktop
import java.io.File
import kotlinx.coroutines.withContext

actual object PlatformPdfOpener {
    actual suspend fun openPdf(path: String): Boolean = withContext(AppDispatchers.IO) {
        runCatching {
            val file = File(path)
            if (!file.exists()) return@runCatching false
            if (!Desktop.isDesktopSupported()) return@runCatching false
            Desktop.getDesktop().open(file)
            true
        }.getOrDefault(false)
    }
}
