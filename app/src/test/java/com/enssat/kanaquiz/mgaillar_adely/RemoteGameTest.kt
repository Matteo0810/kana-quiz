package com.enssat.kanaquiz.mgaillar_adely

import com.enssat.kanaquiz.mgaillar_adely.business.quiz.*
import com.enssat.kanaquiz.mgaillar_adely.business.remote.*
import org.junit.Assert.*
import org.junit.Test

class RemoteGameTest {
    private val quiz = Quiz(
        QuizParams(CharacterType.KANJI, QuestionType.CHARACTER_TO_MEANING),
        List(3) { QuizQuestion("水", listOf("water", "fire", "tree", "mountain"), 0) },
    )

    private fun startedHost(): Pair<HostGame, List<ProtocolMessage>> {
        val host = HostGame("alice", 2, quiz)
        assertEquals(listOf(JoinAck("alice", 2)), host.onMessage(Join("bob", 1)))
        return host to host.onMessage(Ready)
    }

    @Test fun hostHandshakeStartsTheGame() {
        val (host, sent) = startedHost()
        assertEquals(StartGame(3, 2), sent[0])
        assertEquals(SendQuestion(RemoteQuestion(QUESTION_KIND_KANJI, listOf("water", "fire", "tree", "mountain"), "水"), 0), sent[1])
        assertEquals(RemotePhase.PLAYING, host.view.phase)
        assertEquals("bob", host.view.opponent)
    }

    @Test fun hostIgnoresReadyBeforeJoinAndEchoesOfItsOwnMessages() {
        val host = HostGame("alice", 1, quiz)
        assertTrue(host.onMessage(Ready).isEmpty())
        assertTrue(host.onMessage(JoinAck("alice", 1)).isEmpty())
        assertTrue(host.onMessage(StartGame(3, 1)).isEmpty())
        assertEquals(RemotePhase.LOBBY, host.view.phase)
    }

    @Test fun meaningToCharacterIsSentAsWord() {
        val host = HostGame("a", 1, quiz.copy(params = quiz.params.copy(questionType = QuestionType.MEANING_TO_CHARACTER)))
        host.onMessage(Join("b", 1))
        assertEquals(QUESTION_KIND_WORD, (host.onMessage(Ready)[1] as SendQuestion).question.kind)
    }

    @Test fun questionClosesOnlyWhenBothAnswered() {
        val (host, _) = startedHost()
        assertTrue(host.pick("fire").isEmpty())
        assertFalse(host.awaitingNext)
        assertEquals(listOf(EndQuestion(0, "water", 0, 1)), host.onMessage(SubmitAnswer(0, "water")))
        assertTrue(host.awaitingNext)
        assertEquals("water", host.view.correct)
    }

    @Test fun bothPlayersCanScoreOnTheSameQuestion() {
        val (host, _) = startedHost()
        host.onMessage(SubmitAnswer(0, "water"))
        assertEquals(listOf(EndQuestion(0, "water", 1, 1)), host.pick("water"))
    }

    @Test fun onlyTheFirstAnswerCountsAndLateOrWrongNumbersAreIgnored() {
        val (host, _) = startedHost()
        assertTrue(host.onMessage(SubmitAnswer(1, "water")).isEmpty())
        assertTrue(host.onMessage(SubmitAnswer(0, "fire")).isEmpty())
        assertTrue(host.onMessage(SubmitAnswer(0, "water")).isEmpty())
        assertEquals(listOf(EndQuestion(0, "water", 1, 0)), host.pick("water"))
        assertTrue(host.pick("fire").isEmpty())
        host.next()
        assertTrue(host.onMessage(SubmitAnswer(0, "water")).isEmpty())
        assertEquals(0, host.view.opponentScore)
    }

    @Test fun hostCannotPickOutsideTheChoices() {
        val (host, _) = startedHost()
        assertTrue(host.pick("cat").isEmpty())
        assertNull(host.view.picked)
    }

    @Test fun nextSendsQuestionsThenEndGame() {
        val (host, _) = startedHost()
        assertTrue(host.next().isEmpty())
        repeat(3) { number ->
            host.pick("water")
            host.onMessage(SubmitAnswer(number, if (number == 0) "water" else "fire"))
            val sent = host.next()
            if (number < 2) assertEquals(number + 1, (sent.single() as SendQuestion).questionNumber)
            else assertEquals(listOf(EndGame("alice", 3, 1)), sent)
        }
        assertEquals(RemotePhase.FINISHED, host.view.phase)
        assertEquals(RemoteOutcome.WIN, host.view.outcome)
        assertTrue(host.leave().isEmpty())
    }

