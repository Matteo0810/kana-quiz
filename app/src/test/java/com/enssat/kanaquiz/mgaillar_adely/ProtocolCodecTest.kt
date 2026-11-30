package com.enssat.kanaquiz.mgaillar_adely

import com.enssat.kanaquiz.mgaillar_adely.business.remote.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Exemples repris tels quels de WEBSOCKET_PROTOCOL_v3.md. */
class ProtocolCodecTest {
    private fun decode(text: String) = ProtocolCodec.decode(text)!!

    @Test fun decodesSpecExamples() {
        assertEquals(Received("player2", Join("player2", 1)), decode(
            """{"version":1,"kind":"join","payload":{"user":"player2","grade":1},"timestamp":"2026-11-30T10:30:00Z","user":"player2"}"""))
        assertEquals(JoinAck("player1", 1), decode(
            """{"version":1,"kind":"joinACK","payload":{"user":"player1","grade":1},"timestamp":"2026-11-30T10:30:01Z","user":"player1"}""").message)
        assertEquals(Ready, decode(
            """{"version":1,"kind":"ready","payload":{},"timestamp":"2026-11-30T10:30:02Z","user":"player2"}""").message)
        assertEquals(StartGame(2, 1), decode(
            """{"version":1,"kind":"start_game","payload":{"amount":2,"grade":1},"timestamp":"2026-11-30T10:30:03Z","user":"player1"}""").message)
        assertEquals(SendQuestion(RemoteQuestion("kanji", listOf("Eau", "Feu", "Arbre", "Montagne"), "水"), 0), decode(
            """{"version":1,"kind":"send_question","payload":{"question":{"kind":"kanji","answers":["Eau","Feu","Arbre","Montagne"],"enonce":"水"},"question_number":0},"timestamp":"2026-11-30T10:30:04Z","user":"player1"}""").message)
        assertEquals(SubmitAnswer(0, "Eau"), decode(
            """{"version":1,"kind":"submit_answer","payload":{"question_number":0,"answer":"Eau"},"timestamp":"2026-11-30T10:30:09Z","user":"player2"}""").message)
        assertEquals(EndQuestion(0, "Eau", 0, 1), decode(
            """{"version":1,"kind":"end_question","payload":{"question_number":0,"answer":"Eau","score_host":0,"score_client":1},"timestamp":"2026-11-30T10:30:12Z","user":"player1"}""").message)
        assertEquals(EndGame("player2", 1, 2), decode(
            """{"version":1,"kind":"end_game","payload":{"winner":"player2","score_host":1,"score_client":2},"timestamp":"2026-11-30T10:30:30Z","user":"player1"}""").message)
        assertEquals(Leave, decode(
            """{"version":1,"kind":"leave","payload":{},"timestamp":"2026-11-30T10:30:32Z","user":"player2"}""").message)
    }

    @Test fun encodesTheSpecFieldNames() {
        val text = ProtocolCodec.encode(EndQuestion(0, "Eau", 0, 1), "player1", "2026-11-30T10:30:12Z")
        assertEquals(Json.parseToJsonElement(
            """{"version":1,"kind":"end_question","payload":{"question_number":0,"answer":"Eau","score_host":0,"score_client":1},"timestamp":"2026-11-30T10:30:12Z","user":"player1"}"""),
            Json.parseToJsonElement(text))
        val ready = Json.parseToJsonElement(ProtocolCodec.encode(Ready, "p", "t")).jsonObject
        assertEquals("ready", ready["kind"]!!.jsonPrimitive.content)
        assertEquals(JsonObject(emptyMap()), ready["payload"])
        assertEquals("joinACK", Json.parseToJsonElement(ProtocolCodec.encode(JoinAck("a", 1), "a")).jsonObject["kind"]!!.jsonPrimitive.content)
    }

    @Test fun everyMessageSurvivesARoundTrip() {
        listOf(Join("a", 1), JoinAck("b", 2), Ready, StartGame(10, 3),
            SendQuestion(RemoteQuestion("word", listOf("水", "火", "木", "山"), "Feu"), 4),
            SubmitAnswer(4, "火"), EndQuestion(4, "火", 2, 3), EndGame("draw", 5, 5), Leave,
        ).forEach { assertEquals(it, ProtocolCodec.decode(ProtocolCodec.encode(it, "me"))!!.message) }
    }

    @Test fun timestampIsIsoUtc() {
        assertTrue(ProtocolCodec.now().matches(Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z""")))
    }

    @Test fun ignoresForeignOrInvalidText() {
        assertNull(ProtocolCodec.decode("salut tout le monde"))
        assertNull(ProtocolCodec.decode("""{"version":2,"kind":"ready","payload":{},"timestamp":"t","user":"u"}"""))
        assertNull(ProtocolCodec.decode("""{"version":1,"kind":"chat","payload":{},"timestamp":"t","user":"u"}"""))
        assertNull(ProtocolCodec.decode("""{"version":1,"kind":"submit_answer","payload":{"answer":"Eau"},"timestamp":"t","user":"u"}"""))
        assertNull(ProtocolCodec.decode("[1,2]"))
    }

    @Test fun toleratesUnknownFields() {
        assertEquals(Ready, ProtocolCodec.decode(
            """{"version":1,"kind":"ready","payload":{"extra":true},"timestamp":"t","user":"u","room":"x"}""")!!.message)
    }
}
