package com.enssat.kanaquiz.mgaillar_adely.business.remote

import com.enssat.kanaquiz.mgaillar_adely.business.quiz.CharacterType
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.KANJI_GRADES
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.QUESTION_COUNT
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.QuestionType
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.Quiz
import com.enssat.kanaquiz.mgaillar_adely.data.QuizResult
import java.util.UUID
import kotlin.math.roundToInt

enum class RemoteRole { HOST, CLIENT }
enum class RemotePhase { LOBBY, PLAYING, FINISHED, OPPONENT_LEFT, CONNECTION_LOST }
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
    /** Vrai si l'adversaire a été considéré parti faute de réponse, et non par un `leave`. */
    val opponentTimedOut: Boolean = false,
    /** Résultat de chaque question : `true` juste, `false` fausse, `null` pas encore corrigée. */
    val myResults: List<Boolean?> = emptyList(),
    val opponentResults: List<Boolean?> = emptyList(),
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

    /** Vrai quand la suite de la partie dépend d'un message de l'adversaire. */
    val waitingForOpponent: Boolean

    /** Vrai pour les messages que seul l'autre rôle émet (les échos des nôtres sont exclus). */
    fun isFromOpponent(message: ProtocolMessage): Boolean

    /** L'adversaire ne répond plus : on le considère parti et on le lui signale. */
    fun opponentTimedOut(): List<ProtocolMessage>

    /** Notre connexion au serveur est perdue sans retour : la partie s'arrête. */
    fun connectionLost()

    /** Résultat à enregistrer dans la progression : seulement pour une partie jouée jusqu'au bout. */
    fun result(timestamp: Long): QuizResult?
}

/**
 * Construit le résultat d'une partie terminée. Le score est ramené sur [QUESTION_COUNT]
 * si l'hôte (une autre application) a choisi un autre nombre de questions.
 */
internal fun remoteResult(view: RemoteView, questionType: QuestionType?, grade: Int, timestamp: Long): QuizResult? {
    if (view.phase != RemotePhase.FINISHED || view.amount <= 0 || questionType == null || grade !in KANJI_GRADES) return null
    val score = (view.myScore.toDouble() * QUESTION_COUNT / view.amount).roundToInt().coerceIn(0, QUESTION_COUNT)
    return QuizResult(UUID.randomUUID().toString(), timestamp, CharacterType.KANJI, questionType, grade, withHelp = false, score = score)
}

private fun questionTypeOf(kind: String): QuestionType? = when (kind) {
    QUESTION_KIND_KANJI -> QuestionType.CHARACTER_TO_MEANING
    QUESTION_KIND_WORD -> QuestionType.MEANING_TO_CHARACTER
    else -> null
}

private fun List<Boolean?>.with(index: Int, value: Boolean): List<Boolean?> =
    if (index in indices) mapIndexed { i, old -> if (i == index) value else old } else this

/** Délais d'abandon d'une partie quand un joueur ne répond plus ou que le serveur est injoignable. */
const val OPPONENT_TIMEOUT_MS = 60_000L
const val RECONNECT_TIMEOUT_MS = 15_000L

/** Mesure depuis combien de temps on attend l'adversaire sans rien recevoir de lui. */
class OpponentWatchdog(private val timeoutMs: Long = OPPONENT_TIMEOUT_MS) {
    private var since: Long? = null

    /** À appeler après chaque changement d'état : l'attente démarre quand elle devient nécessaire. */
    fun update(waiting: Boolean, now: Long) {
        since = if (waiting) since ?: now else null
    }

    /** Un message de l'adversaire relance le délai. */
    fun heard() {
        since = null
    }

    fun expired(now: Long): Boolean = since?.let { now - it >= timeoutMs } ?: false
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

    override val waitingForOpponent: Boolean
        get() = when (view.phase) {
            RemotePhase.LOBBY -> view.opponent != null
            RemotePhase.PLAYING -> !closed && clientAnswer == null
            else -> false
        }

    override fun isFromOpponent(message: ProtocolMessage): Boolean =
        message is Join || message == Ready || message is SubmitAnswer || message == Leave