    @Test fun tieIsSentAsDraw() {
        val (host, _) = startedHost()
        var last = emptyList<ProtocolMessage>()
        repeat(3) { number -> host.pick("water"); host.onMessage(SubmitAnswer(number, "water")); last = host.next() }
        assertEquals(listOf(EndGame(DRAW_WINNER, 3, 3)), last)
        assertEquals(RemoteOutcome.DRAW, host.view.outcome)
    }

    @Test fun opponentLeavingMidGameMakesHostWin() {
        val (host, _) = startedHost()
        host.onMessage(Leave)
        assertEquals(RemotePhase.OPPONENT_LEFT, host.view.phase)
        assertEquals(RemoteOutcome.WIN, host.view.outcome)
    }

    @Test fun opponentLeavingTheLobbyFreesTheSeat() {
        val host = HostGame("alice", 1, quiz)
        host.onMessage(Join("bob", 1))
        host.onMessage(Leave)
        assertNull(host.view.opponent)
        assertEquals(listOf(JoinAck("alice", 1)), host.onMessage(Join("carol", 1)))
    }

    @Test fun clientFollowsTheHost() {
        val client = ClientGame("bob", 1)
        assertEquals(listOf(Join("bob", 1)), client.hello())
        assertTrue(client.onMessage(Join("bob", 1)).isEmpty()) // écho ignoré
        assertEquals(listOf(Ready), client.onMessage(JoinAck("alice", 2)))
        client.onMessage(StartGame(3, 2))
        val question = RemoteQuestion(QUESTION_KIND_KANJI, listOf("water", "fire", "tree", "mountain"), "水")
        client.onMessage(SendQuestion(question, 0))
        assertEquals(question, client.view.question)
        assertEquals(listOf(SubmitAnswer(0, "fire")), client.pick("fire"))
        assertTrue(client.pick("water").isEmpty())
        assertNull(client.view.correct)
        client.onMessage(EndQuestion(0, "water", 1, 0))
        assertEquals("water", client.view.correct)
        assertEquals(0, client.view.myScore)
        assertEquals(1, client.view.opponentScore)
        client.onMessage(EndGame("alice", 3, 1))
        assertEquals(RemotePhase.FINISHED, client.view.phase)
        assertEquals(1, client.view.myScore)
        assertEquals(RemoteOutcome.LOSE, client.view.outcome)
    }

    @Test fun clientIgnoresStaleCorrections() {
        val client = ClientGame("bob", 1)
        client.onMessage(JoinAck("alice", 1))
        client.onMessage(StartGame(3, 1))
        client.onMessage(SendQuestion(RemoteQuestion("kanji", listOf("a", "b"), "水"), 1))
        client.onMessage(EndQuestion(0, "a", 1, 1))
        assertNull(client.view.correct)
        client.onMessage(SendQuestion(RemoteQuestion("kanji", listOf("c", "d"), "火"), 0))
        assertEquals(1, client.view.questionNumber)
    }

    /** Host et client reliés directement : chaque message est relayé à l'autre, écho compris. */
    @Test fun fullGameBetweenHostAndClient() {
        val host = HostGame("same", 1, quiz)
        val client = ClientGame("same", 1)
        fun relay(messages: List<ProtocolMessage>) {
            var pending = messages
            while (pending.isNotEmpty()) {
                pending = pending.flatMap { message ->
                    val wire = ProtocolCodec.decode(ProtocolCodec.encode(message, "same"))!!.message
                    host.onMessage(wire) + client.onMessage(wire)
                }
            }
        }
        relay(client.hello())
        assertEquals(RemotePhase.PLAYING, client.view.phase)
        repeat(3) { number ->
            relay(client.pick(if (number < 2) "water" else "tree"))
            relay(host.pick("water"))
            assertEquals("water", client.view.correct)
            relay(host.next())
        }
        assertEquals(RemotePhase.FINISHED, client.view.phase)
        assertEquals(3 to 2, host.view.myScore to host.view.opponentScore)
        assertEquals(2 to 3, client.view.myScore to client.view.opponentScore)
        assertEquals(RemoteOutcome.LOSE, client.view.outcome)
    }
}
