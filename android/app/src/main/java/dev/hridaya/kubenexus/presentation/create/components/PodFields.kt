package dev.hridaya.kubenexus.presentation.create.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import dev.hridaya.kubenexus.domain.create.PodDraft

@Composable
internal fun PodFields(
    draft: PodDraft,
    errors: Map<String, String>,
    onChange: (PodDraft) -> Unit,
    namespacePicker: @Composable () -> Unit,
) {
    FormGroup {
        FormTextField(
            label = "Name",
            value = draft.name,
            error = errors["name"],
            onValueChange = { onChange(draft.copy(name = it)) },
            placeholder = "my-pod",
        )
        namespacePicker()
        FormTextField(
            label = "Image",
            value = draft.image,
            error = errors["image"],
            onValueChange = { onChange(draft.copy(image = it)) },
            placeholder = "nginx:1.27",
        )
        FormTextField(
            label = "Container port (optional)",
            value = draft.containerPort,
            error = errors["containerPort"],
            onValueChange = { onChange(draft.copy(containerPort = it)) },
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
        )
    }
}
