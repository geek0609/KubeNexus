package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink

/** A container image's full name, linked to its registry page when it has a public one. */
@Composable
internal fun ImageName(
    image: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    val linkStyle = SpanStyle(
        color = MaterialTheme.colorScheme.primary,
        textDecoration = TextDecoration.Underline,
    )
    Text(
        text = imagePageUrl(image)?.let { url ->
            buildAnnotatedString {
                withLink(LinkAnnotation.Url(url, TextLinkStyles(linkStyle))) { append(image) }
            }
        } ?: AnnotatedString(image),
        style = style,
        fontFamily = FontFamily.Monospace,
        color = color,
        modifier = modifier,
    )
}

/**
 * The web page about [image], or null for a registry that is not known to have one, such as a
 * private one or registry.k8s.io.
 */
internal fun imagePageUrl(image: String): String? {
    val name = image.substringBefore('@')
    val first = name.substringBefore('/', missingDelimiterValue = "")
    val hasRegistry = '.' in first || ':' in first || first == "localhost"
    val registry = if (hasRegistry) first else "docker.io"
    val path = if (hasRegistry) name.substringAfter('/') else name
    val repository = path.substringBefore(':')
    if (repository.isBlank()) return null
    return when (registry) {
        "docker.io", "index.docker.io", "registry-1.docker.io" -> dockerHubUrl(repository)
        "quay.io" -> "https://quay.io/repository/$repository"
        // Forwards to the package's page on GitHub.
        "ghcr.io" -> "https://ghcr.io/$repository"
        "public.ecr.aws" -> "https://gallery.ecr.aws/$repository"
        "mcr.microsoft.com" -> "https://mcr.microsoft.com/artifact/mar/$repository"
        // These two serve images that are published on Docker Hub and have no pages of their own.
        "docker.gitea.com" -> dockerHubUrl("gitea/$repository")
        "lscr.io" -> dockerHubUrl(repository)
        else -> null
    }
}

private fun dockerHubUrl(repository: String): String {
    val official = repository.removePrefix("library/")
    return if ('/' in official) "https://hub.docker.com/r/$official" else "https://hub.docker.com/_/$official"
}
