package com.enssat.kanaquiz.mgaillar_adely.business.battle

import com.enssat.kanaquiz.mgaillar_adely.business.quiz.Quiz
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.QuizSession

const val PLAYER_COUNT = 2

enum class BattleOutcome { PLAYER_1, PLAYER_2, DRAW }

/** Deux joueurs répondent, chacun à son rythme, aux mêmes questions. Rien n'est enregistré. */
data class BattleSession(val players: List<QuizSession>) {
    init {
        require(players.size == PLAYER_COUNT) { "Un battle se joue à $PLAYER_COUNT joueurs" }
        require(players.all { it.quiz == players.first().quiz }) { "Les joueurs doivent avoir le même quiz" }
    }

    val quiz: Quiz get() = players.first().quiz
    val complete: Boolean get() = players.all { it.complete }

    val outcome: BattleOutcome?
        get() {
            if (!complete) return null
            val (first, second) = players.map { it.score }
            return when {
                first > second -> BattleOutcome.PLAYER_1
                second > first -> BattleOutcome.PLAYER_2
                else -> BattleOutcome.DRAW
            }
        }

    fun answer(player: Int, choice: Int): BattleSession = update(player) { it.answer(choice) }

    fun advance(player: Int): BattleSession = update(player) { it.advance() }

    private fun update(player: Int, change: (QuizSession) -> QuizSession): BattleSession {
        if (player !in players.indices) return this
        return copy(players = players.mapIndexed { index, session -> if (index == player) change(session) else session })
    }

    companion object {
        fun start(quiz: Quiz) = BattleSession(List(PLAYER_COUNT) { QuizSession(quiz) })
    }
}
