package com.tekome.vcman.ui

import androidx.compose.runtime.Composable

/**
 * Intercepts the system back gesture while [enabled]. Per platform because the non-deprecated APIs differ:
 * Android dispatches back through `androidx.activity`, iOS through `androidx.navigationevent`.
 */
@Composable
internal expect fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
)
