package me.joxquin.notivas.data.model

/**
 * Nota dentro de un [Book].
 *
 * Los enlaces del grafo NO se persisten; se derivan en tiempo de ejecución
 * (ver `me.joxquin.notivas.domain.books.buildGraph`).
 *
 * @param id identificador único estable (UUID generado en cliente).
 * @param bookId id del libro al que pertenece la nota.
 * @param title título de la nota.
 * @param content contenido en texto plano.
 * @param parentNoteId id de la nota padre dentro del libro, o null si cuelga de la carpeta. Fuente de verdad de la jerarquía; no se deriva del contenido.
 * @param pdfPath ruta en almacenamiento propio de la app al PDF copiado, o null. Nunca la URI original.
 * @param pdfName nombre original del archivo PDF, o null.
 * @param updatedAt instante de última modificación en epoch millis.
 */
data class Note(
    val id: String,
    val bookId: String,
    val title: String,
    val content: String,
    val parentNoteId: String? = null,
    val pdfPath: String? = null,
    val pdfName: String? = null,
    val updatedAt: Long
)
