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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LibraryBooks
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import me.joxquin.notivas.util.SelectedDocument
import me.joxquin.notivas.util.rememberDocumentPicker
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.unit.dp
import me.joxquin.notivas.data.local.AppThemeStyle
import me.joxquin.notivas.data.model.Book
import me.joxquin.notivas.shared.resources.Res
import me.joxquin.notivas.shared.resources.back
import me.joxquin.notivas.shared.resources.books_backup_cd
import me.joxquin.notivas.shared.resources.books_import_file
import me.joxquin.notivas.shared.resources.books_import_error
import me.joxquin.notivas.shared.resources.books_import_success
import me.joxquin.notivas.shared.resources.close
import me.joxquin.notivas.shared.resources.books_cd_create
import me.joxquin.notivas.shared.resources.books_cd_delete
import me.joxquin.notivas.shared.resources.books_cd_rename
import me.joxquin.notivas.shared.resources.books_create
import me.joxquin.notivas.shared.resources.books_create_title
import me.joxquin.notivas.shared.resources.books_delete_confirm
import me.joxquin.notivas.shared.resources.books_delete_title
import me.joxquin.notivas.shared.resources.books_empty_body
import me.joxquin.notivas.shared.resources.books_empty_title
import me.joxquin.notivas.shared.resources.books_name_label
import me.joxquin.notivas.shared.resources.books_rename
import me.joxquin.notivas.shared.resources.books_rename_title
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
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/** Pantalla 1 — Libros (carpetas). Crear, renombrar, borrar; tocar un libro abre la pantalla 2. */
@Composable
fun BooksScreen(
    viewModel: BooksViewModel,
    themeStyle: AppThemeStyle,
    onBack: () -> Unit,
    onOpenBook: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = false, onBack = onBack)

    val books by viewModel.books.collectAsState()
    val title = stringResource(Res.string.books_title)
    val backdrop = rememberMiuixBlurBackdrop()
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()

    var showCreateSheet by remember { mutableStateOf(false) }
    var showBackupSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Book?>(null) }
    var deleteTarget by remember { mutableStateOf<Book?>(null) }
    var isDeleted by remember { mutableStateOf(false) }
    val fileTransfer by viewModel.fileTransfer.collectAsState()
    val importFileLabel = stringResource(Res.string.books_import_file)
    val importError = stringResource(Res.string.books_import_error)
    val importSuccessTemplate = stringResource(Res.string.books_import_success)

    val importPicker = rememberDocumentPicker { doc: SelectedDocument ->
        val name = doc.name.lowercase()
        when {
            name.endsWith(".zip") -> viewModel.importBookFromZipBytes(doc.bytes, doc.name)
            else -> viewModel.importBookFromJsonText(runCatching { doc.bytes.decodeToString() }.getOrDefault(""))
        }
    }

    val transferMessage = when (fileTransfer.phase) {
        FileTransferPhase.Success -> importSuccessTemplate.replace("%1\$s", fileTransfer.bookTitle.orEmpty())
        FileTransferPhase.Error -> importError
        else -> null
    }
    if (transferMessage != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { viewModel.clearFileTransfer() },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { viewModel.clearFileTransfer() }) {
                    Text(stringResource(Res.string.close))
                }
            },
            title = { Text(if (fileTransfer.phase == FileTransferPhase.Error) stringResource(Res.string.books_import_error) else stringResource(Res.string.books_import_file)) },
            text = { Text(transferMessage) }
        )
    }

    val createLabel = stringResource(Res.string.books_create)
    val renameLabel = stringResource(Res.string.books_rename)

    // ---- Hojas ----
    BookBackupSheet(
        show = showBackupSheet,
        bookId = null,
        viewModel = viewModel,
        themeStyle = themeStyle,
        backdrop = backdrop,
        onDismissRequest = { showBackupSheet = false },
        onImportLocal = {
            showBackupSheet = false
            importPicker.launchDocumentPicker(listOf("json", "zip"))
        }
    )
    EditorSheet(
        show = showCreateSheet,
        title = stringResource(Res.string.books_create_title),
        fieldLabel = stringResource(Res.string.books_name_label),
        initialValue = "",
        themeStyle = themeStyle,
        backdrop = backdrop,
        onDismiss = { showCreateSheet = false },
        onConfirm = { name ->
            viewModel.createBook(name)
            showCreateSheet = false
        }
    )
    EditorSheet(
        show = renameTarget != null,
        title = stringResource(Res.string.books_rename_title),
        fieldLabel = stringResource(Res.string.books_name_label),
        initialValue = renameTarget?.title.orEmpty(),
        themeStyle = themeStyle,
        backdrop = backdrop,
        onDismiss = { renameTarget = null },
        onConfirm = { name ->
            renameTarget?.let { viewModel.renameBook(it.id, name) }
            renameTarget = null
        }
    )
    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            themeStyle = themeStyle,
            title = stringResource(Res.string.books_delete_title),
            message = stringResource(Res.string.books_delete_confirm, target.title),
            onDismiss = { deleteTarget = null },
            onConfirm = {
                if (!isDeleted) {
                    isDeleted = true
                    deleteTarget = null
                    viewModel.deleteBook(target.id) { isDeleted = false }
                }
            }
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
                            GlassIconButton(onClick = { showBackupSheet = true }, backdrop = backdrop) {
                                MiuixIcon(
                                    imageVector = Icons.Default.CloudUpload,
                                    contentDescription = stringResource(Res.string.books_backup_cd),
                                    tint = MiuixTheme.colorScheme.onSurface
                                )
                            }
                            if (books.isNotEmpty()) {
                                GlassIconButton(onClick = { showCreateSheet = true }, backdrop = backdrop) {
                                    MiuixIcon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = stringResource(Res.string.books_cd_create),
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
                    if (books.isEmpty()) {
                        item {
                            EmptyBooks(
                                isMiuix = true,
                                title = stringResource(Res.string.books_empty_title),
                                body = stringResource(Res.string.books_empty_body),
                                cta = createLabel,
                                onCreate = { showCreateSheet = true }
                            )
                        }
                    } else {
                        items(books, key = { it.id }) { book ->
                            MiuixBookCard(
                                book = book,
                                renameLabel = renameLabel,
                                deleteLabel = stringResource(Res.string.books_cd_delete),
                                onOpen = { onOpenBook(book.id) },
                                onRename = { renameTarget = book },
                                onDelete = { deleteTarget = book }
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
                    title = { Text(title) },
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
                        IconButton(onClick = { showBackupSheet = true }) {
                            Icon(
                                imageVector = Icons.Default.CloudUpload,
                                contentDescription = stringResource(Res.string.books_backup_cd),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (books.isNotEmpty()) {
                            IconButton(onClick = { showCreateSheet = true }) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = stringResource(Res.string.books_cd_create),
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
                if (books.isEmpty()) {
                    item {
                        EmptyBooks(
                            isMiuix = false,
                            title = stringResource(Res.string.books_empty_title),
                            body = stringResource(Res.string.books_empty_body),
                            cta = createLabel,
                            onCreate = { showCreateSheet = true }
                        )
                    }
                } else {
                    items(books, key = { it.id }) { book ->
                        MaterialBookCard(
                            book = book,
                            renameLabel = renameLabel,
                            deleteLabel = stringResource(Res.string.books_cd_delete),
                            onOpen = { onOpenBook(book.id) },
                            onRename = { renameTarget = book },
                            onDelete = { deleteTarget = book }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyBooks(
    isMiuix: Boolean,
    title: String,
    body: String,
    cta: String,
    onCreate: () -> Unit
) {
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
                MiuixIcon(
                    imageVector = Icons.Default.LibraryBooks,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(36.dp)
                )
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
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LibraryBooks,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(36.dp)
                )
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(text = body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                androidx.compose.material3.TextButton(onClick = onCreate) { Text(cta) }
            }
        }
    }
}

@Composable
private fun MiuixBookCard(
    book: Book,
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
        Row(modifier = Modifier.fillMaxWidth().animateContentSize(), verticalAlignment = Alignment.CenterVertically) {
            MiuixIcon(
                imageVector = Icons.Default.LibraryBooks,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                MiuixText(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
private fun MaterialBookCard(
    book: Book,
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
                imageVector = Icons.Default.LibraryBooks,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
