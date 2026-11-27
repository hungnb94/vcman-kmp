package com.tekome.vcman.data

import com.tekome.vcman.domain.LanguageTag
import com.tekome.vcman.domain.Rubric
import com.tekome.vcman.domain.RubricQuestion
import com.tekome.vcman.domain.RubricSection
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class KoogScoreAnalysisServiceTest {
    private val rubric =
        Rubric(
            id = "r1",
            title = "Rubric",
            description = "",
            sections = listOf(RubricSection("s1", "Team", listOf(RubricQuestion("q1", "Founder", 2.0, "")))),
            updatedAtEpochMillis = 0L,
        )

    private val fakePromptBuilder =
        object : PromptBuilder {
            override fun buildSystemPrompt(
                rubric: Rubric,
                webSearchAvailable: Boolean,
            ): String = "SYSTEM:${rubric.title}:search=$webSearchAvailable"

            override fun buildUserPrompt(
                subjectQuery: String,
                outputLanguage: LanguageTag,
            ): String = "USER:${outputLanguage.value}:$subjectQuery"
        }

    private val validEnvelope =
        """
        {"subjectName":"Acme","overallSummary":"Great fit","scores":[
          {"id":"q1","rawScore":8.0,"comment":"Strong","sourceUrl":"https://example.com"}
        ]}
        """.trimIndent()

    private fun serviceWith(
        resolver: LlmChatResolver,
        searchToolResolver: (WebSearchToolConfig) -> WebSearchTool = defaultSearchToolResolver(HttpClient(MockEngine { respondOk() })),
        nowMillis: () -> Long = { 42L },
    ) = KoogScoreAnalysisService(
        llmChatResolver = resolver,
        searchToolResolver = searchToolResolver,
        promptBuilder = fakePromptBuilder,
        nowMillis = nowMillis,
    )

    private fun requestConfig(
        providerType: LlmProviderType = LlmProviderType.AnthropicCompatible,
        searchTool: WebSearchToolConfig? = null,
    ) = LlmRequestConfig(settings = validSettings(providerType, key = "key"), searchTool = searchTool)

    @Test
    fun analyze_validEnvelopeReturnsMappedReport() =
        runTest {
            val chat = LlmChat { _, _, _ -> validEnvelope }
            val service = serviceWith({ chat }, nowMillis = { 999L })

            val result = service.analyze(rubric, "Acme Inc", requestConfig(), LanguageTag.Default)

            val report = result.getOrThrow()
            assertEquals("Acme", report.subjectName)
            assertEquals("Rubric", report.rubricTitle)
            assertEquals(999L, report.generatedAtEpochMillis)
            val question =
                report.sections
                    .single()
                    .questions
                    .single()
            assertEquals("q1", question.id)
            assertEquals("Founder", question.label)
            assertEquals(2.0, question.weight)
            assertEquals(8.0, question.rawScore)
            assertEquals("https://example.com", question.sourceUrl)
        }

    @Test
    fun analyze_missingRubricQuestionReturnsInvalidResponse() =
        runTest {
            val raw = """{"subjectName":"Acme","overallSummary":"S","scores":[{"id":"other","rawScore":5.0,"comment":"c"}]}"""
            val service = serviceWith({ LlmChat { _, _, _ -> raw } })

            val result = service.analyze(rubric, "Acme", requestConfig(), LanguageTag.Default)

            assertIs<AnalysisError.InvalidResponse>(assertIs<AnalysisException>(result.exceptionOrNull()).error)
        }

    @Test
    fun analyze_emptyScoresReturnsAmbiguousSubject() =
        runTest {
            val raw = """{"subjectName":"X","overallSummary":"Ambiguous: Foo Inc vs Foo Corp","scores":[]}"""
            val chat = LlmChat { _, _, _ -> raw }
            val service = serviceWith({ chat })

            val result = service.analyze(rubric, "Foo", requestConfig(), LanguageTag.Default)

            val exception = assertIs<AnalysisException>(result.exceptionOrNull())
            val error = assertIs<AnalysisError.AmbiguousSubject>(exception.error)
            assertEquals("Ambiguous: Foo Inc vs Foo Corp", error.explanation)
        }

    @Test
    fun analyze_chatThrowsIOExceptionReturnsNetwork() =
        runTest {
            val chat = LlmChat { _, _, _ -> throw IOException("connection refused") }
            val service = serviceWith({ chat })

            val result = service.analyze(rubric, "Acme", requestConfig(), LanguageTag.Default)

            val exception = assertIs<AnalysisException>(result.exceptionOrNull())
            assertEquals(AnalysisError.Network, exception.error)
        }

    @Test
    fun analyze_chatThrowsResponseExceptionReturnsApiError() =
        runTest {
            val unauthorizedClient =
                HttpClient(MockEngine { respond("nope", HttpStatusCode.Unauthorized) }) {
                    expectSuccess = true
                }
            val chat =
                LlmChat { _, _, _ ->
                    unauthorizedClient.get("https://example.invalid/v1/messages")
                    error("unreachable")
                }
            val service = serviceWith({ chat })

            val result = service.analyze(rubric, "Acme", requestConfig(), LanguageTag.Default)

            val exception = assertIs<AnalysisException>(result.exceptionOrNull())
            assertEquals(AnalysisError.ApiError(401), exception.error)
        }

    @Test
    fun analyze_garbageResponseReturnsInvalidResponse() =
        runTest {
            val chat = LlmChat { _, _, _ -> "not json at all" }
            val service = serviceWith({ chat })

            val result = service.analyze(rubric, "Acme", requestConfig(), LanguageTag.Default)

            assertIs<AnalysisError.InvalidResponse>(assertIs<AnalysisException>(result.exceptionOrNull()).error)
        }

    @Test
    fun analyze_cancellationIsRethrownNotWrapped() =
        runTest {
            val chat = LlmChat { _, _, _ -> throw CancellationException("cancelled") }
            val service = serviceWith({ chat })

            assertFailsWith<CancellationException> {
                service.analyze(rubric, "Acme", requestConfig(), LanguageTag.Default)
            }
        }

    @Test
    fun analyze_resolverReceivesSavedSettingsForEveryProvider() =
        runTest {
            val received = mutableListOf<LlmSettings>()
            val chat = LlmChat { _, _, _ -> validEnvelope }
            val resolver: LlmChatResolver = { settings ->
                received += settings
                chat
            }
            val service = serviceWith(resolver)

            LlmProviderType.entries.forEach { service.analyze(rubric, "Acme", requestConfig(it), LanguageTag.Default) }

            assertEquals(LlmProviderType.entries.map { validSettings(it, key = "key") }, received)
        }

    @Test
    fun analyze_nullSearchToolPassesNoTools() =
        runTest {
            var capturedTools: List<WebSearchTool>? = null
            val chat =
                LlmChat { _, _, tools ->
                    capturedTools = tools
                    validEnvelope
                }
            val service = serviceWith({ chat })

            service.analyze(rubric, "Acme", requestConfig(searchTool = null), LanguageTag.Default)

            assertEquals(emptyList(), capturedTools)
        }

    @Test
    fun analyze_firecrawlConfigPassesMatchingTool() =
        runTest {
            var capturedTools: List<WebSearchTool>? = null
            val chat =
                LlmChat { _, _, tools ->
                    capturedTools = tools
                    validEnvelope
                }
            val service = serviceWith({ chat })

            service.analyze(
                rubric,
                "Acme",
                requestConfig(searchTool = WebSearchToolConfig.Firecrawl(ApiKey("firecrawl-key"))),
                LanguageTag.Default,
            )

            assertEquals(1, capturedTools?.size)
            assertIs<RecordingWebSearchTool>(capturedTools!!.first())
        }

    private fun searchingService(
        search: WebSearchTool,
        afterSearch: () -> String = { validEnvelope },
    ) = serviceWith(
        resolver = {
            LlmChat { _, _, tools ->
                tools.forEach { tool -> runCatching { tool.search("acme") } }
                afterSearch()
            }
        },
        searchToolResolver = { search },
    )

    private val firecrawlConfig = requestConfig(searchTool = WebSearchToolConfig.Firecrawl(ApiKey("firecrawl-key")))

    @Test
    fun analyze_tellsPromptBuilderWhetherSearchIsAttached() =
        runTest {
            var capturedSystem: String? = null
            val service =
                serviceWith(
                    resolver = {
                        LlmChat { system, _, _ ->
                            capturedSystem = system
                            validEnvelope
                        }
                    },
                    searchToolResolver = { WebSearchTool { emptyList() } },
                )

            service.analyze(rubric, "Acme", firecrawlConfig, LanguageTag.Default)

            assertEquals("SYSTEM:Rubric:search=true", capturedSystem)
        }

    @Test
    fun analyze_withoutSearchToolReportIsNotFlaggedSkipped() =
        runTest {
            val result = serviceWith({ LlmChat { _, _, _ -> validEnvelope } }).analyze(rubric, "Acme", requestConfig(), LanguageTag.Default)

            assertEquals(false, result.getOrThrow().webSearchSkipped)
        }

    @Test
    fun analyze_unavailableSearchStillSucceedsAndFlagsReport() =
        runTest {
            val service = searchingService(WebSearchTool { throw WebSearchUnavailableException(503) })

            val result = service.analyze(rubric, "Acme", firecrawlConfig, LanguageTag.Default)

            assertEquals(true, result.getOrThrow().webSearchSkipped)
        }

    @Test
    fun analyze_successfulSearchDoesNotFlagReport() =
        runTest {
            val service = searchingService(WebSearchTool { emptyList() })

            val result = service.analyze(rubric, "Acme", firecrawlConfig, LanguageTag.Default)

            assertEquals(false, result.getOrThrow().webSearchSkipped)
        }

    @Test
    fun analyze_rejectedKeyFailsEvenWhenTheAgentStillAnswers() =
        runTest {
            val service = searchingService(WebSearchTool { throw AnalysisException(AnalysisError.WebSearchRejected(402)) })

            val result = service.analyze(rubric, "Acme", firecrawlConfig, LanguageTag.Default)

            assertEquals(AnalysisError.WebSearchRejected(402), (result.exceptionOrNull() as AnalysisException).error)
        }

    @Test
    fun analyze_rejectedKeyWinsOverTheAgentFailureItCaused() =
        runTest {
            val service =
                searchingService(
                    search = WebSearchTool { throw AnalysisException(AnalysisError.WebSearchRejected(401)) },
                    afterSearch = { throw IOException("agent gave up") },
                )

            val result = service.analyze(rubric, "Acme", firecrawlConfig, LanguageTag.Default)

            assertEquals(AnalysisError.WebSearchRejected(401), (result.exceptionOrNull() as AnalysisException).error)
        }

    @Test
    fun analyze_passesPromptBuilderOutputVerbatim() =
        runTest {
            var capturedSystem: String? = null
            var capturedUser: String? = null
            val chat =
                LlmChat { system, user, _ ->
                    capturedSystem = system
                    capturedUser = user
                    validEnvelope
                }
            val service = serviceWith({ chat })

            service.analyze(rubric, "Acme Query", requestConfig(), LanguageTag.parse("vi"))

            assertEquals("SYSTEM:Rubric:search=false", capturedSystem)
            assertEquals("USER:vi:Acme Query", capturedUser)
        }
}
