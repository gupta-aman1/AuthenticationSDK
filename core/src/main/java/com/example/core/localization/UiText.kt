package com.example.core.localization

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources

/**
 * A message as its translation key and values. It becomes text only when it is
 * shown, so a message already on the screen follows a change of language too.
 * [args] can be plain values, which are never translated, or other [UiText]s.
 */
data class UiText(@param:StringRes val id: Int, val args: List<Any>) {

    constructor(@StringRes id: Int, vararg args: Any) : this(id, args.toList())

    fun resolve(resources: Resources): String =
        if (args.isEmpty()) {
            resources.getString(id)
        } else {
            resources.getString(id, *args.map { if (it is UiText) it.resolve(resources) else it }.toTypedArray())
        }
}

@Composable
fun UiText.asString(): String = resolve(LocalResources.current)
