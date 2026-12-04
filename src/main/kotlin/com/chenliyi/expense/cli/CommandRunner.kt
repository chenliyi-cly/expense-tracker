package com.chenliyi.expense.cli

import com.chenliyi.expense.model.Expense
import com.chenliyi.expense.service.ExpenseService
import java.io.PrintStream
import java.math.BigDecimal
import java.time.YearMonth

/**
 * Applies a parsed [Command] against the [ExpenseService] and writes human-readable output.
 *
 * The output stream is injectable so tests can capture the result.
 */
class CommandRunner(
    private val service: ExpenseService,
    private val out: PrintStream = System.out,
) {
    private companion object {
        const val ID_WIDTH = 3
        const val CATEGORY_WIDTH = 14
        const val AMOUNT_WIDTH = 8
        const val MONEY_SCALE = 2
    }

    fun run(command: Command): Int =
        when (command) {
            is Command.Help -> {
                printUsage()
                0
            }
            is Command.ListExpenses -> {
                listExpenses()
                0
            }
            is Command.Add -> {
                addExpense(command)
                0
            }
            is Command.Delete -> {
                deleteExpense(command)
                0
            }
            is Command.Update -> {
                updateExpense(command)
                0
            }
            is Command.Report -> {
                report(command)
                0
            }
        }

    private fun addExpense(command: Command.Add) {
        val expense = service.add(command.date, command.category, command.amount, command.note)
        out.println(
            "Added expense #${expense.id}: ${expense.category} ${formatMoney(expense.amount)} " +
                "on ${expense.date}${if (expense.note.isBlank()) "" else " (${expense.note})"}",
        )
    }

    private fun deleteExpense(command: Command.Delete) {
        val removed = service.delete(command.id)
        out.println(
            "Deleted expense #${removed.id}: ${removed.category} ${formatMoney(removed.amount)} " +
                "on ${removed.date}",
        )
    }

    private fun updateExpense(command: Command.Update) {
        val updated = service.update(command.id, command.category, command.amount, command.note)
        out.println(
            "Updated expense #${updated.id}: ${updated.category} ${formatMoney(updated.amount)} " +
                "on ${updated.date}${if (updated.note.isBlank()) "" else " (${updated.note})"}",
        )
    }

    private fun listExpenses() {
        val expenses = service.listAll()
        if (expenses.isEmpty()) {
            out.println("No expenses recorded.")
            return
        }
        out.println("ID  Date        Category       Amount   Note")
        expenses.forEach { expense -> printExpense(expense) }
    }

    private fun printExpense(expense: Expense) {
        out.println(
            "${expense.id.toString().padEnd(ID_WIDTH)} ${expense.date}  " +
                "${expense.category.padEnd(CATEGORY_WIDTH)} " +
                "${formatMoney(expense.amount).padEnd(AMOUNT_WIDTH)} ${expense.note}",
        )
    }

    private fun report(command: Command.Report) {
        val month = command.month ?: YearMonth.now()
        val categoryTotals = service.categoryTotals(month)
        val total = service.totalForMonth(month)

        out.println("Report for $month")
        if (categoryTotals.isEmpty()) {
            out.println("No expenses in this month.")
            return
        }
        categoryTotals.forEach { (category, amount) ->
            out.println("  ${category.padEnd(CATEGORY_WIDTH)} ${formatMoney(amount)}")
        }
        out.println("  ---------------------------")
        out.println("  Total           ${formatMoney(total)}")
    }

    private fun formatMoney(amount: BigDecimal): String = amount.setScale(MONEY_SCALE).toPlainString()

    private fun printUsage() {
        out.println("Expense Tracker")
        out.println()
        out.println("Usage:")
        out.println("  expense-tracker add --date YYYY-MM-DD --category food --amount 12.50 [--note lunch]")
        out.println("  expense-tracker list")
        out.println("  expense-tracker delete --id 3")
        out.println("  expense-tracker update --id 3 [--category food] [--amount 15.00] [--note text]")
        out.println("  expense-tracker report [--month YYYY-MM]")
        out.println("  expense-tracker help")
        out.println()
        out.println("Categories: ${com.chenliyi.expense.model.Categories.ALL.joinToString(", ")}")
    }
}
