package com.chenliyi.expense.cli

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

/**
 * Commands understood by the command-line interface.
 */
sealed interface Command {
    /** Print usage help. */
    object Help : Command

    /** List all recorded expenses. */
    object ListExpenses : Command

    /** Record a new expense. */
    data class Add(
        val date: LocalDate,
        val category: String,
        val amount: BigDecimal,
        val note: String,
    ) : Command

    /** Remove one expense by its identifier. */
    data class Delete(val id: Long) : Command

    /** Change fields of an existing expense; a null field is left untouched. */
    data class Update(
        val id: Long,
        val category: String?,
        val amount: BigDecimal?,
        val note: String?,
    ) : Command

    /** Show monthly totals; a null month means the current month. */
    data class Report(val month: YearMonth?) : Command
}
