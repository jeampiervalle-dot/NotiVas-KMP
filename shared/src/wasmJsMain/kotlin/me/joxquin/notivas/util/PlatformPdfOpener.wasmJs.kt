package me.joxquin.notivas.util

/** wasmJs: sin almacenamiento binario propio; apertura externa pendiente. */
actual object PlatformPdfOpener {
    actual fun openPdf(path: String): Boolean = false
}
