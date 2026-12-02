package com.chenliyi.expense.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class DeleteCommandParserTest {

    private val parser = CommandParser()

    @Test
    fun `delete parses a numeric id`() {
        val command = parser.parse(arrayOf("delete", "--id", "7"))
        assertIs<Command.Delete>(command)
        assertEquals(7L, command.id)
    }

    @Test
    fun `delete accepts the short option and rm alias`() {
        val command = parser.parse(arrayOf("rm", "-i", "12"))
        assertIs<Command.Delete>(command)
        assertEquals(12L, command.id)
    }

    @Test
    fun `delete without an id is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            parser.parse(arrayOf("delete"))
        }
    }

    @Test
    fun `delete with a non-numeric id is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            parser.parse(arrayOf("delete", "--id", "abc"))
        }
    }
}
