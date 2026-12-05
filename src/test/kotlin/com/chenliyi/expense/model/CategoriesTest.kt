package com.chenliyi.expense.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CategoriesTest {
    @Test
    fun `isValid tolerates case and surrounding spaces`() {
        // The service normalises before validating, so a test that only ever passes lower-case
        // input would not notice if isValid stopped normalising on its own.
        assertTrue(Categories.isValid("Food"))
        assertTrue(Categories.isValid("  TRANSPORT  "))
        assertTrue(Categories.isValid("other"))
        assertFalse(Categories.isValid("groceries"))
        assertFalse(Categories.isValid(""))
        assertFalse(Categories.isValid("   "))
    }

    @Test
    fun `normalize trims and lowercases`() {
        assertEquals("food", Categories.normalize("  FoOd "))
        assertEquals("other", Categories.normalize("OTHER"))
        assertEquals("", Categories.normalize("  "))
    }

    @Test
    fun `the category list is fixed and duplicate-free`() {
        assertEquals(7, Categories.ALL.size)
        assertEquals(Categories.ALL.size, Categories.ALL.toSet().size)
    }
}
