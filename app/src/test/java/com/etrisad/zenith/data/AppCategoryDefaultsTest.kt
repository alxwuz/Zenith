package com.etrisad.zenith.data

import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.AppCategoryDefaults
import org.junit.Assert.assertEquals
import org.junit.Test

class AppCategoryDefaultsTest {
    @Test
    fun shortKeywordsMatchWholeWordsOnly() {
        assertEquals(null, AppCategoryDefaults.forPackage("com.lenovo.hub", "Lenovo Hub"))
        assertEquals(null, AppCategoryDefaults.forPackage("org.brilliant.android", "Brilliant"))
        assertEquals(AppCategory.UTILITIES, AppCategoryDefaults.forPackage("id.co.bri.brimo", "BRImo"))
        assertEquals(AppCategory.LEISURE, AppCategoryDefaults.forPackage("com.example.viewer", "Smart TV"))
    }
}
