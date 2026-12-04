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

class ExpenseUpdateTest {
    @TempDir
    lateinit var tempDir: Path

    private fun newService() = ExpenseService(FileCsvRepository(tempDir.resolve("expenses.csv")))

    private fun seed(service: ExpenseService) =
        service.add(
            LocalDate.of(2026, 11, 1),
            "food",
            BigDecimal("10.00"),
            "lunch",
        )

    @Test
    fun `update changes only the amount`() {
        val service = newService()
        val original = seed(service)

        val updated = service.update(original.id, null, BigDecimal("12.50"), null)

        assertEquals(BigDecimal("12.50"), updated.amount)
        assertEquals(original.category, updated.category)
        assertEquals(original.note, updated.note)
    }

    @Test
    fun `update changes category and note`() {
        val service = newService()
        val original = seed(service)

        val updated = service.update(original.id, "Transport", null, "  bus  ")

        assertEquals("transport", updated.category)
        assertEquals("bus", updated.note)
        assertEquals(original.amount, updated.amount)
    }

    @Test
    fun `update is persisted so it survives a reload`() {
        val service = newService()
        val original = seed(service)
        service.update(original.id, null, BigDecimal("99.00"), null)

        val reloaded = ExpenseService(FileCsvRepository(tempDir.resolve("expenses.csv")))

        assertEquals(BigDecimal("99.00"), reloaded.listAll().first().amount)
    }

    @Test
    fun `updated amount is reflected in monthly totals`() {
        val service = newService()
        val original = seed(service)
        service.update(original.id, null, BigDecimal("25.00"), null)

        assertEquals(BigDecimal("25.00"), service.totalForMonth(YearMonth.of(2026, 11)))
    }

    @Test
    fun `update without any field is rejected`() {
        val service = newService()
        val original = seed(service)

        assertFailsWith<IllegalArgumentException> { service.update(original.id, null, null, null) }
    }

    @Test
    fun `update with a non-positive amount is rejected`() {
        val service = newService()
        val original = seed(service)

        assertFailsWith<IllegalArgumentException> {
            service.update(original.id, null, BigDecimal.ZERO, null)
        }
    }

    @Test
    fun `update with an unknown category is rejected`() {
        val service = newService()
        val original = seed(service)

        assertFailsWith<IllegalArgumentException> { service.update(original.id, "rocket", null, null) }
    }

    @Test
    fun `updating an unknown id is rejected`() {
        val service = newService()

        assertFailsWith<IllegalArgumentException> {
            service.update(99, null, BigDecimal("5"), null)
        }
    }
}
