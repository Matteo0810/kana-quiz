package com.enssat.kanaquiz.mgaillar_adely.ui.remote

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.KANJI_GRADES
import com.enssat.kanaquiz.mgaillar_adely.business.remote.*
import com.enssat.kanaquiz.mgaillar_adely.ui.components.*
import com.enssat.kanaquiz.mgaillar_adely.ui.theme.LocalRailColors
import com.enssat.kanaquiz.mgaillar_adely.ui.theme.japanese

@Composable
fun RemoteBattleScreen(onExit: () -> Unit, model: RemoteBattleViewModel = viewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { model.connect() }
    // Quitter l'écran (bouton retour compris) envoie `leave` et ferme la connexion.
    DisposableEffect(Unit) { onDispose { model.close() } }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        when (state.step) {
            RemoteStep.CONNECTING -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                Text("Connexion au serveur…")
            }
            RemoteStep.CONNECTION_FAILED -> {
                Text("Battle en ligne", style = MaterialTheme.typography.headlineMedium)
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                RailButton(model::connect, Modifier.fillMaxWidth()) { Text("Réessayer") }
            }
            RemoteStep.MENU -> RemoteMenu(state, model)
            RemoteStep.IN_GAME -> state.game?.let { RemoteGameContent(it, state, model::pick, onExit) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.RemoteMenu(state: RemoteUiState, model: RemoteBattleViewModel) {
    Text("Battle en ligne", style = MaterialTheme.typography.headlineMedium)
    Text("Affronte un joueur sur un autre téléphone, même avec une autre application compatible.",
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    OutlinedTextField(state.userName, model::setUserName, Modifier.fillMaxWidth(), label = { Text("Ton pseudo") }, singleLine = true)
    SectionCard {
        Text("Ton niveau (grade des kanji)", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KANJI_GRADES.forEach { grade -> FilterChip(state.grade == grade, { model.setGrade(grade) }, label = { Text("$grade") }) }
        }
    }
    SectionCard {
        Text("Créer une room", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(state.roomName, model::setRoomName, Modifier.fillMaxWidth(), label = { Text("Nom de la room") }, singleLine = true)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            REMOTE_QUESTION_TYPES.forEach { type ->
                FilterChip(state.questionType == type, { model.setQuestionType(type) }, label = { Text(type.label()) })
            }
        }
        RailButton(model::host, enabled = !state.busy && state.userName.isNotBlank() && state.roomName.isNotBlank(),
            modifier = Modifier.fillMaxWidth()) { Text("Créer et attendre un adversaire") }
    }
    SectionCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Rejoindre une room", style = MaterialTheme.typography.titleLarge)
            TextButton(model::refreshRooms) { Text("Actualiser") }
        }
        if (state.rooms.isEmpty()) Text("Aucune room disponible.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        state.rooms.forEach { room ->
            RailOutlinedButton({ model.join(room) }, enabled = !state.busy && state.userName.isNotBlank(),
                modifier = Modifier.fillMaxWidth()) { Text(room) }
        }
    }
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}

@Composable
private fun ColumnScope.RemoteGameContent(game: RemoteView, state: RemoteUiState, onPick: (String) -> Unit, onExit: () -> Unit) {
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    when (game.phase) {
        RemotePhase.LOBBY -> {
            Text("Room « ${state.room} »", style = MaterialTheme.typography.headlineMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                Text(when {
                    game.role == RemoteRole.HOST && game.opponent == null -> "En attente d’un adversaire…"
                    game.role == RemoteRole.HOST -> "${game.opponent} a rejoint, la partie va commencer…"
                    else -> "Connexion à l’hôte…"
                })
            }
            RailOutlinedButton(onExit, Modifier.fillMaxWidth()) { Text("Quitter") }
        }
        RemotePhase.PLAYING -> RemoteQuestionPanel(game, onPick)
        RemotePhase.FINISHED, RemotePhase.OPPONENT_LEFT, RemotePhase.CONNECTION_LOST -> {
            Text(when (game.outcome) {
                RemoteOutcome.WIN -> "Tu gagnes !"
                RemoteOutcome.LOSE -> "Tu perds…"
                RemoteOutcome.DRAW -> "Égalité !"
                null -> "Partie annulée"
            }, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.testTag("remote-outcome"))
            when {
                game.phase == RemotePhase.CONNECTION_LOST -> Text("Connexion au serveur perdue.")
                game.opponentTimedOut -> Text("L’adversaire ne répond plus.")
                game.phase == RemotePhase.OPPONENT_LEFT -> Text("L’adversaire a quitté la partie.")
            }
            SectionCard {
                ScoreRow("Toi", game.myScore, game.amount)
                ScoreRow(game.opponent ?: "Adversaire", game.opponentScore, game.amount)
                ResultRows(game)
                Text(when {
                    game.phase != RemotePhase.FINISHED -> "Partie interrompue : elle ne compte pas dans ta progression."
                    state.resultSaved == true -> "Résultat enregistré dans ta progression."
                    state.resultSaved == false -> "Enregistrement du résultat impossible."
                    else -> "Enregistrement…"
                }, color = if (state.resultSaved == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            RailButton(onExit, Modifier.fillMaxWidth()) { Text("Revenir à l’accueil") }
        }
    }
}

/** Pastilles juste/faux de chaque question, pour les deux joueurs. */
@Composable
private fun ResultRows(game: RemoteView) {
    if (game.myResults.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Toi", style = MaterialTheme.typography.labelLarge)
        AnswerIndicators(game.myResults, Modifier.testTag("remote-my-results"))
        Text(game.opponent ?: "Adversaire", style = MaterialTheme.typography.labelLarge)
        AnswerIndicators(game.opponentResults, Modifier.testTag("remote-opponent-results"))
    }
}

@Composable
private fun ScoreRow(name: String, score: Int, amount: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = MaterialTheme.typography.titleLarge)
        Text("$score / $amount", style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
private fun RemoteQuestionPanel(game: RemoteView, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Question ${game.questionNumber + 1} / ${game.amount}", style = MaterialTheme.typography.titleLarge)
        Text("Toi ${game.myScore} – ${game.opponentScore} ${game.opponent ?: "Adversaire"}")
    }
    ResultRows(game)
    val question = game.question
    if (question == null) {
        Text("La partie commence…")
        return
    }
    SectionCard {
        Text(if (question.kind == QUESTION_KIND_WORD) "Sens → kanji" else "Kanji → sens", color = MaterialTheme.colorScheme.primary)
        Text(question.enonce, Modifier.fillMaxWidth(), fontSize = if (question.enonce.length <= 3) 72.sp else 32.sp, textAlign = TextAlign.Center,
            lineHeight = 1.2.em, style = LocalTextStyle.current.japanese())
    }
    question.answers.forEachIndexed { index, answer ->
        val isCorrect = game.correct == answer
        val isWrong = game.picked == answer && game.correct != null && !isCorrect
        val color = when {
            isCorrect -> LocalRailColors.current.correctContainer
            isWrong -> MaterialTheme.colorScheme.errorContainer
            game.picked == answer -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainer
        }
        OutlinedButton(
            onClick = { onPick(answer) }, enabled = game.picked == null && game.correct == null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("remote-answer-$index"),
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.outlinedButtonColors(containerColor = color, contentColor = MaterialTheme.colorScheme.onSurface,
                disabledContainerColor = color, disabledContentColor = MaterialTheme.colorScheme.onSurface),
        ) { Text(answer + if (isCorrect) "  ✓" else if (isWrong) "  ×" else "", style = MaterialTheme.typography.titleMedium.japanese()) }
    }
    Text(when {
        game.correct != null -> if (game.picked == game.correct) "Bonne réponse !" else "Bonne réponse : ${game.correct}"
        game.picked != null -> "En attente de l’adversaire…"
        else -> ""
    }, style = MaterialTheme.typography.titleMedium)
}
