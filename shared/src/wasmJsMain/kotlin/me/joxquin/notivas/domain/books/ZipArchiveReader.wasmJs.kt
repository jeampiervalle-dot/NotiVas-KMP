package me.joxquin.notivas.domain.books

internal actual fun inflateRaw(data: ByteArray, expectedSize: Int): ByteArray {
    error("Este ZIP usa compresión DEFLATE, que no es compatible en web. Exporta el libro desde NotiVas para obtener un ZIP compatible.")
}
