package me.joxquin.notivas.data.local.db.entities

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import me.joxquin.notivas.data.model.Note

@Entity(
    tableName = "notes",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("book_id")
    ]
)
data class NoteEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "book_id")
    val bookId: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "content")
    val content: String,
    @ColumnInfo(name = "parent_note_id")
    val parentNoteId: String? = null,
    @ColumnInfo(name = "pdf_path")
    val pdfPath: String? = null,
    @ColumnInfo(name = "pdf_name")
    val pdfName: String? = null,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
) {
    fun toDomain(): Note = Note(
        id = id,
        bookId = bookId,
        title = title,
        content = content,
        parentNoteId = parentNoteId,
        pdfPath = pdfPath,
        pdfName = pdfName,
        updatedAt = updatedAt
    )

    companion object {
        fun fromDomain(note: Note): NoteEntity = NoteEntity(
            id = note.id,
            bookId = note.bookId,
            title = note.title,
            content = note.content,
            parentNoteId = note.parentNoteId,
            pdfPath = note.pdfPath,
            pdfName = note.pdfName,
            updatedAt = note.updatedAt
        )
    }
}
