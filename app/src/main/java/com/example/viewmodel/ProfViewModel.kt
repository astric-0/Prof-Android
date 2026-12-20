package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccentMode
import com.example.data.AppFontChoice
import com.example.data.AppPreferencesStore
import com.example.data.AskMode
import com.example.data.DefaultProfs
import com.example.data.DockSide
import com.example.data.GeminiTutorEngine
import com.example.data.LessonDoc
import com.example.data.LocalAppSettings
import com.example.data.MessageDoc
import com.example.data.PreferencesDoc
import com.example.data.ProfDoc
import com.example.data.ProfPrompts
import com.example.data.ProfRepository
import com.example.data.ProfThemeMode
import com.example.data.ProtocolParser
import com.example.data.ReviewQuality
import com.example.data.SessionDoc
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ProfViewModel"

data class StreamingTurnState(
    val sessionId: String,
    val messageId: String,
    val displayText: String,
    val writingLesson: Boolean,
    val corrections: List<String>
)

data class ForkUndoState(
    val parentSessionId: String,
    val forkSessionId: String,
    val forkTitle: String
)

data class ProfNotice(
    val message: String,
    val isError: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProfViewModel(
    private val repository: ProfRepository,
    private val localPrefsStore: AppPreferencesStore,
    private val engine: GeminiTutorEngine = GeminiTutorEngine()
) : ViewModel() {

    private var activeGenerationJob: Job? = null
    private var prefsDocExists: Boolean = false

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val _openTabIds = MutableStateFlow<List<String>>(emptyList())
    val openTabIds: StateFlow<List<String>> = _openTabIds.asStateFlow()

    private val _streamingTurn = MutableStateFlow<StreamingTurnState?>(null)
    val streamingTurn: StateFlow<StreamingTurnState?> = _streamingTurn.asStateFlow()

    private val _selectedLessonSlug = MutableStateFlow<String?>(null)
    val selectedLessonSlug: StateFlow<String?> = _selectedLessonSlug.asStateFlow()

    private val _pendingForkUndo = MutableStateFlow<ForkUndoState?>(null)
    val pendingForkUndo: StateFlow<ForkUndoState?> = _pendingForkUndo.asStateFlow()

    private val _notice = MutableStateFlow<ProfNotice?>(null)
    val notice: StateFlow<ProfNotice?> = _notice.asStateFlow()

    private val _composerMode = MutableStateFlow(AskMode.EXPLAIN)
    val composerMode: StateFlow<AskMode> = _composerMode.asStateFlow()

    private val _localProfOverride = MutableStateFlow<String?>(null)
    val localProfOverride: StateFlow<String?> = _localProfOverride.asStateFlow()

    private val _bubblesEnabled = MutableStateFlow(true)
    val bubblesEnabled: StateFlow<Boolean> = _bubblesEnabled.asStateFlow()

    val localSettings: StateFlow<LocalAppSettings> = localPrefsStore.settings
        .catch { emit(LocalAppSettings()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LocalAppSettings())

    init {
        viewModelScope.launch {
            localPrefsStore.settings.collect { settings ->
                _bubblesEnabled.value = settings.bubblesEnabled
                if (_openTabIds.value.isEmpty() && settings.pinnedSessionIds.isNotEmpty()) {
                    _openTabIds.value = settings.pinnedSessionIds
                }
                if (_activeSessionId.value == null && !settings.activeSessionId.isNullOrBlank()) {
                    _activeSessionId.value = settings.activeSessionId
                }
            }
        }
    }

    private fun Throwable.unwrapFirestoreMessage(fallback: String): Pair<Boolean, String> {
        val fsError = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && this is CancellationException) {
            return true to ""
        }
        val root = fsError ?: this
        return false to (root.message ?: fallback)
    }

    val sessionsState: StateFlow<UiState<List<SessionDoc>>> = repository.observeSessions()
        .map<List<SessionDoc>, UiState<List<SessionDoc>>> { list ->
            if (_activeSessionId.value == null && list.isNotEmpty()) {
                val firstActive = list.firstOrNull { !it.archived } ?: list.first()
                _activeSessionId.value = firstActive.id
                if (_openTabIds.value.isEmpty()) {
                    _openTabIds.value = list.filter { !it.archived }.take(4).map { it.id }
                }
            }
            UiState.Success(list)
        }
        .catch { error ->
            val (isPureCancel, msg) = error.unwrapFirestoreMessage("Failed to load sessions.")
            if (isPureCancel) throw error
            emit(UiState.Error(msg))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val activeMessages: StateFlow<UiState<List<MessageDoc>>> = _activeSessionId
        .flatMapLatest { sid ->
            if (sid.isNullOrBlank()) {
                flowOf<UiState<List<MessageDoc>>>(UiState.Success(emptyList()))
            } else {
                flow<UiState<List<MessageDoc>>> {
                    emit(UiState.Loading)
                    emitAll(
                        repository.observeMessages(sid)
                            .map<List<MessageDoc>, UiState<List<MessageDoc>>> { UiState.Success(it) }
                    )
                }
            }
        }
        .catch { error ->
            val (isPureCancel, msg) = error.unwrapFirestoreMessage("Failed to load messages.")
            if (isPureCancel) throw error
            emit(UiState.Error(msg))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Success(emptyList()))

    val lessonsState: StateFlow<UiState<List<LessonDoc>>> = repository.observeLessons()
        .map<List<LessonDoc>, UiState<List<LessonDoc>>> { UiState.Success(it) }
        .catch { error ->
            val (isPureCancel, msg) = error.unwrapFirestoreMessage("Failed to load lessons.")
            if (isPureCancel) throw error
            emit(UiState.Error(msg))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val customProfsState: StateFlow<List<ProfDoc>> = repository.observeCustomProfs()
        .catch { error ->
            val (isPureCancel, msg) = error.unwrapFirestoreMessage("Failed to load custom Profs.")
            if (isPureCancel) throw error
            Log.e(TAG, "Custom profs listener failed: $msg", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val preferences: StateFlow<PreferencesDoc> = repository.observePreferences()
        .map { doc ->
            prefsDocExists = doc != null
            val resolved = doc ?: PreferencesDoc()
            // Keep local cache synced so the floating bubble service always mirrors the selected theme (e.g. Pure Black)
            viewModelScope.launch {
                localPrefsStore.setCachedThemeMode(ProfThemeMode.fromWire(resolved.theme))
                localPrefsStore.setCachedReplyLength(resolved.replyLength.toInt())
            }
            resolved
        }
        .catch { error ->
            val (isPureCancel, msg) = error.unwrapFirestoreMessage("Failed to load preferences.")
            if (isPureCancel) throw error
            Log.e(TAG, "Preferences listener failed: $msg", error)
            emit(PreferencesDoc())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), PreferencesDoc())

    fun allProfs(): List<ProfDoc> = DefaultProfs.mergeWithCustom(customProfsState.value)

    fun currentSessions(): List<SessionDoc> =
        (sessionsState.value as? UiState.Success)?.data ?: emptyList()

    fun currentLessons(): List<LessonDoc> =
        (lessonsState.value as? UiState.Success)?.data ?: emptyList()

    fun currentMessages(): List<MessageDoc> =
        (activeMessages.value as? UiState.Success)?.data ?: emptyList()

    fun clearNotice() {
        _notice.value = null
    }

    fun showNotice(message: String, isError: Boolean = false) {
        _notice.value = ProfNotice(message = message, isError = isError)
    }

    fun setComposerMode(mode: AskMode) {
        _composerMode.value = mode
    }

    fun setLocalProfOverride(profId: String?) {
        _localProfOverride.value = profId
    }

    fun selectLesson(slug: String?) {
        _selectedLessonSlug.value = slug
    }

    fun selectSession(sessionId: String) {
        _activeSessionId.value = sessionId
        _localProfOverride.value = null
        _composerMode.value = AskMode.EXPLAIN
        val updatedPins = if (sessionId !in _openTabIds.value) {
            (_openTabIds.value + sessionId).takeLast(8)
        } else {
            _openTabIds.value
        }
        _openTabIds.value = updatedPins
        viewModelScope.launch {
            localPrefsStore.setActiveSessionId(sessionId)
            localPrefsStore.setPinnedSessionIds(updatedPins)
        }
        val linkedSlug = currentSessions().firstOrNull { it.id == sessionId }?.lessonSlug
        if (!linkedSlug.isNullOrBlank()) {
            _selectedLessonSlug.value = linkedSlug
        }
    }

    fun closeTab(sessionId: String) {
        val updated = _openTabIds.value.filterNot { it == sessionId }
        _openTabIds.value = updated
        val nextActive = if (_activeSessionId.value == sessionId) {
            updated.lastOrNull()
                ?: currentSessions().firstOrNull { !it.archived && it.id != sessionId }?.id
        } else {
            _activeSessionId.value
        }
        _activeSessionId.value = nextActive
        viewModelScope.launch {
            localPrefsStore.setPinnedSessionIds(updated)
            localPrefsStore.setActiveSessionId(nextActive)
        }
    }

    fun setBubblesEnabled(enabled: Boolean) {
        _bubblesEnabled.value = enabled
        val seedPins = if (enabled && _openTabIds.value.isEmpty()) {
            val seedId = _activeSessionId.value
                ?: currentSessions().firstOrNull { !it.archived }?.id
            if (seedId != null) {
                _openTabIds.value = listOf(seedId)
                listOf(seedId)
            } else emptyList()
        } else {
            _openTabIds.value
        }
        viewModelScope.launch {
            localPrefsStore.setBubblesEnabled(enabled)
            if (seedPins.isNotEmpty()) localPrefsStore.setPinnedSessionIds(seedPins)
        }
    }

    fun setOverlayBubblesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            localPrefsStore.setOverlayBubblesEnabled(enabled)
            if (enabled) {
                localPrefsStore.setBubblesEnabled(true)
                localPrefsStore.setPinnedSessionIds(_openTabIds.value)
                localPrefsStore.setActiveSessionId(_activeSessionId.value)
            }
        }
    }

    fun setAccentMode(mode: AccentMode) {
        viewModelScope.launch {
            localPrefsStore.setAccentMode(mode)
        }
    }

    fun setCustomAccentHex(hex: String) {
        viewModelScope.launch {
            localPrefsStore.setCustomAccentHex(hex)
        }
    }

    fun setFontChoice(choice: AppFontChoice) {
        viewModelScope.launch {
            localPrefsStore.setFontChoice(choice)
        }
    }

    fun setImmersiveFullscreen(enabled: Boolean) {
        viewModelScope.launch {
            localPrefsStore.setImmersiveFullscreen(enabled)
        }
    }

    fun toggleBubblePin(sessionId: String) {
        val current = _openTabIds.value
        if (sessionId in current) {
            closeTab(sessionId)
            showNotice("Removed from bubbles.")
        } else {
            val updated = (current + sessionId).takeLast(8)
            _openTabIds.value = updated
            _bubblesEnabled.value = true
            viewModelScope.launch {
                localPrefsStore.setPinnedSessionIds(updated)
                localPrefsStore.setBubblesEnabled(true)
            }
            showNotice("Pinned to chat bubbles.")
        }
    }

    fun pinRecentBubbles() {
        val recent = currentSessions().filter { !it.archived }.take(3).map { it.id }
        val active = _activeSessionId.value
        val combined = if (active != null && active !in recent) {
            (recent + active).takeLast(8)
        } else {
            recent
        }
        _openTabIds.value = combined
        _bubblesEnabled.value = true
        viewModelScope.launch {
            localPrefsStore.setPinnedSessionIds(combined)
            localPrefsStore.setBubblesEnabled(true)
        }
        showNotice(
            if (combined.isEmpty()) "No sessions to pin yet."
            else "Pinned ${combined.size} recent session${if (combined.size == 1) "" else "s"}."
        )
    }

    fun forkQuickAside() {
        viewModelScope.launch {
            val parent = currentSessions().firstOrNull { it.id == _activeSessionId.value }
            val prefs = preferences.value
            val chosenProf = when {
                !_localProfOverride.value.isNullOrBlank() -> _localProfOverride.value!!
                parent != null && parent.profId.isNotBlank() -> parent.profId
                prefs.defaultProfId != "auto" -> prefs.defaultProfId
                else -> "dev"
            }
            val title = if (parent != null && parent.title.isNotBlank()) {
                "Aside: ${parent.title.take(36)}"
            } else {
                "Quick aside"
            }
            val seed = parent?.let { "Parent topic: ${it.title}" }
            val result = repository.createSession(
                title = title,
                profId = chosenProf,
                seed = seed,
                routeFrom = parent?.id
            )
            result.onSuccess { newId ->
                val updated = (_openTabIds.value + newId).takeLast(8)
                _openTabIds.value = updated
                _activeSessionId.value = newId
                _localProfOverride.value = null
                _composerMode.value = AskMode.ASIDE
                _bubblesEnabled.value = true
                localPrefsStore.setPinnedSessionIds(updated)
                localPrefsStore.setActiveSessionId(newId)
                localPrefsStore.setBubblesEnabled(true)
                showNotice("Branched quick aside bubble.")
            }.onFailure { err ->
                showNotice(err.localizedMessage ?: "Couldn't create aside.", isError = true)
            }
        }
    }

    fun createNewSession(profId: String? = null) {
        val prefs = preferences.value
        val chosenProf = when {
            !profId.isNullOrBlank() && profId != "auto" -> profId
            prefs.defaultProfId != "auto" -> prefs.defaultProfId
            else -> "dev"
        }
        // Keep new chats local as a blank draft — only create the Firestore session once a prompt is sent.
        _activeSessionId.value = null
        _localProfOverride.value = chosenProf
        _composerMode.value = AskMode.EXPLAIN
        viewModelScope.launch {
            localPrefsStore.setActiveSessionId(null)
        }
    }

    fun renameSession(sessionId: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.updateSession(sessionId = sessionId, title = trimmed)
                .onFailure { showNotice("Couldn't rename session.", isError = true) }
        }
    }

    fun setSessionArchived(sessionId: String, archived: Boolean) {
        viewModelScope.launch {
            repository.updateSession(sessionId = sessionId, archived = archived)
                .onSuccess {
                    if (archived) closeTab(sessionId)
                    showNotice(if (archived) "Session archived." else "Session restored.")
                }
                .onFailure { showNotice("Couldn't update session.", isError = true) }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
                .onSuccess {
                    closeTab(sessionId)
                    showNotice("Session deleted.")
                }
                .onFailure { showNotice("Couldn't delete session.", isError = true) }
        }
    }

    fun switchSessionProf(sessionId: String, profId: String) {
        _localProfOverride.value = profId
        viewModelScope.launch {
            repository.updateSession(sessionId = sessionId, profId = profId)
                .onFailure { showNotice("Couldn't switch professor.", isError = true) }
        }
    }

    fun stopStreaming() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _streamingTurn.value = null
    }

    fun sendPrompt(rawPrompt: String, explicitMode: AskMode? = null) {
        val prompt = rawPrompt.trim()
        val mode = explicitMode ?: _composerMode.value
        val effectivePrompt = when {
            prompt.isNotEmpty() -> prompt
            mode == AskMode.QUIZ -> "Quiz me on what we learned in this session, one question at a time."
            mode == AskMode.SAVE -> "Save a structured lesson note covering everything we studied in this session."
            mode == AskMode.REVIEW -> "Start a 3-question review quiz on this lesson, one question at a time."
            else -> return
        }

        if (_streamingTurn.value != null) {
            showNotice("Please wait for Prof to finish replying.")
            return
        }

        activeGenerationJob = viewModelScope.launch {
            val prefs = preferences.value
            val profs = allProfs()
            val existingSessions = currentSessions()
            var targetSession = existingSessions.firstOrNull { it.id == _activeSessionId.value }

            val allowAutoRoute = prefs.defaultProfId == "auto" && _localProfOverride.value == null
            val (detectedProf, hitCount) = DefaultProfs.detectProf(effectivePrompt, profs)

            // Ensure a session exists before writing messages
            if (targetSession == null) {
                val initialProfId = when {
                    _localProfOverride.value != null -> _localProfOverride.value!!
                    prefs.defaultProfId != "auto" -> prefs.defaultProfId
                    hitCount > 0 -> detectedProf.id
                    else -> "dev"
                }
                val created = repository.createSession(
                    title = effectivePrompt.split(" ").take(4).joinToString(" ").take(48),
                    profId = initialProfId
                )
                val newId = created.getOrElse {
                    showNotice(it.localizedMessage ?: "Couldn't start session.", isError = true)
                    return@launch
                }
                _activeSessionId.value = newId
                _openTabIds.value = (_openTabIds.value + newId).takeLast(8)
                targetSession = SessionDoc(
                    id = newId,
                    title = "New session",
                    profId = initialProfId
                )
            }

            val sessionId = targetSession.id
            val historySnapshot = currentMessages()
            val nextSeq = (historySnapshot.maxOfOrNull { it.seq } ?: 0L) + 1L

            val activeProf = when {
                _localProfOverride.value != null -> profs.firstOrNull { it.id == _localProfOverride.value } ?: detectedProf
                historySnapshot.isEmpty() && allowAutoRoute && hitCount > 0 -> detectedProf
                else -> profs.firstOrNull { it.id == targetSession.profId } ?: detectedProf
            }

            // Persist user turn
            val userMsgId = repository.addMessage(
                sessionId = sessionId,
                role = "user",
                content = effectivePrompt,
                seq = nextSeq,
                profId = activeProf.id
            ).getOrElse {
                showNotice(it.localizedMessage ?: "Couldn't send message.", isError = true)
                return@launch
            }

            // Create placeholder assistant turn
            val assistantMsgId = repository.addMessage(
                sessionId = sessionId,
                role = "assistant",
                content = "",
                seq = nextSeq + 1L,
                profId = activeProf.id
            ).getOrElse {
                showNotice(it.localizedMessage ?: "Couldn't prepare reply.", isError = true)
                return@launch
            }

            _streamingTurn.value = StreamingTurnState(
                sessionId = sessionId,
                messageId = assistantMsgId,
                displayText = "",
                writingLesson = false,
                corrections = emptyList()
            )

            // Reset one-shot modes back to Explain after sending
            if (mode == AskMode.SAVE || mode == AskMode.ASIDE) {
                _composerMode.value = AskMode.EXPLAIN
            }

            val existingLesson = targetSession.lessonSlug?.let { slug ->
                currentLessons().firstOrNull { it.id == slug }
            }

            val formattedPrompt = ProfPrompts.buildUserPrompt(
                prompt = effectivePrompt,
                topic = targetSession.title.takeUnless { it == "New session" }.orEmpty(),
                activeProf = activeProf,
                replyLength = prefs.replyLength.toInt(),
                mode = mode,
                todayIso = ProtocolParser.todayIso(),
                carriedContext = targetSession.seed,
                existingLesson = existingLesson,
                availableProfs = profs,
                allowAutoPersona = allowAutoRoute && (historySnapshot.isEmpty() || mode == AskMode.ASIDE)
            )

            try {
                val rawReply = engine.streamReply(
                    historyMessages = historySnapshot,
                    formattedPrompt = formattedPrompt,
                    onChunk = { accumulated ->
                        val sanitized = ProtocolParser.sanitizeStreamingDisplay(accumulated, streaming = true)
                        _streamingTurn.value = StreamingTurnState(
                            sessionId = sessionId,
                            messageId = assistantMsgId,
                            displayText = sanitized.display,
                            writingLesson = sanitized.writingLesson,
                            corrections = sanitized.corrections
                        )
                    }
                )

                val parsed = ProtocolParser.parse(rawReply)
                val finalProfId = parsed.meta?.prof
                    ?.takeIf { id -> profs.any { it.id.equals(id, ignoreCase = true) } }
                    ?: activeProf.id
                val finalBody = parsed.body.ifBlank {
                    if (parsed.lesson != null) "Saved lesson: **${parsed.lesson.title}**."
                    else "I didn't get text back—try asking again."
                }

                // Update user message if corrections belong underneath student turn
                if (parsed.corrections.isNotEmpty()) {
                    repository.updateMessage(
                        sessionId = sessionId,
                        messageId = userMsgId,
                        corrections = parsed.corrections
                    )
                }

                // Persist assistant reply
                repository.updateMessage(
                    sessionId = sessionId,
                    messageId = assistantMsgId,
                    content = finalBody,
                    reviewScore = parsed.review?.score,
                    reviewOf = parsed.review?.of,
                    profId = finalProfId
                )

                // Save/merge lesson if emitted
                var savedLessonSlug = targetSession.lessonSlug
                parsed.lesson?.let { lesson ->
                    val existingBySlug = currentLessons().firstOrNull { it.id == lesson.slug }
                    repository.upsertLesson(
                        lesson = lesson,
                        profId = finalProfId,
                        existing = existingBySlug
                    ).onSuccess {
                        savedLessonSlug = lesson.slug
                        _selectedLessonSlug.value = lesson.slug
                        showNotice(if (existingBySlug != null) "Updated lesson: ${lesson.title}" else "Saved lesson: ${lesson.title}")
                    }.onFailure {
                        showNotice("Couldn't save lesson note.", isError = true)
                    }
                }

                // Auto-fork handling (side / new)
                val relation = parsed.meta?.relation ?: "same"
                val shouldFork = prefs.autoFork &&
                    historySnapshot.isNotEmpty() &&
                    mode != AskMode.QUIZ &&
                    mode != AskMode.REVIEW &&
                    mode != AskMode.REFLECT &&
                    mode != AskMode.SAVE &&
                    (relation == "side" || relation == "new" || mode == AskMode.ASIDE)

                val newTopic = parsed.meta?.topic?.takeIf { it.isNotBlank() } ?: targetSession.title

                if (shouldFork) {
                    val carriedSeed = if (relation == "side" || mode == AskMode.ASIDE) {
                        "Parent topic: ${targetSession.title}\nRecent student question: $effectivePrompt"
                    } else null
                    val forkResult = repository.createSession(
                        title = newTopic,
                        profId = finalProfId,
                        seed = carriedSeed,
                        routeFrom = sessionId,
                        tags = parsed.meta?.tags ?: emptyList()
                    )
                    forkResult.onSuccess { forkId ->
                        // Move this turn pair into the forked session and link from parent
                        repository.addMessage(
                            sessionId = forkId,
                            role = "user",
                            content = effectivePrompt,
                            seq = 1L,
                            profId = finalProfId,
                            corrections = parsed.corrections
                        )
                        repository.addMessage(
                            sessionId = forkId,
                            role = "assistant",
                            content = finalBody,
                            seq = 2L,
                            profId = finalProfId,
                            reviewScore = parsed.review?.score,
                            reviewOf = parsed.review?.of
                        )
                        repository.deleteMessage(sessionId, userMsgId)
                        repository.updateMessage(
                            sessionId = sessionId,
                            messageId = assistantMsgId,
                            content = "Branched to **$newTopic** tab.",
                            forkId = forkId,
                            profId = finalProfId
                        )
                        _pendingForkUndo.value = ForkUndoState(
                            parentSessionId = sessionId,
                            forkSessionId = forkId,
                            forkTitle = newTopic
                        )
                        _openTabIds.value = (_openTabIds.value + forkId).takeLast(8)
                        _activeSessionId.value = forkId
                        showNotice("Forked \"$newTopic\" into a new tab.")
                    }
                } else {
                    val updateTitle = if (targetSession.title == "New session" && newTopic.isNotBlank()) newTopic else null
                    repository.updateSession(
                        sessionId = sessionId,
                        title = updateTitle,
                        profId = if (historySnapshot.isEmpty() || finalProfId != targetSession.profId) finalProfId else null,
                        lessonSlug = savedLessonSlug,
                        tags = parsed.meta?.tags?.takeIf { it.isNotEmpty() }
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini reply timed out", e)
                val msg = "Prof timed out while replying. Tap Retry to try again."
                repository.updateMessage(sessionId, assistantMsgId, content = "", error = msg)
                showNotice(msg, isError = true)
            } catch (e: CancellationException) {
                // User stopped generation or scope cancelled
                val partial = _streamingTurn.value?.displayText.orEmpty()
                if (partial.isNotBlank()) {
                    repository.updateMessage(sessionId, assistantMsgId, content = partial)
                } else {
                    repository.updateMessage(sessionId, assistantMsgId, content = "Stopped.")
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini generation failed", e)
                val msg = e.localizedMessage ?: "Couldn't reach Gemini right now."
                repository.updateMessage(sessionId, assistantMsgId, content = "", error = msg)
                showNotice(msg, isError = true)
            } finally {
                _streamingTurn.value = null
            }
        }
    }

    fun undoPendingFork() {
        val undo = _pendingForkUndo.value ?: return
        _pendingForkUndo.value = null
        viewModelScope.launch {
            repository.deleteSession(undo.forkSessionId)
            closeTab(undo.forkSessionId)
            _activeSessionId.value = undo.parentSessionId
            showNotice("Fork undone — back on parent thread.")
        }
    }

    fun dismissForkUndo() {
        _pendingForkUndo.value = null
    }

    fun retryFailedTurn(failedMessage: MessageDoc) {
        val sid = _activeSessionId.value ?: return
        val msgs = currentMessages()
        val idx = msgs.indexOfFirst { it.id == failedMessage.id }
        val userPrompt = if (idx > 0) msgs[idx - 1].takeIf { it.role == "user" }?.content else null
        viewModelScope.launch {
            repository.deleteMessage(sid, failedMessage.id)
            if (!userPrompt.isNullOrBlank()) {
                sendPrompt(userPrompt)
            }
        }
    }

    fun gradeQuiz(message: MessageDoc, quality: ReviewQuality) {
        val sid = _activeSessionId.value ?: return
        val session = currentSessions().firstOrNull { it.id == sid }
        viewModelScope.launch {
            repository.updateMessage(
                sessionId = sid,
                messageId = message.id,
                reviewQuality = quality.wireValue
            )
            val linkedLesson = session?.lessonSlug?.let { slug ->
                currentLessons().firstOrNull { it.id == slug }
            }
            if (linkedLesson != null) {
                repository.gradeLesson(
                    lesson = linkedLesson,
                    quality = quality,
                    score = message.reviewScore?.toInt(),
                    of = message.reviewOf?.toInt()
                ).onSuccess { nextDate ->
                    showNotice("Graded ${quality.label}. Next review: $nextDate")
                }
            } else {
                showNotice("Graded ${quality.label}. Save a lesson note to schedule reviews!")
            }
        }
    }

    fun gradeLessonDirect(lesson: LessonDoc, quality: ReviewQuality) {
        viewModelScope.launch {
            repository.gradeLesson(lesson = lesson, quality = quality)
                .onSuccess { nextDate ->
                    showNotice("${lesson.title} scheduled for $nextDate.")
                }
                .onFailure {
                    showNotice("Couldn't record review grade.", isError = true)
                }
        }
    }

    fun startReviewTab(lesson: LessonDoc) {
        viewModelScope.launch {
            val seed = "Lesson: ${lesson.title}\nSummary: ${lesson.summary}\n\n${lesson.markdown.take(5500)}"
            repository.createSession(
                title = "Review: ${lesson.title}".take(120),
                profId = lesson.profId.ifBlank { "dev" },
                seed = seed,
                lessonSlug = lesson.id,
                tags = lesson.tags
            ).onSuccess { sid ->
                _openTabIds.value = (_openTabIds.value + sid).takeLast(8)
                _activeSessionId.value = sid
                _selectedLessonSlug.value = lesson.id
                sendPrompt(
                    "Start my spaced-repetition review quiz for \"${lesson.title}\" based on the hidden carried lesson context. Ask question 1 of 3.",
                    explicitMode = AskMode.REVIEW
                )
            }.onFailure {
                showNotice("Couldn't start review tab.", isError = true)
            }
        }
    }

    fun resumeLessonTab(lesson: LessonDoc) {
        viewModelScope.launch {
            val seed = "Resume lesson: ${lesson.title}\n${lesson.markdown.take(5500)}"
            repository.createSession(
                title = lesson.title.take(120),
                profId = lesson.profId.ifBlank { "dev" },
                seed = seed,
                lessonSlug = lesson.id,
                tags = lesson.tags
            ).onSuccess { sid ->
                _openTabIds.value = (_openTabIds.value + sid).takeLast(8)
                _activeSessionId.value = sid
                _selectedLessonSlug.value = lesson.id
                showNotice("Resumed \"${lesson.title}\" with full context.")
            }.onFailure {
                showNotice("Couldn't resume lesson.", isError = true)
            }
        }
    }

    fun deleteLesson(slug: String) {
        viewModelScope.launch {
            repository.deleteLesson(slug)
                .onSuccess {
                    if (_selectedLessonSlug.value == slug) _selectedLessonSlug.value = null
                    showNotice("Lesson deleted.")
                }
                .onFailure { showNotice("Couldn't delete lesson.", isError = true) }
        }
    }

    fun updatePreferences(transform: (PreferencesDoc) -> PreferencesDoc) {
        val next = transform(preferences.value)
        viewModelScope.launch {
            repository.savePreferences(next, exists = prefsDocExists)
                .onSuccess { prefsDocExists = true }
                .onFailure { showNotice("Couldn't save setting.", isError = true) }
        }
    }

    fun setTheme(mode: ProfThemeMode) {
        updatePreferences { it.copy(theme = mode.wireValue) }
        viewModelScope.launch { localPrefsStore.setCachedThemeMode(mode) }
    }

    fun setReplyLength(level: Int) {
        val clamped = level.coerceIn(1, 5)
        updatePreferences { it.copy(replyLength = clamped.toLong()) }
        viewModelScope.launch { localPrefsStore.setCachedReplyLength(clamped) }
    }
    fun setShowVisibilityBar(show: Boolean) = updatePreferences { it.copy(showVisibilityBar = show) }
    fun setAutoFork(enabled: Boolean) = updatePreferences { it.copy(autoFork = enabled) }
    fun setDefaultProf(profId: String) = updatePreferences { it.copy(defaultProfId = profId) }
    fun setDockSide(side: DockSide) = updatePreferences { it.copy(dockSide = side.wireValue) }
    fun setFontScale(scale: Double) {
        val wide = scale.coerceIn(0.55, 1.80)
        viewModelScope.launch { localPrefsStore.setFontScale(wide.toFloat()) }
        updatePreferences { it.copy(fontScale = wide.coerceIn(0.8, 1.3)) }
    }

    fun saveCustomProf(
        id: String,
        name: String,
        title: String,
        accent: String,
        description: String,
        keywordsRaw: String,
        systemHint: String
    ) {
        if (name.isBlank() || systemHint.isBlank()) {
            showNotice("Name and teaching hint are required.", isError = true)
            return
        }
        val cleanId = id.ifBlank { name }
        val keywords = keywordsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val exists = customProfsState.value.any { it.id.equals(ProtocolParser.slugify(cleanId), ignoreCase = true) }
        viewModelScope.launch {
            repository.saveCustomProf(
                id = cleanId,
                name = name,
                title = title.ifBlank { "$name Professor" },
                accent = accent.ifBlank { "#0d9488" },
                description = description,
                keywords = keywords,
                systemHint = systemHint,
                exists = exists
            ).onSuccess {
                showNotice("Saved professor $name.")
            }.onFailure {
                showNotice("Couldn't save custom professor.", isError = true)
            }
        }
    }

    fun deleteCustomProf(profId: String) {
        viewModelScope.launch {
            repository.deleteCustomProf(profId)
                .onSuccess { showNotice("Removed custom professor.") }
                .onFailure { showNotice("Couldn't remove professor.", isError = true) }
        }
    }
}
