package dev.hridaya.kubenexus.presentation.resources

import dev.hridaya.kubenexus.presentation.resources.kinds.ArgoApplicationsPresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** Argo Rollouts, Workflows and Events serve other kinds from the same group. */
internal val ARGO_CD = KnownApi(
    group = "argoproj.io",
    title = "Argo CD",
    ownsGroup = false,
    kinds = linkedMapOf(
        "Application" to KnownKind(
            ArgoApplicationsPresentation.title,
            ArgoApplicationsPresentation.description,
            ArgoApplicationsPresentation.icon
        ),
        "ApplicationSet" to KnownKind(
            "ApplicationSets",
            "Templates that generate Applications",
            AppIcons.Outlined.ContentCopy
        ),
        "AppProject" to KnownKind(
            "AppProjects",
            "What may be deployed, and where",
            AppIcons.Outlined.Gavel
        ),
    ),
)
