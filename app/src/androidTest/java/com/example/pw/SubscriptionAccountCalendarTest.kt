package com.example.pw

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Calendar

@RunWith(AndroidJUnit4::class)
class SubscriptionAccountCalendarTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun groupsFiltersAndEditsSubscriptionsForTheSelectedDay() {
        val day = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        val subscriptions = mutableStateOf(listOf(
            Subscription(id = "1", name = "Music", account = "Chase", amount = "12.50", dueDate = "$day", period = "monthly"),
            Subscription(id = "2", name = "Video", account = "Chase", amount = "7.50", dueDate = "$day", period = "monthly"),
            Subscription(id = "3", name = "Storage", account = "Apple Card", amount = "2.99", dueDate = "$day", period = "monthly"),
            Subscription(id = "4", name = "Other", amount = "1.00", dueDate = "$day", period = "monthly")
        ))
        val account = mutableStateOf<String?>(null)
        val date = mutableStateOf<Calendar?>(null)
        val edited = mutableStateOf<Subscription?>(null)
        val toggle: (SubscriptionCalendarEntry) -> Unit = { entry ->
            subscriptions.value = subscriptions.value.map {
                if (it.id == entry.subscription.id) subscriptionPaymentUpdate(it, entry.periodKey, !entry.isRecorded) else it
            }
        }

        composeRule.setContent {
            MaterialTheme {
                val visible = filterSubscriptionsByAccount(subscriptions.value, account.value)
                SubscriptionCalendarView(
                    subscriptions = visible,
                    accountOptions = subscriptionAccountNames(subscriptions.value),
                    selectedAccount = account.value,
                    onAccountSelected = { account.value = it },
                    onViewItem = {},
                    onEditItem = { edited.value = it.subscription },
                    onDeleteItem = {},
                    onSelectDate = { date.value = it },
                    onToggleRecorded = toggle
                )
                date.value?.let { selected ->
                    DateSubscriptionsModal(
                        date = selected,
                        entries = subscriptionCalendarEntriesForDate(visible, selected),
                        onViewItem = {},
                        onEditItem = { edited.value = it.subscription; date.value = null },
                        onDeleteItem = {},
                        onToggleRecorded = toggle,
                        onDismiss = { date.value = null }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("sub_calendar_day_$day").performScrollTo().performClick()
        composeRule.onNodeWithTag("sub_account_card_Chase").assertExists()
        composeRule.onNodeWithTag("sub_account_card_Apple Card").assertExists()
        composeRule.onNodeWithTag("sub_account_card_Unassigned").assertExists()
        composeRule.onNodeWithText("2 subscriptions · $20.00").assertExists()
        composeRule.onNodeWithTag("checkbox_account_sub_1").performClick().assertIsOn()
        composeRule.onNodeWithTag("account_sub_1").performClick()
        composeRule.runOnIdle { assertEquals("1", edited.value?.id) }

        composeRule.onNodeWithTag("btn_sub_account_filter").performClick()
        composeRule.onNodeWithTag("sub_account_filter_Chase").performClick()
        composeRule.onNodeWithTag("sub_calendar_day_$day").performScrollTo().performClick()
        composeRule.onNodeWithTag("sub_account_card_Chase").assertExists()
        composeRule.onNodeWithTag("sub_account_card_Apple Card").assertDoesNotExist()
        composeRule.onNodeWithTag("sub_account_card_Unassigned").assertDoesNotExist()
    }
}
