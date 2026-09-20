package com.example.pw

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test

class SwimWorkoutFlowTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun workout_list_selects_workout_and_fab_opens_add_form() {
        composeTestRule.waitUntil(20000) {
            composeTestRule.onAllNodesWithTag("debug_login").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("debug_login").performClick()

        composeTestRule.waitUntil(20000) {
            composeTestRule.onAllNodesWithTag("nav_swim").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("nav_swim").performClick()

        composeTestRule.waitUntil(20000) {
            composeTestRule.onAllNodesWithTag("btn_swim_mode_workouts").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("btn_swim_mode_workouts").performClick()

        composeTestRule.onNodeWithTag("fab_add_swim").performClick()
        composeTestRule.onNodeWithText("Add Workout").assertIsDisplayed()

        composeTestRule.onNodeWithTag("input_workout_name").performTextInput("Tempo Ladder")
        composeTestRule.onNodeWithTag("btn_save_workout").performClick()

        composeTestRule.waitUntil(10000) {
            composeTestRule.onAllNodesWithTag("workout_card_Tempo Ladder").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("workout_card_Tempo Ladder").performClick()
        composeTestRule.onNodeWithText("Edit Workout").assertIsDisplayed()
    }
}
