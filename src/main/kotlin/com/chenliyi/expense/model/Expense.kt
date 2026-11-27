package com.chenliyi.expense.model

import java.math.BigDecimal
import java.time.LocalDate

/**
 * A single recorded expense.
 *
 * @property id stable identifier assigned by the repository on creation.
 * @property date the date the expense occurred.
 * @property category one of the values defined in [Categories].
 * @property amount non-positive amount in the default currency.
 * @property note free-text description; may be blank.
 */
data class Expense(
    val id: Long,
    val date: LocalDate,
    val category: String,
    val amount: BigDecimal,
    val note: String
)
