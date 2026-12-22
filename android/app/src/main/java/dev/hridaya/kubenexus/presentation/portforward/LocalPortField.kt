package dev.hridaya.kubenexus.presentation.portforward

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import dev.hridaya.kubenexus.presentation.common.components.AppTextField

/**
 * Local port input shared by the pod and service forward dialogs. An empty field shows a
 * placeholder rather than an error, so a missing suggestion does not look like a mistake.
 */
@Composable
internal fun LocalPortField(
    input: String,
    errorMessage: String?,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shownError = errorMessage.takeIf { input.isNotBlank() }
    AppTextField(
        value = input,
        onValueChange = onChange,
        label = { Text("Local port") },
        placeholder = { Text("e.g. 8080") },
        prefix = { Text("127.0.0.1:") },
        singleLine = true,
        isError = shownError != null,
        supportingText = {
            Text(
                text = shownError
                    ?: if (input.isBlank()) "No free port to suggest. Enter one."
                    else "Defaults to the remote port plus 2000",
                color =
                    if (shownError != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}
