package com.enssat.kanaquiz.mgaillar_adely.business.remote

import com.enssat.kanaquiz.mgaillar_adely.business.quiz.QuestionType
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.Quiz

enum class RemoteRole { HOST, CLIENT }
enum class RemotePhase { LOBBY, PLAYING, FINISHED, OPPONENT_LEFT }
enum class RemoteOutcome { WIN, LOSE, DRAW }

/** Ce que l'écran affiche, du point de vue du joueur local. */
data class RemoteView(
    val role: RemoteRole,
    val phase: RemotePhase = RemotePhase.LOBBY,
    val opponent: String? = null,
    val amount: Int = 0,
    val questionNumber: Int = 0,
    val question: RemoteQuestion? = null,
    val picked: String? = null,
    val correct: String? = null,
    val myScore: Int = 0,
    val opponentScore: Int = 0,
) {
    val outcome: RemoteOutcome?
        get() = when (phase) {
            RemotePhase.OPPONENT_LEFT -> if (question != null) RemoteOutcome.WIN else null
            RemotePhase.FINISHED -> when {
                myScore > opponentScore -> RemoteOutcome.WIN
                myScore < opponentScore -> RemoteOutcome.LOSE
                else -> RemoteOutcome.DRAW
            }
            else -> null
        }
}

/**
 * Machine à états d'un joueur. Chaque appel renvoie les messages à envoyer.
 * Chaque rôle ne traite que les messages que l'autre rôle émet : les échos de nos propres
 * messages sont donc ignorés, même si les deux joueurs ont le même nom.
 */
sealed interface RemoteGame {
    val view: RemoteView
    fun onMessage(message: ProtocolMessage): List<ProtocolMessage>
    fun pick(answer: String): List<ProtocolMessage>
    fun leave(): List<ProtocolMessage> =
        if (view.phase == RemotePhase.LOBBY || view.phase == RemotePhase.PLAYING) listOf(Leave) else emptyList()
}

/** Questions autorisées par la spec : kanji vers mot et inversement. */
val REMOTE_QUESTION_TYPES = listOf(QuestionType.CHARACTER_TO_MEANING, QuestionType.MEANING_TO_CHARACTER)

/** Le host génère les questions, corrige les réponses et tient les scores. */
class HostGame(private val me: String, private val grade: Int, private val quiz: Quiz) : RemoteGame {
    init { require(quiz.params.questionType in REMOTE_QUESTION_TYPES) { "Type de question non prévu par le protocole" } }

    private val kind = if (quiz.params.questionType == QuestionType.MEANING_TO_CHARACTER) QUESTION_KIND_WORD else QUESTION_KIND_KANJI
    private var index = 0
    private var hostAnswer: String? = null
    private var clientAnswer: String? = null
    private var closed = false
    private var scoreHost = 0
    private var scoreClient = 0

    override var view = RemoteView(RemoteRole.HOST, amount = quiz.questions.size)
        private set

    /** Vrai quand la question est corrigée et que la suivante (ou la fin) peut être envoyée. */
    val awaitingNext: Boolean get() = closed && view.phase == RemotePhase.PLAYING

    private fun question(i: Int) = quiz.questions[i].let { RemoteQuestion(kind, it.choices, it.prompt) }
    private fun correctAnswer(i: Int) = quiz.questions[i].let { it.choices[it.correctIndex] }

    override fun onMessage(message: ProtocolMessage): List<ProtocolMessage> = when (message) {
        is Join -> if (view.phase == RemotePhase.LOBBY && view.opponent == null) {
            view = view.copy(opponent = message.user)
            listOf(JoinAck(me, grade))
        } else emptyList()
        Ready -> if (view.phase == RemotePhase.LOBBY && view.opponent != null) start() else emptyList()
        is SubmitAnswer -> if (view.phase == RemotePhase.PLAYING && !closed &&
            message.questionNumber == index && clientAnswer == null) {
            clientAnswer = message.answer
            closeIfAnswered()
        } else emptyList()
        Leave -> {
            when (view.phase) {
                RemotePhase.LOBBY -> view = view.copy(opponent = null)
                RemotePhase.PLAYING -> view = view.copy(phase = RemotePhase.OPPONENT_LEFT)
                else -> Unit
            }
            emptyList()
        }
        else -> emptyList()
    }

