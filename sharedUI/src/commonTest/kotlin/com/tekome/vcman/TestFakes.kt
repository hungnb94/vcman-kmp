package com.tekome.vcman

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.CreationExtras
import com.tekome.vcman.data.ApiKey
import com.tekome.vcman.data.LlmProviderType
import com.tekome.vcman.data.LlmSettings
import com.tekome.vcman.data.SettingsRepository
import com.tekome.vcman.data.WebSearchSettings
import com.tekome.vcman.data.rubric.RubricRepository
import com.tekome.vcman.domain.IdGenerator
import com.tekome.vcman.domain.Rubric
import com.tekome.vcman.domain.RubricQuestion
import com.tekome.vcman.domain.RubricSection
import com.tekome.vcman.presentation.RubricSummary
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.reflect.KClass
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

internal class InMemorySettingsRepository(
    var settings: LlmSettings? = null,
    var webSearch: WebSearchSettings = WebSearchSettings.Off,
) : SettingsRepository {
    override suspend fun load(): LlmSettings? = settings

    override suspend fun save(settings: LlmSettings) {
        this.settings = settings
    }

    override suspend fun loadWebSearch(): WebSearchSettings = webSearch

    override suspend fun saveWebSearch(settings: WebSearchSettings) {
        webSearch = settings
    }
}

internal fun configuredSettings(
    providerType: LlmProviderType = LlmProviderType.AnthropicCompatible,
    key: String = "sk-configured",
) = LlmSettings(providerType, ApiKey(key), providerType.defaultBaseUrl, providerType.defaultModel)

/** [assisted] builds ViewModels that read their arguments from [CreationExtras], like `assistedMetroViewModel`. */
internal class TestViewModelFactory(
    vararg providers: Pair<KClass<out ViewModel>, () -> ViewModel>,
    assisted: Map<KClass<out ViewModel>, (CreationExtras) -> ViewModel> = emptyMap(),
) : MetroViewModelFactory() {
    override val viewModelProviders: Map<KClass<out ViewModel>, () -> ViewModel> = providers.toMap()

    override val assistedFactoryProviders: Map<KClass<out ViewModel>, () -> ViewModelAssistedFactory> =
        assisted.mapValues { (_, create) ->
            {
                object : ViewModelAssistedFactory {
                    override fun create(extras: CreationExtras): ViewModel = create(extras)
                }
            }
        }
}

internal class SequentialIdGenerator(
    private val prefix: String = "id",
) : IdGenerator {
    private var next = 1

    override fun newId(): String = "$prefix${next++}"
}

@OptIn(ExperimentalTime::class)
internal class FixedClock(
    private val epochMillis: Long,
) : Clock {
    override fun now(): Instant = Instant.fromEpochMilliseconds(epochMillis)
}

internal class InMemoryRubricRepository(
    initial: List<Rubric> = emptyList(),
) : RubricRepository {
    private val rubrics = MutableStateFlow(initial.associateBy { it.id })

    val stored: List<Rubric>
        get() = rubrics.value.values.toList()

    override fun observeAll(): Flow<List<Rubric>> =
        rubrics.map { byId -> byId.values.sortedByDescending { it.updatedAtEpochMillis } }

    override suspend fun get(id: String): Rubric? = rubrics.value[id]

    override suspend fun save(rubric: Rubric) {
        rubrics.update { it + (rubric.id to rubric) }
    }

    override suspend fun delete(id: String) {
        rubrics.update { it - id }
    }
}

internal fun testRubric(
    id: String,
    title: String = "Rubric $id",
    updatedAtEpochMillis: Long = 0L,
    questionCount: Int = 1,
) = Rubric(
    id = id,
    title = title,
    description = "",
    sections =
        listOf(
            RubricSection(
                id = "$id.s",
                name = "Section",
                questions = List(questionCount) { RubricQuestion(id = "$id.q$it", text = "Question $it", weight = 1.0, guidance = "") },
            ),
        ),
    updatedAtEpochMillis = updatedAtEpochMillis,
)

internal fun Rubric.summary() = RubricSummary(id, title, questionCount, updatedAtEpochMillis)
