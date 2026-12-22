package com.etrisad.zenith.i18n

import java.util.Locale

/** Zenith's texts by their [StringKey]. */
class AppStrings {

    fun t(key: String, vararg args: Any?): String {
        val template = BaseStrings.values[key] ?: key
        if (args.isEmpty()) return template
        return try {
            String.format(Locale.getDefault(), template, *args)
        } catch (_: Exception) {
            template
        }
    }

    /** [one] for exactly 1, otherwise [many]; both show the number. */
    fun count(number: Int, one: String, many: String): String = t(if (number == 1) one else many, number)
}
