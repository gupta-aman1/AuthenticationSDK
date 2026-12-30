package com.example.core.localization

import java.util.Locale

/**
 * Languages of the app's screens. To add one: add it here, add its name to the
 * language menu, and translate the strings*.xml files into a new values folder.
 */
enum class AppLanguage(val tag: String) {
    ENGLISH("en-IN"),
    HINDI("hi-IN");

    val locale: Locale get() = Locale.forLanguageTag(tag)

    companion object {
        val DEFAULT = ENGLISH

        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: DEFAULT
    }
}
