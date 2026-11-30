package com.enssat.kanaquiz.mgaillar_adely.ui.remote

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.enssat.kanaquiz.mgaillar_adely.BuildConfig
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.*
import com.enssat.kanaquiz.mgaillar_adely.business.remote.*
import com.enssat.kanaquiz.mgaillar_adely.data.KanaRepository
import com.enssat.kanaquiz.mgaillar_adely.data.remote.BattleServer
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

enum class RemoteStep { CONNECTING, CONNECTION_FAILED, MENU, IN_GAME }

data class RemoteUiState(
    val step: RemoteStep = RemoteStep.CONNECTING,
    val busy: Boolean = false,
    val error: String? = null,
    val userName: String = BuildConfig.WS_USER_NAME,
    val roomName: String = BuildConfig.WS_ROOM_NAME,
    val rooms: List<String> = emptyList(),
    val questionType: QuestionType = QuestionType.CHARACTER_TO_MEANING,
    val grade: Int = 1,
    val room: String? = null,
    val game: RemoteView? = null,
)

class RemoteBattleViewModel(application: Application) : AndroidViewModel(application) {
    private val server = BattleServer(BuildConfig.WS_URL)
    private val mutableState = MutableStateFlow(RemoteUiState())
    val state = mutableState.asStateFlow()
    private var game: RemoteGame? = null
    private var generator: QuizGenerator? = null
    private var nextJob: Job? = null
    private var connectJob: Job? = null

    init {
        // Les callbacks du socket arrivent sur un autre thread : on traite tout sur le thread principal.
        server.onMessage = { text -> viewModelScope.launch { receive(text) } }
        server.onConnectionLost = {
            viewModelScope.launch {
                if (state.value.step == RemoteStep.IN_GAME && game?.view?.phase in listOf(RemotePhase.LOBBY, RemotePhase.PLAYING)) {
                    mutableState.update { it.copy(error = "Connexion perdue. Reconnexion en cours…") }
                }
            }
        }
    }

    fun connect() {
        if (connectJob?.isActive == true || state.value.step == RemoteStep.MENU || state.value.step == RemoteStep.IN_GAME) return
        if (BuildConfig.WS_URL.isBlank() || BuildConfig.WS_CLIENT_ID.isBlank()) {
            mutableState.update { it.copy(step = RemoteStep.CONNECTION_FAILED, error = "Identifiants du serveur absents : remplis le fichier .env puis recompile.") }
            return
        }
        mutableState.update { it.copy(step = RemoteStep.CONNECTING, error = null) }
        connectJob = viewModelScope.launch {
            try {
                server.connect(server.login(BuildConfig.WS_CLIENT_ID, BuildConfig.WS_CLIENT_SECRET))
                mutableState.update { it.copy(step = RemoteStep.MENU) }
                refreshRooms()
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                server.disconnect()
                mutableState.update { it.copy(step = RemoteStep.CONNECTION_FAILED, error = e.message ?: "Connexion impossible.") }
            }
        }
    }

    fun refreshRooms() {
        viewModelScope.launch {
            try {
                val rooms = server.rooms()
                mutableState.update { it.copy(rooms = rooms, error = null) }
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(error = "Impossible de lister les rooms.") }
            }
        }
    }

    fun setUserName(name: String) = mutableState.update { it.copy(userName = name) }
    fun setRoomName(name: String) = mutableState.update { it.copy(roomName = name) }
    fun setQuestionType(type: QuestionType) = mutableState.update { it.copy(questionType = type) }
    fun setGrade(grade: Int) = mutableState.update { it.copy(grade = grade) }

    fun host() {
        val current = state.value
        if (current.busy || current.userName.isBlank() || current.roomName.isBlank()) return
        mutableState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                val params = QuizParams(CharacterType.KANJI, current.questionType, requestedGrade = current.grade)
                val quiz = withContext(Dispatchers.IO) {
                    val source = generator ?: KanaRepository().let {
                        QuizGenerator(it.loadKanas(getApplication()), it.loadKanjis(getApplication()))
                    }.also { generator = it }
                    source.generate(params)
                }
                server.signin(current.userName.trim(), current.roomName.trim())
                enter(HostGame(current.userName.trim(), current.grade, quiz), current.roomName.trim())
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(busy = false, error = "Impossible de créer la room : ${e.message}") }
            }
        }
    }

    fun join(room: String) {
        val current = state.value
        if (current.busy || current.userName.isBlank()) return
        mutableState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                server.signin(current.userName.trim(), room)
                val client = ClientGame(current.userName.trim(), current.grade)
                enter(client, room)
                send(client.hello())
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(busy = false, error = "Impossible de rejoindre la room : ${e.message}") }
            }
        }
    }

    fun pick(answer: String) {
        val current = game ?: return
        send(current.pick(answer))
        publish()
    }

    /** Quitte la partie (envoie `leave`) et le serveur. Le prochain [connect] repart de zéro. */
    fun close() {
        game?.let { send(it.leave()) }
        game = null
        nextJob?.cancel()
        connectJob?.cancel()
        server.disconnect()
        mutableState.update { RemoteUiState(userName = it.userName, roomName = it.roomName, questionType = it.questionType, grade = it.grade) }
    }

    private fun enter(newGame: RemoteGame, room: String) {
        game = newGame
        mutableState.update { it.copy(step = RemoteStep.IN_GAME, busy = false, room = room, game = newGame.view) }
    }

    private fun receive(text: String) {
        val current = game ?: return
        val received = ProtocolCodec.decode(text) ?: return
        send(current.onMessage(received.message))
        publish()
    }

    private fun send(messages: List<ProtocolMessage>) {
        val user = state.value.userName.trim()
        messages.forEach { server.send(ProtocolCodec.encode(it, user)) }
    }

    private fun publish() {
        val current = game ?: return
        mutableState.update { it.copy(game = current.view, error = null) }
        // Le host laisse le temps de voir la correction avant la question suivante.
        if (current is HostGame && current.awaitingNext && nextJob?.isActive != true) {
            nextJob = viewModelScope.launch {
                delay(CORRECTION_DELAY_MS)
                if (game === current) {
                    send(current.next())
                    publish()
                }
            }
        }
    }

    override fun onCleared() = close()

    private companion object {
        const val CORRECTION_DELAY_MS = 2_500L
    }
}
