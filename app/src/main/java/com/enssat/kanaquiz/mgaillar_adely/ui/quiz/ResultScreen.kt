package com.enssat.kanaquiz.mgaillar_adely.ui.quiz

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.QuizSession
import com.enssat.kanaquiz.mgaillar_adely.business.stats.GradeCalculator
import com.enssat.kanaquiz.mgaillar_adely.data.QuizResult
import com.enssat.kanaquiz.mgaillar_adely.ui.components.*
import com.enssat.kanaquiz.mgaillar_adely.ui.theme.SignInk
import com.enssat.kanaquiz.mgaillar_adely.ui.theme.SignInkMuted

@Composable
fun ResultScreen(state: QuizUiState, results: List<QuizResult>, onReplay: () -> Unit, onHome: () -> Unit, onProgress: () -> Unit) {
    val session = state.session ?: return
    val type = session.quiz.params.characterType
    val grade = GradeCalculator.calculate(results, type)
    // Le ticket sort de la machine une seule fois, pas après une rotation de l'écran.
    var printed by rememberSaveable(session.id) { mutableStateOf(false) }
    val entrance = remember(session.id) { Animatable(if (printed) 1f else 0f) }
    LaunchedEffect(session.id) {
        printed = true
        entrance.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow))
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Quiz terminé !", style = MaterialTheme.typography.headlineLarge)
        Ticket(
            color = type.signColor,
            modifier = Modifier.graphicsLayer {
                translationY = (entrance.value - 1f) * 80.dp.toPx()
                alpha = entrance.value.coerceIn(0f, 1f)
            },
            header = {
                Text("Ligne ${type.lineCode} · ${type.label()}", style = MaterialTheme.typography.titleMedium)
                Text("${session.score} / ${session.quiz.questions.size}", style = MaterialTheme.typography.displayLarge)
                Text(if (session.score >= 8) "Bien joué, continue comme ça." else "Chaque essai te fait avancer.")
            },
            stub = {
                PunchedAnswers(session)
                Text("Un trou par bonne réponse", color = SignInkMuted, style = MaterialTheme.typography.bodySmall)
                Text("Grade ${grade.validatedGrade}", style = MaterialTheme.typography.titleLarge)
                Text("Note au grade ${grade.noteLevel} : ${grade.note.noteLabel()} / 10")
                if (state.saved) Text("Résultat enregistré", color = type.signColor, style = MaterialTheme.typography.labelLarge)
            },
        )
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        RailButton(onReplay, enabled = !state.loading, modifier = Modifier.fillMaxWidth()) { Text(if (state.loading) "Préparation…" else "Rejouer") }
        RailOutlinedButton(onProgress, enabled = !state.loading, modifier = Modifier.fillMaxWidth()) { Text("Voir ma progression") }
        TextButton(onHome, enabled = !state.loading) { Text("Revenir à l’accueil") }
    }
}

/** Dix cases : percées (pleines) si la réponse est juste, numérotées sinon. */
@Composable
private fun PunchedAnswers(session: QuizSession) {
    val description = "${session.score} bonnes réponses sur ${session.quiz.questions.size}"
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }, horizontalArrangement = Arrangement.SpaceBetween) {
        session.quiz.questions.forEachIndexed { index, question ->
            val correct = session.answers.getOrNull(index) == question.correctIndex
            Box(Modifier.size(22.dp).then(
                if (correct) Modifier.background(SignInk, CircleShape)
                else Modifier.border(1.5.dp, SignInkMuted, CircleShape)
            ), contentAlignment = Alignment.Center) {
                if (!correct) Text("${index + 1}", color = SignInkMuted, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
