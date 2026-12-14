package com.enssat.kanaquiz.mgaillar_adely.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.CharacterType
import com.enssat.kanaquiz.mgaillar_adely.ui.battle.*
import com.enssat.kanaquiz.mgaillar_adely.ui.components.lineColor
import com.enssat.kanaquiz.mgaillar_adely.ui.home.HomeScreen
import com.enssat.kanaquiz.mgaillar_adely.ui.learning.LearningScreen
import com.enssat.kanaquiz.mgaillar_adely.ui.progress.ProgressScreen
import com.enssat.kanaquiz.mgaillar_adely.ui.quiz.*
import com.enssat.kanaquiz.mgaillar_adely.ui.remote.RemoteBattleScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KanaQuizApp(model: QuizViewModel = viewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    val results by model.results.collectAsStateWithLifecycle()
    BackHandler(enabled = state.page != Page.HOME) { model.back() }
    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = { Text("KanaQuiz") }, navigationIcon = {
                    if (state.page != Page.HOME) {
                        IconButton(onClick = model::back, enabled = !state.loading && !state.saving) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                        }
                    }
                })
                // Les trois lignes du réseau, rappelées sur chaque écran.
                Row(Modifier.fillMaxWidth().height(4.dp)) {
                    CharacterType.entries.forEach { Box(Modifier.weight(1f).fillMaxHeight().background(it.lineColor())) }
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.historyError != null && state.page in listOf(Page.HOME, Page.PROGRESS)) {
                Text(state.historyError!!, color = MaterialTheme.colorScheme.error)
                TextButton(model::refreshHistory) { Text("Réessayer") }
            }
            Box(Modifier.weight(1f)) {
                when (state.page) {
                    Page.HOME -> HomeScreen(results, { model.navigate(Page.SETUP) }, { model.navigate(Page.BATTLE_SETUP) }, { model.navigate(Page.REMOTE) }, { model.navigate(Page.LEARNING) }, model::showProgress)
                    Page.LEARNING -> LearningScreen()
                    Page.SETUP -> QuizSetupScreen(state, model::setParams, model::start)
                    Page.QUIZ -> QuizScreen(state, model::answer, model::next, model::replaySpeech)
                    Page.RESULT -> ResultScreen(state, results, model::start, { model.navigate(Page.HOME) }, { model.showProgress(state.params.characterType) })
                    Page.PROGRESS -> ProgressScreen(results, state.progressType)
                    Page.BATTLE_SETUP -> QuizSetupScreen(state, model::setParams, model::startBattle, battle = true)
                    Page.BATTLE -> state.battle?.let { BattleScreen(it, model::battleAnswer, model::battleNext) }
                    Page.REMOTE -> RemoteBattleScreen(onExit = { model.navigate(Page.HOME) })
                    Page.BATTLE_RESULT -> state.battle?.let { BattleResultScreen(it, state.loading, model::startBattle) { model.navigate(Page.HOME) } }
                }
            }
        }
    }
    if (state.confirmExit) {
        AlertDialog(onDismissRequest = model::dismissExit,
            title = { Text(if (state.page == Page.BATTLE) "Quitter ce battle ?" else "Quitter ce quiz ?") },
            text = { Text(if (state.page == Page.BATTLE) "La partie en cours sera perdue." else "Ce quiz ne sera pas enregistré dans ta progression.") },
            confirmButton = { TextButton(model::abandon) { Text("Quitter le quiz") } },
            dismissButton = { TextButton(model::dismissExit) { Text("Continuer") } })
    }
}
