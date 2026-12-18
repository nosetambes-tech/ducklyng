package com.ducklyng.chat.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ducklyng.chat.ChatViewModel
import com.ducklyng.chat.InstalledModel
import com.ducklyng.chat.ModelNames
import com.ducklyng.chat.UiState
import com.ducklyng.chat.formatBytes

@Composable
fun SetupScreen(state: UiState, vm: ChatViewModel) {
    val setup = state.setup
    var toDelete by remember { mutableStateOf<InstalledModel?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importModel(uri)
    }

    KeepScreenOn(setup.busy)
    BackHandler(enabled = state.canLeaveSetup && !setup.busy) { vm.closeSetup() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        if (state.canLeaveSetup && !setup.busy) {
            TextButton(onClick = { vm.closeSetup() }) { Text("← Volver al chat") }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            DuckBadge(size = 64)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    "Prepara tu IA",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Se hace una sola vez",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Ducklyng funciona con un modelo de IA en formato GGUF que ya tengas guardado en tu teléfono. " +
                "Elígelo y la app lo copia. Esta app no tiene permiso de internet: " +
                "todo ocurre dentro de tu teléfono.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { picker.launch(arrayOf("*/*")) },
            enabled = !setup.busy,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text("📂  Elegir archivo .gguf")
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Para un teléfono de 4 GB de RAM, usa modelos de 1 GB o menos, cuantizados en Q4 " +
                "(por ejemplo gemma-3-1b-it-Q4_K_M.gguf). Necesitas ese mismo espacio libre, " +
                "porque el archivo se copia a la app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (setup.busy) {
            Spacer(Modifier.height(20.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(16.dp),
            ) {
                Text(setup.busyLabel, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(12.dp))
                val p = setup.progress
                if (p != null) {
                    LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        setup.progressText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { vm.cancelSetupTask() }) { Text("Cancelar") }
                }
            }
        }

        if (setup.error != null) {
            Spacer(Modifier.height(16.dp))
            Text(
                setup.error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        if (setup.installed.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            Text("En tu teléfono", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            setup.installed.forEach { m ->
                InstalledRow(
                    model = m,
                    canDelete = !(m.active && state.canLeaveSetup),
                    // Si el modelo "en uso" no se pudo cargar, debe poder reintentarse o cambiarse.
                    showUse = !m.active || !state.canLeaveSetup,
                    enabled = !setup.busy,
                    onUse = { vm.useInstalled(m.fileName) },
                    onDelete = { toDelete = m },
                )
                Spacer(Modifier.height(8.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    toDelete?.let { m ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("¿Borrar modelo?") },
            text = {
                Text("Se eliminará ${ModelNames.display(m.fileName)} (${formatBytes(m.sizeBytes)}) del teléfono.")
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteInstalled(m.fileName)
                    toDelete = null
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun InstalledRow(
    model: InstalledModel,
    canDelete: Boolean,
    showUse: Boolean,
    enabled: Boolean,
    onUse: () -> Unit,
    onDelete: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cs.surfaceContainerLow)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(ModelNames.display(model.fileName), style = MaterialTheme.typography.titleSmall)
            Text(
                formatBytes(model.sizeBytes) + if (model.active) " · en uso" else "",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
        if (showUse) {
            FilledTonalButton(onClick = onUse, enabled = enabled) { Text("Usar") }
        }
        if (canDelete) {
            TextButton(onClick = onDelete, enabled = enabled) { Text("Borrar") }
        }
    }
}

@Composable
private fun KeepScreenOn(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}
