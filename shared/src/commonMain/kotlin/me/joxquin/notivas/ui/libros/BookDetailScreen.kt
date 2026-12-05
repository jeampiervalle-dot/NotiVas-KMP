package me.joxquin.notivas.ui.libros

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Note
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import me.joxquin.notivas.util.rememberFileSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.unit.dp
import me.joxquin.notivas.data.local.AppThemeStyle
import me.joxquin.notivas.data.model.Book
import me.joxquin.notivas.data.model.Note
import me.joxquin.notivas.shared.resources.Res
import me.joxquin.notivas.shared.resources.back
import me.joxquin.notivas.shared.resources.books_backup_cd
import me.joxquin.notivas.shared.resources.books_export_error
import me.joxquin.notivas.shared.resources.books_export_json
import me.joxquin.notivas.shared.resources.books_export_zip
import me.joxquin.notivas.shared.resources.save
import me.joxquin.notivas.shared.resources.cancel
import me.joxquin.notivas.shared.resources.book_notes_cd_create
import me.joxquin.notivas.shared.resources.book_notes_cd_delete
import me.joxquin.notivas.shared.resources.book_notes_cd_open_note
import me.joxquin.notivas.shared.resources.book_notes_cd_rename
import me.joxquin.notivas.shared.resources.books_cd_delete
import me.joxquin.notivas.shared.resources.books_delete_confirm
import me.joxquin.notivas.shared.resources.books_delete_title
import me.joxquin.notivas.shared.resources.book_notes_create
import me.joxquin.notivas.shared.resources.book_notes_create_title
import me.joxquin.notivas.shared.resources.book_notes_delete_confirm
import me.joxquin.notivas.shared.resources.book_notes_delete_title
import me.joxquin.notivas.shared.resources.book_notes_empty_body
import me.joxquin.notivas.shared.resources.book_notes_empty_title
import me.joxquin.notivas.shared.resources.book_notes_name_label
import me.joxquin.notivas.shared.resources.book_notes_rename_title
import me.joxquin.notivas.shared.resources.books_cd_open_graph
import me.joxquin.notivas.shared.resources.books_title
import me.joxquin.notivas.ui.components.BackHandler
import me.joxquin.notivas.ui.components.miuix.BackNavigationIcon
import me.joxquin.notivas.ui.components.miuix.MiuixBlurredBar
import me.joxquin.notivas.ui.components.miuix.MiuixPageTopAppBar
import me.joxquin.notivas.ui.components.miuix.miuixBackdropModifier
import me.joxquin.notivas.ui.components.miuix.miuixPageContentPadding
import me.joxquin.notivas.ui.components.miuix.miuixPageScrollModifiers
import me.joxquin.notivas.ui.components.miuix.rememberMiuixBlurBackdrop
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import me.joxquin.notivas.ui.components.miuix.GlassSheetHeaderAction
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton

