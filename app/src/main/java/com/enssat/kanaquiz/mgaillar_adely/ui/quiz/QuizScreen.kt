package com.enssat.kanaquiz.mgaillar_adely.ui.quiz

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.enssat.kanaquiz.mgaillar_adely.ui.components.*
import com.enssat.kanaquiz.mgaillar_adely.ui.theme.japanese

@Composable
fun QuizScreen(state: QuizUiState, onAnswer: (Int) -> Unit, onNext: () -> Unit, onSpeak: () -> Unit) {
    val session = state.session ?: return
    val question = session.question
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text("Question ${session.index + 1} / ${session.quiz.questions.size}", style = MaterialTheme.typography.titleLarge)
        AnswerIndicators(session)
        StationSign(session.quiz.params.characterType, question.prompt, session.quiz.params.questionType.label(),
            characterSize = if (question.prompt.length <= 3) 72.sp else 32.sp) {
            question.help?.let { Text("Indice : $it", style = MaterialTheme.typography.bodyLarge.japanese(), textAlign = TextAlign.Center) }
            val speech = if (session.answered) question.speechAfterAnswer else question.speechBeforeAnswer
            if (speech != null) TextButton(onSpeak, colors = ButtonDefaults.textButtonColors(contentColor = session.quiz.params.characterType.signColor)) { Text("Écouter") }
        }
        question.choices.indices.forEach { index ->
            AnswerButton(session, index, onAnswer, Modifier.fillMaxWidth().testTag("answer-$index"))
        }
        if (session.answered) {
            Text(if (session.answers[session.index] == question.correctIndex) "Bonne réponse !" else "Bonne réponse : ${question.choices[question.correctIndex]}", style = MaterialTheme.typography.titleMedium.japanese())
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            RailButton(onNext, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.saving) "Enregistrement…" else if (session.complete) "Voir mon résultat" else "Question suivante")
            }
        }
    }
}
