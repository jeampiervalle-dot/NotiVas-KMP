package me.joxquin.notivas.data.local.db.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow
import me.joxquin.notivas.data.local.db.entities.NoteEntity

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE book_id = :bookId ORDER BY updated_at DESC")
    fun observeByBook(bookId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE book_id = :bookId ORDER BY updated_at DESC")
    suspend fun getByBook(bookId: String): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): NoteEntity?

    @Upsert
    suspend fun upsert(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM notes WHERE book_id = :bookId")
    suspend fun deleteByBook(bookId: String)

    @Query("UPDATE notes SET parent_note_id = NULL WHERE parent_note_id = :id")
    suspend fun clearParentOfChildren(id: String)
}
