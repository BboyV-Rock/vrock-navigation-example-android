package com.vrock.navigationexample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
internal fun OsrmSettingsControl(
    current: () -> OsrmDemoSettings,
    onSave: (OsrmDemoSettings) -> Unit,
    enabled: Boolean,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { editing = true }, enabled = enabled) {
        Text(stringResource(R.string.osrm_settings_title))
    }
    if (!editing) return

    val settings = current()
    var endpoint by rememberSaveable { mutableStateOf(settings.endpoint) }
    var query by rememberSaveable { mutableStateOf(settings.query) }
    val edited = OsrmDemoSettings(endpoint.trim(), query.trim())
    AlertDialog(
        onDismissRequest = { editing = false },
        title = { Text(stringResource(R.string.osrm_settings_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text(stringResource(R.string.osrm_settings_endpoint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    isError = endpoint.isNotBlank() && !edited.isValid,
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.osrm_settings_query)) },
                    supportingText = { Text(stringResource(R.string.osrm_settings_query_hint)) },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = enabled && edited.isValid,
                onClick = {
                    onSave(edited)
                    editing = false
                },
            ) { Text(stringResource(R.string.osrm_settings_apply)) }
        },
        dismissButton = {
            TextButton(onClick = { editing = false }) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}
