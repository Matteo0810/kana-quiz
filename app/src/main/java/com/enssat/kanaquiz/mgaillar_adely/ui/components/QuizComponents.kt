package com.enssat.kanaquiz.mgaillar_adely.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.*
import com.enssat.kanaquiz.mgaillar_adely.ui.theme.*
import java.util.Locale

fun CharacterType.label() = when (this) {
    CharacterType.HIRAGANA -> "Hiragana"
    CharacterType.KATAKANA -> "Katakana"
    CharacterType.KANJI -> "Kanji"
}

fun QuestionType.label() = when (this) {
    QuestionType.CHARACTER_TO_ROMAJI -> "Caractère → romaji"
    QuestionType.ROMAJI_TO_CHARACTER -> "Romaji → caractère"
    QuestionType.CHARACTER_TO_MEANING -> "Caractère → sens"
    QuestionType.MEANING_TO_CHARACTER -> "Sens → caractère"
    QuestionType.CHARACTER_TO_READING -> "Caractère → lecture"
    QuestionType.READING_TO_CHARACTER -> "Lecture → caractère"
}

fun Double.gradeLabel(): String = String.format(Locale.FRANCE, "%.2f", this)

/** Note sur 10 avec une décimale, « – » s'il n'y a pas encore de note. */
fun Double?.noteLabel(): String = this?.let { String.format(Locale.FRANCE, "%.1f", it) } ?: "–"

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterTypeSelector(selected: CharacterType, onSelect: (CharacterType) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CharacterType.entries.forEach { type ->
            FilterChip(selected == type, { onSelect(type) }, label = { Text(type.label()) })
        }
    }
}

@Composable
fun SettingSwitch(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onChange, modifier = Modifier.semantics { contentDescription = title })
    }
}

@Composable
fun AnswerIndicators(session: QuizSession) = AnswerIndicators(
    session.quiz.questions.mapIndexed { index, question -> session.answers.getOrNull(index)?.let { it == question.correctIndex } },
    current = session.index,
)

/**
 * Un arrêt par question, reliés par la voie : `true` juste, `false` fausse, `null` pas encore jouée.
 * [current] est entouré.
 */
@Composable
fun AnswerIndicators(results: List<Boolean?>, modifier: Modifier = Modifier, current: Int? = null) {
    val track = MaterialTheme.colorScheme.outlineVariant
    Row(modifier.fillMaxWidth()) {
        results.forEachIndexed { index, correct ->
            val label = when (correct) { null -> "En attente"; true -> "Correcte"; false -> "Incorrecte" }
            Box(
                Modifier.weight(1f).height(32.dp)
                    .semantics { contentDescription = "Question ${index + 1} : $label" }
                    .drawBehind {
                        val start = if (index == 0) size.width / 2 else 0f
                        val end = if (index == results.lastIndex) size.width / 2 else size.width
                        drawLine(track, Offset(start, size.height / 2), Offset(end, size.height / 2), 4.dp.toPx())
                    },
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    Modifier.size(28.dp), shape = CircleShape,
                    color = when (correct) { null -> MaterialTheme.colorScheme.surfaceContainer
                        true -> LocalRailColors.current.correctContainer
                        false -> MaterialTheme.colorScheme.errorContainer },
                    contentColor = when (correct) { null -> MaterialTheme.colorScheme.onSurfaceVariant
                        true -> LocalRailColors.current.onCorrectContainer
                        false -> MaterialTheme.colorScheme.onErrorContainer },
                    border = if (index == current) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else BorderStroke(2.dp, track),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(when (correct) { null -> "${index + 1}"; true -> "✓"; false -> "×" },
                            // Taille en dp : le cercle est fixe, le texte ne doit pas grandir avec la police système.
                            fontSize = with(LocalDensity.current) { (if (correct == false) 22.dp else 12.dp).toSp() },
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun AnswerButton(session: QuizSession, index: Int, onAnswer: (Int) -> Unit, modifier: Modifier = Modifier) {
    val selected = session.answers.getOrNull(session.index) == index
    val correct = session.answered && index == session.question.correctIndex
    val wrong = selected && !correct
    val color = when { correct -> LocalRailColors.current.correctContainer
        wrong -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceContainer }
    OutlinedButton(
        onClick = { onAnswer(index) }, enabled = !session.answered,
        modifier = modifier.heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.outlinedButtonColors(containerColor = color, contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = color, disabledContentColor = MaterialTheme.colorScheme.onSurface)
    ) { Text(session.question.choices[index] + if (correct) "  ✓" else if (wrong) "  ×" else "", style = MaterialTheme.typography.titleMedium.japanese()) }
}
