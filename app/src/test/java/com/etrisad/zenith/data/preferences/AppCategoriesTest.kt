package com.etrisad.zenith.data.preferences

import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.CategoryCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppCategoriesTest {
    private val settings = ApplicationProvider.getApplicationContext<ZenithApplication>().userPreferencesRepository

    /** Ten apps were picked for an own category, and six arrived. */
    @Test
    fun noAppGetsLost() = runBlocking {
        val apps = (1..10).map { "com.app$it" }
        val own = settings.addCustomCategory("Zed", "", "social", 1)
        settings.setAppCategories(apps, own)
        assertEquals(apps.toSet(), settings.userPreferencesFlow.first { "com.app10" in it.appCategories }.appCategories.filterValues { it == own.id }.keys)

        runBlocking { apps.forEach { app -> launch(Dispatchers.IO) { settings.setAppCategory(app, AppCategory.SOCIAL) } } }
        val social = settings.userPreferencesFlow.first { preferences -> apps.all { preferences.appCategories[it] == AppCategory.SOCIAL.id } }
        assertEquals(10, social.appCategories.size)
    }

    @Test
    fun uncategorizedStaysWhenChosen() = runBlocking {
        val youtube = "com.google.android.youtube"
        assertFalse(CategoryCatalog(UserPreferences()).resolve(youtube) == AppCategory.UNCATEGORIZED)
        settings.setAppCategory(youtube, AppCategory.UNCATEGORIZED)
        val chosen = settings.userPreferencesFlow.first { youtube in it.appCategories }
        assertEquals(AppCategory.UNCATEGORIZED, CategoryCatalog(chosen).resolve(youtube))
    }
}
