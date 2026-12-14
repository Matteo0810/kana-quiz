package com.enssat.kanaquiz.mgaillar_adely.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.CharacterType
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.KANJI_GRADES
import com.enssat.kanaquiz.mgaillar_adely.business.stats.GradeCalculator
import com.enssat.kanaquiz.mgaillar_adely.business.stats.GradeProgress
import com.enssat.kanaquiz.mgaillar_adely.data.QuizResult
import com.enssat.kanaquiz.mgaillar_adely.ui.components.*

@Composable
fun HomeScreen(results: List<QuizResult>, onQuiz: () -> Unit, onBattle: () -> Unit, onRemoteBattle: () -> Unit, onLearn: () -> Unit, onProgress: (CharacterType) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text("Prochain arrêt :\nle japonais.", style = MaterialTheme.typography.headlineLarge)
        NetworkMap(results, onProgress)
        RailButton(onQuiz, Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
            Text("Lancer un quiz", style = MaterialTheme.typography.titleLarge)
        }
        SectionCardFlush {
            Destination(Icons.AutoMirrored.Filled.MenuBook, "Apprendre les caractères", onLearn)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Destination(Icons.Filled.Group, "Battle à deux joueurs", onBattle)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Destination(Icons.Filled.Public, "Battle en ligne", onRemoteBattle)
        }
    }
}

/** Même avancement que la position du train. Arrondi vers le bas : 100 % voudrait dire que le grade est validé. */
private fun GradeProgress.advancementLabel(): String {
    val next = nextGrade ?: return "Grade $validatedGrade · terminus, tout est validé"
    val percent = ((grade - validatedGrade) / (next - validatedGrade) * 100 + 1e-6).toInt()
    return "Grade $validatedGrade · $percent % vers le grade $next"
}

/** Plan du réseau : une ligne par type de caractères, une station par grade. */
@Composable
private fun NetworkMap(results: List<QuizResult>, onProgress: (CharacterType) -> Unit) {
    SectionCardFlush {
        CharacterType.entries.forEach { type ->
            val progress = remember(results, type) { GradeCalculator.calculate(results, type) }
            Column(
                Modifier.fillMaxWidth().clickable(onClickLabel = "Voir la progression") { onProgress(type) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LineBadge(type, type.lineColor())
                    Column(Modifier.weight(1f)) {
                        Text(type.label(), style = MaterialTheme.typography.titleMedium)
                        Text(progress.advancementLabel(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LineMap(type.lineColor(), stations = if (type == CharacterType.KANJI) KANJI_GRADES.size else 1, position = progress.grade)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        Text("${results.size} quiz terminé${if (results.size == 1) "" else "s"}", Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SectionCardFlush(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) { Column(content = content) }
}

@Composable
private fun Destination(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
