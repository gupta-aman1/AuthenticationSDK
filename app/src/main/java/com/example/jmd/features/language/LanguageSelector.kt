package com.example.jmd.features.language

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalLanguageSettings
import com.example.jmd.R

private val AppLanguage.label: Int
    get() = when (this) {
        AppLanguage.ENGLISH -> R.string.language_english
        AppLanguage.HINDI -> R.string.language_hindi
    }

/** Dropdown showing the selected language, in the chip style of the dashboard header. */
@Composable
fun LanguageDropdown(contentColor: Color, modifier: Modifier = Modifier) {

    var expanded by remember { mutableStateOf(false) }

    Box(modifier) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(contentColor.copy(alpha = 0.16f))
                .clickable(role = Role.DropdownList) { expanded = true }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Translate,
                contentDescription = stringResource(R.string.language),
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(LocalLanguageSettings.current.current.label),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
        }
        LanguageMenu(expanded, onDismiss = { expanded = false })
    }
}

/** The same menu behind an icon, for top bars. */
@Composable
fun LanguageIconButton() {

    var expanded by remember { mutableStateOf(false) }

    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.Translate, contentDescription = stringResource(R.string.language))
        }
        LanguageMenu(expanded, onDismiss = { expanded = false })
    }
}

@Composable
private fun LanguageMenu(expanded: Boolean, onDismiss: () -> Unit) {

    val settings = LocalLanguageSettings.current

    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        AppLanguage.entries.forEach { language ->

            val isSelected = language == settings.current

            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(language.label),
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                },
                trailingIcon = if (isSelected) {
                    { Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                } else {
                    null
                },
                onClick = {
                    onDismiss()
                    settings.onSelect(language)
                }
            )
        }
    }
}
