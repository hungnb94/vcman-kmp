package com.tekome.vcman.presentation

/** The rubrics the Setup screen can pick from. */
sealed interface RubricOptions {
    /** Nothing read from storage yet; distinct from an empty [Loaded]. */
    data object Loading : RubricOptions

    data class Loaded(
        val rubrics: List<RubricSummary>,
    ) : RubricOptions

    data object LoadFailed : RubricOptions
}
