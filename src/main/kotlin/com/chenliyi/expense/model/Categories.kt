package com.chenliyi.expense.model

/**
 * Fixed set of expense categories with a small validation helper.
 */
object Categories {
    val ALL: List<String> =
        listOf(
            "food",
            "transport",
            "entertainment",
            "housing",
            "shopping",
            "health",
            "other",
        )

    fun isValid(category: String): Boolean = category.trim().lowercase() in ALL

    fun normalize(category: String): String = category.trim().lowercase()
}
