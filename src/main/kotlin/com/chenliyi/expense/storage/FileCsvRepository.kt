package com.chenliyi.expense.storage

import com.chenliyi.expense.model.Expense
import java.math.BigDecimal
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate

/**
 * File-backed repository that persists expenses as CSV rows.
 *
 * Column order: id,date,category,amount,note. Fields containing commas,
 * quotes or newlines are quoted and doubled, following RFC 4180.
 */
class FileCsvRepository(private val file: Path) : ExpenseRepository {

    private companion object {
        const val COLUMN_COUNT = 5
        const val COL_ID = 0
        const val COL_DATE = 1
        const val COL_CATEGORY = 2
        const val COL_AMOUNT = 3
        const val COL_NOTE = 4
    }

    override fun findAll(): List<Expense> {
        if (!Files.exists(file)) return emptyList()
        return Files.readAllLines(file, Charsets.UTF_8)
            .filter { it.isNotBlank() }
            .map { line -> parseLine(line) }
            .map { fields ->
                require(fields.size == COLUMN_COUNT) { "Malformed CSV row: $fields" }
                Expense(
                    id = fields[COL_ID].toLong(),
                    date = LocalDate.parse(fields[COL_DATE]),
                    category = fields[COL_CATEGORY],
                    amount = BigDecimal(fields[COL_AMOUNT]),
                    note = fields[COL_NOTE]
                )
            }
    }

    override fun saveAll(expenses: List<Expense>) {
        Files.createDirectories(file.parent)
        val lines = expenses.map { e ->
            listOf(
                e.id.toString(),
                e.date.toString(),
                e.category,
                e.amount.toPlainString(),
                e.note
            ).joinToString(",") { escape(it) }
        }
        Files.write(file, lines, Charsets.UTF_8)
    }

    override fun nextId(): Long = findAll().maxOfOrNull { it.id }?.plus(1) ?: 1L

    private fun escape(field: String): String {
        val needsQuote = field.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuote) "\"" + field.replace("\"", "\"\"") + "\"" else field
    }

    // RFC 4180 parsing is an inherently nested quote/branch state machine;
    // the depth is local to this parser and kept readable here.
    @Suppress("NestedBlockDepth")
    private fun parseLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                inQuotes -> {
                    if (c == '"') {
                        if (i + 1 < line.length && line[i + 1] == '"') {
                            sb.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        sb.append(c)
                    }
                }
                c == '"' -> inQuotes = true
                c == ',' -> {
                    out.add(sb.toString())
                    sb.clear()
                }
                else -> sb.append(c)
            }
            i++
        }
        out.add(sb.toString())
        return out
    }
}
