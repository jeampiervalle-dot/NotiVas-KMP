package me.joxquin.notivas.ui.libros

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import me.joxquin.notivas.data.local.AppThemeStyle
import me.joxquin.notivas.shared.resources.Res
import me.joxquin.notivas.shared.resources.cancel
import me.joxquin.notivas.shared.resources.delete
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Diálogo de confirmación destructivo. El botón de confirmar usa errorContainer / onErrorContainer. */
@Composable
fun ConfirmDeleteDialog(
    themeStyle: AppThemeStyle,
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val deleteLabel = stringResource(Res.string.delete)
    val cancelLabel = stringResource(Res.string.cancel)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            if (themeStyle == AppThemeStyle.MIUIX) {
                TextButton(
                    text = deleteLabel,
                    onClick = onConfirm,
                    colors = ButtonDefaults.textButtonColors(
                        color = MiuixTheme.colorScheme.errorContainer,
                        textColor = MiuixTheme.colorScheme.onErrorContainer
                    )
                )
            } else {
                androidx.compose.material3.TextButton(
                    onClick = onConfirm,
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) { Text(deleteLabel) }
            }
        },
        dismissButton = {
            if (themeStyle == AppThemeStyle.MIUIX) {
                TextButton(text = cancelLabel, onClick = onDismiss)
            } else {
                androidx.compose.material3.TextButton(onClick = onDismiss) { Text(cancelLabel) }
            }
        }
    )
}

/** Diálogo de confirmación genérico (no destructivo-rojo obligatorio). */
@Composable
fun ConfirmDialog(
    themeStyle: AppThemeStyle,
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    destructive: Boolean = false
) {
    val cancelLabel = stringResource(Res.string.cancel)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            if (themeStyle == AppThemeStyle.MIUIX) {
                TextButton(
                    text = confirmLabel,
                    onClick = onConfirm,
                    colors = if (destructive) ButtonDefaults.textButtonColors(color = MiuixTheme.colorScheme.errorContainer, textColor = MiuixTheme.colorScheme.onErrorContainer) else ButtonDefaults.textButtonColorsPrimary()
                )
            } else {
                androidx.compose.material3.TextButton(
                    onClick = onConfirm,
                    colors = if (destructive) androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer, containerColor = MaterialTheme.colorScheme.errorContainer) else androidx.compose.material3.ButtonDefaults.textButtonColors()
                ) { Text(confirmLabel) }
            }
        },
        dismissButton = {
            if (themeStyle == AppThemeStyle.MIUIX) TextButton(text = cancelLabel, onClick = onDismiss)
            else androidx.compose.material3.TextButton(onClick = onDismiss) { Text(cancelLabel) }
        }
    )
}
