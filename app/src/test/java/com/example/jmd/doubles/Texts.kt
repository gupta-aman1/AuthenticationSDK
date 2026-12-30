package com.example.jmd.doubles

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.localization.AppLanguage
import com.example.core.localization.UiText
import com.example.core.localization.localizedResources

fun UiText.inEnglish(): String = shownIn(AppLanguage.ENGLISH)

fun UiText.shownIn(language: AppLanguage): String =
    resolve(ApplicationProvider.getApplicationContext<Context>().localizedResources(language))
