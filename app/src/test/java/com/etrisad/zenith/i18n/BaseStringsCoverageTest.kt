package com.etrisad.zenith.i18n

import org.junit.Assert.assertTrue
import org.junit.Test

class BaseStringsCoverageTest {

    /** Every key constant declared in StringKey's nested objects. */
    private fun allKeys(): List<String> =
        StringKey::class.java.declaredClasses.flatMap { group ->
            group.declaredFields
                .filter { it.type == String::class.java && java.lang.reflect.Modifier.isStatic(it.modifiers) }
                .map { it.get(null) as String }
        }

    @Test
    fun everyKeyHasEnglishText() {
        val keys = allKeys()
        assertTrue("found no keys; reflection broke", keys.size > 1000)
        val missing = keys.filter { BaseStrings.values[it].isNullOrBlank() }
        // A missing entry renders the raw key (e.g. "permission.grant") on screen.
        assertTrue("keys without English text: $missing", missing.isEmpty())
    }

    @Test
    fun noValueLeaksKotlinTemplates() {
        val leaked = BaseStrings.values.filterValues { Regex("""(?<!%\d)(?<!%\d\d)\$(\{|[A-Za-z_])""").containsMatchIn(it) }
        assertTrue("values printing a Kotlin template literally: ${leaked.keys}", leaked.isEmpty())
    }

    @Test
    fun noTextIsJustItsOwnCodeName() {
        // Animation names such as "SelectScale" are never shown, so only words that start in lower case matter.
        val codeWords = BaseStrings.values.filter { (key, text) ->
            text == key.substringAfterLast('.') && Regex("[a-z]+(?:[A-Z0-9][A-Za-z0-9]*)+").matches(text)
        }
        assertTrue("texts showing a code name: ${codeWords.keys}", codeWords.isEmpty())
    }
}
