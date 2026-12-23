package dev.hridaya.kubenexus.presentation.explore.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.model.ResourceField
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** One field as `kubectl explain` lists it. */
@Composable
fun ResourceFieldCard(
    field: ResourceField,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = field.name,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "<${field.type}>",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.primary,
            )
            if (field.required) {
                Text(
                    text = "Required",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (field.description.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                ExplainDescriptionText(text = field.description)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ResourceFieldCardPreview() {
    KubeNexusTheme {
        ResourceFieldCard(
            field = ResourceField(
                name = "spec",
                type = "PodSpec",
                description = "Specification of the desired behavior of the pod.",
                required = true,
            ),
            modifier = Modifier.padding(16.dp),
        )
    }
}
