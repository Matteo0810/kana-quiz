package com.enssat.kanaquiz.mgaillar_adely

import com.enssat.kanaquiz.mgaillar_adely.business.quiz.CharacterType
import com.enssat.kanaquiz.mgaillar_adely.ui.learning.LearningCharacter
import com.enssat.kanaquiz.mgaillar_adely.ui.learning.LearningUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LearningUiStateTest {
    private fun character(char: String, type: CharacterType) = LearningCharacter(char, "", "", type)

    private val state = LearningUiState(characters = listOf(
        character("あ", CharacterType.HIRAGANA), character("い", CharacterType.HIRAGANA), character("う", CharacterType.HIRAGANA),
        character("ア", CharacterType.KATAKANA), character("イ", CharacterType.KATAKANA),
    ))

    @Test fun middleCharacterHasBothNeighbors() {
        val middle = state.copy(currentIndex = 1)
        assertEquals("あ", middle.previousNeighbor?.character)
        assertEquals("う", middle.nextNeighbor?.character)
    }

    @Test fun neighborsStopAtBothEndsOfTheLine() {
        assertNull(state.previousNeighbor)
        // « ア » suit « う » dans la liste complète, mais c'est une autre ligne.
        assertNull(state.copy(currentIndex = 2).nextNeighbor)
    }

    @Test fun neighborsFollowTheSelectedLine() {
        val katakana = state.copy(selectedType = CharacterType.KATAKANA)
        assertNull(katakana.previousNeighbor)
        assertEquals("イ", katakana.nextNeighbor?.character)
    }
}
