package me.joxquin.notivas.domain.books

import java.util.zip.Inflater

internal actual fun inflateRaw(data: ByteArray, expectedSize: Int): ByteArray {
    val inflater = Inflater(true)
    return try {
        inflater.setInput(data)
        val out = ByteArray(expectedSize.coerceAtLeast(0))
        var offset = 0
        while (!inflater.finished() && offset < out.size) {
            val count = inflater.inflate(out, offset, out.size - offset)
            if (count == 0) {
                if (inflater.needsInput() || inflater.needsDictionary()) error("ZIP DEFLATE inválido")
            }
            offset += count
        }
        if (!inflater.finished() || offset != out.size) error("ZIP DEFLATE inválido")
        out
    } finally {
        inflater.end()
    }
}
