package me.joxquin.notivas.ui.libros

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.joxquin.notivas.data.local.AppThemeStyle
import me.joxquin.notivas.shared.resources.Res
import me.joxquin.notivas.shared.resources.books_backup_action
import me.joxquin.notivas.shared.resources.books_backup_connect
import me.joxquin.notivas.shared.resources.books_import_file
import me.joxquin.notivas.shared.resources.books_backup_connected
import me.joxquin.notivas.shared.resources.books_backup_empty
import me.joxquin.notivas.shared.resources.books_backup_failed
import me.joxquin.notivas.shared.resources.books_backup_includes
import me.joxquin.notivas.shared.resources.books_backup_loading
import me.joxquin.notivas.shared.resources.books_backup_not_connected
import me.joxquin.notivas.shared.resources.books_backup_restore_action
import me.joxquin.notivas.shared.resources.books_backup_restore_confirm_action
import me.joxquin.notivas.shared.resources.books_backup_restore_confirm_message
import me.joxquin.notivas.shared.resources.books_backup_restore_confirm_title
import me.joxquin.notivas.shared.resources.books_backup_restored
import me.joxquin.notivas.shared.resources.books_backup_restoring
import me.joxquin.notivas.shared.resources.books_backup_section_book
import me.joxquin.notivas.shared.resources.books_backup_section_restore
import me.joxquin.notivas.shared.resources.books_backup_title
import me.joxquin.notivas.shared.resources.books_backup_uploaded
import me.joxquin.notivas.shared.resources.books_backup_uploaded_partial
import me.joxquin.notivas.shared.resources.books_backup_uploading
import me.joxquin.notivas.shared.resources.close
import me.joxquin.notivas.ui.components.miuix.GlassSheetHeaderAction
import me.joxquin.notivas.util.rememberGoogleAuthLauncher
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.window.WindowBottomSheet

/**
 * Hoja de respaldo/restauración de libros en Google Drive.
 *
 * - Si [bookId] no es null, permite subir ese libro (notas + PDFs) a `NotiVas/Libros`.
 * - Siempre lista los respaldos existentes y permite restaurarlos como libros nuevos.
 * - Si Drive no está conectado, ofrece el inicio de sesión de Google.
 */
