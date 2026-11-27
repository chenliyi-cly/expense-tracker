package com.chenliyi.expense.storage

import com.chenliyi.expense.model.Expense

/**
 * Persistence boundary for expenses. Implementations load and store the full list.
 */
interface ExpenseRepository {

    /** All stored expenses, in insertion order. */
    fun findAll(): List<Expense>

    /** Replace the whole persisted collection with [expenses]. */
    fun saveAll(expenses: List<Expense>)

    /** Next identifier that should be assigned to a new expense. */
    fun nextId(): Long
}
