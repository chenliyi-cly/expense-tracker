package com.chenliyi.expense.cli

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class UpdateCommandParserTest {
    private val parser = CommandParser()

    @Test
    fun `update parses id and the given fields`() {
        val command =
            parser.parse(
                arrayOf("update", "--id", "4", "--category", "transport", "--amount", "9.50", "--note", "taxi"),
            )
        assertIs<Command.Update>(command)
        assertEquals(4L, command.id)
        assertEquals("transport", command.category)
        assertEquals(BigDecimal("9.50"), command.amount)
        assertEquals("taxi", command.note)
    }

    @Test
    fun `update leaves omitted fields null`() {
        val command = parser.parse(arrayOf("edit", "-i", "2", "-a", "3"))
        assertIs<Command.Update>(command)
        assertEquals(2L, command.id)
        assertNull(command.category)
        assertEquals(BigDecimal("3"), command.amount)
        assertNull(command.note)
    }

    @Test
    fun `update without an id is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            parser.parse(arrayOf("update", "--amount", "5"))
        }
    }

    @Test
    fun `update with a non-numeric amount is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            parser.parse(arrayOf("update", "--id", "1", "--amount", "cheap"))
        }
    }

    @Test
    fun `update with a non-numeric id is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            parser.parse(arrayOf("update", "--id", "one"))
        }
    }
}
