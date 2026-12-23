package dev.hridaya.kubenexus.presentation.deployments.create

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.model.DeploymentDraft
import dev.hridaya.kubenexus.presentation.common.components.AnimatedPresence
import dev.hridaya.kubenexus.presentation.common.components.AppTextField
import dev.hridaya.kubenexus.presentation.common.components.ErrorBanner
import dev.hridaya.kubenexus.presentation.common.components.FormGroup
import dev.hridaya.kubenexus.presentation.common.components.NamespacePicker
import dev.hridaya.kubenexus.presentation.common.components.ReplicaStepper
import dev.hridaya.kubenexus.presentation.common.components.SectionTitle
import dev.hridaya.kubenexus.presentation.common.components.SingleChoiceButtonGroup
import dev.hridaya.kubenexus.presentation.common.components.StepHeader

@Composable
internal fun CreateDeploymentFormFields(
    uiState: CreateDeploymentUiState,
    onAction: (CreateDeploymentUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        StepHeader(step = 1, description = "Configure the workload")

        AnimatedPresence(uiState.errorMessage) { message ->
            ErrorBanner(
                message = message,
                onDismiss = { onAction(CreateDeploymentUiAction.DismissError) },
            )
        }

        FormGroup {
            val nameError = uiState.fieldErrors["name"]
            AppTextField(
                value = uiState.name,
                onValueChange = { onAction(CreateDeploymentUiAction.NameChanged(it)) },
                label = { Text(text = "Name") },
                placeholder = { Text(text = "my-web-app") },
                isError = nameError != null,
                supportingText = nameError?.let { error ->
                    { Text(text = error, color = MaterialTheme.colorScheme.error) }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            NamespacePicker(
                selectedNamespace = uiState.namespace,
                namespaceError = uiState.fieldErrors["namespace"],
                availableNamespaces = uiState.availableNamespaces,
                onSelectNamespace = { onAction(CreateDeploymentUiAction.NamespaceSelected(it)) },
                onCreateNamespaceClick = { onAction(CreateDeploymentUiAction.CreateNamespaceClicked) },
            )

            val imageError = uiState.fieldErrors["image"]
            AppTextField(
                value = uiState.image,
                onValueChange = { onAction(CreateDeploymentUiAction.ImageChanged(it)) },
                label = { Text(text = "Image") },
                placeholder = { Text(text = "nginx:1.27") },
                isError = imageError != null,
                supportingText = imageError?.let { error ->
                    { Text(text = error, color = MaterialTheme.colorScheme.error) }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        FormGroup {
            val replicasError = uiState.fieldErrors["replicas"]
            FlowRow(
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = "Replicas", style = MaterialTheme.typography.titleMedium)
                ReplicaStepper(
                    value = uiState.replicas,
                    onValueChange = { onAction(CreateDeploymentUiAction.ReplicasChanged(it)) },
                    range = DeploymentDraft.MIN_REPLICAS..DeploymentDraft.MAX_REPLICAS,
                    isError = replicasError != null,
                    imeAction = ImeAction.Next,
                )
            }
            replicasError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            val portError = uiState.fieldErrors["containerPort"]
            AppTextField(
                value = uiState.containerPort,
                onValueChange = { onAction(CreateDeploymentUiAction.ContainerPortChanged(it)) },
                label = { Text(text = "Container port") },
                isError = portError != null,
                supportingText = portError?.let { error ->
                    { Text(text = error, color = MaterialTheme.colorScheme.error) }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = if (uiState.serviceType != DeploymentDraft.SERVICE_TYPE_NONE) {
                        ImeAction.Next
                    } else {
                        ImeAction.Done
                    },
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SectionTitle(text = "Expose with Service")

        SingleChoiceButtonGroup(
            options = DeploymentDraft.SERVICE_TYPES,
            selected = uiState.serviceType,
            label = { it },
            onSelect = { onAction(CreateDeploymentUiAction.ServiceTypeSelected(it)) },
            buttonSize = ToggleButtonSize.Medium,
        )

        if (uiState.serviceType != DeploymentDraft.SERVICE_TYPE_NONE) {
            FormGroup {
                val servicePortError = uiState.fieldErrors["servicePort"]
                AppTextField(
                    value = uiState.servicePort,
                    onValueChange = { onAction(CreateDeploymentUiAction.ServicePortChanged(it)) },
                    label = { Text(text = "Service port") },
                    isError = servicePortError != null,
                    supportingText = servicePortError?.let { error ->
                        { Text(text = error, color = MaterialTheme.colorScheme.error) }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
