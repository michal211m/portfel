package pl.portfel.ui.common

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.Flow

/** Zbiera jednorazowe komunikaty z ViewModelu i wyświetla je jako Snackbar. */
@Composable
fun CollectMessages(messages: Flow<UiMessage>, snackbarHostState: SnackbarHostState) {
    val context = LocalContext.current
    LaunchedEffect(messages) {
        messages.collect { msg ->
            val text = context.getString(msg.text, *msg.args.toTypedArray())
            val result = snackbarHostState.showSnackbar(
                message = text,
                actionLabel = msg.actionLabel?.let(context::getString),
                duration = if (msg.action != null) SnackbarDuration.Long else SnackbarDuration.Short,
                withDismissAction = msg.action == null,
            )
            if (result == SnackbarResult.ActionPerformed) msg.action?.invoke()
        }
    }
}
