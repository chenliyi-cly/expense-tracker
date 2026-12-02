package com.chenliyi.expense.service

import com.chenliyi.expense.storage.FileCsvRepository
import java.math.BigDecimal
import java.nio.file.Path
import java.time.LocalDate
import java.time.YearMonth
import org.junit.jupiter.api.io.TempDir
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Boundaries that the happy-path suite does not reach: the smallest legal amount, dates at the
 * edge of the calendar, category and note normalisation, and months with no data at all.
 */
class ExpenseBoundaryTest {

    @TempDir
    lateinit var tempDir: Path

    private fun service() = ExpenseService(FileCsvRepository(tempDir.resolve("expenses.csv")))

    @Test
    fun `the smallest positive amount is accepted`() {
        val service = service()

        val stored = service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("0.01"), "penny")

        assertEquals(BigDecimal("0.01"), stored.amount)
        assertEquals(1, service.listAll().size)
    }

    @Test
    fun `an amount below the smallest unit is still accepted as given`() {
        val service = service()

        val stored = service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("0.001"), "sub-cent")

        assertEquals(BigDecimal("0.001"), stored.amount)
    }

    @Test
    fun `a leap day is a valid date`() {
        val service = service()

        service.add(LocalDate.of(2024, 2, 29), "food", BigDecimal("5.00"), "leap")

        assertEquals(YearMonth.of(2024, 2), service.monthlyTotals().keys.single())
    }

    @Test
    fun `category is matched case-insensitively and trimmed`() {
        val service = service()

        val stored = service.add(LocalDate.of(2026, 11, 1), "  FOOD  ", BigDecimal("3.00"), "lunch")

        assertEquals("food", stored.category)
        assertEquals(BigDecimal("3.00"), service.categoryTotals(YearMonth.of(2026, 11))["food"])
    }

    @Test
    fun `the note is trimmed before it is stored`() {
        val service = service()

        val stored = service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("3.00"), "  lunch  ")

        assertEquals("lunch", stored.note)
    }

    @Test
    fun `a month with no expenses reports nothing rather than failing`() {
        val service = service()
        service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("3.00"), "lunch")

        assertTrue(service.categoryTotals(YearMonth.of(2026, 12)).isEmpty())
        assertEquals(BigDecimal.ZERO, service.totalForMonth(YearMonth.of(2026, 12)))
    }

    @Test
    fun `expenses on the same day are ordered by descending id`() {
        val service = service()
        val day = LocalDate.of(2026, 11, 1)
        service.add(day, "food", BigDecimal("1.00"), "first")
        service.add(day, "food", BigDecimal("2.00"), "second")

        assertEquals(listOf(2L, 1L), service.listAll().map { it.id })
    }

    @Test
    fun `the next id follows the highest stored id even after a gap`() {
        val service = service()
        val first = service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("1.00"), "a")
        val second = service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("1.00"), "b")
        service.delete(second.id)

        val third = service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("1.00"), "c")

        assertEquals(first.id + 1, third.id, "the freed id is reused, because ids follow the stored maximum")
    }

    @Test
    fun `monthly totals keep two months apart and add up across them`() {
        val service = service()
        service.add(LocalDate.of(2026, 10, 31), "food", BigDecimal("10.00"), "a")
        service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("20.50"), "b")
        service.add(LocalDate.of(2026, 11, 30), "transport", BigDecimal("4.50"), "c")

        val totals = service.monthlyTotals()

        assertEquals(listOf(YearMonth.of(2026, 10), YearMonth.of(2026, 11)), totals.keys.toList())
        assertEquals(BigDecimal("10.00"), totals[YearMonth.of(2026, 10)])
        assertEquals(BigDecimal("25.00"), totals[YearMonth.of(2026, 11)])
    }

    @Test
    fun `an update that only trims whitespace still succeeds`() {
        val service = service()
        val stored = service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("5.00"), "lunch")

        val updated = service.update(stored.id, category = null, amount = null, note = "   ")

        assertEquals("", updated.note)
    }

    @Test
    fun `an empty category is rejected`() {
        val service = service()

        assertFailsWith<IllegalArgumentException> {
            service.add(LocalDate.of(2026, 11, 1), "   ", BigDecimal("1.00"), "x")
        }
    }
}
