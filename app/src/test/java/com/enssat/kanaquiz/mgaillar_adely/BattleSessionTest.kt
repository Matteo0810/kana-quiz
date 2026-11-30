package com.enssat.kanaquiz.mgaillar_adely

import com.enssat.kanaquiz.mgaillar_adely.business.battle.*
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.*
import org.junit.Assert.*
import org.junit.Test

class BattleSessionTest {
    private val quiz = Quiz(
        QuizParams(CharacterType.HIRAGANA, QuestionType.CHARACTER_TO_ROMAJI),
        List(QUESTION_COUNT) { QuizQuestion("あ", listOf("a", "i", "u", "e"), 0) }
    )

    private fun BattleSession.play(player: Int, correct: Int): BattleSession {
        var current = this
        repeat(QUESTION_COUNT) { index ->
            current = current.answer(player, if (index < correct) 0 else 1).advance(player)
        }
        return current
    }

    @Test fun bothPlayersGetTheSameQuestions() {
        val battle = BattleSession.start(quiz)
        assertEquals(battle.players[0].quiz, battle.players[1].quiz)
        assertNotEquals(battle.players[0].id, battle.players[1].id)
    }

    @Test fun playersProgressIndependently() {
        val battle = BattleSession.start(quiz).answer(0, 0).advance(0)
        assertEquals(1, battle.players[0].index)
        assertEquals(0, battle.players[1].index)
        assertFalse(battle.players[1].answered)
    }

    @Test fun invalidPlayerIsIgnored() {
        val battle = BattleSession.start(quiz)
        assertEquals(battle, battle.answer(2, 0))
        assertEquals(battle, battle.answer(-1, 0))
    }

    @Test fun noWinnerUntilBothFinished() {
        val battle = BattleSession.start(quiz).play(0, 10)
        assertFalse(battle.complete)
        assertNull(battle.outcome)
    }

    @Test fun mostCorrectAnswersWins() {
        assertEquals(BattleOutcome.PLAYER_1, BattleSession.start(quiz).play(0, 7).play(1, 5).outcome)
        assertEquals(BattleOutcome.PLAYER_2, BattleSession.start(quiz).play(0, 2).play(1, 9).outcome)
        assertEquals(BattleOutcome.DRAW, BattleSession.start(quiz).play(0, 6).play(1, 6).outcome)
    }

    @Test fun playersMustShareTheQuiz() {
        val other = quiz.copy(questions = quiz.questions.reversed().map { it.copy(prompt = "い") })
        assertThrows(IllegalArgumentException::class.java) {
            BattleSession(listOf(QuizSession(quiz), QuizSession(other)))
        }
    }
}
