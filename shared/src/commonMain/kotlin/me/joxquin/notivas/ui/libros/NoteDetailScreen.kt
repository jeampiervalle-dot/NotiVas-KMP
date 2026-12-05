package me.joxquin.notivas.ui.libros

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.joxquin.notivas.data.local.AppThemeStyle
import kotlinx.coroutines.launch
import me.joxquin.notivas.data.model.Note
import me.joxquin.notivas.shared.resources.Res
import me.joxquin.notivas.shared.resources.back
import me.joxquin.notivas.shared.resources.book_notes_cd_delete
import me.joxquin.notivas.shared.resources.book_notes_delete_confirm
import me.joxquin.notivas.shared.resources.book_notes_delete_title
import me.joxquin.notivas.shared.resources.books_title
import me.joxquin.notivas.shared.resources.note_cd_edit
import me.joxquin.notivas.shared.resources.note_content_label
import me.joxquin.notivas.shared.resources.note_empty_content
import me.joxquin.notivas.shared.resources.note_link
import me.joxquin.notivas.shared.resources.note_unlink
import me.joxquin.notivas.shared.resources.note_linked_notes
import me.joxquin.notivas.shared.resources.note_linked_none
import me.joxquin.notivas.shared.resources.note_parent
import me.joxquin.notivas.shared.resources.note_link_confirm_move
import me.joxquin.notivas.shared.resources.note_unlink_confirm
import me.joxquin.notivas.shared.resources.note_open_parent
import me.joxquin.notivas.shared.resources.note_open_child
import me.joxquin.notivas.shared.resources.note_move
import me.joxquin.notivas.shared.resources.note_link_label
import me.joxquin.notivas.shared.resources.note_unlink_label
import me.joxquin.notivas.shared.resources.note_title_label
import me.joxquin.notivas.shared.resources.pdf_attach
import me.joxquin.notivas.shared.resources.pdf_attach_error
import me.joxquin.notivas.shared.resources.pdf_attach_too_large
import me.joxquin.notivas.shared.resources.pdf_attached
import me.joxquin.notivas.shared.resources.pdf_attaching
import me.joxquin.notivas.shared.resources.pdf_open
import me.joxquin.notivas.shared.resources.pdf_remove
import me.joxquin.notivas.shared.resources.save
import me.joxquin.notivas.ui.components.BackHandler
import me.joxquin.notivas.ui.components.miuix.BackNavigationIcon
import me.joxquin.notivas.domain.books.childrenOf
import me.joxquin.notivas.ui.components.miuix.MiuixBlurredBar
import me.joxquin.notivas.ui.components.miuix.MiuixPageTopAppBar
import me.joxquin.notivas.ui.components.miuix.miuixBackdropModifier
import me.joxquin.notivas.ui.components.miuix.miuixPageContentPadding
import me.joxquin.notivas.ui.components.miuix.miuixPageScrollModifiers
import me.joxquin.notivas.ui.components.miuix.rememberMiuixBlurBackdrop
import me.joxquin.notivas.util.PlatformPdfOpener
import me.joxquin.notivas.util.SelectedDocument
import me.joxquin.notivas.util.rememberDocumentPicker
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Pantalla 3 — Detalle de nota. Lectura / edición con lápiz; guardar; borrar con confirmación; PDF adjunto. */
@Composable
fun NoteDetailScreen(
    noteId: String,
    viewModel: BooksViewModel,
    themeStyle: AppThemeStyle,
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = false, onBack = onBack)

    val selectedNote by viewModel.selectedNote.collectAsState()
    val allNotes by viewModel.notes.collectAsState()
    val pdfOp by viewModel.pdfOp.collectAsState()
    LaunchedEffect(noteId) { viewModel.selectNote(noteId) }

    var lastValidNote by remember { mutableStateOf<Note?>(null) }
    val currentNote = selectedNote?.takeIf { it.id == noteId }
    if (currentNote != null) lastValidNote = currentNote
    val note = currentNote ?: lastValidNote
    val bookId = note?.bookId ?: lastValidNote?.bookId
    LaunchedEffect(bookId) { bookId?.let { viewModel.selectBook(it) } }

    var isEditing by remember { mutableStateOf(false) }
    var editTitle by remember { mutableStateOf("") }
    var editContent by remember { mutableStateOf("") }

    var showDelete by remember { mutableStateOf(false) }
    var showLinkPicker by remember { mutableStateOf(false) }
    var pendingMove by remember { mutableStateOf<Note?>(null) }
    var pendingUnlink by remember { mutableStateOf<Note?>(null) }
    var isDeleted by remember { mutableStateOf(false) }

    val pdfPicker = rememberDocumentPicker { doc: SelectedDocument ->
        viewModel.attachPdf(noteId, doc.bytes, doc.name)
    }

    val backdrop = rememberMiuixBlurBackdrop()
    val scrollBehavior = MiuixScrollBehavior()

    val title = note?.title ?: stringResource(Res.string.books_title)
    val saveLabel = stringResource(Res.string.save)
    val editLabel = stringResource(Res.string.note_cd_edit)
    val titleLabel = stringResource(Res.string.note_title_label)
    val contentLabel = stringResource(Res.string.note_content_label)
    val emptyContentLabel = stringResource(Res.string.note_empty_content)
    val deleteNoteTitle = stringResource(Res.string.book_notes_delete_title)
    val deleteNoteMessage = stringResource(Res.string.book_notes_delete_confirm, title)
    val deleteContentLabel = stringResource(Res.string.book_notes_cd_delete)
    val noteLinkLabel = stringResource(Res.string.note_link_label)
    val noteUnlinkLabel = stringResource(Res.string.note_unlink_label)

    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val onAttachPdf: () -> Unit = { pdfPicker.launchDocumentPicker(listOf("pdf")) }
    val onOpenPdf: () -> Unit = { note?.pdfPath?.let { path -> scope.launch { PlatformPdfOpener.openPdf(path) } } }
    val onRemovePdf: () -> Unit = { viewModel.removePdf(noteId) }

    fun enterEdit() {
        editTitle = note?.title.orEmpty()
        editContent = note?.content.orEmpty()
        isEditing = true
    }

    fun saveEdit() {
        viewModel.updateNote(noteId, editTitle.trim(), editContent)
        isEditing = false
    }

    if (showDelete) {
        ConfirmDeleteDialog(
            themeStyle = themeStyle,
            title = deleteNoteTitle,
            message = deleteNoteMessage,
            onDismiss = { showDelete = false },
            onConfirm = {
                if (!isDeleted) {
                    isDeleted = true
                    showDelete = false
                    viewModel.deleteNote(noteId) { isDeleted = false }
                    onBack()
                }
            }
        )
    }

    LinkPickerSheet(
        show = showLinkPicker,
        currentNoteId = noteId,
        notes = allNotes,
        themeStyle = themeStyle,
        backdrop = backdrop,
        onDismiss = { showLinkPicker = false },
        onPick = { target ->
            showLinkPicker = false
            if (target.parentNoteId != null && target.parentNoteId != noteId) {
                pendingMove = target // pide confirmación antes de mover
            } else {
                viewModel.setParentNote(target.id, noteId)
            }
        }
    )
    pendingMove?.let { target ->
        ConfirmDialog(
            themeStyle = themeStyle,
            title = noteLinkLabel,
            message = stringResource(Res.string.note_link_confirm_move, target.title),
            confirmLabel = stringResource(Res.string.note_move),
            onDismiss = { pendingMove = null },
            onConfirm = { val id = target.id; pendingMove = null; viewModel.setParentNote(id, noteId) }
        )
    }
    pendingUnlink?.let { target ->
        ConfirmDialog(
            themeStyle = themeStyle,
            title = noteUnlinkLabel,
            message = stringResource(Res.string.note_unlink_confirm),
            confirmLabel = noteUnlinkLabel,
            destructive = true,
            onDismiss = { pendingUnlink = null },
            onConfirm = { val id = target.id; pendingUnlink = null; viewModel.setParentNote(id, null) }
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
                            if (isEditing) {
                                GlassIconButton(onClick = { showLinkPicker = true }, backdrop = backdrop) {
                                    MiuixIcon(imageVector = Icons.Default.Link, contentDescription = noteLinkLabel, tint = MiuixTheme.colorScheme.onSurface)
                                }
                            }
                            GlassIconButton(onClick = { if (isEditing) saveEdit() else enterEdit() }, backdrop = backdrop) {
                                MiuixIcon(
                                    imageVector = if (isEditing) Icons.Default.Check else Icons.Default.Edit,
                                    contentDescription = if (isEditing) saveLabel else editLabel,
                                    tint = MiuixTheme.colorScheme.onSurface
                                )
                            }
                            GlassIconButton(onClick = { showDelete = true }, backdrop = backdrop) {
                                MiuixIcon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = deleteContentLabel,
                                    tint = MiuixTheme.colorScheme.error
                                )
                            }
                        }
                    )
                }
            },
            modifier = modifier.fillMaxSize()
        ) { innerPadding ->
            val contentPadding = miuixPageContentPadding(innerPadding, extraTop = 8.dp, extraBottom = 16.dp)
            Box(modifier = Modifier.fillMaxSize().miuixBackdropModifier(backdrop)) {
                LazyColumn(
                    state = rememberLazyListState(),
                    modifier = Modifier.fillMaxSize().miuixPageScrollModifiers(scrollBehavior),
                    contentPadding = contentPadding,
                    overscrollEffect = null,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isEditing) {
                        item {
                            MiuixTextField(
                                value = editTitle,
                                onValueChange = { editTitle = it },
                                label = titleLabel,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            MiuixTextField(
                                value = editContent,
                                onValueChange = { editContent = it },
                                label = contentLabel,
                                minLines = 8,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        item {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                MiuixText(text = title, style = MaterialTheme.typography.headlineSmall, color = MiuixTheme.colorScheme.onSurface)
                                Spacer(Modifier.height(12.dp))
                                val body = note?.content.orEmpty()
                                if (body.isBlank()) {
                                    MiuixText(text = emptyContentLabel, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                } else {
                                    MiuixText(text = body, color = MiuixTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                    item {
                        PdfSection(
                            note = note,
                            themeStyle = themeStyle,
                            isAttaching = pdfOp.isAttaching,
                            error = pdfOp.error,
                            onAttach = onAttachPdf,
                            onOpen = onOpenPdf,
                            onRemove = onRemovePdf
                        )
                    }
                    item {
                        HierarchySection(
                            note = note,
                            notes = allNotes,
                            themeStyle = themeStyle,
                            onOpenNote = onOpenNote,
                            onUnlink = { pendingUnlink = it }
                        )
                    }
                }
            }
        }
    } else {
        Scaffold(
            topBar = {
                @OptIn(ExperimentalMaterial3Api::class)
                TopAppBar(
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back), tint = MaterialTheme.colorScheme.onSurface)
                        }
                    },
                    actions = {
                        if (isEditing) {
                            IconButton(onClick = { showLinkPicker = true }) {
                                Icon(imageVector = Icons.Default.Link, contentDescription = noteLinkLabel, tint = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        IconButton(onClick = { if (isEditing) saveEdit() else enterEdit() }) {
                            Icon(
                                imageVector = if (isEditing) Icons.Default.Check else Icons.Default.Edit,
                                contentDescription = if (isEditing) saveLabel else editLabel,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = { showDelete = true }) {
                            Icon(imageVector = Icons.Default.Delete, contentDescription = deleteContentLabel, tint = MaterialTheme.colorScheme.error)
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isEditing) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text(titleLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editContent,
                        onValueChange = { editContent = it },
                        label = { Text(contentLabel) },
                        minLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(text = title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                    val body = note?.content.orEmpty()
                    if (body.isBlank()) {
                        Text(text = emptyContentLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(text = body, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                PdfSection(
                    note = note,
                    themeStyle = themeStyle,
                    isAttaching = pdfOp.isAttaching,
                    error = pdfOp.error,
                    onAttach = onAttachPdf,
                    onOpen = onOpenPdf,
                    onRemove = onRemovePdf
                )
                HierarchySection(
                    note = note,
                    notes = allNotes,
                    themeStyle = themeStyle,
                    onOpenNote = onOpenNote,
                    onUnlink = { pendingUnlink = it }
                )
            }
        }
    }
}

@Composable
private fun PdfSection(
    note: Note?,
    themeStyle: AppThemeStyle,
    isAttaching: Boolean,
    error: PdfOpError?,
    onAttach: () -> Unit,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    val hasPdf = !note?.pdfPath.isNullOrBlank()
    val attachLabel = stringResource(Res.string.pdf_attach)
    val openLabel = stringResource(Res.string.pdf_open)
    val removeLabel = stringResource(Res.string.pdf_remove)
    val attachedLabel = stringResource(Res.string.pdf_attached)
    val attachingLabel = stringResource(Res.string.pdf_attaching)
    val errorLabel = when (error) {
        PdfOpError.TooLarge -> stringResource(Res.string.pdf_attach_too_large)
        PdfOpError.AttachFailed -> stringResource(Res.string.pdf_attach_error)
        null -> null
    }
    val isMiuix = themeStyle == AppThemeStyle.MIUIX

    if (isMiuix) {
        MiuixCard(
            modifier = Modifier.fillMaxWidth(),
            colors = MiuixCardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
            insideMargin = PaddingValues(16.dp),
            pressFeedbackType = PressFeedbackType.None
        ) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasPdf) {
                    MiuixText(text = attachedLabel, style = MaterialTheme.typography.labelLarge, color = MiuixTheme.colorScheme.primary)
                    MiuixText(text = note?.pdfName.orEmpty(), color = MiuixTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MiuixTextButton(text = openLabel, onClick = onOpen, modifier = Modifier.weight(1f), colors = MiuixButtonDefaults.textButtonColorsPrimary())
                        MiuixTextButton(
                            text = removeLabel,
                            onClick = onRemove,
                            modifier = Modifier.weight(1f),
                            colors = MiuixButtonDefaults.textButtonColors(color = MiuixTheme.colorScheme.errorContainer, textColor = MiuixTheme.colorScheme.onErrorContainer)
                        )
                    }
                } else {
                    MiuixTextButton(
                        text = if (isAttaching) attachingLabel else attachLabel,
                        onClick = onAttach,
                        enabled = !isAttaching,
                        colors = MiuixButtonDefaults.textButtonColorsPrimary()
                    )
                    if (errorLabel != null) {
                        MiuixText(text = errorLabel, color = MiuixTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    } else {
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasPdf) {
                    Text(text = attachedLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(text = note?.pdfName.orEmpty(), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        androidx.compose.material3.TextButton(onClick = onOpen, modifier = Modifier.weight(1f)) { Text(openLabel) }
                        androidx.compose.material3.TextButton(
                            onClick = onRemove,
                            modifier = Modifier.weight(1f),
                            colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer, containerColor = MaterialTheme.colorScheme.errorContainer)
                        ) { Text(removeLabel) }
                    }
                } else {
                    androidx.compose.material3.TextButton(onClick = onAttach, enabled = !isAttaching) {
                        Text(if (isAttaching) attachingLabel else attachLabel)
                    }
                    if (errorLabel != null) {
                        Text(text = errorLabel, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun HierarchySection(
    note: Note?,
    notes: List<Note>,
    themeStyle: AppThemeStyle,
    onOpenNote: (String) -> Unit,
    onUnlink: (Note) -> Unit
) {
    val noteId = note?.id ?: return
    val isMiuix = themeStyle == AppThemeStyle.MIUIX
    val children = childrenOf(notes, noteId)
    val parent = note.parentNoteId?.let { pid -> notes.firstOrNull { it.id == pid } }

    val linkedTitle = stringResource(Res.string.note_linked_notes)
    val noneTitle = stringResource(Res.string.note_linked_none)
    val parentTitle = stringResource(Res.string.note_parent)
    val unlinkLabel = stringResource(Res.string.note_unlink)
    val openParent = stringResource(Res.string.note_open_parent)
    val openChild = stringResource(Res.string.note_open_child)

    if (isMiuix) {
        top.yukonga.miuix.kmp.basic.Card(
            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
            colors = top.yukonga.miuix.kmp.basic.CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
            insideMargin = androidx.compose.foundation.layout.PaddingValues(16.dp),
            pressFeedbackType = top.yukonga.miuix.kmp.utils.PressFeedbackType.None
        ) {
            androidx.compose.foundation.layout.Column(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (parent != null) {
                    MiuixText(text = parentTitle, style = MaterialTheme.typography.labelLarge, color = MiuixTheme.colorScheme.primary)
                    androidx.compose.foundation.layout.Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        MiuixText(text = parent.title, color = MiuixTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.weight(1f).padding(end = 8.dp))
                        // tap abre padre
                        top.yukonga.miuix.kmp.basic.TextButton(text = openParent, onClick = { onOpenNote(parent.id) })
                        top.yukonga.miuix.kmp.basic.TextButton(text = unlinkLabel, onClick = { onUnlink(note) }, colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.textButtonColors(color = MiuixTheme.colorScheme.errorContainer, textColor = MiuixTheme.colorScheme.onErrorContainer))
                    }
                }
                MiuixText(text = linkedTitle, style = MaterialTheme.typography.labelLarge, color = MiuixTheme.colorScheme.onSurface)
                if (children.isEmpty()) {
                    MiuixText(text = noneTitle, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                } else {
                    for (child in children) {
                        androidx.compose.foundation.layout.Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            MiuixText(text = child.title, color = MiuixTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.weight(1f))
                            top.yukonga.miuix.kmp.basic.TextButton(text = openChild, onClick = { onOpenNote(child.id) })
                            top.yukonga.miuix.kmp.basic.TextButton(text = unlinkLabel, onClick = { onUnlink(child) }, colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.textButtonColors(color = MiuixTheme.colorScheme.errorContainer, textColor = MiuixTheme.colorScheme.onErrorContainer))
                        }
                    }
                }
            }
        }
    } else {
        androidx.compose.material3.Card(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            androidx.compose.foundation.layout.Column(modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (parent != null) {
                    Text(text = parentTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    androidx.compose.foundation.layout.Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(text = parent.title, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.weight(1f))
                        androidx.compose.material3.TextButton(onClick = { onOpenNote(parent.id) }) { Text(openParent) }
                        androidx.compose.material3.TextButton(onClick = { onUnlink(note) }, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer, containerColor = MaterialTheme.colorScheme.errorContainer)) { Text(unlinkLabel) }
                    }
                }
                Text(text = linkedTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                if (children.isEmpty()) {
                    Text(text = noneTitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    for (child in children) {
                        androidx.compose.foundation.layout.Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(text = child.title, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.weight(1f))
                            androidx.compose.material3.TextButton(onClick = { onOpenNote(child.id) }) { Text(openChild) }
                            androidx.compose.material3.TextButton(onClick = { onUnlink(child) }, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer, containerColor = MaterialTheme.colorScheme.errorContainer)) { Text(unlinkLabel) }
                        }
                    }
                }
            }
        }
    }
}
