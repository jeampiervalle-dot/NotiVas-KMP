package me.joxquin.notivas.ui.libros

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import me.joxquin.notivas.data.local.AppThemeStyle
import me.joxquin.notivas.shared.resources.Res
import me.joxquin.notivas.shared.resources.cancel
import me.joxquin.notivas.shared.resources.save
import me.joxquin.notivas.ui.components.miuix.GlassSheetHeaderAction
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.window.WindowBottomSheet

/**
 * Hoja para crear/renombrar libro o nota. Campo de texto con label, nunca InputField.
 *
 * Orden garantizado (single Column, NO Box / slot duplicado / altura fija / weight):
 *   manija -> cabecera (startAction X + título, en slots del sheet, NO repetida en contenido)
 *          -> TextField -> botones Cancelar/Guardar.
 * `navigationBarsPadding()` + `imePadding()`. `Arrangement.spacedBy`. padding horizontal 16 (slots propios).
 */
@Composable
fun EditorSheet(
    show: Boolean,
    title: String,
    fieldLabel: String,
    initialValue: String,
    themeStyle: AppThemeStyle,
    backdrop: LayerBackdrop?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    if (!show) return

    var text by remember(show, initialValue) { mutableStateOf(initialValue) }
    LaunchedEffect(show, initialValue) { if (show) text = initialValue }

    val canConfirm = text.isNotBlank()
    val cancelLabel = stringResource(Res.string.cancel)
    val saveLabel = stringResource(Res.string.save)

    if (themeStyle == AppThemeStyle.MIUIX) {
        GlassBottomSheet(
            show = show,
            onDismissRequest = onDismiss,
            backdrop = backdrop,
            progressiveBlur = true,
            // Cabecera SOLO en slots (no repetida en contenido).
            title = title,
            startAction = {
                val dismissState = LocalDismissState.current
                GlassSheetHeaderAction(
                    onClick = { dismissState?.invoke() ?: onDismiss() },
                    imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                    contentDescription = cancelLabel
                )
            }
        ) { sheetPadding ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(sheetPadding)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Campo (la cabecera va arriba en slots; la manija la pone el sheet)
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    label = fieldLabel,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                // 2. Botones
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TextButton(text = cancelLabel, onClick = onDismiss, modifier = Modifier.weight(1f))
                    TextButton(
                        text = saveLabel,
                        onClick = { if (canConfirm) onConfirm(text.trim()) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary()
                    )
                }
            }
        }
    } else {
        WindowBottomSheet(
            show = show,
            onDismissRequest = onDismiss,
            backgroundColor = MaterialTheme.colorScheme.surfaceContainerLow,
            dragHandleColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // cabecera propia (WindowBottomSheet no tiene slot de título); no duplicada
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 4.dp)
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(fieldLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    androidx.compose.material3.TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text(cancelLabel) }
                    androidx.compose.material3.TextButton(
                        onClick = { if (canConfirm) onConfirm(text.trim()) },
                        modifier = Modifier.weight(1f)
                    ) { Text(saveLabel) }
                }
            }
        }
    }
}
