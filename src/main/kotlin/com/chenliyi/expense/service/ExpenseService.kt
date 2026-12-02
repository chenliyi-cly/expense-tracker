package com.chenliyi.expense.service

import com.chenliyi.expense.model.Categories
import com.chenliyi.expense.model.Expense
import com.chenliyi.expense.storage.ExpenseRepository
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

/**
 * Business rules and aggregation over the persisted expenses.
 *
 * Uses a [HashMap] for per-key accumulation and a [LinkedHashMap] to preserve
 * a stable, ordered view when reporting results.
 */
class ExpenseService(private val repository: ExpenseRepository) {

    /** Validate and persist a new expense. Throws [IllegalArgumentException] on invalid input. */
    fun add(date: LocalDate, category: String, amount: BigDecimal, note: String): Expense {
        require(amount.signum() > 0) { "Amount must be greater than zero." }
        val normalizedCategory = Categories.normalize(category)
        require(Categories.isValid(normalizedCategory)) {
            "Unknown category '$category'. Valid categories: ${Categories.ALL.joinToString(", ")}."
        }
        val trimmedNote = note.trim()
        val expenses = repository.findAll().toMutableList()
        val expense = Expense(
            id = repository.nextId(),
            date = date,
            category = normalizedCategory,
            amount = amount,
            note = trimmedNote
        )
        expenses.add(expense)
        repository.saveAll(expenses)
        return expense
    }

    /**
     * Remove the expense with [id]. Throws [IllegalArgumentException] when no such expense exists.
     * Returns the removed expense.
     */
    fun delete(id: Long): Expense {
        val expenses = repository.findAll().toMutableList()
        val removed = expenses.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("No expense with id $id.")
        expenses.remove(removed)
        repository.saveAll(expenses)
        return removed
    }

    /** All expenses, newest date first, ties broken by descending id. */
    fun listAll(): List<Expense> =
        repository.findAll()
            .sortedWith(compareByDescending<Expense> { it.date }.thenByDescending { it.id })

    /** Total spending per month, ordered chronologically. */
    fun monthlyTotals(): LinkedHashMap<YearMonth, BigDecimal> {
        val byMonth = HashMap<YearMonth, BigDecimal>()
        for (expense in repository.findAll()) {
            val month = YearMonth.from(expense.date)
            byMonth[month] = (byMonth[month] ?: BigDecimal.ZERO).add(expense.amount)
        }
        val ordered = LinkedHashMap<YearMonth, BigDecimal>()
        byMonth.toSortedMap().forEach { (month, total) -> ordered[month] = total }
        return ordered
    }

    /** Per-category totals for a single month, in the fixed category order. */
    fun categoryTotals(month: YearMonth): LinkedHashMap<String, BigDecimal> {
        val byCategory = HashMap<String, BigDecimal>()
        for (expense in repository.findAll()) {
            if (YearMonth.from(expense.date) == month) {
                byCategory[expense.category] =
                    (byCategory[expense.category] ?: BigDecimal.ZERO).add(expense.amount)
            }
        }
        val ordered = LinkedHashMap<String, BigDecimal>()
        Categories.ALL.forEach { category ->
            byCategory[category]?.let { ordered[category] = it }
        }
        return ordered
    }

    /** Total spending for one month. */
    fun totalForMonth(month: YearMonth): BigDecimal =
        categoryTotals(month).values.fold(BigDecimal.ZERO) { acc, value -> acc.add(value) }
}
