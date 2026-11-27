package com.chenliyi.expense

import com.chenliyi.expense.cli.CommandParser
import com.chenliyi.expense.cli.CommandRunner
import com.chenliyi.expense.service.ExpenseService
import com.chenliyi.expense.storage.FileCsvRepository
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Process entry point. Kept thin: build the components, parse and run the command,
 * map recoverable failures to a non-zero exit code.
 */
fun main(args: Array<String>) {
    kotlin.system.exitProcess(run(args))
}

/** Separated from [main] so it can be exercised by tests without exiting the JVM. */
fun run(args: Array<String>): Int {
    val repository = FileCsvRepository(resolveDataFile())
    val service = ExpenseService(repository)
    val parser = CommandParser()
    val runner = CommandRunner(service)

    return try {
        val command = parser.parse(args)
        runner.run(command)
    } catch (e: IllegalArgumentException) {
        System.err.println("Error: ${e.message}")
        1
    }
}

/** Data file location: override with the EXPENSE_FILE environment variable. */
fun resolveDataFile(): Path {
    val env = System.getenv("EXPENSE_FILE")
    if (!env.isNullOrBlank()) return Paths.get(env)
    return Paths.get(System.getProperty("user.home"), ".expense-tracker", "expenses.csv")
}
