package com.rafi.jomi.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rafi.jomi.R
import com.rafi.jomi.core.BanglaDigits
import com.rafi.jomi.ui.theme.TextFieldShape

/**
 * Numeric input field that accepts both Bangla and English digits, shows a clear button,
 * and renders inline validation errors in Bangla.
 */
@Composable
fun NumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    errorText: String? = null,
    imeAction: ImeAction = ImeAction.Done
) {
    val focusManager = LocalFocusManager.current

    Column(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = { raw ->
                val filtered = filterNumericInput(raw)
                onValueChange(filtered)
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = label) },
            suffix = suffix?.let { { Text(text = it, style = MaterialTheme.typography.labelLarge) } },
            trailingIcon = {
                if (value.isNotEmpty()) {
                    IconButton(onClick = { onValueChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Clear,
                            contentDescription = stringResource(R.string.cd_clear)
                        )
                    }
                }
            },
            isError = errorText != null,
            singleLine = true,
            shape = TextFieldShape,
            textStyle = MaterialTheme.typography.titleMedium,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = imeAction
            ),
            keyboardActions = KeyboardActions(
                onDone = { focusManager.clearFocus() }
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            )
        )
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp)
            )
        }
    }
}

private fun filterNumericInput(raw: String): String {
    val sb = StringBuilder(raw.length)
    var hasDot = false
    for (ch in raw) {
        when {
            ch in '0'..'9' || ch in '\u09E6'..'\u09EF' -> sb.append(ch)
            ch == '.' && !hasDot -> {
                hasDot = true
                sb.append(ch)
            }
            ch == '-' && sb.isEmpty() -> {
                // Ignore negative sign; land/length inputs are non-negative, or let BanglaDigits validate.
            }
        }
    }
    return BanglaDigits.normaliseInput(sb.toString()).let { normalised ->
        // Preserve the user's Bangla digits while keeping only valid decimal characters.
        if (raw.any { it in '\u09E6'..'\u09EF' }) sb.toString() else normalised
    }
}
