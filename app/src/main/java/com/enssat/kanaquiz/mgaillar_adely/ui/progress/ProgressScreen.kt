package com.enssat.kanaquiz.mgaillar_adely.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.PathEffect
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.CharacterType
import com.enssat.kanaquiz.mgaillar_adely.business.stats.*
import com.enssat.kanaquiz.mgaillar_adely.data.QuizResult
import com.enssat.kanaquiz.mgaillar_adely.ui.components.*
import java.text.DateFormat
import java.util.Date

@Composable
fun ProgressScreen(results: List<QuizResult>, initialType: CharacterType = CharacterType.HIRAGANA) {
    var type by rememberSaveable(initialType) { mutableStateOf(initialType) }
    val progress = remember(results, type) { GradeCalculator.calculate(results, type) }
    val history = remember(results, type) { GradeCalculator.history(results, type) }
    val recent = remember(results, type) { results.filter { it.characterType == type }.sortedByDescending { it.timestamp }.take(10) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Text("Tes progrès", style = MaterialTheme.typography.headlineMedium)
        CharacterTypeSelector(type) { type = it }
        SectionCard {
            Text("Grade ${progress.validatedGrade}", style = MaterialTheme.typography.headlineLarge)
            Text("Note : ${progress.note.noteLabel()} / 10", style = MaterialTheme.typography.titleLarge)
            Text(when {
                progress.nextGrade == null -> "Tous les niveaux sont validés !"
                progress.noteQuizzes == 0 -> "Joue un quiz au grade ${progress.nextGrade} pour avoir une note."
                else -> "${progress.noteQuizzes} quiz au grade ${progress.nextGrade} · il faut ${PASSING_AVERAGE.toInt()}/10 de moyenne sur $MIN_QUIZZES quiz"
            }, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Meilleur grade : ${history.maxOfOrNull { it.validated } ?: 0}")
            ProgressChart(history)
        }
        Text("Comment ça marche ?", style = MaterialTheme.typography.titleMedium)
        Text("Les 20 derniers quiz de ce type comptent. Un niveau est validé avec au moins 3 quiz à ce niveau et 80 % de moyenne. Un quiz avec aide compte pour 80 % de son score. Le grade est le plus haut niveau validé. La note est ta moyenne sur 10 aux quiz du niveau suivant : à 8/10 sur au moins 3 quiz, tu passes au grade supérieur. Le grade peut baisser lorsque d’anciens quiz sortent de la fenêtre.", style = MaterialTheme.typography.bodySmall)
        if (recent.isNotEmpty()) {
            Text("Derniers quiz", style = MaterialTheme.typography.titleLarge)
            recent.forEach { result ->
                SectionCard {
                    Text("${result.score} / 10 · Grade ${result.quizGrade}", style = MaterialTheme.typography.titleMedium)
                    Text(result.questionType.label())
                    Text(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(result.timestamp)) + if (result.withHelp) " · Avec aide" else " · Sans aide", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun ProgressChart(points: List<GradePoint>, modifier: Modifier = Modifier) {
    if (points.isEmpty()) {
        Text("Ta courbe apparaîtra après ton premier quiz.", modifier = modifier.testTag("progress-empty"))
        return
    }
    val lineColor = MaterialTheme.colorScheme.primary
    val scoreColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val passColor = MaterialTheme.colorScheme.secondary
    val last = points.last()
    val description = "Progression : ${points.size} quiz, grade ${last.validated}, note ${last.note.noteLabel()} / 10"
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("— Note", style = MaterialTheme.typography.labelSmall, color = lineColor)
            Text("● Score du quiz", style = MaterialTheme.typography.labelSmall, color = scoreColor)
            Text("┆ Grade validé", style = MaterialTheme.typography.labelSmall, color = passColor)
        }
        Text("Sur 10 · pointillés : seuil de ${PASSING_AVERAGE.toInt()}/10", style = MaterialTheme.typography.labelSmall)
        Canvas(Modifier.fillMaxWidth().height(180.dp).testTag("progress-chart").semantics { contentDescription = description }) {
            val inset = 8.dp.toPx()
            val width = (size.width - 2 * inset).coerceAtLeast(1f)
            val height = (size.height - 2 * inset).coerceAtLeast(1f)
            for (step in 0..4) {
                val y = inset + height * step / 4f
                drawLine(gridColor, Offset(inset, y), Offset(inset + width, y), 1.dp.toPx())
            }
            drawLine(gridColor, Offset(inset, inset), Offset(inset, inset + height), 1.dp.toPx())
            fun x(index: Int) = inset + if (points.size == 1) width / 2 else width * index / (points.size - 1)
            fun y(fraction: Double) = inset + height * (1f - fraction.toFloat().coerceIn(0f, 1f))
            val threshold = y(PASSING_AVERAGE / 10)
            drawLine(passColor, Offset(inset, threshold), Offset(inset + width, threshold), 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())))
            // Trait vertical à chaque quiz qui fait changer le grade validé.
            points.forEachIndexed { index, point ->
                val before = if (index == 0) 0 else points[index - 1].validated
                if (point.validated != before) drawLine(passColor, Offset(x(index), inset), Offset(x(index), inset + height), 2.dp.toPx())
            }
            points.forEachIndexed { index, point ->
                point.score?.let { drawCircle(scoreColor, 4.dp.toPx(), Offset(x(index), y(it / 10.0))) }
            }
            // La note repart de zéro quand on change de niveau : on coupe la ligne à chaque passage de grade.
            val path = Path()
            var previous: GradePoint? = null
            points.forEachIndexed { index, point ->
                val note = point.note
                if (note == null) { previous = null; return@forEachIndexed }
                val position = Offset(x(index), y(note / 10))
                if (previous == null || previous!!.validated != point.validated) path.moveTo(position.x, position.y)
                else path.lineTo(position.x, position.y)
                drawCircle(lineColor, 3.dp.toPx(), position)
                previous = point
            }
            drawPath(path, lineColor, style = Stroke(3.dp.toPx()))
            last.note?.let { drawCircle(lineColor, 6.dp.toPx(), Offset(x(points.lastIndex), y(it / 10))) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Quiz 1", style = MaterialTheme.typography.labelSmall)
            Text("Quiz ${points.size}", style = MaterialTheme.typography.labelSmall)
        }
    }
}
