package com.example.core.ui.components

import android.app.DatePickerDialog
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.view.ContextThemeWrapper
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.core.R
import java.util.Calendar

@Composable
fun DateField(
    label: String,
    value: String,
    onDateSelected: (String) -> Unit,
    error: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resources = LocalResources.current

    // Disabled text field khud click nahi leta, isliye click ek
    // overlay Box par hai — warna picker kabhi kabhi nahi khulta.
    Box(modifier) {

        OutlinedTextField(
            value = value,
            onValueChange = {},
            modifier = Modifier.fillMaxWidth(),
            label = { Text(label) },
            placeholder = { Text(stringResource(R.string.date_placeholder)) },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            },
            readOnly = true,
            enabled = false,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                // disabled hone par bhi normal field jaisa dikhe
                disabledContainerColor = MaterialTheme.colorScheme.surface,
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledBorderColor = if (error != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.outline
                },
                disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledSupportingTextColor = MaterialTheme.colorScheme.error
            )
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable {

                    val calendar = Calendar.getInstance()

                    val language = resources.languageOnly()
                    DatePickerDialog(
                        LocalizedDialogContext(context, language),
                        { _, year, month, day ->
                            val date = "$day/${month + 1}/$year"
                            onDateSelected(date)
                        },
                        calendar.get(Calendar.YEAR),
                        calendar.get(Calendar.MONTH),
                        calendar.get(Calendar.DAY_OF_MONTH)
                    ).apply {
                        // The calendar starts with the phone's language, whatever its context says.
                        datePicker.dispatchConfigurationChanged(language)
                    }.show()
                }
        )
    }
}

private fun Resources.languageOnly(): Configuration {
    val locale = configuration.locales[0]
    return Configuration().apply { setLocale(locale) }
}

/** The screen's own context and theme, with the texts of the selected language. */
private class LocalizedDialogContext(base: Context, language: Configuration) : ContextThemeWrapper(base, 0) {

    init {
        applyOverrideConfiguration(language)
    }

    /** Keeps the theme copied from the screen; 0 would otherwise replace it with a default one. */
    override fun onApplyThemeResource(theme: Resources.Theme, resid: Int, first: Boolean) = Unit
}
