package com.tekome.vcman.ui

import androidx.compose.runtime.Composable
import com.tekome.vcman.presentation.AnalysisFailure
import com.tekome.vcman.presentation.RequiredFieldId
import org.jetbrains.compose.resources.stringResource
import vcman.sharedui.generated.resources.Res
import vcman.sharedui.generated.resources.error_ambiguous_subject
import vcman.sharedui.generated.resources.error_api
import vcman.sharedui.generated.resources.error_api_status
import vcman.sharedui.generated.resources.error_invalid_response
import vcman.sharedui.generated.resources.error_missing_fields
import vcman.sharedui.generated.resources.error_network
import vcman.sharedui.generated.resources.error_not_configured
import vcman.sharedui.generated.resources.error_rubric_not_found
import vcman.sharedui.generated.resources.error_unexpected
import vcman.sharedui.generated.resources.error_web_search_key_rejected
import vcman.sharedui.generated.resources.error_web_search_no_credits
import vcman.sharedui.generated.resources.required_rubric_questions
import vcman.sharedui.generated.resources.setup_subject_label

@Composable
internal fun AnalysisFailure.asText(): String =
    when (this) {
        is AnalysisFailure.MissingFields ->
            stringResource(Res.string.error_missing_fields, fields.map { it.label() }.joinToString(", "))

        AnalysisFailure.RubricNotFound -> stringResource(Res.string.error_rubric_not_found)

        AnalysisFailure.NotConfigured -> stringResource(Res.string.error_not_configured)

        AnalysisFailure.Network -> stringResource(Res.string.error_network)

        is AnalysisFailure.Api ->
            httpStatus?.let { stringResource(Res.string.error_api_status, it) }
                ?: stringResource(Res.string.error_api)

        AnalysisFailure.InvalidResponse -> stringResource(Res.string.error_invalid_response)

        is AnalysisFailure.AmbiguousSubject -> stringResource(Res.string.error_ambiguous_subject, explanation)

        is AnalysisFailure.WebSearchRejected ->
            stringResource(
                if (httpStatus == HTTP_PAYMENT_REQUIRED) Res.string.error_web_search_no_credits else Res.string.error_web_search_key_rejected,
            )

        AnalysisFailure.Unexpected -> stringResource(Res.string.error_unexpected)
    }

private const val HTTP_PAYMENT_REQUIRED = 402

/** Localized field name; reuses the setup-screen labels so each term has a single source. */
@Composable
internal fun RequiredFieldId.label(): String =
    stringResource(
        when (this) {
            RequiredFieldId.RubricQuestions -> Res.string.required_rubric_questions
            RequiredFieldId.Subject -> Res.string.setup_subject_label
        },
    )
