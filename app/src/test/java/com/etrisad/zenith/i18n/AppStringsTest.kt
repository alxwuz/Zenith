package com.etrisad.zenith.i18n

import org.junit.Assert.assertEquals
import org.junit.Test

class AppStringsTest {

    private val key = StringKey.Language.importFailed // "Import failed: %1$s"

    @Test
    fun validTranslationIsFormatted() {
        assertEquals("Fallo: x", AppStrings(mapOf(key to "Fallo: %1\$s")).t(key, "x"))
    }

    @Test
    fun brokenPlaceholderFallsBackToEnglish() {
        // %1$d with a String argument throws; the user should still see a real message.
        assertEquals("Import failed: x", AppStrings(mapOf(key to "Fallo: %1\$d")).t(key, "x"))
    }
}
