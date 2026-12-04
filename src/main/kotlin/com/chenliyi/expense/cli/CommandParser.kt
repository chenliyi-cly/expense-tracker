package com.chenliyi.expense.cli

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException

/**
 * Converts raw command-line arguments into a [Command].
 *
 * Options use a `--name value` (or short `-n value`) form. Any parsing problem
 * raises [IllegalArgumentException] with a human-readable message.
 */
class CommandParser {
    fun parse(args: Array<String>): Command {
        if (args.isEmpty()) return Command.Help
        val subcommand = args[0].lowercase()
        val options = parseOptions(args.drop(1))
        return when (subcommand) {
            "help", "-h", "--help" -> Command.Help
            "list", "ls" -> Command.ListExpenses
            "delete", "rm" -> parseDelete(options)
            "update", "edit" -> parseUpdate(options)
            "add" -> parseAdd(options)
            "report", "summary" -> parseReport(options)
            else -> throw IllegalArgumentException("Unknown command '$subcommand'.")
        }
    }

    private fun parseOptions(tokens: List<String>): Map<String, String> {
        val options = mutableMapOf<String, String>()
        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            require(token.startsWith("-")) { "Unexpected argument '$token'." }
            val key = token.removePrefix("--").removePrefix("-")
            require(i + 1 < tokens.size) { "Missing value for option '--$key'." }
            options[key] = tokens[i + 1]
            i += 2
        }
        return options
    }

    private fun parseAdd(options: Map<String, String>): Command.Add {
        val dateText = options["date"] ?: options["d"]
        requireNotNull(dateText) { "Missing --date (YYYY-MM-DD)." }
        val category = options["category"] ?: options["c"]
        requireNotNull(category) { "Missing --category." }
        val amountText = options["amount"] ?: options["a"]
        requireNotNull(amountText) { "Missing --amount." }
        val note = options["note"] ?: options["n"] ?: ""

        val date =
            try {
                LocalDate.parse(dateText)
            } catch (e: DateTimeParseException) {
                throw IllegalArgumentException("Invalid date '$dateText'. Use YYYY-MM-DD.", e)
            }
        val amount =
            try {
                BigDecimal(amountText)
            } catch (e: NumberFormatException) {
                throw IllegalArgumentException("Invalid amount '$amountText'. Use a number such as 12.50.", e)
            }
        return Command.Add(date, category, amount, note)
    }

    private fun parseUpdate(options: Map<String, String>): Command.Update {
        val idText = options["id"] ?: options["i"]
        requireNotNull(idText) { "Missing --id." }
        val id =
            try {
                idText.toLong()
            } catch (e: NumberFormatException) {
                throw IllegalArgumentException("Invalid id '$idText'. Use a number such as 3.", e)
            }
        val amountText = options["amount"] ?: options["a"]
        val amount =
            amountText?.let {
                try {
                    BigDecimal(it)
                } catch (e: NumberFormatException) {
                    throw IllegalArgumentException("Invalid amount '$it'. Use a number such as 12.50.", e)
                }
            }
        return Command.Update(
            id = id,
            category = options["category"] ?: options["c"],
            amount = amount,
            note = options["note"] ?: options["n"],
        )
    }

    private fun parseReport(options: Map<String, String>): Command.Report {
        val monthText = options["month"] ?: options["m"] ?: return Command.Report(null)
        val month =
            try {
                YearMonth.parse(monthText)
            } catch (e: DateTimeParseException) {
                throw IllegalArgumentException("Invalid month '$monthText'. Use YYYY-MM.", e)
            }
        return Command.Report(month)
    }

    private fun parseDelete(options: Map<String, String>): Command.Delete {
        val idText = options["id"] ?: options["i"]
        requireNotNull(idText) { "Missing --id." }
        val id =
            try {
                idText.toLong()
            } catch (e: NumberFormatException) {
                throw IllegalArgumentException("Invalid id '$idText'. Use a number such as 3.", e)
            }
        return Command.Delete(id)
    }
}
