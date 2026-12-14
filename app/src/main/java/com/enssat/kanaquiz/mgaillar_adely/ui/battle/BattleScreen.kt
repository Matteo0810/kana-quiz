package com.enssat.kanaquiz.mgaillar_adely.ui.battle

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.enssat.kanaquiz.mgaillar_adely.business.battle.*
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.QuizSession
import com.enssat.kanaquiz.mgaillar_adely.ui.components.*
import com.enssat.kanaquiz.mgaillar_adely.ui.theme.japanese

fun playerName(player: Int) = "Joueur ${player + 1}"

/** Joueur 1 en bas, joueur 2 en haut, interface retournée de 180° pour lui faire face. */
@Composable
fun BattleScreen(battle: BattleSession, onAnswer: (player: Int, choice: Int) -> Unit, onNext: (player: Int) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        PlayerPanel(1, battle.players[1], onAnswer, onNext, Modifier.weight(1f).rotate(180f).testTag("battle-player-2"))
        HorizontalDivider(thickness = 4.dp, color = MaterialTheme.colorScheme.primary)
        PlayerPanel(0, battle.players[0], onAnswer, onNext, Modifier.weight(1f).testTag("battle-player-1"))
    }
}

@Composable
private fun PlayerPanel(player: Int, session: QuizSession, onAnswer: (Int, Int) -> Unit, onNext: (Int) -> Unit, modifier: Modifier) {
    val question = session.question
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(playerName(player), style = MaterialTheme.typography.titleMedium)
            Text("Question ${session.index + 1} / ${session.quiz.questions.size}")
        }
        AnswerIndicators(session)
        Text(question.prompt, Modifier.fillMaxWidth(), fontSize = if (question.prompt.length <= 3) 48.sp else 24.sp, textAlign = TextAlign.Center,
            lineHeight = 1.2.em, style = LocalTextStyle.current.japanese())
        question.help?.let { Text("Indice : $it", Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
        question.choices.indices.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { index ->
                    AnswerButton(session, index, { onAnswer(player, it) }, Modifier.weight(1f).testTag("p${player + 1}-answer-$index"))
                }
            }
        }
        when {
            session.complete -> Text("Terminé ! En attente de l’adversaire…", Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            session.answered -> RailButton({ onNext(player) }, Modifier.fillMaxWidth().testTag("p${player + 1}-next")) { Text("Question suivante") }
        }
    }
}

@Composable
fun BattleResultScreen(battle: BattleSession, loading: Boolean, onReplay: () -> Unit, onHome: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(when (battle.outcome) {
            BattleOutcome.PLAYER_1 -> "${playerName(0)} gagne !"
            BattleOutcome.PLAYER_2 -> "${playerName(1)} gagne !"
            BattleOutcome.DRAW, null -> "Égalité !"
        }, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.testTag("battle-outcome"))
        SectionCard {
            battle.players.forEachIndexed { player, session ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(playerName(player), style = MaterialTheme.typography.titleLarge)
                    Text("${session.score} / ${session.quiz.questions.size}", style = MaterialTheme.typography.headlineMedium)
                }
            }
            Text("Les battles locaux ne comptent pas dans ta progression.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RailButton(onReplay, enabled = !loading, modifier = Modifier.fillMaxWidth()) { Text(if (loading) "Préparation…" else "Revanche") }
        TextButton(onHome, enabled = !loading) { Text("Revenir à l’accueil") }
    }
}
