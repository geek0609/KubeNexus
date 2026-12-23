package dev.hridaya.kubenexus.presentation.common.components

/** The health a row's status shape conveys; mapped to theme colors when drawn. */
enum class StatusTone {
    Healthy,
    Pending,

    /** Working, but not fully or not reliably. */
    Warning,
    Completed,
    Failed,
    Unknown,
}