/** Pantalla 2 — Notas del libro. Lista, crear, renombrar, borrar; icono para abrir el grafo (pantalla 4). */
@Composable
fun BookDetailScreen(
    bookId: String,
    viewModel: BooksViewModel,
    themeStyle: AppThemeStyle,
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenGraph: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = false, onBack = onBack)

    val books by viewModel.books.collectAsState()
    val selectedBook by viewModel.selectedBook.collectAsState()
    val notes by viewModel.notes.collectAsState()

    LaunchedEffect(bookId) { viewModel.selectBook(bookId) }

    // Caché del modelo visual durante la transición de salida (AGENTS §3).
    var lastValidBook by remember { mutableStateOf<Book?>(null) }
    val currentBook = books.firstOrNull { it.id == bookId } ?: selectedBook?.takeIf { it.id == bookId }
    if (currentBook != null) lastValidBook = currentBook
    val book = currentBook ?: lastValidBook

    val backdrop = rememberMiuixBlurBackdrop()
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()

    var showCreateSheet by remember { mutableStateOf(false) }
    var showBackupSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Note?>(null) }
    var deleteTarget by remember { mutableStateOf<Note?>(null) }
    var deleteBook by remember { mutableStateOf(false) }
    var isDeleted by remember { mutableStateOf(false) }
    var showActions by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val exportJsonLabel = stringResource(Res.string.books_export_json)
    val exportZipLabel = stringResource(Res.string.books_export_zip)
    val jsonSaver = rememberFileSaver("application/json")
    val zipSaver = rememberFileSaver("application/zip")
    var pendingExport by remember { mutableStateOf<Triple<String, String, ByteArray>?>(null) } // mime, name, bytes

    fun exportJson() {
        scope.launch {
            val payload = viewModel.exportBookJson(bookId) ?: return@launch
            pendingExport = Triple("application/json", payload.first, payload.second)
        }
    }

    fun exportZip() {
        scope.launch {
            val payload = viewModel.exportBookZip(bookId) ?: return@launch
            pendingExport = Triple("application/zip", payload.first, payload.second)
        }
    }

    val title = book?.title ?: stringResource(Res.string.books_title)
    val createLabel = stringResource(Res.string.book_notes_create)

    BookBackupSheet(
        show = showBackupSheet,
        bookId = bookId,
        viewModel = viewModel,
        themeStyle = themeStyle,
        backdrop = backdrop,
        onDismissRequest = { showBackupSheet = false }
    )

    EditorSheet(
        show = showCreateSheet,
        title = stringResource(Res.string.book_notes_create_title),
        fieldLabel = stringResource(Res.string.book_notes_name_label),
        initialValue = "",
        themeStyle = themeStyle,
        backdrop = backdrop,
        onDismiss = { showCreateSheet = false },
        onConfirm = { name ->
            viewModel.createNote(name)
            showCreateSheet = false
        }
    )
    EditorSheet(
        show = renameTarget != null,
        title = stringResource(Res.string.book_notes_rename_title),
        fieldLabel = stringResource(Res.string.book_notes_name_label),
        initialValue = renameTarget?.title.orEmpty(),
        themeStyle = themeStyle,
        backdrop = backdrop,
        onDismiss = { renameTarget = null },
        onConfirm = { name ->
            renameTarget?.let { viewModel.renameNote(it.id, name) }
            renameTarget = null
        }
    )
    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            themeStyle = themeStyle,
            title = stringResource(Res.string.book_notes_delete_title),
            message = stringResource(Res.string.book_notes_delete_confirm, target.title),
            onDismiss = { deleteTarget = null },
            onConfirm = {
                if (!isDeleted) {
                    isDeleted = true
                    deleteTarget = null
                    viewModel.deleteNote(target.id) { isDeleted = false }
                }
            }
        )
    }

    if (deleteBook) {
        ConfirmDeleteDialog(
            themeStyle = themeStyle,
            title = stringResource(Res.string.books_delete_title),
            message = stringResource(Res.string.books_delete_confirm, title),
            onDismiss = { deleteBook = false },
            onConfirm = {
                // AGENTS §3: guardia isDeleted; onBack() SOLO aquí; sin LaunchedEffect.
                if (!isDeleted) {
                    isDeleted = true
                    deleteBook = false
                    viewModel.deleteBook(bookId) { isDeleted = false }
                    onBack()
                }
            }
        )
    }

    BookActionsSheet(
        show = showActions,
        themeStyle = themeStyle,
        backdrop = backdrop,
        onDismiss = { showActions = false },
        onExportJson = { showActions = false; exportJson() },
        onExportZip = { showActions = false; exportZip() },
        onBackup = { showActions = false; showBackupSheet = true }
    )

    pendingExport?.let { (mime, name, bytes) ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingExport = null },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    when (mime) {
                        "application/zip" -> zipSaver.save(name, bytes)
                        else -> jsonSaver.save(name, bytes)
                    }
                    pendingExport = null
                }) { Text(stringResource(Res.string.save)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { pendingExport = null }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
            title = { Text(if (mime == "application/zip") stringResource(Res.string.books_export_zip) else stringResource(Res.string.books_export_json)) },
            text = { Text(name) }
        )
    }

    if (themeStyle == AppThemeStyle.MIUIX) {
        MiuixScaffold(
            popupHost = {},
            topBar = {
                MiuixBlurredBar(backdrop = backdrop, scrollBehavior = scrollBehavior) {
                    MiuixPageTopAppBar(
                        title = title,
                        scrollBehavior = scrollBehavior,
                        navigationIcon = { BackNavigationIcon(onClick = onBack) },
                        actions = {
                            GlassIconButton(onClick = { deleteBook = true }, backdrop = backdrop) {
                                MiuixIcon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = stringResource(Res.string.books_cd_delete),
                                    tint = MiuixTheme.colorScheme.error
                                )
                            }
                            GlassIconButton(onClick = { onOpenGraph(bookId) }, backdrop = backdrop) {
                                MiuixIcon(
                                    imageVector = Icons.Default.AccountTree,
                                    contentDescription = stringResource(Res.string.books_cd_open_graph),
                                    tint = MiuixTheme.colorScheme.onSurface
                                )
                            }
                            GlassIconButton(onClick = { showActions = true }, backdrop = backdrop) {
                                MiuixIcon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = exportZipLabel,
                                    tint = MiuixTheme.colorScheme.onSurface
                                )
                            }
                            if (notes.isNotEmpty()) {
                                GlassIconButton(onClick = { showCreateSheet = true }, backdrop = backdrop) {
                                    MiuixIcon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = stringResource(Res.string.book_notes_cd_create),
                                        tint = MiuixTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    )
                }
            },
            modifier = modifier.fillMaxSize()
        ) { innerPadding ->
            val contentPadding = miuixPageContentPadding(innerPadding)
            Box(modifier = Modifier.fillMaxSize().miuixBackdropModifier(backdrop)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .overScrollVertical()
                        .scrollEndHaptic()
                        .miuixPageScrollModifiers(scrollBehavior),
                    contentPadding = contentPadding,
                    overscrollEffect = null,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (notes.isEmpty()) {
                        item { EmptyNotes(isMiuix = true, cta = createLabel, onCreate = { showCreateSheet = true }) }
                    } else {
                        items(notes, key = { it.id }) { note ->
                            MiuixNoteCard(
                                note = note,
                                openLabel = stringResource(Res.string.book_notes_cd_open_note),
                                renameLabel = stringResource(Res.string.book_notes_cd_rename),
                                deleteLabel = stringResource(Res.string.book_notes_cd_delete),
                                onOpen = { onOpenNote(note.id) },
                                onRename = { renameTarget = note },
                                onDelete = { deleteTarget = note }
                            )
                        }
                    }
                }
                VerticalScrollBar(
                    adapter = rememberScrollBarAdapter(listState),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                    trackPadding = contentPadding
                )
            }
        }
    } else {
        @OptIn(ExperimentalMaterial3Api::class)
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.back),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { deleteBook = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(Res.string.books_cd_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        IconButton(onClick = { onOpenGraph(bookId) }) {
                            Icon(
                                imageVector = Icons.Default.AccountTree,
                                contentDescription = stringResource(Res.string.books_cd_open_graph),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = { showActions = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = exportZipLabel,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (notes.isNotEmpty()) {
                            IconButton(onClick = { showCreateSheet = true }) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = stringResource(Res.string.book_notes_cd_create),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                )
            },
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = modifier.fillMaxSize()
        ) { paddingValues ->
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = paddingValues.calculateTopPadding() + 8.dp,
                    bottom = 120.dp,
                    start = 16.dp,
                    end = 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (notes.isEmpty()) {
                    item { EmptyNotes(isMiuix = false, cta = createLabel, onCreate = { showCreateSheet = true }) }
                } else {
                    items(notes, key = { it.id }) { note ->
                        MaterialNoteCard(
                            note = note,
                            openLabel = stringResource(Res.string.book_notes_cd_open_note),
                            renameLabel = stringResource(Res.string.book_notes_cd_rename),
                            deleteLabel = stringResource(Res.string.book_notes_cd_delete),
                            onOpen = { onOpenNote(note.id) },
                            onRename = { renameTarget = note },
                            onDelete = { deleteTarget = note }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyNotes(isMiuix: Boolean, cta: String, onCreate: () -> Unit) {
    val title = stringResource(Res.string.book_notes_empty_title)
    val body = stringResource(Res.string.book_notes_empty_body)
    if (isMiuix) {
        MiuixCard(
            modifier = Modifier.fillMaxWidth(),
            colors = MiuixCardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
            insideMargin = PaddingValues(24.dp),
            pressFeedbackType = PressFeedbackType.None
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiuixIcon(imageVector = Icons.Default.Note, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.size(36.dp))
                MiuixText(text = title, color = MiuixTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
                MiuixText(text = body, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                top.yukonga.miuix.kmp.basic.TextButton(
                    text = cta,
                    onClick = onCreate,
                    colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.textButtonColorsPrimary()
                )
            }
        }
    } else {
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = Icons.Default.Note, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(text = body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                androidx.compose.material3.TextButton(onClick = onCreate) { Text(cta) }
            }
        }
    }
}

@Composable
private fun MiuixNoteCard(
    note: Note,
    openLabel: String,
    renameLabel: String,
    deleteLabel: String,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        colors = MiuixCardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
        insideMargin = PaddingValues(16.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onOpen
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MiuixIcon(
                imageVector = if (note.pdfPath != null) Icons.Default.Description else Icons.Default.Note,
                contentDescription = openLabel,
                tint = MiuixTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                MiuixText(text = note.title, style = MaterialTheme.typography.titleMedium, color = MiuixTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val snippet = note.content.trim().replace("\n", " ")
                if (snippet.isNotEmpty()) {
                    MiuixText(text = snippet, style = MaterialTheme.typography.bodySmall, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            MiuixIconButton(onClick = onRename) {
                MiuixIcon(imageVector = Icons.Default.Edit, contentDescription = renameLabel, tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
            }
            MiuixIconButton(onClick = onDelete) {
                MiuixIcon(imageVector = Icons.Default.Delete, contentDescription = deleteLabel, tint = MiuixTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun MaterialNoteCard(
    note: Note,
    openLabel: String,
    renameLabel: String,
    deleteLabel: String,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        onClick = onOpen
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (note.pdfPath != null) Icons.Default.Description else Icons.Default.Note,
                contentDescription = openLabel,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                Text(text = note.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val snippet = note.content.trim().replace("\n", " ")
                if (snippet.isNotEmpty()) {
                    Text(text = snippet, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = onRename) {
                Icon(imageVector = Icons.Default.Edit, contentDescription = renameLabel, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) {
                Icon(imageVector = Icons.Default.Delete, contentDescription = deleteLabel, tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun BookActionsSheet(
    show: Boolean,
    themeStyle: AppThemeStyle,
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop?,
    onDismiss: () -> Unit,
    onExportJson: () -> Unit,
    onExportZip: () -> Unit,
    onBackup: () -> Unit
) {
    val title = stringResource(Res.string.books_title)
    val jsonLabel = stringResource(Res.string.books_export_json)
    val zipLabel = stringResource(Res.string.books_export_zip)
    val backupLabel = stringResource(Res.string.books_backup_cd)
    val closeLabel = stringResource(Res.string.back)

    if (themeStyle == AppThemeStyle.MIUIX) {
        GlassBottomSheet(
            show = show,
            onDismissRequest = onDismiss,
            backdrop = backdrop,
            progressiveBlur = true,
            title = title,
            startAction = {
                val dismissState = LocalDismissState.current
                GlassSheetHeaderAction(
                    onClick = { dismissState?.invoke() ?: onDismiss() },
                    imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                    contentDescription = closeLabel
                )
            }
        ) { sheetPadding ->
            Column(
                modifier = Modifier.padding(sheetPadding).fillMaxWidth().padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MiuixTextButton(text = jsonLabel, onClick = onExportJson, modifier = Modifier.fillMaxWidth())
                MiuixTextButton(text = zipLabel, onClick = onExportZip, modifier = Modifier.fillMaxWidth())
                MiuixTextButton(text = backupLabel, onClick = onBackup, modifier = Modifier.fillMaxWidth())
            }
        }
    } else {
        WindowBottomSheet(
            show = show,
            onDismissRequest = onDismiss,
            backgroundColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                androidx.compose.material3.TextButton(onClick = onExportJson, modifier = Modifier.fillMaxWidth()) { Text(jsonLabel) }
                androidx.compose.material3.TextButton(onClick = onExportZip, modifier = Modifier.fillMaxWidth()) { Text(zipLabel) }
                androidx.compose.material3.TextButton(onClick = onBackup, modifier = Modifier.fillMaxWidth()) { Text(backupLabel) }
            }
        }
    }
}
