package com.example.core.localization

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources

class LanguageSettings(val current: AppLanguage, val onSelect: (AppLanguage) -> Unit)

/** The selected language, for the language menu. */
val LocalLanguageSettings = staticCompositionLocalOf { LanguageSettings(AppLanguage.DEFAULT) {} }

/**
 * Shows [content] in [language]. Only the resources behind stringResource() are
 * replaced, dialogs and menus included. The activity is not recreated, so nothing
 * the user has typed is lost.
 *
 * LocalContext and the default locale stay as they are on purpose: invoices,
 * challans and guarantees are made from them and must always be in English.
 */
@Composable
fun LocalizedContent(
    language: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current

    val resources = remember(context, configuration, language) {
        context.localizedResources(language, configuration)
    }

    CompositionLocalProvider(
        LocalResources provides resources,
        LocalLanguageSettings provides LanguageSettings(language, onLanguageSelected),
        content = content
    )
}

/** Strings missing in [language] come from the default values folder, which is English. */
fun Context.localizedResources(
    language: AppLanguage,
    configuration: Configuration = resources.configuration
): Resources = createConfigurationContext(
    Configuration(configuration).apply { setLocale(language.locale) }
).resources
