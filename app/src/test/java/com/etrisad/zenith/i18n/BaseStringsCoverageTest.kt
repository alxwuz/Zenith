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
        val codeWords = BaseStrings.values.filter { (key, text) ->
            text == key.substringAfterLast('.') && Regex("[a-z]+(?:[A-Z0-9][A-Za-z0-9]*)+").matches(text)
        }
        assertTrue("texts showing a code name: ${codeWords.keys}", codeWords.isEmpty())
    }

    @Test
    fun everyKeyBelongsToAModule() {
        // A key without a module can't be found in the translation editor, but 100% needs it.
        val modules = TranslationModules.all.map { it.id }.toSet()
        val lost = BaseStrings.keys.map(TranslationModules::moduleOf).toSet() - modules
        assertTrue("modules missing from the editor: $lost", lost.isEmpty())
    }

    @Test
    fun noKeyIsListedTwice() {
        // In a map the last copy silently wins, so a fix in the first one would do nothing.
        val source = java.io.File("src/main/java/com/etrisad/zenith/i18n/BaseStrings.kt").readText()
        val twice = Regex("""^\s+StringKey\.(\w+\.\w+) to""", RegexOption.MULTILINE).findAll(source)
            .map { it.groupValues[1] }.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        assertTrue("keys listed twice: $twice", twice.isEmpty())
    }
}
