package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** The destructive action that ends an object's page. */
@Composable
internal fun DeleteResourceButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    LargeActionButton(
        text = text,
        onClick = onClick,
        icon = AppIcons.Outlined.DeleteOutline,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        modifier = modifier,
    )
}
