package com.chenliyi.expense.service

import com.chenliyi.expense.storage.FileCsvRepository
import org.junit.jupiter.api.io.TempDir
import java.math.BigDecimal
import java.nio.file.Path
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class ExpenseServiceTest {
    @TempDir
    lateinit var tempDir: Path

    private fun newService() = ExpenseService(FileCsvRepository(tempDir.resolve("expenses.csv")))

    @Test
    fun `add persists expense with generated id`() {
        val service = newService()
        val expense =
            service.add(
                LocalDate.of(2026, 11, 1),
                "food",
                BigDecimal("12.50"),
                "lunch",
            )
        assertEquals(1, expense.id)
        assertEquals(1, service.listAll().size)
    }

    @Test
    fun `zero or negative amount is rejected`() {
        val service = newService()
        assertFailsWith<IllegalArgumentException> {
            service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("-1"), "x")
        }
        assertFailsWith<IllegalArgumentException> {
            service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal.ZERO, "x")
        }
    }

    @Test
    fun `unknown category is rejected`() {
        val service = newService()
        assertFailsWith<IllegalArgumentException> {
            service.add(LocalDate.of(2026, 11, 1), "rocket", BigDecimal("5"), "x")
        }
    }

    @Test
    fun `monthly totals group expenses by month`() {
        val service = newService()
        service.add(LocalDate.of(2026, 10, 20), "food", BigDecimal("10"), "")
        service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("3"), "")
        service.add(LocalDate.of(2026, 11, 5), "transport", BigDecimal("7"), "")

        val totals = service.monthlyTotals()
        assertEquals(BigDecimal("10"), totals[YearMonth.of(2026, 10)])
        assertEquals(BigDecimal("10"), totals[YearMonth.of(2026, 11)])
    }

    @Test
    fun `monthly totals are ordered chronologically whatever the insertion order`() {
        val service = newService()
        // Deliberately inserted out of order, and spanning two years: if monthlyTotals returned
        // the HashMap in its own order this assertion would not hold by accident.
        service.add(LocalDate.of(2026, 3, 4), "food", BigDecimal("3"), "")
        service.add(LocalDate.of(2025, 12, 31), "food", BigDecimal("1"), "")
        service.add(LocalDate.of(2026, 1, 15), "food", BigDecimal("2"), "")
        service.add(LocalDate.of(2026, 2, 1), "housing", BigDecimal("4"), "")

        val months = service.monthlyTotals().keys.toList()

        assertEquals(
            listOf(
                YearMonth.of(2025, 12),
                YearMonth.of(2026, 1),
                YearMonth.of(2026, 2),
                YearMonth.of(2026, 3),
            ),
            months,
        )
    }

    @Test
    fun `category totals sum within one month`() {
        val service = newService()
        service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("3"), "")
        service.add(LocalDate.of(2026, 11, 2), "food", BigDecimal("2"), "")
        service.add(LocalDate.of(2026, 11, 3), "transport", BigDecimal("8"), "")
        service.add(LocalDate.of(2026, 10, 30), "food", BigDecimal("99"), "")

        val categoryTotals = service.categoryTotals(YearMonth.of(2026, 11))
        assertEquals(BigDecimal("5"), categoryTotals["food"])
        assertEquals(BigDecimal("8"), categoryTotals["transport"])
        assertEquals(BigDecimal("13"), service.totalForMonth(YearMonth.of(2026, 11)))
    }

    @Test
    fun `expenses survive a reload from file`() {
        val first = newService()
        first.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("12.50"), "lunch")

        val reloaded = ExpenseService(FileCsvRepository(tempDir.resolve("expenses.csv")))
        val stored = reloaded.listAll()
        assertEquals(1, stored.size)
        assertNotNull(stored.first().id)
        assertEquals("food", stored.first().category)
    }

    @Test
    fun `list all orders by date descending`() {
        val service = newService()
        service.add(LocalDate.of(2026, 10, 1), "food", BigDecimal("1"), "")
        service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("2"), "")
        service.add(LocalDate.of(2026, 10, 20), "food", BigDecimal("3"), "")

        val dates = service.listAll().map { it.date }
        assertEquals(LocalDate.of(2026, 11, 1), dates.first())
    }
}
