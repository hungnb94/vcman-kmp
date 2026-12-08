package com.tekome.vcman.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class ScoreEnvelopeTest {
    private val validEnvelope =
        """
        {
          "subjectName": "Acme Inc",
          "overallSummary": "Solid fundamentals",
          "scores": [
            {"id": "q1", "rawScore": 8.5, "comment": "Strong", "sourceUrl": "https://example.com/a"},
            {"id": "q2", "rawScore": 6.0, "comment": "OK", "sourceUrl": null}
          ]
        }
        """.trimIndent()

    @Test
    fun decodeScoreEnvelope_mapsEveryFieldOneToOne() {
        val envelope = decodeScoreEnvelope(validEnvelope)

        assertEquals("Acme Inc", envelope.subjectName)
        assertEquals("Solid fundamentals", envelope.overallSummary)
        assertEquals(2, envelope.scores.size)

        val q1 = envelope.scores[0]
        assertEquals("q1", q1.id)
        assertEquals(8.5, q1.rawScore)
        assertEquals("Strong", q1.comment)
        assertEquals("https://example.com/a", q1.sourceUrl)

        assertNull(envelope.scores[1].sourceUrl)
    }

    @Test
    fun decodeScoreEnvelope_toleratesCodeFenceAndPreamble() {
        val wrapped = "Sure, here is the analysis:\n```json\n$validEnvelope\n```\nHope that helps!"

        val envelope = decodeScoreEnvelope(wrapped)

        assertEquals("Acme Inc", envelope.subjectName)
    }

    @Test
    fun decodeScoreEnvelope_ignoresUnknownKeys() {
        val withExtra =
            """
            {"subjectName":"X","overallSummary":"Y","unexpectedField":"noise","scores":[
                {"id":"q","label":"L","weight":1.0,"rawScore":1.0,"comment":"C","extraField":true}
            ]}
            """.trimIndent()

        val envelope = decodeScoreEnvelope(withExtra)

        assertEquals("X", envelope.subjectName)
    }

    @Test
    fun decodeScoreEnvelope_emptyScoresKeepsSummaryForTheReconciler() {
        val raw = """{"subjectName":"X","overallSummary":"Ambiguous: X Inc vs X Corp","scores":[]}"""

        val envelope = decodeScoreEnvelope(raw)

        assertEquals(emptyList(), envelope.scores)
        assertEquals("Ambiguous: X Inc vs X Corp", envelope.overallSummary)
    }

    @Test
    fun decodeScoreEnvelope_missingRequiredFieldIsInvalidResponse() {
        val raw = """{"subjectName":"X"}"""

        val exception =
            assertFailsWith<AnalysisException> {
                decodeScoreEnvelope(raw)
            }

        assertIs<AnalysisError.InvalidResponse>(exception.error)
    }

    @Test
    fun decodeScoreEnvelope_nonJsonIsInvalidResponse() {
        val exception =
            assertFailsWith<AnalysisException> {
                decodeScoreEnvelope("I'm sorry, I cannot help with that.")
            }

        assertIs<AnalysisError.InvalidResponse>(exception.error)
    }

    @Test
    fun decodeScoreEnvelope_wrongTypeIsInvalidResponse() {
        val raw =
            """
            {"subjectName":"X","overallSummary":"Y","scores":[
                {"id":"q","rawScore":"not-a-number","comment":"C"}
            ]}
            """.trimIndent()

        val exception =
            assertFailsWith<AnalysisException> {
                decodeScoreEnvelope(raw)
            }

        assertIs<AnalysisError.InvalidResponse>(exception.error)
    }

    @Test
    fun decodeScoreEnvelope_preamblePostambleWithBracesOutsideCodeFence() {
        val raw = "Preamble {not JSON} here\n$validEnvelope\nPostamble {also not JSON}"

        val envelope = decodeScoreEnvelope(raw)

        assertEquals("Acme Inc", envelope.subjectName)
    }

    @Test
    fun decodeScoreEnvelope_codeFenceWithPreamblePostambleContainingBraces() {
        val raw = "```json\n{ \"ignored\": { \"nested\": \"object\" } }\n$validEnvelope\n```"

        val envelope = decodeScoreEnvelope(raw)

        assertEquals("Acme Inc", envelope.subjectName)
    }

    @Test
    fun decodeScoreEnvelope_jsonWithEscapedQuotesAndBracesInStringValues() {
        val raw =
            """
            {
              "subjectName": "Test",
              "overallSummary": "Summary",
              "scores": [
                {
                  "id": "q1",
                  "rawScore": 5.0,
                  "comment": "Value with \"escaped quotes\" and {braces} inside",
                  "sourceUrl": null
                }
              ]
            }
            """.trimIndent()

        val envelope = decodeScoreEnvelope(raw)

        assertEquals("Test", envelope.subjectName)
        assertEquals("Value with \"escaped quotes\" and {braces} inside", envelope.scores.single().comment)
    }

    @Test
    fun decodeScoreEnvelope_multipleJsonCandidatesPicksLargest() {
        val raw = "Small {}\n$validEnvelope\nExtra { small: 1 }"

        val envelope = decodeScoreEnvelope(raw)

        assertEquals("Acme Inc", envelope.subjectName)
    }

    @Test
    fun decodeScoreEnvelope_emptyObjectBecomesInvalidResponse() {
        val raw = "{}"

        val exception =
            assertFailsWith<AnalysisException> {
                decodeScoreEnvelope(raw)
            }

        assertIs<AnalysisError.InvalidResponse>(exception.error)
    }

    @Test
    fun decodeScoreEnvelope_unbalancedBraceInPreambleStillFindsEnvelope() {
        val raw = "Scores use the {0-10 scale, see below:\n$validEnvelope"

        val envelope = decodeScoreEnvelope(raw)

        assertEquals("Acme Inc", envelope.subjectName)
    }

    @Test
    fun decodeScoreEnvelope_missingScoresKeyIsInvalidResponseNotAmbiguous() {
        val raw = """{"subjectName":"X","overallSummary":"Truncated"}"""

        val exception =
            assertFailsWith<AnalysisException> {
                decodeScoreEnvelope(raw)
            }

        assertIs<AnalysisError.InvalidResponse>(exception.error)
    }

    @Test
    fun decodeScoreEnvelope_largerNonEnvelopeObjectDoesNotHideEnvelope() {
        val echoedInput = """{"rubric": {"title": "${"x".repeat(2_000)}", "questions": [{"id": "q1"}]}}"""
        val raw = "Input was:\n$echoedInput\nResult:\n$validEnvelope"

        val envelope = decodeScoreEnvelope(raw)

        assertEquals("Acme Inc", envelope.subjectName)
    }

    @Test
    fun decodeScoreEnvelope_fencedNonEnvelopeFallsBackToUnfencedEnvelope() {
        val raw = "Example format:\n```json\n{\"example\": true}\n```\n$validEnvelope"

        val envelope = decodeScoreEnvelope(raw)

        assertEquals("Acme Inc", envelope.subjectName)
    }

    @Test
    fun decodeScoreEnvelope_falseBalancedMatchInProseDoesNotSwallowEnvelope() {
        val raw = "Note {\"quote} here\n" + validEnvelope.replace("\"Strong\"", "\"Strong } lead\"")

        val envelope = decodeScoreEnvelope(raw)

        assertEquals("Acme Inc", envelope.subjectName)
    }
}
