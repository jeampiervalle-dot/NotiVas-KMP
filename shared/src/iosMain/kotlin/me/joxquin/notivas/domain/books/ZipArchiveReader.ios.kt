package me.joxquin.notivas.domain.books

internal actual fun inflateRaw(data: ByteArray, expectedSize: Int): ByteArray {
    error("Este ZIP usa compresión DEFLATE y no se puede importar en esta plataforma. Usa un ZIP exportado por NotiVas.")
}
