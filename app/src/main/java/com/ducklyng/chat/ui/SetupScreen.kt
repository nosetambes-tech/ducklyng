package com.ducklyng.chat.ui

import android.app.ActivityManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ducklyng.chat.ChatViewModel
import com.ducklyng.chat.InstalledModel
import com.ducklyng.chat.ModelCatalog
import com.ducklyng.chat.ModelInfo
import com.ducklyng.chat.UiState
import com.ducklyng.chat.formatBytes

@Composable
fun SetupScreen(state: UiState, vm: ChatViewModel) {
    val setup = state.setup
    val context = LocalContext.current
    var method by rememberSaveable { mutableIntStateOf(0) }
    var selectedId by rememberSaveable {
        mutableStateOf(ModelCatalog.models.first { it.recommended }.id)
    }
    var toDelete by remember { mutableStateOf<InstalledModel?>(null) }
    val totalRam = remember { totalRamBytes(context) }
    val selected = ModelCatalog.models.firstOrNull { it.id == selectedId } ?: ModelCatalog.models.first()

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
            DuckBadge(size = 56)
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
        Spacer(Modifier.height(12.dp))
        Text(
            "Ducklyng necesita un modelo de lenguaje en tu teléfono. Elige cómo conseguirlo; " +
                "después todo funciona sin internet y tus conversaciones nunca salen del teléfono.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MethodCard(
                selected = method == 0,
                enabled = !setup.busy,
                emoji = "⬇️",
                title = "Descargar",
                subtitle = "Una sola vez, con internet",
                onClick = { method = 0 },
                modifier = Modifier.weight(1f),
            )
            MethodCard(
                selected = method == 1,
                enabled = !setup.busy,
                emoji = "📂",
                title = "Importar archivo",
                subtitle = "Un .gguf que ya tengas",
                onClick = { method = 1 },
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(20.dp))

        if (method == 0) {
            ModelCatalog.models.forEach { m ->
                ModelRow(
                    model = m,
                    selected = m.id == selectedId,
                    enabled = !setup.busy,
                    heavy = totalRam > 0 && m.sizeBytes > totalRam * 0.30,
                    onClick = { selectedId = m.id },
                )
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { vm.startDownload(selected) },
                enabled = !setup.busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text("Descargar ${selected.name} · ${formatBytes(selected.sizeBytes)}")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Necesitas internet solo para esta descarga. Si se corta, al reintentar continúa donde quedó.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                "¿Ya tienes un modelo en formato GGUF en tu teléfono (por ejemplo en Descargas)? " +
                    "Elígelo y listo: no se usa internet.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { picker.launch(arrayOf("*/*")) },
                enabled = !setup.busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text("Elegir archivo .gguf")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Recomendado: modelos de 1 GB o menos, cuantizados en Q4 (por ejemplo …Q4_K_M.gguf). " +
                    "El archivo se copia a la app, así que necesitas ese espacio libre.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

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
                Text("Se eliminará ${ModelCatalog.displayName(m.fileName)} (${formatBytes(m.sizeBytes)}) del teléfono.")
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
private fun MethodCard(
    selected: Boolean,
    enabled: Boolean,
    emoji: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) cs.primaryContainer else cs.surfaceContainerLow)
            .border(if (selected) 2.dp else 1.dp, if (selected) cs.primary else cs.outlineVariant, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(16.dp),
    ) {
        Text(emoji, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
        )
    }
}

@Composable
private fun ModelRow(
    model: ModelInfo,
    selected: Boolean,
    enabled: Boolean,
    heavy: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) cs.surfaceContainerHigh else cs.surfaceContainerLow)
            .border(1.dp, if (selected) cs.primary else cs.outlineVariant, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled, modifier = Modifier.padding(horizontal = 8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(model.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (model.recommended) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Recomendado",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onPrimaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(cs.primaryContainer)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                model.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
            if (heavy) {
                Text(
                    "Puede ir justo de memoria en este teléfono",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.error,
                )
            }
        }
        Text(
            formatBytes(model.sizeBytes),
            style = MaterialTheme.typography.labelLarge,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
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
            Text(ModelCatalog.displayName(model.fileName), style = MaterialTheme.typography.titleSmall)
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

private fun totalRamBytes(context: Context): Long {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
    val info = ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    return info.totalMem
}
