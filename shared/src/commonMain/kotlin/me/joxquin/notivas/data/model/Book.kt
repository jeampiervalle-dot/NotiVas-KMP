package me.joxquin.notivas.data.model

/**
 * Libro (carpeta) que agrupa notas. Análogo a un vault/folder de Obsidian.
 *
 * @param id identificador único estable (UUID generado en cliente).
 * @param title título visible del libro.
 * @param createdAt instante de creación en epoch millis.
 */
data class Book(
    val id: String,
    val title: String,
    val createdAt: Long
)
