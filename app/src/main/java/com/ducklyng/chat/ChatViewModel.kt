package com.ducklyng.chat

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arm.aichat.AiChat
import com.arm.aichat.InferenceEngine
import com.arm.aichat.UnsupportedArchitectureException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID

enum class Stage { BOOT, SETUP, LOADING, CHAT }

data class InstalledModel(val fileName: String, val sizeBytes: Long, val active: Boolean)

data class SetupUi(
    val busy: Boolean = false,
    val busyLabel: String = "",
    /** null = progreso indeterminado */
    val progress: Float? = null,
    val progressText: String = "",
    val error: String? = null,
    val installed: List<InstalledModel> = emptyList(),
)

data class UiState(
    val stage: Stage = Stage.BOOT,
    val setup: SetupUi = SetupUi(),
    /** true cuando ya hay un modelo cargado al que se puede volver desde la pantalla de configuración */
    val canLeaveSetup: Boolean = false,
    val modelName: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val generating: Boolean = false,
    /** true mientras se reinicia el contexto del chat (nuevo chat / abrir un chat guardado) */
    val preparing: Boolean = false,
    val conversations: List<ConversationSummary> = emptyList(),
    val currentConversationId: String? = null,
    val notice: String? = null,
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val engine: InferenceEngine = AiChat.getInferenceEngine(application)
    private val store = ModelStore(application)
    private val repo = ChatRepository(application)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var nextId = 1L
    private var generationJob: Job? = null
    private var setupJob: Job? = null
    private var loadJob: Job? = null

    init {
        refreshInstalled()
        refreshConversations()
        val active = store.activeModelFile()
        if (active != null) {
            loadModel(active)
        } else {
            _state.update { it.copy(stage = Stage.SETUP) }
        }
    }

    // ------------------------------------------------------------------ configuración del modelo

    fun startDownload(model: ModelInfo) {
        if (_state.value.setup.busy) return
        setupJob = viewModelScope.launch {
            _state.update {
                it.copy(setup = it.setup.copy(busy = true, busyLabel = "Descargando ${model.name}…",
                    progress = null, progressText = "Conectando…", error = null))
            }
            try {
                val file = store.download(model) { done, total -> publishProgress(done, total) }
                endBusy(null)
                loadModel(file)
            } catch (e: CancellationException) {
                endBusy(null)
                throw e
            } catch (e: Exception) {
                endBusy("No se pudo descargar: ${friendly(e)}")
            }
        }
    }

    fun importModel(uri: Uri) {
        if (_state.value.setup.busy) return
        setupJob = viewModelScope.launch {
            _state.update {
                it.copy(setup = it.setup.copy(busy = true, busyLabel = "Importando archivo…",
                    progress = null, progressText = "Copiando…", error = null))
            }
            try {
                val file = store.importFrom(uri) { done, total -> publishProgress(done, total) }
                endBusy(null)
                loadModel(file)
            } catch (e: CancellationException) {
                endBusy(null)
                throw e
            } catch (e: Exception) {
                endBusy("No se pudo importar: ${friendly(e)}")
            }
        }
    }

    fun cancelSetupTask() {
        setupJob?.cancel()
    }

    fun useInstalled(fileName: String) {
        val f = store.file(fileName)
        if (f.isFile) loadModel(f)
    }

    fun deleteInstalled(fileName: String) {
        if (fileName == store.activeModelName && _state.value.canLeaveSetup) return
        store.delete(fileName)
        refreshInstalled()
    }

    fun openSetup() {
        stopGeneration()
        _state.update { it.copy(stage = Stage.SETUP) }
    }

    fun closeSetup() {
        if (_state.value.canLeaveSetup) _state.update { it.copy(stage = Stage.CHAT) }
    }

    private fun publishProgress(done: Long, total: Long) {
        val p = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else null
        val text = if (total > 0) "${formatBytes(done)} de ${formatBytes(total)}" else formatBytes(done)
        _state.update { it.copy(setup = it.setup.copy(progress = p, progressText = text)) }
    }

    private fun endBusy(error: String?) {
        _state.update {
            it.copy(setup = it.setup.copy(busy = false, progress = null, progressText = "", error = error))
        }
    }

    private fun friendly(e: Exception): String = when (e) {
        is UnknownHostException -> "no hay conexión a internet."
        is SocketTimeoutException -> "la conexión tardó demasiado. Vuelve a intentarlo, la descarga continuará donde quedó."
        else -> e.message ?: e.javaClass.simpleName
    }

    private fun refreshInstalled() {
        val active = store.activeModelName
        val list = store.installed().map { InstalledModel(it.name, it.length(), it.name == active) }
        _state.update { it.copy(setup = it.setup.copy(installed = list)) }
    }

    // ------------------------------------------------------------------ carga del modelo

    private fun loadModel(file: File, keepConversation: Boolean = false) {
        loadJob?.cancel()
        generationJob?.cancel()
        _state.update {
            it.copy(stage = Stage.LOADING, modelName = ModelCatalog.displayName(file.name),
                generating = false, preparing = false)
        }
        loadJob = viewModelScope.launch {
            try {
                generationJob?.join()
                awaitEngineIdle()
                withContext(Dispatchers.IO) { resetEngineIfLoaded() }
                engine.loadModel(file.absolutePath)
                val history = if (keepConversation) _state.value.messages else emptyList()
                engine.setSystemPrompt(buildSystemPrompt(history))
                store.activeModelName = file.name
                refreshInstalled()
                _state.update {
                    it.copy(
                        stage = Stage.CHAT,
                        canLeaveSetup = true,
                        messages = history,
                        currentConversationId = if (keepConversation) it.currentConversationId else null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val reason = if (e is UnsupportedArchitectureException) {
                    "el archivo está dañado o su arquitectura no es compatible con este motor."
                } else {
                    e.message ?: e.javaClass.simpleName
                }
                _state.update {
                    it.copy(
                        stage = Stage.SETUP,
                        canLeaveSetup = false,
                        setup = it.setup.copy(error = "No se pudo cargar el modelo: $reason"),
                    )
                }
            }
        }
    }

    private suspend fun awaitEngineIdle() {
        val ok = withTimeoutOrNull(60_000) {
            engine.state.first {
                it is InferenceEngine.State.Initialized ||
                    it is InferenceEngine.State.ModelReady ||
                    it is InferenceEngine.State.Error
            }
        }
        if (ok == null) throw IllegalStateException("El motor de IA no responde.")
    }

    /** Bloqueante: llamar fuera del hilo principal. */
    private fun resetEngineIfLoaded() {
        when (engine.state.value) {
            is InferenceEngine.State.ModelReady,
            is InferenceEngine.State.Error -> engine.cleanUp()
            else -> Unit
        }
    }

    // ------------------------------------------------------------------ chat

    fun send(text: String) {
        val clean = text.trim()
        val s = _state.value
        if (clean.isEmpty() || s.generating || s.preparing || s.stage != Stage.CHAT) return

        val convId = s.currentConversationId ?: UUID.randomUUID().toString()
        val user = ChatMessage(nextId++, Role.USER, clean)
        val bot = ChatMessage(nextId++, Role.ASSISTANT, "")
        _state.update {
            it.copy(messages = it.messages + user + bot, generating = true, currentConversationId = convId)
        }

        generationJob = viewModelScope.launch {
            val sb = StringBuilder()
            var failure: String? = null
            var cancelled = false
            try {
                val ready = withTimeoutOrNull(10_000) {
                    engine.state.first {
                        it is InferenceEngine.State.ModelReady || it is InferenceEngine.State.Error
                    }
                }
                if (ready !is InferenceEngine.State.ModelReady) {
                    throw IllegalStateException("El motor de IA no está listo. Inténtalo de nuevo.")
                }
                engine.sendUserPrompt(clean).collect { token ->
                    sb.append(token)
                    setAssistantText(bot.id, sb.toString())
                }
            } catch (e: CancellationException) {
                cancelled = true
                throw e
            } catch (e: Exception) {
                failure = e.message ?: "Error al generar la respuesta."
            } finally {
                withContext(NonCancellable) {
                    finishGeneration(convId, bot.id, sb.toString(), failure, cancelled)
                }
            }
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
    }

    private fun setAssistantText(id: Long, text: String) {
        _state.update { s ->
            s.copy(messages = s.messages.map { if (it.id == id) it.copy(text = text) else it })
        }
    }

    private suspend fun finishGeneration(
        convId: String,
        botId: Long,
        text: String,
        failure: String?,
        cancelled: Boolean,
    ) {
        // Tras cancelar, el motor tarda un instante en volver a "listo".
        withTimeoutOrNull(10_000) {
            engine.state.first {
                it is InferenceEngine.State.ModelReady ||
                    it is InferenceEngine.State.Error ||
                    it is InferenceEngine.State.Initialized
            }
        }

        val blank = text.isBlank()
        val notice = when {
            failure != null -> failure
            blank && !cancelled ->
                "No hubo respuesta. Si la conversación es muy larga, empieza un chat nuevo."
            else -> null
        }
        _state.update { s ->
            val msgs = if (blank) {
                s.messages.filterNot { it.id == botId }
            } else {
                s.messages.map { if (it.id == botId) it.copy(text = text.trim()) else it }
            }
            s.copy(messages = msgs, generating = false, notice = notice ?: s.notice)
        }

        persist(convId)

        if (engine.state.value is InferenceEngine.State.Error) {
            val f = store.activeModelFile()
            if (f != null) loadModel(f, keepConversation = true)
        }
    }

    private suspend fun persist(convId: String) {
        val msgs = _state.value.messages
        if (msgs.isEmpty()) return
        val title = msgs.firstOrNull { it.role == Role.USER }?.text?.replace('\n', ' ')?.trim()?.let {
            if (it.length > 40) it.take(40).trimEnd() + "…" else it
        } ?: "Chat"
        withContext(Dispatchers.IO) {
            repo.save(Conversation(convId, title, System.currentTimeMillis(), msgs))
        }
        refreshConversations()
    }

    fun newChat() {
        if (_state.value.stage != Stage.CHAT) return
        viewModelScope.launch {
            generationJob?.cancelAndJoin()
            resetConversation(emptyList(), null)
        }
    }

    fun openConversation(id: String) {
        val s = _state.value
        if (s.stage != Stage.CHAT || id == s.currentConversationId) return
        viewModelScope.launch {
            generationJob?.cancelAndJoin()
            val conv = withContext(Dispatchers.IO) { repo.load(id) } ?: return@launch
            val msgs = conv.messages.map { ChatMessage(nextId++, it.role, it.text) }
            resetConversation(msgs, id)
        }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            // Si es el chat abierto, primero se detiene y se cierra para que no se vuelva a guardar.
            if (_state.value.currentConversationId == id) {
                generationJob?.cancelAndJoin()
                resetConversation(emptyList(), null)
            }
            withContext(Dispatchers.IO) { repo.delete(id) }
            refreshConversations()
        }
    }

    private suspend fun resetConversation(messages: List<ChatMessage>, id: String?) {
        _state.update {
            it.copy(messages = messages, currentConversationId = id, generating = false, preparing = true)
        }
        try {
            withTimeoutOrNull(10_000) {
                engine.state.first { it is InferenceEngine.State.ModelReady }
            }
            engine.setSystemPrompt(buildSystemPrompt(messages))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(notice = "No se pudo reiniciar el chat: ${e.message ?: "error desconocido"}") }
        } finally {
            _state.update { it.copy(preparing = false) }
        }
    }

    private fun buildSystemPrompt(history: List<ChatMessage>): String {
        if (history.isEmpty()) return BASE_PROMPT
        val transcript = history.joinToString("\n") {
            (if (it.role == Role.USER) "Usuario: " else "Ducklyng: ") + it.text
        }
        val tail = if (transcript.length > 3000) "…" + transcript.takeLast(3000) else transcript
        return BASE_PROMPT +
            "\n\nEsto es lo último que se habló antes en esta misma conversación; retómala con naturalidad:\n" +
            tail
    }

    private fun refreshConversations() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { repo.list() }
            _state.update { it.copy(conversations = list) }
        }
    }

    fun consumeNotice() {
        _state.update { it.copy(notice = null) }
    }

    override fun onCleared() {
        generationJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val BASE_PROMPT =
            "Eres Ducklyng, un asistente de IA amable que funciona sin internet, dentro del teléfono del usuario. " +
                "Responde en el mismo idioma que use el usuario (por defecto, español). " +
                "Sé claro y breve; usa listas solo cuando ayuden. " +
                "Si no sabes algo o no estás seguro, dilo en lugar de inventar."
    }
}
