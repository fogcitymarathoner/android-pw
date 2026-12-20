package com.example.pw

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.auth.FirebaseAuth
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountAutocompleteUITest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        AppDatabase.setTestInstance(null)
    }

    private fun loginAsMockUser() {
        composeTestRule.activity.runOnUiThread { FirebaseAuth.getInstance().signOut() }
        composeTestRule.waitUntil(10000) {
            composeTestRule.onAllNodesWithTag("debug_login").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("debug_login").performClick()

        composeTestRule.waitUntil(10000) {
            composeTestRule.onAllNodesWithTag("fab_add").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun testSelectingSuggestionFillsAccountFieldWithoutSubmitting() {
        loginAsMockUser()

        // 1. Add a prior password entry with account "clseller@sfgeek.net"
        composeTestRule.onNodeWithTag("fab_add").performClick()
        composeTestRule.onNodeWithTag("input_vendor").performTextInput("SFGeek Site")
        composeTestRule.onNodeWithTag("input_account").performTextInput("clseller@sfgeek.net")
        composeTestRule.onNodeWithTag("input_password").performTextInput("secret123")
        composeTestRule.onNodeWithTag("dialog_save").performClick()

        composeTestRule.onNodeWithText("Add Password").assertDoesNotExist()

        // 2. Open Add Password dialog again to test autocomplete
        composeTestRule.onNodeWithTag("fab_add").performClick()
        composeTestRule.onNodeWithText("Add Password").assertIsDisplayed()

        // 3. Type prefix "cl" into account input field
        composeTestRule.onNodeWithTag("input_account").performTextInput("cl")

        // 4. Verify suggestion card appears
        composeTestRule.waitUntil(5000) {
            composeTestRule.onAllNodesWithTag("suggestion_clseller@sfgeek.net").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("suggestion_clseller@sfgeek.net").assertIsDisplayed()

        // 5. Select the suggestion
        composeTestRule.onNodeWithTag("suggestion_clseller@sfgeek.net").performClick()

        // 6. Assert account input field is filled with "clseller@sfgeek.net"
        assertAccountEquals("clseller@sfgeek.net")
        composeTestRule.onNodeWithTag("account_suggestions_card").assertDoesNotExist()

        // 7. Assert dialog is STILL open (record was NOT submitted or saved)
        composeTestRule.onNodeWithText("Add Password").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dialog_save").assertIsDisplayed()

        // Typing a prefix and pressing Done accepts the top-ranked full account name.
        composeTestRule.onNodeWithTag("input_account").performTextClearance()
        composeTestRule.onNodeWithTag("input_account").performTextInput("cl")
        composeTestRule.onNodeWithTag("input_account").performImeAction()
        assertAccountEquals("clseller@sfgeek.net")
        composeTestRule.onNodeWithTag("account_suggestions_card").assertDoesNotExist()
    }

    private fun assertAccountEquals(expected: String) {
        composeTestRule.onNodeWithTag("input_account").assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,
                AnnotatedString(expected)
            )
        )
    }
}
