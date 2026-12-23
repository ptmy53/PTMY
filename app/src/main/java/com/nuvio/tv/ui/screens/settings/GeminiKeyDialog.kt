package com.nuvio.tv.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.screens.collection.NuvioTextField
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames

/**
 * Dublaj için Gemini API anahtarı girme diyaloğu.
 * Anahtar SharedPreferences ("dublaj" / api_key) içine yazılır; APK'ya gömülmez.
 */
@Composable
internal fun GeminiApiKeyDialog(
    initialKey: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var key by remember { mutableStateOf(initialKey) }
    val fieldFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { fieldFocusRequester.requestFocusAfterFrames() }

    NuvioDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.dublaj_gemini_key_title),
        subtitle = stringResource(R.string.dublaj_gemini_key_subtitle),
        width = 560.dp,
        contentPadding = 20.dp,
        contentSpacing = 12.dp
    ) {
        NuvioTextField(
            value = key,
            onValueChange = { key = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "AQ...",
            focusRequester = fieldFocusRequester
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).height(40.dp)
            ) {
                Text(stringResource(R.string.action_cancel))
            }
            Button(
                onClick = { onConfirm(key.trim()) },
                enabled = key.isNotBlank(),
                modifier = Modifier.weight(1f).height(40.dp)
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}
