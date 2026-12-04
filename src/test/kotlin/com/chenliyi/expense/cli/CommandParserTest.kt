package com.chenliyi.expense.cli

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class CommandParserTest {
    private val parser = CommandParser()

    @Test
    fun `empty arguments return help`() {
        assertIs<Command.Help>(parser.parse(emptyArray()))
    }

    @Test
    fun `list command parsed`() {
        assertIs<Command.ListExpenses>(parser.parse(arrayOf("list")))
    }

    @Test
    fun `add command parses long options`() {
        val command =
            parser.parse(
                arrayOf(
                    "add", "--date", "2026-11-01", "--category", "food",
                    "--amount", "12.50", "--note", "lunch",
                ),
            )
        assertIs<Command.Add>(command)
        assertEquals(LocalDate.of(2026, 11, 1), command.date)
        assertEquals("food", command.category)
        assertEquals(BigDecimal("12.50"), command.amount)
        assertEquals("lunch", command.note)
    }

    @Test
    fun `add command accepts short options`() {
        val command =
            parser.parse(
                arrayOf("add", "-d", "2026-11-01", "-c", "food", "-a", "9.9"),
            )
        assertIs<Command.Add>(command)
        assertEquals(BigDecimal("9.9"), command.amount)
    }

    @Test
    fun `report without month defaults to null`() {
        val command = parser.parse(arrayOf("report"))
        assertIs<Command.Report>(command)
        assertNull(command.month)
    }

    @Test
    fun `report parses month`() {
        val command = parser.parse(arrayOf("report", "--month", "2026-11"))
        assertIs<Command.Report>(command)
        assertEquals(YearMonth.of(2026, 11), command.month)
    }

    @Test
    fun `unknown command throws`() {
        assertFailsWith<IllegalArgumentException> { parser.parse(arrayOf("delete")) }
    }

    @Test
    fun `add missing amount throws`() {
        assertFailsWith<IllegalArgumentException> {
            parser.parse(arrayOf("add", "--date", "2026-11-01", "--category", "food"))
        }
    }

    @Test
    fun `invalid date throws`() {
        assertFailsWith<IllegalArgumentException> {
            parser.parse(arrayOf("add", "--date", "01/11/2026", "--category", "food", "--amount", "5"))
        }
    }

    @Test
    fun `invalid amount throws`() {
        assertFailsWith<IllegalArgumentException> {
            parser.parse(arrayOf("add", "--date", "2026-11-01", "--category", "food", "--amount", "abc"))
        }
    }
}
