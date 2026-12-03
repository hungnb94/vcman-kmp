package com.tekome.vcman

import androidx.lifecycle.ViewModel
import com.tekome.vcman.data.ApiKey
import com.tekome.vcman.data.LlmProviderType
import com.tekome.vcman.data.LlmSettings
import com.tekome.vcman.data.SettingsRepository
import com.tekome.vcman.data.WebSearchSettings
import com.tekome.vcman.data.rubric.RubricRepository
import com.tekome.vcman.domain.Rubric
import com.tekome.vcman.domain.RubricQuestion
import com.tekome.vcman.domain.RubricSection
import com.tekome.vcman.presentation.RubricSummary
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.reflect.KClass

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

internal class TestViewModelFactory(
    vararg providers: Pair<KClass<out ViewModel>, () -> ViewModel>,
) : MetroViewModelFactory() {
    override val viewModelProviders: Map<KClass<out ViewModel>, () -> ViewModel> = providers.toMap()
}

internal class InMemoryRubricRepository(
    initial: List<Rubric> = emptyList(),
) : RubricRepository {
    private val rubrics = MutableStateFlow(initial.associateBy { it.id })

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
