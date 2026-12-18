package com.ducklyng.chat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ducklyng.chat.ChatMessage
import com.ducklyng.chat.ChatViewModel
import com.ducklyng.chat.ConversationSummary
import com.ducklyng.chat.Role
import com.ducklyng.chat.UiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(state: UiState, vm: ChatViewModel) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var menuOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ConversationSummary?>(null) }

    LaunchedEffect(state.notice) {
        val n = state.notice
        if (n != null) {
            snackbar.showSnackbar(n)
            vm.consumeNotice()
        }
    }
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ConversationsDrawer(
                conversations = state.conversations,
                currentId = state.currentConversationId,
                onNew = {
                    vm.newChat()
                    scope.launch { drawerState.close() }
                },
                onOpen = { id ->
                    vm.openConversation(id)
                    scope.launch { drawerState.close() }
                },
                onDelete = { pendingDelete = it },
            )
        },
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Ducklyng", fontWeight = FontWeight.Bold)
                            Text(
                                state.modelName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Filled.Menu, contentDescription = "Historial")
                        }
                    },
                    actions = {
                        IconButton(onClick = { vm.newChat() }, enabled = !state.preparing) {
                            Icon(Icons.Filled.Add, contentDescription = "Nuevo chat")
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Más opciones")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Cambiar modelo") },
                                    onClick = {
                                        menuOpen = false
                                        vm.openSetup()
                                    },
                                )
                            }
                        }
                    },
                )
            },
        ) { inner ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .consumeWindowInsets(inner)
                    .imePadding(),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (state.messages.isEmpty()) {
                        EmptyState(enabled = !state.preparing, onSuggestion = { vm.send(it) })
                    } else {
                        MessageList(messages = state.messages, generating = state.generating)
                    }
                }
                Composer(
                    enabled = !state.preparing,
                    generating = state.generating,
                    onSend = { vm.send(it) },
                    onStop = { vm.stopGeneration() },
                )
            }
        }
    }

    pendingDelete?.let { conv ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("¿Borrar conversación?") },
            text = { Text("«${conv.title}» se eliminará del teléfono.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteConversation(conv.id)
                    pendingDelete = null
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun ConversationsDrawer(
    conversations: List<ConversationSummary>,
    currentId: String?,
    onNew: () -> Unit,
    onOpen: (String) -> Unit,
    onDelete: (ConversationSummary) -> Unit,
) {
    ModalDrawerSheet {
        Row(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DuckBadge(size = 40)
            Spacer(Modifier.width(12.dp))
            Text("Ducklyng", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        FilledTonalButton(
            onClick = onNew,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth(),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Nuevo chat")
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Historial",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp),
        )
        if (conversations.isEmpty()) {
            Text(
                "Aquí aparecerán tus conversaciones.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp),
            )
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(conversations, key = { it.id }) { c ->
                    NavigationDrawerItem(
                        label = { Text(c.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        selected = c.id == currentId,
                        onClick = { onOpen(c.id) },
                        badge = {
                            IconButton(onClick = { onDelete(c) }, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Borrar",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState(enabled: Boolean, onSuggestion: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DuckBadge(size = 88)
        Spacer(Modifier.height(20.dp))
        Text(
            "Hola, soy Ducklyng",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Funciono 100 % en tu teléfono, sin internet. Nada de lo que escribas sale de aquí.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        listOf(
            "Cuéntame un chiste",
            "Explícame algo como si tuviera 10 años",
            "Ayúdame a escribir un mensaje",
        ).forEach { s ->
            AssistChip(
                onClick = { onSuggestion(s) },
                enabled = enabled,
                label = { Text(s) },
                modifier = Modifier.padding(vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun MessageList(messages: List<ChatMessage>, generating: Boolean) {
    // reverseLayout: el chat queda anclado abajo y crece hacia arriba mientras llegan palabras.
    val reversed = remember(messages) { messages.asReversed() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        reverseLayout = true,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp),
    ) {
        items(reversed, key = { it.id }) { m ->
            MessageBubble(m, streaming = generating && m.id == messages.last().id)
        }
    }
}

@Composable
private fun MessageBubble(msg: ChatMessage, streaming: Boolean) {
    val isUser = msg.role == Role.USER
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (isUser) 56.dp else 12.dp, end = if (isUser) 12.dp else 32.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!isUser) {
            DuckBadge(size = 32)
            Spacer(Modifier.width(8.dp))
        }
        Surface(
            color = if (isUser) cs.primaryContainer else cs.surfaceContainerHigh,
            contentColor = if (isUser) cs.onPrimaryContainer else cs.onSurface,
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 20.dp,
            ),
        ) {
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (msg.text.isEmpty() && streaming) {
                    TypingDots()
                } else {
                    val rendered = remember(msg.text) { markdownLite(msg.text) }
                    SelectionContainer {
                        Text(rendered, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun TypingDots() {
    val transition = rememberInfiniteTransition(label = "dots")
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { i ->
            val a by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 600, delayMillis = i * 150, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "dot$i",
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(a)
                    .background(color, CircleShape),
            )
        }
    }
}

@Composable
private fun Composer(
    enabled: Boolean,
    generating: Boolean,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val cs = MaterialTheme.colorScheme
    val canSend = enabled && text.isNotBlank()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            enabled = enabled,
            placeholder = { Text("Escribe un mensaje…") },
            shape = RoundedCornerShape(26.dp),
            maxLines = 5,
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                focusedContainerColor = cs.surfaceContainerHigh,
                unfocusedContainerColor = cs.surfaceContainerHigh,
                disabledContainerColor = cs.surfaceContainerHigh,
            ),
        )
        Spacer(Modifier.width(8.dp))
        FilledIconButton(
            onClick = {
                if (generating) {
                    onStop()
                } else if (canSend) {
                    onSend(text)
                    text = ""
                }
            },
            enabled = generating || canSend,
            modifier = Modifier.size(54.dp),
        ) {
            val tint = if (generating || canSend) cs.onPrimary else cs.onSurface.copy(alpha = 0.38f)
            if (generating) StopGlyph(tint) else SendGlyph(tint)
        }
    }
}

@Composable
private fun SendGlyph(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val sw = 2.5.dp.toPx()
        drawLine(color, Offset(w / 2, h * 0.88f), Offset(w / 2, h * 0.14f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.2f, h * 0.44f), Offset(w / 2, h * 0.14f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.8f, h * 0.44f), Offset(w / 2, h * 0.14f), sw, StrokeCap.Round)
    }
}

@Composable
private fun StopGlyph(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        drawRoundRect(color = color, size = Size(size.width, size.height), cornerRadius = CornerRadius(3.dp.toPx()))
    }
}
