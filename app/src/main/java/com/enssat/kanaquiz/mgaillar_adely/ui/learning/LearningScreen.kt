
package com.enssat.kanaquiz.mgaillar_adely.ui.learning

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

import com.enssat.kanaquiz.mgaillar_adely.tts.JapaneseSpeechService
import com.enssat.kanaquiz.mgaillar_adely.ui.components.*

@Composable
fun LearningScreen(
    modifier: Modifier = Modifier,
    learningViewModel: LearningViewModel = viewModel()
) {
    val uiState by learningViewModel.uiState
        .collectAsStateWithLifecycle()

    val context = LocalContext.current

    val speechService = remember(context) {
        JapaneseSpeechService(context)
    }

    DisposableEffect(speechService) {
        onDispose {
            speechService.shutdown()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {

        CharacterTypeSelector(uiState.selectedType, learningViewModel::selectCategory)

        Text(
            text = if (uiState.totalCharacters == 0) {
                "0 / 0"
            } else {
                "${uiState.currentIndex + 1} / ${uiState.totalCharacters}"
            },
            style = MaterialTheme.typography.bodyMedium
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when {
                uiState.isLoading -> {
                    CircularProgressIndicator()
                }

                uiState.error != null -> {
                    Text(
                        text = uiState.error ?: "Erreur",
                        color = MaterialTheme.colorScheme.error
                    )
                }

                uiState.currentCharacter != null -> {
                    val current = uiState.currentCharacter!!

                    StationSign(
                        type = current.type,
                        title = current.character,
                        caption = current.category,
                        characterSize = 96.sp,
                        reading = current.pronunciation,
                        station = uiState.currentIndex + 1,
                        previous = uiState.previousNeighbor?.let {
                            Neighbor(it.character, it.pronunciation.substringBefore("、"), learningViewModel::previousCharacter)
                        },
                        next = uiState.nextNeighbor?.let {
                            Neighbor(it.character, it.pronunciation.substringBefore("、"), learningViewModel::nextCharacter)
                        }
                    ) {
                        if (!current.description.isNullOrBlank()) {
                            Text(current.description, textAlign = TextAlign.Center)
                        }
                        IconButton(onClick = { speechService.speak(current.character) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Prononcer le caractère"
                            )
                        }
                    }
                }

                else -> {
                    Text("Aucun caractère disponible")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            RailOutlinedButton(
                onClick = {
                    learningViewModel.previousCharacter()
                },
                enabled = uiState.hasPrevious && !uiState.isLoading,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Précédent"
                )
                Spacer(Modifier.width(8.dp))
                Text("Précédent")
            }

            RailButton(
                onClick = {
                    learningViewModel.nextCharacter()
                },
                enabled = uiState.hasNext && !uiState.isLoading,
                modifier = Modifier.weight(1f)
            ) {
                Text("Suivant")
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Suivant"
                )
            }
        }
    }
}
