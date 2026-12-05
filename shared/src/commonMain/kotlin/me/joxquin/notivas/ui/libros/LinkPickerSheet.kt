package me.joxquin.notivas.ui.libros

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import me.joxquin.notivas.data.local.AppThemeStyle
import me.joxquin.notivas.data.model.Note
import me.joxquin.notivas.domain.books.ancestorsOf
import me.joxquin.notivas.shared.resources.Res
import me.joxquin.notivas.shared.resources.cancel
import me.joxquin.notivas.shared.resources.note_link_none
import me.joxquin.notivas.shared.resources.note_link_pick
import me.joxquin.notivas.shared.resources.note_link
import me.joxquin.notivas.ui.components.miuix.GlassSheetHeaderAction
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet

/**
 * Selector de nota para ENLAZAR (jerarquía padre-hijo). Mismo libro.
 * Oculta la propia nota y sus ancestros: la elegida pasa a ser hija de la nota abierta, así que
 * un ancestro crearía un ciclo. Las descendientes sí se ofrecen (mover una nieta a hija directa).
 * (Quien ya tiene padre se puede elegir: se mueve con confirmación.)
 */
@Composable
fun LinkPickerSheet(
    show: Boolean,
    currentNoteId: String,
    notes: List<Note>,
    themeStyle: AppThemeStyle,
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop?,
    onDismiss: () -> Unit,
    onPick: (Note) -> Unit
) {
    if (!show) return

    val blocked = rememberBlocked(currentNoteId, notes)
    val candidates = notes.filter { it.id != currentNoteId && it.id !in blocked }.sortedBy { it.title.lowercase() }
    val title = stringResource(Res.string.note_link)
    val cancelLabel = stringResource(Res.string.cancel)

    val body: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = stringResource(Res.string.note_link_pick), style = MaterialTheme.typography.titleMedium, color = if (themeStyle == AppThemeStyle.MIUIX) MiuixTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface)
            if (candidates.isEmpty()) {
                Text(text = stringResource(Res.string.note_link_none), color = if (themeStyle == AppThemeStyle.MIUIX) MiuixTheme.colorScheme.onSurfaceVariantSummary else MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    items(candidates, key = { it.id }) { candidate ->
                        if (themeStyle == AppThemeStyle.MIUIX) {
                            MiuixCard(
                                modifier = Modifier.fillMaxWidth(),
                                colors = MiuixCardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
                                insideMargin = PaddingValues(14.dp),
                                pressFeedbackType = PressFeedbackType.Sink,
                                onClick = { onPick(candidate) }
                            ) {
                                MiuixText(text = candidate.title, color = MiuixTheme.colorScheme.onSurface, maxLines = 1)
                            }
                        } else {
                            androidx.compose.material3.Card(
                                modifier = Modifier.fillMaxWidth().clickable { onPick(candidate) },
                                colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                            ) {
                                Text(text = candidate.title, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, modifier = Modifier.padding(14.dp))
                            }
                        }
                    }
                }
            }
            if (themeStyle == AppThemeStyle.MIUIX) {
                TextButton(text = cancelLabel, onClick = onDismiss, modifier = Modifier.fillMaxWidth())
            } else {
                androidx.compose.material3.TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(cancelLabel) }
            }
        }
    }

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
                    contentDescription = cancelLabel
                )
            }
        ) { sheetPadding -> Column(modifier = Modifier.padding(sheetPadding)) { body() } }
    } else {
        WindowBottomSheet(show = show, onDismissRequest = onDismiss, backgroundColor = MaterialTheme.colorScheme.surfaceContainerLow, dragHandleColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)) { body() }
    }
}

@Composable
private fun rememberBlocked(currentNoteId: String, notes: List<Note>): Set<String> =
    androidx.compose.runtime.remember(currentNoteId, notes) { ancestorsOf(notes, currentNoteId) }
