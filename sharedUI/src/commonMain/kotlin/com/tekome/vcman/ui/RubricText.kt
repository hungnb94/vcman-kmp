package com.tekome.vcman.ui

import androidx.compose.runtime.Composable
import com.tekome.vcman.presentation.QuestionDraft
import com.tekome.vcman.presentation.RubricFieldError
import org.jetbrains.compose.resources.stringResource
import vcman.sharedui.generated.resources.Res
import vcman.sharedui.generated.resources.decimal_separator
import vcman.sharedui.generated.resources.rubric_error_question_text_blank
import vcman.sharedui.generated.resources.rubric_error_section_name_blank
import vcman.sharedui.generated.resources.rubric_error_title_blank
import vcman.sharedui.generated.resources.rubric_error_weight_not_a_number
import vcman.sharedui.generated.resources.rubric_error_weight_out_of_range

/** Exhaustive on purpose: a new [RubricFieldError] does not build until it has a message. */
@Composable
internal fun RubricFieldError.asText(): String =
    when (this) {
        RubricFieldError.BlankTitle -> {
            stringResource(Res.string.rubric_error_title_blank)
        }

        is RubricFieldError.BlankSectionName -> {
            stringResource(Res.string.rubric_error_section_name_blank)
        }

        is RubricFieldError.BlankQuestionText -> {
            stringResource(Res.string.rubric_error_question_text_blank)
        }

        is RubricFieldError.WeightNotANumber -> {
            stringResource(Res.string.rubric_error_weight_not_a_number)
        }

        is RubricFieldError.WeightOutOfRange -> {
            stringResource(
                Res.string.rubric_error_weight_out_of_range,
                formatScore(QuestionDraft.MAX_WEIGHT, stringResource(Res.string.decimal_separator)),
            )
        }
    }

/** The section or question the error belongs to; null for rubric-level errors. */
internal val RubricFieldError.targetId: String?
    get() =
        when (this) {
            RubricFieldError.BlankTitle -> null
            is RubricFieldError.BlankSectionName -> sectionId
            is RubricFieldError.BlankQuestionText -> questionId
            is RubricFieldError.WeightNotANumber -> questionId
            is RubricFieldError.WeightOutOfRange -> questionId
        }

internal val RubricFieldError.isWeightError: Boolean
    get() =
        when (this) {
            RubricFieldError.BlankTitle,
            is RubricFieldError.BlankSectionName,
            is RubricFieldError.BlankQuestionText,
            -> false

            is RubricFieldError.WeightNotANumber,
            is RubricFieldError.WeightOutOfRange,
            -> true
        }
