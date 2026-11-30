package com.enssat.kanaquiz.mgaillar_adely.business.remote

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Protocole applicatif « Kanji Battle », spécification v3 (TP-prof/protocol/WEBSOCKET_PROTOCOL_v3.md). */
const val PROTOCOL_VERSION = 1

/** Question.kind : `kanji` = l'énoncé est un kanji, `word` = l'énoncé est un mot. */
const val QUESTION_KIND_KANJI = "kanji"
const val QUESTION_KIND_WORD = "word"

@Serializable
data class Envelope(
    val version: Int = PROTOCOL_VERSION,
    val kind: String,
    val payload: JsonObject = JsonObject(emptyMap()),
    val timestamp: String = "",
    val user: String = "",
)

@Serializable
data class RemoteQuestion(val kind: String, val answers: List<String>, val enonce: String)

sealed interface ProtocolMessage

@Serializable data class Join(val user: String, val grade: Int) : ProtocolMessage
@Serializable data class JoinAck(val user: String, val grade: Int) : ProtocolMessage
@Serializable data object Ready : ProtocolMessage
@Serializable data class StartGame(val amount: Int, val grade: Int) : ProtocolMessage

@Serializable
data class SendQuestion(
    val question: RemoteQuestion,
    @SerialName("question_number") val questionNumber: Int,
) : ProtocolMessage

@Serializable
data class SubmitAnswer(
    @SerialName("question_number") val questionNumber: Int,
    val answer: String,
) : ProtocolMessage

@Serializable
data class EndQuestion(
    @SerialName("question_number") val questionNumber: Int,
    val answer: String,
    @SerialName("score_host") val scoreHost: Int,
    @SerialName("score_client") val scoreClient: Int,
) : ProtocolMessage

@Serializable
data class EndGame(
    val winner: String,
    @SerialName("score_host") val scoreHost: Int,
    @SerialName("score_client") val scoreClient: Int,
) : ProtocolMessage

@Serializable data object Leave : ProtocolMessage

/** Valeur de `winner` envoyée en cas d'égalité (non normalisée par la spec). */
const val DRAW_WINNER = "draw"

data class Received(val user: String, val message: ProtocolMessage)

object ProtocolCodec {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun kindOf(message: ProtocolMessage): String = when (message) {
        is Join -> "join"
        is JoinAck -> "joinACK"
        Ready -> "ready"
        is StartGame -> "start_game"
        is SendQuestion -> "send_question"
        is SubmitAnswer -> "submit_answer"
        is EndQuestion -> "end_question"
        is EndGame -> "end_game"
        Leave -> "leave"
    }

    @Suppress("UNCHECKED_CAST")
    private fun serializerOf(message: ProtocolMessage): KSerializer<ProtocolMessage> = when (message) {
        is Join -> Join.serializer()
        is JoinAck -> JoinAck.serializer()
        Ready -> Ready.serializer()
        is StartGame -> StartGame.serializer()
        is SendQuestion -> SendQuestion.serializer()
        is SubmitAnswer -> SubmitAnswer.serializer()
        is EndQuestion -> EndQuestion.serializer()
        is EndGame -> EndGame.serializer()
        Leave -> Leave.serializer()
    } as KSerializer<ProtocolMessage>

    private fun serializerOf(kind: String): KSerializer<out ProtocolMessage>? = when (kind) {
        "join" -> Join.serializer()
        "joinACK" -> JoinAck.serializer()
        "ready" -> Ready.serializer()
        "start_game" -> StartGame.serializer()
        "send_question" -> SendQuestion.serializer()
        "submit_answer" -> SubmitAnswer.serializer()
        "end_question" -> EndQuestion.serializer()
        "end_game" -> EndGame.serializer()
        "leave" -> Leave.serializer()
        else -> null
    }

    fun encode(message: ProtocolMessage, user: String, timestamp: String = now()): String {
        val payload = json.encodeToJsonElement(serializerOf(message), message).jsonObject
        return json.encodeToString(Envelope.serializer(), Envelope(PROTOCOL_VERSION, kindOf(message), payload, timestamp, user))
    }

    /** Renvoie null pour tout texte qui n'est pas un message valide du protocole (chat, autre version…). */
    fun decode(text: String): Received? = try {
        val envelope = json.decodeFromString(Envelope.serializer(), text)
        val serializer = serializerOf(envelope.kind)
        if (envelope.version != PROTOCOL_VERSION || serializer == null) null
        else Received(envelope.user, json.decodeFromJsonElement(serializer, envelope.payload))
    } catch (e: IllegalArgumentException) { // SerializationException en hérite
        null
    }

    fun now(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(Date())
}
