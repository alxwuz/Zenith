package com.etrisad.zenith.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

class AppStrings(
    private val overrides: Map<String, String> = emptyMap(),
    val localeTag: String = ""
) {

    fun t(key: String, vararg args: Any): String {
        val template = overrides[key]?.takeIf { it.isNotBlank() } ?: BaseStrings.values[key] ?: key
        if (args.isEmpty()) return template
        return try {
            String.format(Locale.getDefault(), template, *args)
        } catch (_: Exception) {
            // A translation with broken placeholders falls back to English instead of showing raw %1$s.
            val english = BaseStrings.values[key] ?: return template
            try { String.format(Locale.getDefault(), english, *args) } catch (_: Exception) { english }
        }
    }

    fun overrideOf(key: String): String? = overrides[key]

    val overrideCount: Int get() = overrides.size
}

val LocalAppStrings = staticCompositionLocalOf { AppStrings() }
