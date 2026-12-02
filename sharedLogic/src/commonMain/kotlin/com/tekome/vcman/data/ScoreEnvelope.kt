package com.tekome.vcman.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private val envelopeJson =
    Json {
        ignoreUnknownKeys = true
    }

@Serializable
internal data class ScoreEnvelope(
    val subjectName: String,
    val overallSummary: String,
    val scores: List<QuestionScore>,
)

@Serializable
internal data class QuestionScore(
    val id: String,
    val rawScore: Double,
    val comment: String,
    val sourceUrl: String? = null,
)

internal fun decodeScoreEnvelope(raw: String): ScoreEnvelope {
    val candidates = findBalancedBraceCandidates(raw).sortedByDescending { it.length }.toList()
    if (candidates.isEmpty()) {
        throw AnalysisException(AnalysisError.InvalidResponse("LLM response does not contain a JSON object"))
    }

    var firstFailure: SerializationException? = null
    for (candidate in candidates) {
        try {
            return envelopeJson.decodeFromString(ScoreEnvelope.serializer(), candidate)
        } catch (e: SerializationException) {
            if (firstFailure == null) firstFailure = e
        }
    }
    throw AnalysisException(AnalysisError.InvalidResponse("LLM response is not valid JSON"), firstFailure)
}

private fun findBalancedBraceCandidates(text: String): Sequence<String> =
    text.indices
        .asSequence()
        .filter { text[it] == '{' }
        .mapNotNull { start -> balancedEnd(text, start)?.let { end -> text.substring(start, end) } }

private fun balancedEnd(
    text: String,
    start: Int,
): Int? {
    var depth = 0
    var inString = false
    var i = start
    while (i < text.length) {
        val c = text[i]
        if (inString) {
            when (c) {
                '\\' -> i++
                '"' -> inString = false
            }
        } else {
            when (c) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> if (--depth == 0) return i + 1
            }
        }
        i++
    }
    return null
}
