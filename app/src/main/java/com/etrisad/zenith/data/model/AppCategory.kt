package com.etrisad.zenith.data.model

import androidx.annotation.Keep
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey

@Keep
data class AppCategory(
    val id: String,
    val labelKey: String = "",
    val customLabel: String = "",
    val descriptionKey: String = "",
    val customDescription: String = "",
    val iconKey: String,
    val colorArgb: Int? = null,
    val isCustom: Boolean = false
) {
    val label: String
        get() = if (customLabel.isNotBlank()) customLabel
        else if (labelKey.isNotBlank()) AppStringsHolder.current.t(labelKey)
        else id
    val description: String
        get() = if (customDescription.isNotBlank()) customDescription
        else if (descriptionKey.isNotBlank()) AppStringsHolder.current.t(descriptionKey)
        else ""
    companion object {
        val PRODUCTIVE = AppCategory(
            id = "PRODUCTIVE",
            labelKey = StringKey.AppCategory.productiveLabel,
            descriptionKey = StringKey.AppCategory.productive,
            iconKey = "productive"
        )
        val SOCIAL = AppCategory(
            id = "SOCIAL",
            labelKey = StringKey.AppCategory.socialLabel,
            descriptionKey = StringKey.AppCategory.social,
            iconKey = "social"
        )
        val LEISURE = AppCategory(
            id = "LEISURE",
            labelKey = StringKey.AppCategory.leisureLabel,
            descriptionKey = StringKey.AppCategory.leisure,
            iconKey = "leisure"
        )
        val UTILITIES = AppCategory(
            id = "UTILITIES",
            labelKey = StringKey.AppCategory.utilitiesLabel,
            descriptionKey = StringKey.AppCategory.utilities,
            iconKey = "utilities"
        )
        val UNCATEGORIZED = AppCategory(
            id = "UNCATEGORIZED",
            labelKey = StringKey.AppCategory.uncategorizedLabel,
            descriptionKey = StringKey.AppCategory.uncategorized,
            iconKey = "uncategorized"
        )

        val assignable: List<AppCategory> = listOf(PRODUCTIVE, SOCIAL, LEISURE, UTILITIES)
        val builtIns: List<AppCategory> = assignable + UNCATEGORIZED

        fun fromStorage(raw: String?): AppCategory =
            builtIns.firstOrNull { it.id == raw } ?: UNCATEGORIZED
    }
}