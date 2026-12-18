package com.ducklyng.chat.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ducklyng.chat.ChatViewModel
import com.ducklyng.chat.Stage

@Composable
fun DucklyngApp(vm: ChatViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Crossfade(targetState = state.stage, label = "stage") { stage ->
            when (stage) {
                Stage.BOOT -> LoadingScreen(null)
                Stage.SETUP -> SetupScreen(state, vm)
                Stage.LOADING -> LoadingScreen(state.modelName)
                Stage.CHAT -> ChatScreen(state, vm)
            }
        }
    }
}

@Composable
private fun LoadingScreen(modelName: String?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DuckBadge(size = 88)
        Spacer(Modifier.height(28.dp))
        CircularProgressIndicator()
        if (modelName != null) {
            Spacer(Modifier.height(24.dp))
            Text(
                "Cargando $modelName…",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Solo tarda unos segundos. Todo ocurre en tu teléfono.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