    override fun pick(answer: String): List<ProtocolMessage> {
        val current = view.question ?: return emptyList()
        if (view.phase != RemotePhase.PLAYING || closed || hostAnswer != null || answer !in current.answers) return emptyList()
        hostAnswer = answer
        view = view.copy(picked = answer)
        return closeIfAnswered()
    }

    fun next(): List<ProtocolMessage> {
        if (!awaitingNext) return emptyList()
        if (index + 1 < quiz.questions.size) {
            index++
            return sendQuestion()
        }
        view = view.copy(phase = RemotePhase.FINISHED)
        val winner = when {
            scoreHost > scoreClient -> me
            scoreClient > scoreHost -> view.opponent.orEmpty()
            else -> DRAW_WINNER
        }
        return listOf(EndGame(winner, scoreHost, scoreClient))
    }

    private fun start(): List<ProtocolMessage> {
        view = view.copy(phase = RemotePhase.PLAYING)
        return listOf(StartGame(quiz.questions.size, grade)) + sendQuestion()
    }

    private fun sendQuestion(): List<ProtocolMessage> {
        hostAnswer = null
        clientAnswer = null
        closed = false
        val question = question(index)
        view = view.copy(questionNumber = index, question = question, picked = null, correct = null)
        return listOf(SendQuestion(question, index))
    }

    private fun closeIfAnswered(): List<ProtocolMessage> {
        val host = hostAnswer ?: return emptyList()
        val client = clientAnswer ?: return emptyList()
        closed = true
        val correct = correctAnswer(index)
        if (host == correct) scoreHost++
        if (client == correct) scoreClient++
        view = view.copy(correct = correct, myScore = scoreHost, opponentScore = scoreClient)
        return listOf(EndQuestion(index, correct, scoreHost, scoreClient))
    }
}

/** Le client affiche ce que le host envoie et transmet ses réponses. */
class ClientGame(private val me: String, private val grade: Int) : RemoteGame {
    override var view = RemoteView(RemoteRole.CLIENT)
        private set

    /** Premier message, à envoyer une fois dans la room. */
    fun hello(): List<ProtocolMessage> = listOf(Join(me, grade))

    override fun onMessage(message: ProtocolMessage): List<ProtocolMessage> {
        when (message) {
            is JoinAck -> if (view.phase == RemotePhase.LOBBY && view.opponent == null) {
                view = view.copy(opponent = message.user)
                return listOf(Ready)
            }
            is StartGame -> if (view.phase == RemotePhase.LOBBY) {
                view = view.copy(phase = RemotePhase.PLAYING, amount = message.amount)
            }
            is SendQuestion -> if (view.phase == RemotePhase.PLAYING &&
                (view.question == null || message.questionNumber > view.questionNumber)) {
                view = view.copy(questionNumber = message.questionNumber, question = message.question, picked = null, correct = null)
            }
            is EndQuestion -> if (view.phase == RemotePhase.PLAYING && view.question != null &&
                message.questionNumber == view.questionNumber) {
                view = view.copy(correct = message.answer, myScore = message.scoreClient, opponentScore = message.scoreHost)
            }
            is EndGame -> if (view.phase == RemotePhase.PLAYING) {
                view = view.copy(phase = RemotePhase.FINISHED, myScore = message.scoreClient, opponentScore = message.scoreHost)
            }
            Leave -> if (view.phase == RemotePhase.LOBBY || view.phase == RemotePhase.PLAYING) {
                view = view.copy(phase = RemotePhase.OPPONENT_LEFT)
            }
            else -> Unit
        }
        return emptyList()
    }

    override fun pick(answer: String): List<ProtocolMessage> {
        val current = view.question ?: return emptyList()
        if (view.phase != RemotePhase.PLAYING || view.picked != null || view.correct != null || answer !in current.answers) return emptyList()
        view = view.copy(picked = answer)
        return listOf(SubmitAnswer(view.questionNumber, answer))
    }
}
