package me.joxquin.notivas.util

/**
 * Abre un PDF con una aplicación externa del sistema.
 *
 * [path] es una ruta de almacenamiento interno de la app (devuelta por PlatformFileSystem),
 * NO una URI de picker temporal. Devuelve true si se pudo lanzar la apertura.
 */
expect object PlatformPdfOpener {
    suspend fun openPdf(path: String): Boolean
}
