package me.joxquin.notivas.util

/**
 * Fase 1 del visor PDF: abrir el PDF copiado en almacenamiento propio con la app externa del sistema.
 * Android primero; iOS/Desktop/wasmJs implementación mínima o marcada como pendiente.
 * Fase 2 (visor propio PdfRenderer/PDFKit) fuera de alcance.
 */
expect object PlatformPdfOpener {
    /** @return true si se pudo iniciar la apertura; false si no hay visor o plataforma pendiente. */
    fun openPdf(path: String): Boolean
}
