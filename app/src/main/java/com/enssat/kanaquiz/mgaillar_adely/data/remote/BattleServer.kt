package com.enssat.kanaquiz.mgaillar_adely.data.remote

import io.socket.client.Ack
import io.socket.client.IO
import io.socket.client.Manager
import io.socket.client.Socket
import io.socket.engineio.client.transports.WebSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class ServerException(message: String) : IOException(message)

/**
 * Client du serveur Socket.IO du TP (même API que sa page web) :
 * - `POST /auth/login {username, password}` → `{token}`
 * - socket authentifié par `auth.token`
 * - `getRooms` (ack : liste des rooms), `signin {user, room}` (ack : erreur, historique),
 *   `sendMessage` (texte), réception `message {user, text}`.
 * Les messages du protocole voyagent en JSON dans `text`.
 */
class BattleServer(private val baseUrl: String) {
    private var socket: Socket? = null
    private var signedIn: Pair<String, String>? = null

    /** Appelé sur un thread du socket avec le `text` de chaque message reçu. */
    var onMessage: (String) -> Unit = {}
    var onConnectionLost: () -> Unit = {}
    var onReconnected: () -> Unit = {}

    suspend fun login(clientId: String, clientSecret: String): String = withContext(Dispatchers.IO) {
        val connection = URL(baseUrl.trimEnd('/') + "/auth/login").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = TIMEOUT_MS.toInt()
            connection.readTimeout = TIMEOUT_MS.toInt()
            connection.doOutput = true
            connection.setRequestProperty("content-type", "application/json")
            connection.setRequestProperty("accept", "application/json")
            val body = JSONObject().put("username", clientId).put("password", clientSecret).toString()
            connection.outputStream.use { it.write(body.toByteArray()) }
            if (connection.responseCode !in 200..299) throw ServerException("Connexion refusée (${connection.responseCode})")
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            JSONObject(response).optString("token").ifEmpty { throw ServerException("Pas de jeton reçu") }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun connect(token: String) = withTimeout(TIMEOUT_MS) {
        disconnect()
        val options = IO.Options.builder()
            .setTransports(arrayOf(WebSocket.NAME))
            .setAuth(mapOf("token" to token))
            .build()
        val created = IO.socket(URI.create(baseUrl), options)
        socket = created
        created.on("message") { args ->
            val text = (args.firstOrNull() as? JSONObject)?.opt("text")
            if (text is String) onMessage(text)
        }
        created.on(Socket.EVENT_DISCONNECT) { args ->
            if (args.firstOrNull() == "io server disconnect") created.connect() else onConnectionLost()
        }
        created.io().on(Manager.EVENT_RECONNECT) {
            signedIn?.let { (user, room) -> created.emit("updateSocketId", JSONObject().put("user", user).put("room", room)) }
            onReconnected()
        }
        suspendCancellableCoroutine { continuation ->
            created.once(Socket.EVENT_CONNECT) { if (continuation.isActive) continuation.resume(Unit) }
            created.once(Socket.EVENT_CONNECT_ERROR) { args ->
                if (continuation.isActive) continuation.resumeWithException(ServerException("Connexion impossible : ${args.firstOrNull()}"))
            }
            created.connect()
        }
    }

    suspend fun rooms(): List<String> {
        val args = call("getRooms")
        val list = args.firstOrNull() as? JSONArray ?: return emptyList()
        return (0 until list.length()).map { list.get(it).toString() }
    }

    /** Crée la room si elle n'existe pas, sinon la rejoint. L'historique renvoyé est ignoré. */
    suspend fun signin(user: String, room: String) {
        val args = call("signin", JSONObject().put("user", user).put("room", room))
        val error = args.firstOrNull()
        if (error != null && error != JSONObject.NULL && error != false) throw ServerException(error.toString())
        signedIn = user to room
    }

    fun send(text: String) {
        socket?.emit("sendMessage", text)
    }

    fun disconnect() {
        signedIn = null
        socket?.off()
        socket?.io()?.off()
        socket?.disconnect()
        socket = null
    }

    private suspend fun call(event: String, vararg args: Any): Array<out Any?> = withTimeout(TIMEOUT_MS) {
        val current = socket ?: throw ServerException("Non connecté")
        suspendCancellableCoroutine { continuation ->
            current.emit(event, arrayOf(*args), Ack { reply -> if (continuation.isActive) continuation.resume(reply) })
        }
    }

    private companion object {
        const val TIMEOUT_MS = 15_000L
    }
}
