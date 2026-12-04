package com.chenliyi.expense.storage

import com.chenliyi.expense.model.Expense
import org.junit.jupiter.api.io.TempDir
import java.math.BigDecimal
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FileCsvRepositoryTest {
    @TempDir
    lateinit var tempDir: Path

    private fun repository() = FileCsvRepository(tempDir.resolve("expenses.csv"))

    private fun expense(
        id: Long,
        note: String = "",
        category: String = "food",
        amount: String = "1.00",
    ) = Expense(id, LocalDate.of(2026, 11, 1), category, BigDecimal(amount), note)

    @Test
    fun `missing file reads as an empty list`() {
        assertTrue(repository().findAll().isEmpty())
    }

    @Test
    fun `saved expenses are read back unchanged`() {
        val repo = repository()
        val original = listOf(expense(1, "lunch"), expense(2, "bus", "transport", "2.50"))

        repo.saveAll(original)

        assertEquals(original, repo.findAll())
    }

    @Test
    fun `next id continues after the highest stored id`() {
        val repo = repository()
        assertEquals(1L, repo.nextId())

        repo.saveAll(listOf(expense(3), expense(7)))

        assertEquals(8L, repo.nextId())
    }

    @Test
    fun `note containing a comma survives the round trip`() {
        val repo = repository()
        val original = listOf(expense(1, "coffee, croissant"))

        repo.saveAll(original)

        assertEquals(original, repo.findAll())
    }

    @Test
    fun `note containing quotes survives the round trip`() {
        val repo = repository()
        val original = listOf(expense(1, "the \"good\" bakery"))

        repo.saveAll(original)

        assertEquals(original, repo.findAll())
    }

    @Test
    fun `blank lines in the file are ignored`() {
        val file = tempDir.resolve("expenses.csv")
        Files.write(
            file,
            listOf("1,2026-11-01,food,1.00,lunch", "", "2,2026-11-02,transport,2.50,"),
            Charsets.UTF_8,
        )

        val stored = FileCsvRepository(file).findAll()

        assertEquals(2, stored.size)
        assertEquals("", stored[1].note)
    }

    @Test
    fun `a row with the wrong number of columns is rejected`() {
        val file = tempDir.resolve("expenses.csv")
        Files.write(file, listOf("1,2026-11-01,food,1.00"), Charsets.UTF_8)

        assertFailsWith<IllegalArgumentException> { FileCsvRepository(file).findAll() }
    }

    @Test
    fun `saving creates the parent directory`() {
        val nested = tempDir.resolve("nested").resolve("dir").resolve("expenses.csv")
        val repo = FileCsvRepository(nested)

        repo.saveAll(listOf(expense(1)))

        assertTrue(Files.exists(nested))
    }

    @Test
    fun `an empty file reads as an empty list`() {
        val file = tempDir.resolve("expenses.csv")
        Files.createFile(file)

        assertTrue(FileCsvRepository(file).findAll().isEmpty())
    }

    @Test
    fun `a file holding only blank lines reads as an empty list`() {
        val file = tempDir.resolve("expenses.csv")
        Files.write(file, listOf("", "   ", ""), Charsets.UTF_8)

        assertTrue(FileCsvRepository(file).findAll().isEmpty())
    }

    @Test
    fun `note containing a newline survives the round trip`() {
        val repo = repository()
        val original = listOf(expense(1, "dinner with Ana\npaid by card"), expense(2, "bus"))

        repo.saveAll(original)

        assertEquals(original, repo.findAll())
    }

    @Test
    fun `note containing a carriage return survives the round trip`() {
        val repo = repository()
        val original = listOf(expense(1, "first line\r\nsecond line"))

        repo.saveAll(original)

        assertEquals(original, repo.findAll())
    }

    @Test
    fun `note containing non-ASCII text survives the round trip`() {
        val repo = repository()
        val original = listOf(expense(1, "地铁 4 号线 · 咖啡"))

        repo.saveAll(original)

        assertEquals(original, repo.findAll())
    }

    @Test
    fun `note that is only whitespace is stored as given`() {
        val repo = repository()
        val original = listOf(expense(1, " "))

        repo.saveAll(original)

        assertEquals(original, repo.findAll())
    }

    @Test
    fun `a large amount keeps its exact value`() {
        val repo = repository()
        val original = listOf(expense(1, "rent", "housing", "123456789012.34"))

        repo.saveAll(original)

        assertEquals(original, repo.findAll())
        assertEquals(BigDecimal("123456789012.34"), repo.findAll().single().amount)
    }

    @Test
    fun `an amount with trailing zeros keeps its scale`() {
        val repo = repository()
        val original = listOf(expense(1, "", "food", "12.500"))

        repo.saveAll(original)

        assertEquals(BigDecimal("12.500"), repo.findAll().single().amount)
    }

    @Test
    fun `the file is rewritten on every save rather than appended to`() {
        val repo = repository()
        repo.saveAll(listOf(expense(1), expense(2)))

        repo.saveAll(listOf(expense(1)))

        assertEquals(listOf(1L), repo.findAll().map { it.id })
    }
}