@Composable
fun BookBackupSheet(
    show: Boolean,
    bookId: String?,
    viewModel: BooksViewModel,
    themeStyle: AppThemeStyle,
    backdrop: LayerBackdrop?,
    onDismissRequest: () -> Unit,
    onImportLocal: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (!show) return

    val state by viewModel.driveBackup.collectAsState()
    val connected by viewModel.isDriveConnected.collectAsState()
    val listState = rememberLazyListState()
    var restoreTarget by remember { mutableStateOf<DriveBackupEntry?>(null) }
    var authError by remember { mutableStateOf<String?>(null) }

    val authLauncher = rememberGoogleAuthLauncher(
        onAuthSuccess = { token, refreshToken, email ->
            authError = null
            viewModel.saveDriveAuth(token, refreshToken, email)
        },
        onAuthError = { message -> authError = message }
    )

    LaunchedEffect(show) { viewModel.refreshBackups() }

    val working = state.phase == DriveBackupPhase.Loading ||
        state.phase == DriveBackupPhase.Uploading ||
        state.phase == DriveBackupPhase.Restoring

    restoreTarget?.let { target ->
        ConfirmDialog(
            themeStyle = themeStyle,
            title = stringResource(Res.string.books_backup_restore_confirm_title),
            message = stringResource(Res.string.books_backup_restore_confirm_message, target.displayName),
            confirmLabel = stringResource(Res.string.books_backup_restore_confirm_action),
            onDismiss = { restoreTarget = null },
            onConfirm = {
                restoreTarget = null
                viewModel.restoreBackup(target.fileId)
            }
        )
    }

    val statusText = if (state.phase == DriveBackupPhase.NotConnected && !connected) {
        null
    } else {
        driveStatusText(state)
    }

    if (themeStyle == AppThemeStyle.MIUIX) {
        GlassBottomSheet(
            title = stringResource(Res.string.books_backup_title),
            show = show,
            onDismissRequest = onDismissRequest,
            backdrop = backdrop,
            progressiveBlur = true,
            startAction = {
                val dismissState = LocalDismissState.current
                GlassSheetHeaderAction(
                    onClick = { dismissState?.invoke() ?: onDismissRequest() },
                    imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                    contentDescription = stringResource(Res.string.close)
                )
            },
            modifier = modifier
        ) { innerPadding ->
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    bottom = 24.dp
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .scrollEndHaptic()
                    .navigationBarsPadding()
            ) {
                item {
                    MiuixCard(
                        modifier = Modifier.padding(bottom = 12.dp),
                        colors = MiuixCardDefaults.defaultColors(
                            color = MiuixTheme.colorScheme.surfaceContainer
                        ),
                        insideMargin = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MiuixIcon(
                                    imageVector = if (connected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = if (connected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.size(24.dp)
                                )
                                MiuixText(
                                    text = if (connected) {
                                        stringResource(Res.string.books_backup_connected)
                                    } else {
                                        stringResource(Res.string.books_backup_not_connected)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MiuixTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (!connected) {
                                MiuixTextButton(
                                    text = stringResource(Res.string.books_backup_connect),
                                    onClick = { authLauncher.launchSignIn() },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = MiuixButtonDefaults.textButtonColorsPrimary()
                                )
                                if (onImportLocal != null) {
                                    MiuixTextButton(
                                        text = stringResource(Res.string.books_import_file),
                                        onClick = onImportLocal,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            authError?.let { message ->
                                MiuixText(
                                    text = message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MiuixTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                if (connected && bookId != null) {
                    item {
                        SmallTitle(
                            text = stringResource(Res.string.books_backup_section_book),
                            insideMargin = PaddingValues(16.dp, 8.dp)
                        )
                        MiuixCard(
                            modifier = Modifier.padding(bottom = 12.dp),
                            colors = MiuixCardDefaults.defaultColors(
                                color = MiuixTheme.colorScheme.surfaceContainer
                            ),
                            insideMargin = PaddingValues(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                MiuixText(
                                    text = stringResource(Res.string.books_backup_includes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                )
                                MiuixTextButton(
                                    text = stringResource(Res.string.books_backup_action),
                                    onClick = { viewModel.backupBook(bookId) },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !working,
                                    colors = MiuixButtonDefaults.textButtonColorsPrimary()
                                )
                            }
                        }
                    }
                }

                if (connected) {
                    item {
                        SmallTitle(
                            text = stringResource(Res.string.books_backup_section_restore),
                            insideMargin = PaddingValues(16.dp, 8.dp)
                        )
                    }
                    if (state.backups.isEmpty()) {
                        item {
                            MiuixCard(
                                modifier = Modifier.padding(bottom = 12.dp),
                                colors = MiuixCardDefaults.defaultColors(
                                    color = MiuixTheme.colorScheme.surfaceContainer
                                ),
                                insideMargin = PaddingValues(16.dp)
                            ) {
                                MiuixText(
                                    text = stringResource(Res.string.books_backup_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                )
                            }
                        }
                    } else {
                        items(state.backups, key = { it.fileId }) { entry ->
                            MiuixBackupRow(
                                entry = entry,
                                enabled = !working,
                                onRestore = { restoreTarget = entry }
                            )
                        }
                    }
                }

                if (statusText != null) {
                    item {
                        MiuixText(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.phase == DriveBackupPhase.Failed) {
                                MiuixTheme.colorScheme.error
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    } else {
        WindowBottomSheet(
            show = show,
            onDismissRequest = onDismissRequest,
            backgroundColor = MaterialTheme.colorScheme.surfaceContainerLow,
            dragHandleColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = modifier
        ) {
            val dismissState = LocalDismissState.current
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(Res.string.books_backup_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { dismissState?.invoke() ?: onDismissRequest() }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(Res.string.close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    MaterialConnectionCard(
                        connected = connected,
                        authError = authError,
                        onConnect = { authLauncher.launchSignIn() }
                    )
                }
                if (!connected && onImportLocal != null) {
                    item {
                        androidx.compose.material3.OutlinedButton(
                            onClick = onImportLocal,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(Res.string.books_import_file))
                        }
                    }
                }

                if (connected && bookId != null) {
                    item {
                        Text(
                            text = stringResource(Res.string.books_backup_section_book),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        MaterialBackupActionCard(
                            enabled = !working,
                            onBackup = { viewModel.backupBook(bookId) }
                        )
                    }
                }

                if (connected) {
                    item {
                        Text(
                            text = stringResource(Res.string.books_backup_section_restore),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (state.backups.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(Res.string.books_backup_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(state.backups, key = { it.fileId }) { entry ->
                            MaterialBackupRow(
                                entry = entry,
                                enabled = !working,
                                onRestore = { restoreTarget = entry }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }

                if (statusText != null) {
                    item {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.phase == DriveBackupPhase.Failed) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun driveStatusText(state: DriveBackupState): String? = when (state.phase) {
    DriveBackupPhase.Idle -> null
    DriveBackupPhase.Loading -> stringResource(Res.string.books_backup_loading)
    DriveBackupPhase.Uploading -> stringResource(Res.string.books_backup_uploading)
    DriveBackupPhase.Restoring -> stringResource(Res.string.books_backup_restoring)
    DriveBackupPhase.Uploaded -> stringResource(Res.string.books_backup_uploaded)
    DriveBackupPhase.UploadedPartial -> stringResource(Res.string.books_backup_uploaded_partial)
    DriveBackupPhase.Restored -> stringResource(
        Res.string.books_backup_restored,
        state.restoredBookTitle.orEmpty()
    )
    DriveBackupPhase.NotConnected -> stringResource(Res.string.books_backup_not_connected)
    DriveBackupPhase.Failed -> stringResource(Res.string.books_backup_failed)
}

@Composable
private fun MiuixBackupRow(
    entry: DriveBackupEntry,
    enabled: Boolean,
    onRestore: () -> Unit
) {
    MiuixCard(
        modifier = Modifier.padding(bottom = 8.dp),
        colors = MiuixCardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MiuixIcon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(22.dp)
            )
            MiuixText(
                text = entry.displayName,
                style = MaterialTheme.typography.bodyMedium,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            MiuixTextButton(
                text = stringResource(Res.string.books_backup_restore_action),
                onClick = onRestore,
                enabled = enabled,
                colors = MiuixButtonDefaults.textButtonColorsPrimary()
            )
        }
    }
}

@Composable
private fun MaterialConnectionCard(
    connected: Boolean,
    authError: String?,
    onConnect: () -> Unit
) {
    androidx.compose.material3.Card(
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (connected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                    contentDescription = null,
                    tint = if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = if (connected) {
                        stringResource(Res.string.books_backup_connected)
                    } else {
                        stringResource(Res.string.books_backup_not_connected)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
            if (!connected) {
                androidx.compose.material3.Button(
                    onClick = onConnect,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(Res.string.books_backup_connect),
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
            authError?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun MaterialBackupActionCard(
    enabled: Boolean,
    onBackup: () -> Unit
) {
    androidx.compose.material3.Card(
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(Res.string.books_backup_includes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            androidx.compose.material3.Button(
                onClick = onBackup,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.CloudUpload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(Res.string.books_backup_action),
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun MaterialBackupRow(
    entry: DriveBackupEntry,
    enabled: Boolean,
    onRestore: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Default.CloudDownload,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = entry.displayName,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        androidx.compose.material3.TextButton(
            onClick = onRestore,
            enabled = enabled
        ) {
            Text(stringResource(Res.string.books_backup_restore_action))
        }
    }
}