    override fun opponentTimedOut(): List<ProtocolMessage> {
        if (!waitingForOpponent) return emptyList()
        val sent = leave()
        // Au lobby, on libère la place pour un autre joueur, comme pour un `leave`.
        view = if (view.phase == RemotePhase.LOBBY) view.copy(opponent = null)
        else view.copy(phase = RemotePhase.OPPONENT_LEFT, opponentTimedOut = true)
        return sent
    }

    override fun connectionLost() {
        if (view.phase == RemotePhase.LOBBY || view.phase == RemotePhase.PLAYING) view = view.copy(phase = RemotePhase.CONNECTION_LOST)
    }

    override fun result(timestamp: Long): QuizResult? = remoteResult(view, quiz.params.questionType, grade, timestamp)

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
        val empty = List<Boolean?>(quiz.questions.size) { null }
        view = view.copy(phase = RemotePhase.PLAYING, myResults = empty, opponentResults = empty)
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
        view = view.copy(correct = correct, myScore = scoreHost, opponentScore = scoreClient,
            myResults = view.myResults.with(index, host == correct),
            opponentResults = view.opponentResults.with(index, client == correct))
        return listOf(EndQuestion(index, correct, scoreHost, scoreClient))
    }
}

/** Le client affiche ce que le host envoie et transmet ses réponses. */
class ClientGame(private val me: String, private val grade: Int) : RemoteGame {
    override var view = RemoteView(RemoteRole.CLIENT)
        private set

    /** Premier message, à envoyer une fois dans la room. */
    fun hello(): List<ProtocolMessage> = listOf(Join(me, grade))

    /** Grade annoncé par l'hôte dans `start_game` : c'est lui qui a choisi les questions. */
    private var gameGrade = grade

    override fun result(timestamp: Long): QuizResult? =
        remoteResult(view, view.question?.kind?.let(::questionTypeOf), gameGrade, timestamp)

    override val waitingForOpponent: Boolean
        get() = when (view.phase) {
            RemotePhase.LOBBY -> true
            // Seul le cas « question affichée, pas encore répondue » dépend de nous.
            RemotePhase.PLAYING -> view.question == null || view.picked != null || view.correct != null
            else -> false
        }

    override fun isFromOpponent(message: ProtocolMessage): Boolean = message is JoinAck || message is StartGame ||
        message is SendQuestion || message is EndQuestion || message is EndGame || message == Leave

    override fun opponentTimedOut(): List<ProtocolMessage> {
        if (!waitingForOpponent) return emptyList()
        val sent = leave()
        view = view.copy(phase = RemotePhase.OPPONENT_LEFT, opponentTimedOut = true)
        return sent
    }

    override fun connectionLost() {
        if (view.phase == RemotePhase.LOBBY || view.phase == RemotePhase.PLAYING) view = view.copy(phase = RemotePhase.CONNECTION_LOST)
    }

    override fun onMessage(message: ProtocolMessage): List<ProtocolMessage> {
        when (message) {
            is JoinAck -> if (view.phase == RemotePhase.LOBBY && view.opponent == null) {
                view = view.copy(opponent = message.user)
                return listOf(Ready)
            }
            is StartGame -> if (view.phase == RemotePhase.LOBBY) {
                gameGrade = message.grade
                val empty = List<Boolean?>(message.amount.coerceAtLeast(0)) { null }
                view = view.copy(phase = RemotePhase.PLAYING, amount = message.amount, myResults = empty, opponentResults = empty)
            }
            is SendQuestion -> if (view.phase == RemotePhase.PLAYING &&
                (view.question == null || message.questionNumber > view.questionNumber)) {
                view = view.copy(questionNumber = message.questionNumber, question = message.question, picked = null, correct = null)
            }
            is EndQuestion -> if (view.phase == RemotePhase.PLAYING && view.question != null &&
                message.questionNumber == view.questionNumber) {
                // Le protocole ne donne que les scores : une hausse signifie une bonne réponse.
                view = view.copy(correct = message.answer, myScore = message.scoreClient, opponentScore = message.scoreHost,
                    myResults = view.myResults.with(message.questionNumber, message.scoreClient > view.myScore),
                    opponentResults = view.opponentResults.with(message.questionNumber, message.scoreHost > view.opponentScore))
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
