package dev.hridaya.kubenexus.presentation.services.detail.components

import android.text.format.DateUtils
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hridaya.kubenexus.domain.resources.ServiceDetails
import dev.hridaya.kubenexus.presentation.common.components.HeroCard
import dev.hridaya.kubenexus.presentation.common.components.Tag

/** The address other workloads reach the service at. */
@Composable
internal fun ServiceOverviewCard(service: ServiceDetails, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    HeroCard(modifier = modifier) {
        Tag(text = service.type, containerColor = scheme.primary, contentColor = scheme.onPrimary)
        Text(
            text = "Cluster IP",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            text = service.clusterIP.ifBlank { "None" },
            style = MaterialTheme.typography.headlineLargeEmphasized,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 32.sp),
        )
        if (service.clusterIPs.size > 1) {
            Text(
                text = "All: ${service.clusterIPs.joinToString(", ")}",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
            )
        }
        Text(
            text = DateUtils.getRelativeTimeSpanString(service.creationTimestampMillis).toString(),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}
