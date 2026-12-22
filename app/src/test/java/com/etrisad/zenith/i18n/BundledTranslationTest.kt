package com.etrisad.zenith.i18n

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class BundledTranslationTest {
    @Test
    fun anUpdateAddsNewTextsAndKeepsTheUsersOwn() {
        val saved = """{"locale":"de","name":"Deutsch","strings":{"a":"mine"}}"""
        val bundled = """{"locale":"de","strings":{"a":"theirs","b":"new"}}"""
        val merged = JSONObject(TranslationRepository.addMissingStrings(saved, bundled))
        assertEquals("mine", merged.getJSONObject("strings").getString("a"))
        assertEquals("new", merged.getJSONObject("strings").getString("b"))
        assertEquals("Deutsch", merged.getString("name"))
        assertEquals(saved, TranslationRepository.addMissingStrings(saved, saved)) // nothing new: the file is left alone
    }
}
