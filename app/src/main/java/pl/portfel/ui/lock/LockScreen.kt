package pl.portfel.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import pl.portfel.R

/** Stan ekranu blokady. [lockedOutSeconds] > 0 oznacza czasową blokadę po zbyt wielu próbach. */
data class LockUiState(
    val error: Boolean = false,
    val failedAttempts: Int = 0,
    val lockedOutSeconds: Int = 0,
    val checking: Boolean = false,
)

@Composable
fun LockScreen(state: LockUiState, onSubmit: (String) -> Unit) {
    var pin by rememberSaveable { mutableStateOf("") }
    val submit = {
        if (pin.isNotEmpty()) {
            onSubmit(pin)
            pin = ""
        }
    }
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.lock_title), style = MaterialTheme.typography.headlineSmall)
            val enabled = state.lockedOutSeconds == 0 && !state.checking
            OutlinedTextField(
                value = pin,
                onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                label = { Text(stringResource(R.string.field_pin)) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                isError = state.error,
                enabled = enabled,
                supportingText = {
                    when {
                        state.lockedOutSeconds > 0 -> Text(stringResource(R.string.lock_locked_out, state.lockedOutSeconds))
                        state.error -> Text(stringResource(R.string.lock_wrong_pin, state.failedAttempts))
                    }
                },
                singleLine = true,
                modifier = Modifier.widthIn(max = 320.dp).testTag("pin"),
            )
            Button(onClick = submit, enabled = enabled, modifier = Modifier.widthIn(min = 160.dp)) {
                Text(stringResource(R.string.unlock))
            }
        }
    }
}
