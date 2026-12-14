package com.example.expensetracker

// NEW (Lab 6): the ONLY class that talks to the API.
// The ViewModel asks it for Expenses. It never sees JSON, DTOs or URLs.
// If we later add a local database (Room), only this class changes.
class ExpenseRepository(private val api: ExpenseApi) {

    suspend fun getExpenses(): List<Expense> =
        api.getExpenses().map { it.toExpense() }

    // Save on a NEW expense -> POST (the id was already made with UUID.randomUUID())
    suspend fun addExpense(expense: Expense) =
        api.addExpense(expense.toDto())

    // Save on an EDIT -> PUT
    suspend fun updateExpense(expense: Expense) =
        api.updateExpense(expense.id, expense.toDto())

    suspend fun deleteExpense(expense: Expense) =
        api.deleteExpense(expense.id)
}
