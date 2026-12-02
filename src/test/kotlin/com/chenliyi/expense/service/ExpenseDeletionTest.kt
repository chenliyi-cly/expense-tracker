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

class ExpenseDeletionTest {

    @TempDir
    lateinit var tempDir: Path

    private fun newService() =
        ExpenseService(FileCsvRepository(tempDir.resolve("expenses.csv")))

    @Test
    fun `delete removes the requested expense`() {
        val service = newService()
        val first = service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("10"), "a")
        val second = service.add(LocalDate.of(2026, 11, 2), "transport", BigDecimal("4"), "b")

        val removed = service.delete(first.id)

        assertEquals(first.id, removed.id)
        val remaining = service.listAll()
        assertEquals(1, remaining.size)
        assertEquals(second.id, remaining.first().id)
    }

    @Test
    fun `delete is persisted so it survives a reload`() {
        val service = newService()
        val expense = service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("10"), "a")
        service.delete(expense.id)

        val reloaded = ExpenseService(FileCsvRepository(tempDir.resolve("expenses.csv")))
        assertTrue(reloaded.listAll().isEmpty())
    }

    @Test
    fun `deleting an unknown id is rejected`() {
        val service = newService()
        assertFailsWith<IllegalArgumentException> { service.delete(99) }
    }

    @Test
    fun `deleted expense no longer counts towards monthly totals`() {
        val service = newService()
        val expense = service.add(LocalDate.of(2026, 11, 1), "food", BigDecimal("10"), "a")
        assertEquals(BigDecimal("10"), service.totalForMonth(YearMonth.of(2026, 11)))

        service.delete(expense.id)

        assertEquals(BigDecimal.ZERO, service.totalForMonth(YearMonth.of(2026, 11)))
    }
}
