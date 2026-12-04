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
 * quotes or newlines are quoted and doubled, following RFC 4180; the reader
 * splits records only outside quotes, so a quoted field may span lines.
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
        val text = Files.readString(file, Charsets.UTF_8)
        return parseRecords(text)
            .filter { record -> record.any { it.isNotBlank() } }
            .map { fields ->
                require(fields.size == COLUMN_COUNT) { "Malformed CSV row: $fields" }
                Expense(
                    id = fields[COL_ID].toLong(),
                    date = LocalDate.parse(fields[COL_DATE]),
                    category = fields[COL_CATEGORY],
                    amount = BigDecimal(fields[COL_AMOUNT]),
                    note = fields[COL_NOTE],
                )
            }
    }

    override fun saveAll(expenses: List<Expense>) {
        Files.createDirectories(file.parent)
        val lines =
            expenses.map { e ->
                listOf(
                    e.id.toString(),
                    e.date.toString(),
                    e.category,
                    e.amount.toPlainString(),
                    e.note,
                ).joinToString(",") { escape(it) }
            }
        Files.write(file, lines, Charsets.UTF_8)
    }

    override fun nextId(): Long = findAll().maxOfOrNull { it.id }?.plus(1) ?: 1L

    private fun escape(field: String): String {
        val needsQuote = field.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuote) "\"" + field.replace("\"", "\"\"") + "\"" else field
    }

    // RFC 4180 parsing. Each call consumes one character and reports how many it used, so the
    // scanner stays a loop and the quote rules live in one place.
    private fun parseRecords(text: String): List<List<String>> {
        val builder = RecordBuilder()
        var i = 0
        while (i < text.length) {
            i += builder.consume(text, i)
        }
        return builder.finish()
    }

    /** Accumulates records one character at a time. */
    private class RecordBuilder {
        private val records = mutableListOf<List<String>>()
        private var fields = mutableListOf<String>()
        private val current = StringBuilder()
        private var inQuotes = false

        /** Consumes the character at [index] and returns how many characters were used. */
        fun consume(
            text: String,
            index: Int,
        ): Int = if (inQuotes) consumeQuoted(text, index) else consumeBare(text, index)

        private fun consumeQuoted(
            text: String,
            index: Int,
        ): Int {
            val c = text[index]
            val escaped = c == '"' && index + 1 < text.length && text[index + 1] == '"'
            return when {
                escaped -> {
                    current.append('"')
                    2
                }
                c == '"' -> {
                    inQuotes = false
                    1
                }
                else -> {
                    current.append(c)
                    1
                }
            }
        }

        private fun consumeBare(
            text: String,
            index: Int,
        ): Int {
            when (val c = text[index]) {
                '"' -> inQuotes = true
                ',' -> endField()
                '\r', '\n' -> {
                    endRecord()
                    return lineEndingLength(text, index)
                }
                else -> current.append(c)
            }
            return 1
        }

        private fun lineEndingLength(
            text: String,
            index: Int,
        ): Int = if (text[index] == '\r' && index + 1 < text.length && text[index + 1] == '\n') 2 else 1

        private fun endField() {
            fields.add(current.toString())
            current.clear()
        }

        private fun endRecord() {
            endField()
            records.add(fields)
            fields = mutableListOf()
        }

        fun finish(): List<List<String>> {
            if (fields.isNotEmpty() || current.isNotEmpty()) endRecord()
            return records
        }
    }
}
