package com.enssat.kanaquiz.mgaillar_adely.business.stats

import com.enssat.kanaquiz.mgaillar_adely.business.quiz.*
import com.enssat.kanaquiz.mgaillar_adely.data.QuizResult
import kotlin.math.min

private const val WINDOW_SIZE = 20
const val MIN_QUIZZES = 3
const val PASSING_AVERAGE = 8.0
private const val HELP_WEIGHT = 0.8
private const val EPSILON = 1e-9

/**
 * Un point de la courbe, après un quiz : [score] est le score brut du quiz (sur 10),
 * [validated] le grade validé et [note] la note au niveau en cours à ce moment-là.
 */
data class GradePoint(val resultId: String, val timestamp: Long, val grade: Double, val score: Int? = null,
    val validated: Int = 0, val note: Double? = null)

/**
 * [grade] garde les décimales (avancement vers le niveau suivant) pour les calculs.
 * L'affichage utilise [validatedGrade] et [note] : la moyenne sur 10 des quiz du niveau en cours
 * ([noteLevel], le niveau à valider, ou le dernier si tout est validé), null sans quiz à ce niveau.
 */
data class GradeProgress(val grade: Double, val validatedGrade: Int, val nextGrade: Int?,
    val note: Double? = null, val noteLevel: Int = 1, val noteQuizzes: Int = 0)

object GradeCalculator {
    fun calculate(results: List<QuizResult>, type: CharacterType): GradeProgress {
        val levels = if (type == CharacterType.KANJI) KANJI_GRADES else listOf(1)
        val window = ordered(results.filter { it.characterType == type }).takeLast(WINDOW_SIZE)
        val quizzesByLevel = window.groupBy { it.quizGrade }

        val validated = levels.lastOrNull { level ->
            val quizzes = quizzesByLevel[level].orEmpty()
            quizzes.size >= MIN_QUIZZES && average(quizzes) >= PASSING_AVERAGE - EPSILON
        } ?: 0
        val next = levels.firstOrNull { it > validated }

        val progress = next?.let { (it - validated) * fractionTowards(quizzesByLevel[it].orEmpty()) } ?: 0.0
        val noteLevel = next ?: validated
        val noteQuizzes = quizzesByLevel[noteLevel].orEmpty()
        val note = if (noteQuizzes.isEmpty()) null else average(noteQuizzes)
        return GradeProgress(validated + progress, validated, next, note, noteLevel, noteQuizzes.size)
    }

    fun history(results: List<QuizResult>, type: CharacterType): List<GradePoint> {
        val sorted = ordered(results.filter { it.characterType == type })
        return sorted.mapIndexed { index, result ->
            val window = sorted.subList((index - WINDOW_SIZE + 1).coerceAtLeast(0), index + 1)
            val progress = calculate(window, type)
            GradePoint(result.id, result.timestamp, progress.grade, result.score, progress.validatedGrade, progress.note)
        }
    }

    /**
     * Avancement vers le niveau : la moyenne rapportée au seuil, plafonnée par le nombre de quiz joués.
     * Un mauvais quiz fait donc baisser l'avancement, et il faut 3 quiz pour l'atteindre en entier.
     */
    private fun fractionTowards(quizzes: List<QuizResult>): Double {
        if (quizzes.isEmpty()) return 0.0
        return min(average(quizzes) / PASSING_AVERAGE, min(quizzes.size.toDouble() / MIN_QUIZZES, 1.0))
    }

    private fun average(quizzes: List<QuizResult>): Double =
        quizzes.map { if (it.withHelp) it.score * HELP_WEIGHT else it.score.toDouble() }.average()

    private fun ordered(results: List<QuizResult>) = results.sortedWith(
        compareBy<QuizResult> { it.timestamp }.thenBy { it.id }
    )
}
