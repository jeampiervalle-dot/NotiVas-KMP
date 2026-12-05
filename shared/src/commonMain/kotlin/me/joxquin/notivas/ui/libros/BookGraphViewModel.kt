package me.joxquin.notivas.ui.libros

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import me.joxquin.notivas.data.repository.BooksRepository
import me.joxquin.notivas.domain.books.BookGraph
import me.joxquin.notivas.domain.books.buildGraph
import me.joxquin.notivas.util.AppDispatchers

data class BookGraphUiState(
    val graph: BookGraph? = null,
    val loading: Boolean = true,
    val warnings: List<String> = emptyList()
)

/**
 * Calcula el grafo del libro en [AppDispatchers.Default], expone [StateFlow], recalcula al cambiar las notas.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BookGraphViewModel(
    private val repository: BooksRepository
) : ViewModel() {

    private val _bookId = MutableStateFlow<String?>(null)

    val state: StateFlow<BookGraphUiState> = _bookId
        .flatMapLatest { bookId ->
            if (bookId == null) {
                flowOf(BookGraphUiState(graph = null, loading = false))
            } else {
                combine(
                    repository.observeBooks(),
                    repository.observeNotes(bookId)
                ) { books, notes ->
                    val book = books.firstOrNull { it.id == bookId }
                    if (book == null) {
                        BookGraphUiState(graph = null, loading = false)
                    } else {
                        val graph = buildGraph(book, notes)
                        BookGraphUiState(graph = graph, loading = false, warnings = graph.warnings)
                    }
                }
            }
        }
        .flowOn(AppDispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BookGraphUiState(loading = true))

    fun selectBook(bookId: String?) {
        _bookId.value = bookId
    }
}
