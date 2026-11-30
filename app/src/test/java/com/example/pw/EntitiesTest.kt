package com.example.pw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class EntitiesTest {

    @Test
    fun testExpense_DefaultsAndCopy() {
        val expense = Expense(
            remoteId = "exp_1",
            vendorId = "v_1",
            categoryId = "c_1",
            amount = "45.50",
            date = "2026-03-16",
            memo = "Lunch meeting",
            userId = "u_1"
        )

        assertEquals("exp_1", expense.remoteId)
        assertEquals("v_1", expense.vendorId)
        assertEquals("c_1", expense.categoryId)
        assertEquals("45.50", expense.amount)
        assertEquals("2026-03-16", expense.date)
        assertEquals("Lunch meeting", expense.memo)
        assertEquals("u_1", expense.userId)

        val updated = expense.copy(amount = "50.00")
        assertEquals("50.00", updated.amount)
        assertEquals(expense, expense.copy())
        assertNotEquals(expense, updated)
    }

    @Test
    fun testExpenseWithDetails() {
        val expense = Expense(remoteId = "exp_1", amount = "12.00")
        val details = ExpenseWithDetails(
            expense = expense,
            categoryName = "Dining",
            vendorName = "Cafe"
        )

        assertEquals("exp_1", details.expense.remoteId)
        assertEquals("Dining", details.categoryName)
        assertEquals("Cafe", details.vendorName)
    }

    @Test
    fun testVendor_DefaultsAndBusinessProperty() {
        val defaultVendor = Vendor(remoteId = "v_1", name = "Target", userId = "u_1")
        assertEquals("v_1", defaultVendor.remoteId)
        assertEquals("Target", defaultVendor.name)
        assertEquals("u_1", defaultVendor.userId)
        assertEquals(true, defaultVendor.isBusiness)

        val nonBusinessVendor = Vendor(remoteId = "v_2", name = "Personal Friend", userId = "u_1", isBusiness = false)
        assertEquals(false, nonBusinessVendor.isBusiness)

        val businessVendor = Vendor(remoteId = "v_3", name = "Office Supplies Co", userId = "u_1", isBusiness = true)
        assertEquals(true, businessVendor.isBusiness)

        val category = Category(remoteId = "c_1", name = "Groceries", userId = "u_1")
        assertEquals("c_1", category.remoteId)
        assertEquals("Groceries", category.name)
        assertEquals("u_1", category.userId)
    }
}

