package com.chenliyi.expense

import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ApplicationTest {
    @TempDir
    lateinit var tempDir: Path

    private val dataFile: Path get() = tempDir.resolve("data").resolve("expenses.csv")

    private class Result(val code: Int, val out: String, val err: String)

    private fun invoke(vararg args: String): Result {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code =
            PrintStream(out, true, "UTF-8").use { outStream ->
                PrintStream(err, true, "UTF-8").use { errStream ->
                    run(arrayOf(*args), dataFile, outStream, errStream)
                }
            }
        return Result(code, out.toString("UTF-8"), err.toString("UTF-8"))
    }

    @Test
    fun `add then list succeeds and prints the new expense`() {
        val add = invoke("add", "--date", "2026-11-01", "--category", "food", "--amount", "12.50", "--note", "lunch")
        assertEquals(0, add.code)
        assertTrue(add.out.contains("Added expense #1"))

        val list = invoke("list")
        assertEquals(0, list.code)
        assertTrue(list.out.contains("food"))
        assertTrue(list.out.contains("12.50"))
    }

    @Test
    fun `invalid date reports an error and returns exit code 1`() {
        val result = invoke("add", "--date", "2026-13-01", "--category", "food", "--amount", "5")
        assertEquals(1, result.code)
        assertTrue(result.err.contains("Invalid date"))
        assertEquals("", result.out)
    }

    @Test
    fun `unknown command returns exit code 1`() {
        val result = invoke("explode")
        assertEquals(1, result.code)
        assertTrue(result.err.contains("Unknown command"))
    }

    @Test
    fun `deleting an unknown id returns exit code 1`() {
        val result = invoke("delete", "--id", "42")
        assertEquals(1, result.code)
        assertTrue(result.err.contains("No expense with id 42"))
    }

    @Test
    fun `data written by one invocation is visible to the next`() {
        invoke("add", "--date", "2026-11-01", "--category", "health", "--amount", "30")
        val report = invoke("report", "--month", "2026-11")
        assertEquals(0, report.code)
        assertTrue(report.out.contains("health"))
        assertTrue(Files.exists(dataFile))
    }

    @Test
    fun `help prints usage`() {
        val result = invoke("help")
        assertEquals(0, result.code)
        assertTrue(result.out.contains("Expense Tracker"))
        assertTrue(result.out.contains("add --date"))
    }

    @Test
    fun `data file follows EXPENSE_FILE when set, otherwise the home directory`() {
        val fromEnv = System.getenv("EXPENSE_FILE")
        val path = resolveDataFile()
        if (fromEnv.isNullOrBlank()) {
            assertTrue(path.toString().contains(".expense-tracker"))
        } else {
            assertEquals(fromEnv, path.toString())
        }
    }
}
